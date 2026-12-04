package com.example.data

import android.content.Context
import com.example.R
import com.example.model.ChatMessage
import com.example.model.Conversation
import com.example.model.GeneratedImageRecord
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

class IraqiAiRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) : IraqiAiDataStoreContract {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(expectedUid: String? = null): String {
        val uid = auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
        if (expectedUid != null) {
            check(uid == expectedUid) { "Authenticated user mismatch; refusing cross-user access." }
        }
        return uid
    }

    override fun observeConversations(userId: String): Flow<List<Conversation>> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/conversations"
        emitAll(
            db.collection("users").document(uid).collection("conversations")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        Conversation::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    override fun observeMessages(userId: String, conversationId: String): Flow<List<ChatMessage>> = flow {
        if (conversationId.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val uid = requireUserId(userId)
        val path = "users/$uid/conversations/$conversationId/messages"
        emitAll(
            db.collection("users").document(uid)
                .collection("conversations").document(conversationId)
                .collection("messages")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        ChatMessage::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedBy { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    override fun observeGeneratedImages(userId: String): Flow<List<GeneratedImageRecord>> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/generated_images"
        emitAll(
            db.collection("users").document(uid).collection("generated_images")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        GeneratedImageRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    override suspend fun createConversation(
        userId: String,
        title: String,
        domain: String,
        mood: String
    ): Result<String> {
        val convId = "conv_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val path = "users/$userId/conversations/$convId"
        return try {
            val uid = requireUserId(userId)
            val safeTitle = title.trim().ifBlank { "محادثة جديدة" }.take(140)
            val payload = mapOf(
                "userId" to uid,
                "title" to safeTitle,
                "domain" to domain.take(60),
                "mood" to mood.take(60),
                "memorySummary" to "",
                "messageCount" to 0L,
                "summarizedCount" to 0L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("users").document(uid)
                .collection("conversations").document(convId)
                .set(payload)
                .await()
            Result.success(convId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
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
    ): Result<Unit> {
        val path = "users/$userId/conversations/$conversationId"
        return try {
            val uid = requireUserId(userId)
            require(conversationId.isNotBlank()) { "Conversation ID cannot be blank" }
            val updates = mutableMapOf<String, Any>(
                "updatedAt" to FieldValue.serverTimestamp()
            )
            title?.let { updates["title"] = it.trim().ifBlank { "محادثة" }.take(140) }
            domain?.let { updates["domain"] = it.take(60) }
            mood?.let { updates["mood"] = it.take(60) }
            memorySummary?.let { updates["memorySummary"] = it.take(16000) }
            messageCount?.let { updates["messageCount"] = it.coerceAtLeast(0L) }
            summarizedCount?.let { updates["summarizedCount"] = it.coerceAtLeast(0L) }

            db.collection("users").document(uid)
                .collection("conversations").document(conversationId)
                .update(updates)
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun deleteConversation(userId: String, conversationId: String): Result<Unit> {
        val path = "users/$userId/conversations/$conversationId"
        return try {
            val uid = requireUserId(userId)
            require(conversationId.isNotBlank()) { "Conversation ID cannot be blank" }
            val convRef = db.collection("users").document(uid)
                .collection("conversations").document(conversationId)
            // Clean child messages in batches first
            val msgs = convRef.collection("messages").get().await()
            for (chunk in msgs.documents.chunked(200)) {
                val batch = db.batch()
                chunk.forEach { batch.delete(it.reference) }
                batch.commit().await()
            }
            convRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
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
    ): Result<Unit> {
        val msgId = "msg_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(8)}"
        val path = "users/$userId/conversations/$conversationId/messages/$msgId"
        return try {
            val uid = requireUserId(userId)
            require(conversationId.isNotBlank()) { "Conversation ID cannot be blank" }
            val safeRole = if (role == "model") "model" else "user"
            val payload = mapOf(
                "userId" to uid,
                "role" to safeRole,
                "text" to text.take(40000),
                "attachmentSummary" to attachmentSummary.take(12000),
                "attachmentCount" to attachmentCount.coerceIn(0, 1000).toLong(),
                "moodUsed" to moodUsed.take(60),
                "citationsJson" to citationsJson.take(16000),
                "createdAt" to FieldValue.serverTimestamp()
            )
            db.collection("users").document(uid)
                .collection("conversations").document(conversationId)
                .collection("messages").document(msgId)
                .set(payload)
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    override suspend fun addGeneratedImageRecord(
        userId: String,
        prompt: String,
        quality: String,
        style: String,
        aspectRatio: String,
        localFileName: String
    ): Result<Unit> {
        val imgId = "img_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(8)}"
        val path = "users/$userId/generated_images/$imgId"
        return try {
            val uid = requireUserId(userId)
            val payload = mapOf(
                "userId" to uid,
                "prompt" to prompt.trim().ifBlank { "Image" }.take(4000),
                "quality" to quality.take(40),
                "style" to style.take(60),
                "aspectRatio" to aspectRatio.take(20),
                "localFileName" to localFileName.take(255),
                "createdAt" to FieldValue.serverTimestamp()
            )
            db.collection("users").document(uid)
                .collection("generated_images").document(imgId)
                .set(payload)
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }
}
