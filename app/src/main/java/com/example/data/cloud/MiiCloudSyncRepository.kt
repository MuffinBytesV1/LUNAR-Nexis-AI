package com.example.data.cloud

import android.content.Context
import android.util.Log
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.tasks.await

private const val TAG = "MiiCloudSync"

/**
 * Best-effort owner-scoped Cloud Firestore sync for Mii AI conversations,
 * messages, and preferences. Never throws into the UI when offline or signed out;
 * Room remains the instant local source of truth.
 */
class MiiCloudSyncRepository(private val context: Context) {

    private val firestore: FirebaseFirestore?
        get() {
            if (FirebaseApp.getApps(context).isEmpty()) return null
            return runCatching {
                FirebaseFirestore.getInstance(context.getString(R.string.firestore_database_id))
            }.getOrNull()
        }

    private fun currentUid(): String? =
        if (FirebaseApp.getApps(context).isEmpty()) null
        else runCatching { Firebase.auth.currentUser?.uid }.getOrNull()?.takeIf { it.isNotBlank() }

    suspend fun syncConversation(localId: Long, title: String, modelId: String) {
        val db = firestore ?: return
        val uid = currentUid() ?: return
        runCatching {
            val data = mapOf(
                "userId" to uid,
                "localId" to localId,
                "title" to title.take(120).ifBlank { "New chat" },
                "modelId" to modelId.take(80),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            db.collection("users").document(uid)
                .collection("conversations").document("c_$localId")
                .set(data, SetOptions.merge())
                .await()
        }.onFailure { e ->
            Log.w(TAG, "Skipped cloud conversation sync: ${e.message}")
        }
    }

    suspend fun syncMessage(
        convoLocalId: Long,
        msgLocalId: Long,
        role: String,
        content: String,
        modelLabel: String,
        isVoice: Boolean,
    ) {
        val db = firestore ?: return
        val uid = currentUid() ?: return
        if (role != "user" && role != "assistant") return
        runCatching {
            val data = mapOf(
                "userId" to uid,
                "role" to role,
                "content" to content.take(30_000),
                "modelLabel" to modelLabel.take(80),
                "isVoice" to isVoice,
                "createdAt" to FieldValue.serverTimestamp(),
            )
            db.collection("users").document(uid)
                .collection("conversations").document("c_$convoLocalId")
                .collection("messages").document("m_$msgLocalId")
                .set(data, SetOptions.merge())
                .await()
        }.onFailure { e ->
            Log.w(TAG, "Skipped cloud message sync: ${e.message}")
        }
    }

    suspend fun deleteConversation(localId: Long) {
        val db = firestore ?: return
        val uid = currentUid() ?: return
        runCatching {
            val ref = db.collection("users").document(uid)
                .collection("conversations").document("c_$localId")
            val msgs = ref.collection("messages").get().await()
            msgs.documents.forEach { it.reference.delete().await() }
            ref.delete().await()
        }.onFailure { e ->
            Log.w(TAG, "Skipped cloud conversation delete: ${e.message}")
        }
    }

    suspend fun syncPreferences(
        engineId: String,
        autoSpeak: Boolean,
        speechRate: Float,
        speechPitch: Float,
        smoothTyping: Boolean,
    ) {
        val db = firestore ?: return
        val uid = currentUid() ?: return
        runCatching {
            val data = mapOf(
                "userId" to uid,
                "engineId" to engineId.take(80),
                "autoSpeak" to autoSpeak,
                "speechRate" to speechRate.toDouble().coerceIn(0.5, 2.0),
                "speechPitch" to speechPitch.toDouble().coerceIn(0.5, 2.0),
                "smoothTyping" to smoothTyping,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            db.collection("users").document(uid)
                .collection("preferences").document("settings")
                .set(data, SetOptions.merge())
                .await()
        }.onFailure { e ->
            Log.w(TAG, "Skipped cloud preferences sync: ${e.message}")
        }
    }
}
