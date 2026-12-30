package com.example.ai

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.AspectRatio
import com.google.firebase.ai.type.ImageConfig
import com.google.firebase.ai.type.ImagePart
import com.google.firebase.ai.type.ImageSize
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.util.concurrent.TimeUnit

data class GeneratedImageResult(
    val bitmap: Bitmap,
    val remoteUrl: String? = null
)

data class GeneratedVideoResult(
    val videoUrl: String,
    val jobId: String? = null
)

class AiMediaEngine(
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(25, TimeUnit.SECONDS)
        .readTimeout(90, TimeUnit.SECONDS)
        .writeTimeout(25, TimeUnit.SECONDS)
        .build()
) {
    suspend fun generateImage(
        provider: AiProvider,
        apiKey: String,
        modelId: String,
        prompt: String,
        aspectRatio: String,
        sourceImage: Bitmap? = null
    ): GeneratedImageResult = withContext(Dispatchers.IO) {
        when (provider.type) {
            ProviderType.FIREBASE_GEMINI -> generateFirebaseImage(
                modelId = modelId.ifBlank { "gemini-nano-banana-2.1" },
                prompt = prompt,
                aspectRatio = aspectRatio,
                sourceImage = sourceImage
            )

            ProviderType.OPENAI,
            ProviderType.XKIRO,
            ProviderType.OPENROUTER,
            ProviderType.TOGETHER,
            ProviderType.FIREWORKS,
            ProviderType.CUSTOM_OPENAI,
            ProviderType.CUSTOM_GATEWAY -> generateOpenAiCompatibleImage(
                provider = provider,
                apiKey = apiKey,
                modelId = modelId,
                prompt = prompt,
                aspectRatio = aspectRatio
            )

            else -> throw IllegalStateException(
                "${provider.displayName} does not support image generation. Switch to Google Gemini (Studio Cloud), OpenAI, or an Image Gateway."
            )
        }
    }

    private suspend fun generateFirebaseImage(
        modelId: String,
        prompt: String,
        aspectRatio: String,
        sourceImage: Bitmap?
    ): GeneratedImageResult {
        val ratio = when (aspectRatio) {
            "16:9" -> AspectRatio.LANDSCAPE_16x9
            "9:16" -> AspectRatio.PORTRAIT_9x16
            "4:3" -> AspectRatio.LANDSCAPE_4x3
            "3:4" -> AspectRatio.PORTRAIT_3x4
            else -> AspectRatio.SQUARE_1x1
        }
        val config = generationConfig {
            responseModalities = listOf(ResponseModality.IMAGE)
            imageConfig = ImageConfig.builder()
                .setAspectRatio(ratio)
                .setImageSize(ImageSize.SIZE_1K)
                .build()
        }
        val model = Firebase.ai.generativeModel(
            modelName = modelId,
            generationConfig = config
        )

        val response = withTimeout(60_000L) {
            if (sourceImage != null) {
                model.generateContent(
                    content {
                        image(sourceImage)
                        text(prompt)
                    }
                )
            } else {
                model.generateContent(prompt)
            }
        }

        val imagePart = response.candidates.firstOrNull()
            ?.content?.parts?.filterIsInstance<ImagePart>()
            ?.firstOrNull()
            ?: throw IllegalStateException("No image was returned by $modelId.")

        return GeneratedImageResult(bitmap = imagePart.image)
    }

    private fun generateOpenAiCompatibleImage(
        provider: AiProvider,
        apiKey: String,
        modelId: String,
        prompt: String,
        aspectRatio: String
    ): GeneratedImageResult {
        if (provider.type.requiresApiKey && apiKey.isBlank()) {
            throw IllegalStateException("API key required for ${provider.displayName}. Add it in AI Providers.")
        }
        val size = when (aspectRatio) {
            "16:9" -> "1792x1024"
            "9:16" -> "1024x1792"
            else -> "1024x1024"
        }
        val url = "${provider.baseUrl.trimEnd('/')}/images/generations"
        val payload = JSONObject().apply {
            put("model", modelId)
            put("prompt", prompt)
            put("n", 1)
            put("size", size)
        }
        val reqBuilder = Request.Builder()
            .url(url)
            .addHeader("Content-Type", "application/json")
            .post(payload.toString().toRequestBody("application/json".toMediaType()))
        if (apiKey.isNotBlank()) reqBuilder.addHeader("Authorization", "Bearer $apiKey")

        httpClient.newCall(reqBuilder.build()).execute().use { resp ->
            val body = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                throw IllegalStateException(extractError(resp.code, body))
            }
            val first = JSONObject(body).optJSONArray("data")?.optJSONObject(0)
                ?: throw IllegalStateException("Provider returned empty image payload.")

            val b64 = first.optString("b64_json", "")
            if (b64.isNotBlank()) {
                val bytes = Base64.decode(b64, Base64.DEFAULT)
                val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                    ?: throw IllegalStateException("Failed to decode returned image bytes.")
                return GeneratedImageResult(bitmap = bmp)
            }

            val remoteUrl = first.optString("url", "")
            if (remoteUrl.isNotBlank()) {
                val imgReq = Request.Builder().url(remoteUrl).get().build()
                httpClient.newCall(imgReq).execute().use { imgResp ->
                    if (!imgResp.isSuccessful) {
                        throw IllegalStateException("Failed to download generated image (HTTP ${imgResp.code}).")
                    }
                    val bytes = imgResp.body?.bytes()
                        ?: throw IllegalStateException("Empty image download.")
                    val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                        ?: throw IllegalStateException("Failed to decode downloaded image.")
                    return GeneratedImageResult(bitmap = bmp, remoteUrl = remoteUrl)
                }
            }
            throw IllegalStateException("No image URL or base64 data returned.")
        }
    }

    suspend fun generateVideo(
        provider: AiProvider,
        apiKey: String,
        modelId: String,
        prompt: String,
        aspectRatio: String,
        durationSec: Int,
        sourceImage: Bitmap? = null,
        onStatusUpdate: (String) -> Unit
    ): GeneratedVideoResult = withContext(Dispatchers.IO) {
        if (!provider.supportsVideoGen) {
            throw IllegalStateException(
                "${provider.displayName} does not have video generation enabled. Configure OpenAI (Sora-enabled key) or a Custom Video endpoint in AI Providers."
            )
        }
        if (provider.type.requiresApiKey && apiKey.isBlank()) {
            throw IllegalStateException(
                "API key is missing for ${provider.displayName}. Add your valid API key in AI Providers to generate real videos."
            )
        }
        if (sourceImage != null && !provider.supportsImageToVideo) {
            throw IllegalStateException(
                "${provider.displayName} does not support Image-to-Video for the selected configuration."
            )
        }

        onStatusUpdate("Submitting video synthesis job...")
        val cleanBase = provider.baseUrl.trimEnd('/')
        val submitUrl = "$cleanBase/videos/generations"

        val payload = JSONObject().apply {
            put("model", modelId)
            put("prompt", prompt)
            put("aspect_ratio", aspectRatio)
            put("duration", durationSec)
            if (sourceImage != null) {
                val out = ByteArrayOutputStream()
                sourceImage.compress(Bitmap.CompressFormat.JPEG, 85, out)
                val b64 = Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
                put("image_url", "data:image/jpeg;base64,$b64")
            }
        }

        val reqBuilder = Request.Builder()
            .url(submitUrl)
            .addHeader("Content-Type", "application/json")
            .post(payload.toString().toRequestBody("application/json".toMediaType()))
        if (apiKey.isNotBlank()) reqBuilder.addHeader("Authorization", "Bearer $apiKey")

        val jobResponse = httpClient.newCall(reqBuilder.build()).execute().use { resp ->
            val body = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                throw IllegalStateException(extractError(resp.code, body))
            }
            JSONObject(body)
        }

        val directUrl = jobResponse.optString("video_url").ifBlank {
            jobResponse.optJSONArray("data")?.optJSONObject(0)?.optString("url").orEmpty()
        }
        if (directUrl.isNotBlank()) {
            return@withContext GeneratedVideoResult(videoUrl = directUrl)
        }

        val jobId = jobResponse.optString("id").ifBlank { jobResponse.optString("job_id") }
        if (jobId.isBlank()) {
            throw IllegalStateException("Video API did not return a video URL or job ID.")
        }

        repeat(45) { attempt ->
            delay(3_000L)
            onStatusUpdate("Rendering frames on provider (poll ${attempt + 1})...")
            val pollReq = Request.Builder()
                .url("$cleanBase/videos/generations/$jobId")
                .apply {
                    if (apiKey.isNotBlank()) addHeader("Authorization", "Bearer $apiKey")
                }
                .get()
                .build()

            httpClient.newCall(pollReq).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    throw IllegalStateException(extractError(resp.code, body))
                }
                val json = JSONObject(body)
                val status = json.optString("status").lowercase()
                when (status) {
                    "completed", "succeeded", "ready" -> {
                        val url = json.optString("video_url").ifBlank {
                            json.optJSONArray("data")?.optJSONObject(0)?.optString("url").orEmpty()
                        }
                        if (url.isNotBlank()) {
                            return@withContext GeneratedVideoResult(videoUrl = url, jobId = jobId)
                        }
                        throw IllegalStateException("Video job completed but no URL was returned.")
                    }
                    "failed", "error", "cancelled" -> {
                        val reason = json.optString("error").ifBlank { "Video generation failed on provider." }
                        throw IllegalStateException(reason)
                    }
                }
            }
        }
        throw IllegalStateException("Video generation timed out while waiting for provider job $jobId.")
    }

    private fun extractError(code: Int, body: String): String {
        val parsed = try {
            val obj = JSONObject(body)
            obj.optJSONObject("error")?.optString("message")
                ?: obj.optString("message").takeIf { it.isNotBlank() }
        } catch (_: Exception) {
            null
        }
        return "HTTP $code: ${parsed ?: body.take(220).ifBlank { "Request rejected by provider." }}"
    }
}
