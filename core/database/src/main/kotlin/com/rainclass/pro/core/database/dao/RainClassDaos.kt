package com.rainclass.pro.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.rainclass.pro.core.database.entities.AccountEntity
import com.rainclass.pro.core.database.entities.AiChatMessageEntity
import com.rainclass.pro.core.database.entities.AiChatSessionEntity
import com.rainclass.pro.core.database.entities.CourseEntity
import com.rainclass.pro.core.database.entities.CoursewareDeckEntity
import com.rainclass.pro.core.database.entities.DeckSlideEntity
import com.rainclass.pro.core.database.entities.FeedItemEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface AccountDao {
    @Query("SELECT * FROM accounts ORDER BY isActive DESC, lastVerifiedAtMs DESC")
    fun observeAll(): Flow<List<AccountEntity>>

    @Query("SELECT * FROM accounts WHERE isActive = 1 LIMIT 1")
    fun observeActive(): Flow<AccountEntity?>

    @Query("SELECT * FROM accounts WHERE isActive = 1 LIMIT 1")
    suspend fun getActive(): AccountEntity?

    @Query("SELECT * FROM accounts WHERE accountId = :accountId LIMIT 1")
    suspend fun getById(accountId: String): AccountEntity?

    @Query("SELECT * FROM accounts ORDER BY lastVerifiedAtMs DESC")
    suspend fun getAll(): List<AccountEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(account: AccountEntity)

    @Query("UPDATE accounts SET isActive = 0")
    suspend fun clearAllActiveFlags()

    @Query("UPDATE accounts SET isActive = 1 WHERE accountId = :accountId")
    suspend fun markActive(accountId: String)

    @Transaction
    suspend fun activateAccount(accountId: String) {
        clearAllActiveFlags()
        markActive(accountId)
    }

    @Transaction
    suspend fun upsertAndActivate(account: AccountEntity) {
        clearAllActiveFlags()
        upsert(account.copy(isActive = true))
    }

    @Query("UPDATE accounts SET sessionValid = :valid, lastVerifiedAtMs = :verifiedAtMs WHERE accountId = :accountId")
    suspend fun updateSessionStatus(accountId: String, valid: Boolean, verifiedAtMs: Long)

    @Query("DELETE FROM accounts WHERE accountId = :accountId")
    suspend fun deleteById(accountId: String)
}

@Dao
interface CourseDao {
    @Query("SELECT * FROM courses WHERE accountId = :accountId ORDER BY isLiveNow DESC, sortOrder ASC")
    fun observeByAccount(accountId: String): Flow<List<CourseEntity>>

    @Query("SELECT * FROM courses WHERE accountId = :accountId ORDER BY isLiveNow DESC, sortOrder ASC")
    suspend fun getByAccount(accountId: String): List<CourseEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(courses: List<CourseEntity>)

    @Query("DELETE FROM courses WHERE accountId = :accountId")
    suspend fun deleteByAccount(accountId: String)

    @Query("UPDATE courses SET deckCount = :deckCount WHERE accountId = :accountId AND classroomId = :classroomId")
    suspend fun updateDeckCount(accountId: String, classroomId: String, deckCount: Int)

    @Transaction
    suspend fun replaceForAccount(accountId: String, courses: List<CourseEntity>) {
        deleteByAccount(accountId)
        if (courses.isNotEmpty()) {
            insertAll(courses)
        }
    }
}

@Dao
interface FeedItemDao {
    @Query("SELECT * FROM feed_items WHERE accountId = :accountId ORDER BY sortOrder ASC, createdAtMs DESC")
    fun observeByAccount(accountId: String): Flow<List<FeedItemEntity>>

    @Query("SELECT * FROM feed_items WHERE accountId = :accountId ORDER BY createdAtMs DESC, sortOrder ASC")
    suspend fun getByAccount(accountId: String): List<FeedItemEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<FeedItemEntity>)

    @Query("DELETE FROM feed_items WHERE accountId = :accountId")
    suspend fun deleteByAccount(accountId: String)

    @Transaction
    suspend fun replaceForAccount(accountId: String, items: List<FeedItemEntity>) {
        deleteByAccount(accountId)
        if (items.isNotEmpty()) {
            insertAll(items)
        }
    }
}

@Dao
interface CoursewareDeckDao {
    @Query("SELECT * FROM courseware_decks WHERE accountId = :accountId ORDER BY createdAtMs DESC, deckId DESC")
    fun observeByAccount(accountId: String): Flow<List<CoursewareDeckEntity>>

    @Query("SELECT * FROM courseware_decks WHERE accountId = :accountId AND classroomId = :classroomId ORDER BY createdAtMs DESC, deckId DESC")
    suspend fun getByCourse(accountId: String, classroomId: String): List<CoursewareDeckEntity>

    @Query("SELECT * FROM courseware_decks WHERE accountId = :accountId AND deckId = :deckId LIMIT 1")
    suspend fun getById(accountId: String, deckId: String): CoursewareDeckEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(decks: List<CoursewareDeckEntity>)

    @Query("UPDATE courseware_decks SET pageCount = :pageCount, problemCount = :problemCount, coverUrl = COALESCE(:coverUrl, coverUrl) WHERE accountId = :accountId AND deckId = :deckId")
    suspend fun updateDeckMetrics(
        accountId: String,
        deckId: String,
        pageCount: Int,
        problemCount: Int,
        coverUrl: String?,
    )

    @Query(
        """
        UPDATE courseware_decks
        SET isExportedPdf = 1,
            dedupSavedPages = :dedupSavedPages,
            badge = :badge,
            exportedPdfUri = :exportedPdfUri,
            exportedFileName = :exportedFileName,
            exportedFileSizeBytes = :exportedFileSizeBytes,
            exportedAtMs = :exportedAtMs
        WHERE accountId = :accountId AND deckId = :deckId
        """,
    )
    suspend fun markPdfExported(
        accountId: String,
        deckId: String,
        dedupSavedPages: Int,
        badge: String,
        exportedPdfUri: String,
        exportedFileName: String,
        exportedFileSizeBytes: Long,
        exportedAtMs: Long,
    )

    @Query("SELECT * FROM courseware_decks WHERE accountId = :accountId AND isExportedPdf = 1 ORDER BY exportedAtMs DESC")
    suspend fun getExportedDecks(accountId: String): List<CoursewareDeckEntity>

    @Query(
        """
        UPDATE courseware_decks
        SET isExportedPdf = 0,
            dedupSavedPages = 0,
            badge = :restoredBadge,
            exportedPdfUri = '',
            exportedFileName = '',
            exportedFileSizeBytes = 0,
            exportedAtMs = 0
        WHERE accountId = :accountId AND deckId = :deckId
        """,
    )
    suspend fun clearPdfExported(
        accountId: String,
        deckId: String,
        restoredBadge: String,
    )

    @Query("DELETE FROM courseware_decks WHERE accountId = :accountId AND classroomId = :classroomId")
    suspend fun deleteByCourse(accountId: String, classroomId: String)

    @Query("DELETE FROM courseware_decks WHERE accountId = :accountId")
    suspend fun deleteByAccount(accountId: String)
}

@Dao
interface DeckSlideDao {
    @Query("SELECT * FROM deck_slides WHERE accountId = :accountId AND deckId = :deckId ORDER BY pageIndex ASC")
    fun observeByDeck(accountId: String, deckId: String): Flow<List<DeckSlideEntity>>

    @Query("SELECT * FROM deck_slides WHERE accountId = :accountId AND deckId = :deckId ORDER BY pageIndex ASC")
    suspend fun getByDeck(accountId: String, deckId: String): List<DeckSlideEntity>

    @Query("SELECT * FROM deck_slides WHERE accountId = :accountId AND deckId IN (:deckIds) AND pageIndex IN (1, 11, 21)")
    suspend fun getStackedPreviewSlides(accountId: String, deckIds: List<String>): List<DeckSlideEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(slides: List<DeckSlideEntity>)

    @Query("DELETE FROM deck_slides WHERE accountId = :accountId AND deckId = :deckId")
    suspend fun deleteByDeck(accountId: String, deckId: String)

    @Query("DELETE FROM deck_slides WHERE accountId = :accountId")
    suspend fun deleteByAccount(accountId: String)

    @Transaction
    suspend fun replaceForDeck(accountId: String, deckId: String, slides: List<DeckSlideEntity>) {
        deleteByDeck(accountId, deckId)
        if (slides.isNotEmpty()) {
            insertAll(slides)
        }
    }
}

@Dao
interface AiChatSessionDao {
    @Query("SELECT * FROM ai_chat_sessions ORDER BY updatedAtMs DESC")
    fun observeAll(): Flow<List<AiChatSessionEntity>>

    @Query("SELECT * FROM ai_chat_sessions ORDER BY updatedAtMs DESC")
    suspend fun getAll(): List<AiChatSessionEntity>

    @Query("SELECT * FROM ai_chat_sessions WHERE sessionId = :sessionId LIMIT 1")
    suspend fun getById(sessionId: String): AiChatSessionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(session: AiChatSessionEntity)

    @Query("UPDATE ai_chat_sessions SET title = :title WHERE sessionId = :sessionId")
    suspend fun updateTitle(sessionId: String, title: String): Int

    @Query("DELETE FROM ai_chat_sessions WHERE sessionId = :sessionId")
    suspend fun deleteById(sessionId: String)

    @Query("DELETE FROM ai_chat_sessions")
    suspend fun clearAll()
}

@Dao
interface AiChatMessageDao {
    @Query("SELECT * FROM ai_chat_messages ORDER BY createdAtMs ASC")
    fun observeAll(): Flow<List<AiChatMessageEntity>>

    @Query("SELECT * FROM ai_chat_messages WHERE sessionId = :sessionId ORDER BY createdAtMs ASC")
    fun observeBySession(sessionId: String): Flow<List<AiChatMessageEntity>>

    @Query("SELECT * FROM ai_chat_messages WHERE sessionId = :sessionId ORDER BY createdAtMs ASC")
    suspend fun getBySession(sessionId: String): List<AiChatMessageEntity>

    @Query("SELECT COUNT(*) FROM ai_chat_messages WHERE sessionId = :sessionId")
    suspend fun countBySession(sessionId: String): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(message: AiChatMessageEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(messages: List<AiChatMessageEntity>)

    @Query("DELETE FROM ai_chat_messages WHERE sessionId = :sessionId")
    suspend fun deleteBySession(sessionId: String)

    @Query("DELETE FROM ai_chat_messages")
    suspend fun clearAll()
}
