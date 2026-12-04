package com.example.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import com.example.model.ChatMessage
import com.example.model.Conversation
import com.example.model.GeneratedImageRecord
import com.google.firebase.Timestamp
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
import java.util.Date
import java.util.UUID

interface IraqiAiDataStoreContract {
    fun observeConversations(userId: String): Flow<List<Conversation>>
    fun observeMessages(userId: String, conversationId: String): Flow<List<ChatMessage>>
    fun observeGeneratedImages(userId: String): Flow<List<GeneratedImageRecord>>

    suspend fun createConversation(
        userId: String,
        title: String,
        domain: String,
        mood: String
    ): Result<String>

    suspend fun updateConversation(
        userId: String,
        conversationId: String,
        title: String? = null,
        domain: String? = null,
        mood: String? = null,
        memorySummary: String? = null,
        messageCount: Long? = null,
        summarizedCount: Long? = null
    ): Result<Unit>

    suspend fun deleteConversation(userId: String, conversationId: String): Result<Unit>

    suspend fun addMessage(
        userId: String,
        conversationId: String,
        role: String,
        text: String,
        attachmentSummary: String,
        attachmentCount: Int,
        moodUsed: String,
        citationsJson: String = ""
    ): Result<Unit>

    suspend fun addGeneratedImageRecord(
        userId: String,
        prompt: String,
        quality: String,
        style: String,
        aspectRatio: String,
        localFileName: String
    ): Result<Unit>
}

@Entity(tableName = "local_conversations")
data class LocalConversationEntity(
    @PrimaryKey val id: String,
    val title: String,
    val domain: String,
    val mood: String,
    val memorySummary: String,
    val messageCount: Long,
    val summarizedCount: Long,
    val createdAtMs: Long,
    val updatedAtMs: Long
)

@Entity(
    tableName = "local_messages",
    foreignKeys = [
        ForeignKey(
            entity = LocalConversationEntity::class,
            parentColumns = ["id"],
            childColumns = ["conversationId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("conversationId")]
)
data class LocalMessageEntity(
    @PrimaryKey val id: String,
    val conversationId: String,
    val role: String,
    val text: String,
    val attachmentSummary: String,
    val attachmentCount: Long,
    val moodUsed: String,
    val citationsJson: String,
    val createdAtMs: Long
)

@Entity(tableName = "local_generated_images")
data class LocalImageRecordEntity(
    @PrimaryKey val id: String,
    val prompt: String,
    val quality: String,
    val style: String,
    val aspectRatio: String,
    val localFileName: String,
    val createdAtMs: Long
)

@Dao
interface LocalIraqiAiDao {
    @Query("SELECT * FROM local_conversations ORDER BY updatedAtMs DESC")
    fun observeConversations(): Flow<List<LocalConversationEntity>>

    @Query("SELECT * FROM local_conversations ORDER BY updatedAtMs DESC")
    suspend fun getAllConversationsOnce(): List<LocalConversationEntity>

    @Query("SELECT * FROM local_conversations WHERE id = :id LIMIT 1")
    suspend fun getConversationById(id: String): LocalConversationEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertConversation(entity: LocalConversationEntity)

    @Query("DELETE FROM local_conversations WHERE id = :id")
    suspend fun deleteConversationById(id: String)

    @Query("SELECT * FROM local_messages WHERE conversationId = :conversationId ORDER BY createdAtMs ASC")
    fun observeMessages(conversationId: String): Flow<List<LocalMessageEntity>>

    @Query("SELECT * FROM local_messages WHERE conversationId = :conversationId ORDER BY createdAtMs ASC")
    suspend fun getMessagesOnce(conversationId: String): List<LocalMessageEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMessage(entity: LocalMessageEntity)

    @Query("SELECT * FROM local_generated_images ORDER BY createdAtMs DESC")
    fun observeGeneratedImages(): Flow<List<LocalImageRecordEntity>>

    @Query("SELECT * FROM local_generated_images ORDER BY createdAtMs DESC")
    suspend fun getGeneratedImagesOnce(): List<LocalImageRecordEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertGeneratedImage(entity: LocalImageRecordEntity)
}

@Database(
    entities = [
        LocalConversationEntity::class,
        LocalMessageEntity::class,
        LocalImageRecordEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class IraqiAiLocalDatabase : RoomDatabase() {
    abstract fun dao(): LocalIraqiAiDao

    companion object {
        @Volatile
        private var INSTANCE: IraqiAiLocalDatabase? = null

        fun getInstance(context: Context): IraqiAiLocalDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    IraqiAiLocalDatabase::class.java,
                    "iraqi_ai_guest.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}

class LocalGuestRepository(
    private val dao: LocalIraqiAiDao
) : IraqiAiDataStoreContract {

    constructor(context: Context) : this(IraqiAiLocalDatabase.getInstance(context).dao())

    override fun observeConversations(userId: String): Flow<List<Conversation>> =
        dao.observeConversations().map { list ->
            list.map {
                Conversation(
                    id = it.id,
                    userId = userId,
                    title = it.title,
                    domain = it.domain,
                    mood = it.mood,
                    memorySummary = it.memorySummary,
                    messageCount = it.messageCount,
                    summarizedCount = it.summarizedCount,
                    createdAt = Timestamp(Date(it.createdAtMs)),
                    updatedAt = Timestamp(Date(it.updatedAtMs))
                )
            }
        }

    override fun observeMessages(userId: String, conversationId: String): Flow<List<ChatMessage>> =
        dao.observeMessages(conversationId).map { list ->
            list.map {
                ChatMessage(
                    id = it.id,
                    userId = userId,
                    role = it.role,
                    text = it.text,
                    attachmentSummary = it.attachmentSummary,
                    attachmentCount = it.attachmentCount,
                    moodUsed = it.moodUsed,
                    citationsJson = it.citationsJson,
                    createdAt = Timestamp(Date(it.createdAtMs))
                )
            }
        }

    override fun observeGeneratedImages(userId: String): Flow<List<GeneratedImageRecord>> =
        dao.observeGeneratedImages().map { list ->
            list.map {
                GeneratedImageRecord(
                    id = it.id,
                    userId = userId,
                    prompt = it.prompt,
                    quality = it.quality,
                    style = it.style,
                    aspectRatio = it.aspectRatio,
                    localFileName = it.localFileName,
                    createdAt = Timestamp(Date(it.createdAtMs))
                )
            }
        }

    override suspend fun createConversation(
        userId: String,
        title: String,
        domain: String,
        mood: String
    ): Result<String> = try {
        val convId = "guest_${UUID.randomUUID().toString().replace("-", "").take(14)}"
        val now = System.currentTimeMillis()
        dao.upsertConversation(
            LocalConversationEntity(
                id = convId,
                title = title.trim().ifBlank { "محادثة جديدة" }.take(140),
                domain = domain,
                mood = mood,
                memorySummary = "",
                messageCount = 0L,
                summarizedCount = 0L,
                createdAtMs = now,
                updatedAtMs = now
            )
        )
        Result.success(convId)
    } catch (e: Exception) {
        Result.failure(e)
    }

    override suspend fun updateConversation(
        userId: String,
        conversationId: String,
        title: String?,
        domain: String?,
        mood: String?,
        memorySummary: String?,
        messageCount: Long?,
        summarizedCount: Long?
    ): Result<Unit> = try {
        val existing = dao.getConversationById(conversationId)
            ?: return Result.failure(IllegalStateException("Conversation not found"))
        dao.upsertConversation(
            existing.copy(
                title = title?.trim()?.ifBlank { existing.title }?.take(140) ?: existing.title,
                domain = domain ?: existing.domain,
                mood = mood ?: existing.mood,
                memorySummary = memorySummary ?: existing.memorySummary,
                messageCount = messageCount ?: existing.messageCount,
                summarizedCount = summarizedCount ?: existing.summarizedCount,
                updatedAtMs = System.currentTimeMillis()
            )
        )
        Result.success(Unit)
    } catch (e: Exception) {
        Result.failure(e)
    }

    override suspend fun deleteConversation(userId: String, conversationId: String): Result<Unit> = try {
        dao.deleteConversationById(conversationId)
        Result.success(Unit)
    } catch (e: Exception) {
        Result.failure(e)
    }

    override suspend fun addMessage(
        userId: String,
        conversationId: String,
        role: String,
        text: String,
        attachmentSummary: String,
        attachmentCount: Int,
        moodUsed: String,
        citationsJson: String
    ): Result<Unit> = try {
        val msgId = "gmsg_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(8)}"
        dao.insertMessage(
            LocalMessageEntity(
                id = msgId,
                conversationId = conversationId,
                role = if (role == "model") "model" else "user",
                text = text,
                attachmentSummary = attachmentSummary,
                attachmentCount = attachmentCount.toLong(),
                moodUsed = moodUsed,
                citationsJson = citationsJson,
                createdAtMs = System.currentTimeMillis()
            )
        )
        Result.success(Unit)
    } catch (e: Exception) {
        Result.failure(e)
    }

    override suspend fun addGeneratedImageRecord(
        userId: String,
        prompt: String,
        quality: String,
        style: String,
        aspectRatio: String,
        localFileName: String
    ): Result<Unit> = try {
        val imgId = "gimg_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(8)}"
        dao.insertGeneratedImage(
            LocalImageRecordEntity(
                id = imgId,
                prompt = prompt,
                quality = quality,
                style = style,
                aspectRatio = aspectRatio,
                localFileName = localFileName,
                createdAtMs = System.currentTimeMillis()
            )
        )
        Result.success(Unit)
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun exportGuestBackupJson(prefs: UserAppPreferences): String {
        val convs = dao.getAllConversationsOnce()
        val convArray = JSONArray()
        for (c in convs) {
            val msgs = dao.getMessagesOnce(c.id)
            val msgArray = JSONArray()
            for (m in msgs) {
                msgArray.put(JSONObject().apply {
                    put("id", m.id)
                    put("role", m.role)
                    put("text", m.text)
                    put("attachmentSummary", m.attachmentSummary)
                    put("attachmentCount", m.attachmentCount)
                    put("moodUsed", m.moodUsed)
                    put("citationsJson", m.citationsJson)
                    put("createdAtMs", m.createdAtMs)
                })
            }
            convArray.put(JSONObject().apply {
                put("id", c.id)
                put("title", c.title)
                put("domain", c.domain)
                put("mood", c.mood)
                put("memorySummary", c.memorySummary)
                put("messageCount", c.messageCount)
                put("createdAtMs", c.createdAtMs)
                put("updatedAtMs", c.updatedAtMs)
                put("messages", msgArray)
            })
        }
        val imgArray = JSONArray()
        for (img in dao.getGeneratedImagesOnce()) {
            imgArray.put(JSONObject().apply {
                put("id", img.id)
                put("prompt", img.prompt)
                put("quality", img.quality)
                put("style", img.style)
                put("aspectRatio", img.aspectRatio)
                put("createdAtMs", img.createdAtMs)
            })
        }
        return JSONObject().apply {
            put("app", "Iraqi AI")
            put("mode", "Guest Local Backup")
            put("exportedAt", System.currentTimeMillis())
            put("preferences", JSONObject().apply {
                put("isArabic", prefs.isArabic)
                put("voiceProfile", prefs.voiceProfile.name)
                put("defaultMood", prefs.defaultMood.name)
                put("defaultDomain", prefs.defaultDomain.name)
                put("webSearchEnabled", prefs.webSearchEnabled)
                put("autoSpeak", prefs.autoSpeak)
            })
            put("conversations", convArray)
            put("generatedImages", imgArray)
        }.toString(2)
    }
}
