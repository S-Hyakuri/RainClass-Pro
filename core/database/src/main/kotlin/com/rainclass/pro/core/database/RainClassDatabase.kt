package com.rainclass.pro.core.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.rainclass.pro.core.database.dao.AccountDao
import com.rainclass.pro.core.database.dao.AiChatMessageDao
import com.rainclass.pro.core.database.dao.AiChatSessionDao
import com.rainclass.pro.core.database.dao.CourseDao
import com.rainclass.pro.core.database.dao.CoursewareDeckDao
import com.rainclass.pro.core.database.dao.DeckSlideDao
import com.rainclass.pro.core.database.dao.FeedItemDao
import com.rainclass.pro.core.database.entities.AccountEntity
import com.rainclass.pro.core.database.entities.AiChatMessageEntity
import com.rainclass.pro.core.database.entities.AiChatSessionEntity
import com.rainclass.pro.core.database.entities.CourseEntity
import com.rainclass.pro.core.database.entities.CoursewareDeckEntity
import com.rainclass.pro.core.database.entities.DeckSlideEntity
import com.rainclass.pro.core.database.entities.FeedItemEntity

@Database(
    entities = [
        AccountEntity::class,
        CourseEntity::class,
        FeedItemEntity::class,
        CoursewareDeckEntity::class,
        DeckSlideEntity::class,
        AiChatSessionEntity::class,
        AiChatMessageEntity::class,
    ],
    version = 9,
    exportSchema = false,
)
abstract class RainClassDatabase : RoomDatabase() {
    abstract fun accountDao(): AccountDao
    abstract fun courseDao(): CourseDao
    abstract fun feedItemDao(): FeedItemDao
    abstract fun coursewareDeckDao(): CoursewareDeckDao
    abstract fun deckSlideDao(): DeckSlideDao
    abstract fun aiChatSessionDao(): AiChatSessionDao
    abstract fun aiChatMessageDao(): AiChatMessageDao

    companion object {
        private const val DB_NAME = "rainclass_pro.db"

        /**
         * Preserves existing 0.2.x / 0.3.x logged-in accounts, courses, feeds, and cached decks
         * seamlessly when upgrading to 0.4.0!
         */
        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `ai_chat_messages` (
                        `messageId` TEXT NOT NULL,
                        `isUser` INTEGER NOT NULL,
                        `content` TEXT NOT NULL,
                        `thinking` TEXT NOT NULL,
                        `thinkingDurationSec` REAL,
                        `attachedSlidePage` INTEGER,
                        `attachedPagesCsv` TEXT NOT NULL,
                        `attachmentLabelsJoined` TEXT NOT NULL,
                        `formulaHighlight` TEXT,
                        `suggestedOption` TEXT,
                        `suggestedAnswersJoined` TEXT NOT NULL,
                        `suggestedQuestionType` TEXT,
                        `suggestedProblemId` TEXT,
                        `suggestedConfidence` INTEGER,
                        `parseStageLabel` TEXT,
                        `errorMessage` TEXT,
                        `createdAtMs` INTEGER NOT NULL,
                        PRIMARY KEY(`messageId`)
                    )
                    """.trimIndent(),
                )
            }
        }

        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE `ai_chat_messages` ADD COLUMN `suggestedAnswerDisplayJoined` TEXT NOT NULL DEFAULT ''",
                )
            }
        }

        private val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `ai_chat_sessions` (
                        `sessionId` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `preview` TEXT NOT NULL,
                        `messageCount` INTEGER NOT NULL,
                        `createdAtMs` INTEGER NOT NULL,
                        `updatedAtMs` INTEGER NOT NULL,
                        PRIMARY KEY(`sessionId`)
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    "ALTER TABLE `ai_chat_messages` ADD COLUMN `sessionId` TEXT NOT NULL DEFAULT 'sess_default'",
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_ai_chat_messages_sessionId_createdAtMs` ON `ai_chat_messages` (`sessionId`, `createdAtMs`)",
                )
                db.execSQL(
                    """
                    INSERT OR IGNORE INTO `ai_chat_sessions` (`sessionId`, `title`, `preview`, `messageCount`, `createdAtMs`, `updatedAtMs`)
                    SELECT
                        'sess_default',
                        COALESCE(
                            (SELECT substr(content, 1, 24) FROM ai_chat_messages WHERE isUser = 1 ORDER BY createdAtMs ASC LIMIT 1),
                            '历史对话'
                        ),
                        COALESCE(
                            (SELECT substr(content, 1, 60) FROM ai_chat_messages ORDER BY createdAtMs DESC LIMIT 1),
                            ''
                        ),
                        COUNT(*),
                        MIN(createdAtMs),
                        MAX(createdAtMs)
                    FROM `ai_chat_messages`
                    HAVING COUNT(*) > 0
                    """.trimIndent(),
                )
            }
        }

        /**
         * Preserves all existing accounts, courses, decks, slides, and multi-session AI history
         * seamlessly when upgrading to 0.5.0 PDF export persistence!
         */
        private val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `courseware_decks` ADD COLUMN `exportedPdfUri` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `courseware_decks` ADD COLUMN `exportedFileName` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `courseware_decks` ADD COLUMN `exportedFileSizeBytes` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `courseware_decks` ADD COLUMN `exportedAtMs` INTEGER NOT NULL DEFAULT 0")
            }
        }

        private val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `ai_chat_messages` ADD COLUMN `attachmentMediaUrisJoined` TEXT NOT NULL DEFAULT ''")
            }
        }

        private val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `ai_chat_sessions` ADD COLUMN `modelDisplayName` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `ai_chat_sessions` ADD COLUMN `modelId` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `ai_chat_sessions` ADD COLUMN `providerId` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `ai_chat_sessions` ADD COLUMN `providerBaseUrl` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `ai_chat_messages` ADD COLUMN `modelDisplayName` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `ai_chat_messages` ADD COLUMN `modelId` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `ai_chat_messages` ADD COLUMN `providerId` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `ai_chat_messages` ADD COLUMN `providerBaseUrl` TEXT NOT NULL DEFAULT ''")
            }
        }

        private val MIGRATION_8_9 = object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `ai_chat_messages` ADD COLUMN `isStopped` INTEGER NOT NULL DEFAULT 0")
            }
        }

        fun create(context: Context): RainClassDatabase =
            Room.databaseBuilder(
                context.applicationContext,
                RainClassDatabase::class.java,
                DB_NAME,
            )
                .addMigrations(
                    MIGRATION_2_3,
                    MIGRATION_3_4,
                    MIGRATION_4_5,
                    MIGRATION_5_6,
                    MIGRATION_6_7,
                    MIGRATION_7_8,
                    MIGRATION_8_9,
                )
                .fallbackToDestructiveMigration(dropAllTables = true)
                .build()
    }
}
