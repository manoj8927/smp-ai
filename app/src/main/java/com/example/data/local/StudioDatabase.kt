package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        ConversationEntity::class,
        MessageEntity::class,
        ProviderConfigEntity::class,
        CachedGatewayModelEntity::class,
        MemoryEntity::class,
        MediaHistoryEntity::class
    ],
    version = 3,
    exportSchema = false
)
abstract class StudioDatabase : RoomDatabase() {
    abstract fun conversationDao(): ConversationDao
    abstract fun messageDao(): MessageDao
    abstract fun providerConfigDao(): ProviderConfigDao
    abstract fun gatewayModelDao(): GatewayModelDao
    abstract fun memoryDao(): MemoryDao
    abstract fun mediaHistoryDao(): MediaHistoryDao

    companion object {
        @Volatile
        private var INSTANCE: StudioDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE conversations ADD COLUMN favorite INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE media_history ADD COLUMN favorite INTEGER NOT NULL DEFAULT 0")
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE provider_configs ADD COLUMN apiFormat TEXT NOT NULL DEFAULT 'OPENAI'")
                db.execSQL("ALTER TABLE provider_configs ADD COLUMN isGateway INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE provider_configs ADD COLUMN modelCatalogUrl TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE provider_configs ADD COLUMN encryptedCustomHeadersJson TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE provider_configs ADD COLUMN fallbackProviderId TEXT")
                db.execSQL("ALTER TABLE provider_configs ADD COLUMN fallbackModelId TEXT")
                db.execSQL("ALTER TABLE provider_configs ADD COLUMN lastConnectedAt INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE provider_configs ADD COLUMN totalPromptTokens INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE provider_configs ADD COLUMN totalCompletionTokens INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE provider_configs ADD COLUMN totalRequests INTEGER NOT NULL DEFAULT 0")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `gateway_models` (
                        `providerId` TEXT NOT NULL,
                        `modelId` TEXT NOT NULL,
                        `accountId` TEXT NOT NULL,
                        `displayName` TEXT NOT NULL,
                        `supportsChat` INTEGER NOT NULL DEFAULT 1,
                        `supportsVision` INTEGER NOT NULL DEFAULT 0,
                        `supportsTools` INTEGER NOT NULL DEFAULT 0,
                        `supportsImageGen` INTEGER NOT NULL DEFAULT 0,
                        `supportsVideoGen` INTEGER NOT NULL DEFAULT 0,
                        `contextLength` INTEGER,
                        `inputPricePerMillion` REAL,
                        `outputPricePerMillion` REAL,
                        `pricingTier` TEXT NOT NULL DEFAULT 'UNKNOWN',
                        `category` TEXT NOT NULL DEFAULT 'Chat',
                        `fetchedAt` INTEGER NOT NULL DEFAULT 0,
                        PRIMARY KEY(`providerId`, `modelId`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_gateway_models_accountId_providerId` ON `gateway_models` (`accountId`, `providerId`)")
            }
        }

        fun getInstance(context: Context): StudioDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    StudioDatabase::class.java,
                    "smp_ai_studio.db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
