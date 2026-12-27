package com.example.data.cloud

import android.content.Context
import androidx.annotation.Keep
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

const val LUNAR_OWNER_ADMIN_EMAIL = "uwainporter341@gmail.com"
const val DEFAULT_LIMITED_DAILY_QUOTA = 15L

fun isLunarAdminUser(user: FirebaseUser?): Boolean {
    if (user == null) return false
    return user.isEmailVerified && user.email.equals(LUNAR_OWNER_ADMIN_EMAIL, ignoreCase = true)
}

fun todayUtcDateString(): String {
    val formatter = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
        timeZone = TimeZone.getTimeZone("UTC")
    }
    return formatter.format(Date())
}

@Keep
@IgnoreExtraProperties
data class UserAccount(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val handle: String = "",
    val email: String = "",
    val bio: String = "",
    val photoUrl: String? = null,
    val accountStatus: String = "active", // "active" | "kicked" | "banned"
    val usageTier: String? = null, // "unlimited" | "limited" | null (inherits global)
    val dailyLimit: Long? = null,
    val usageCountToday: Long = 0L,
    val usageResetDate: String? = null,
    val moderationReason: String = "",
    val moderatedAt: Timestamp? = null,
    val sessionVersion: Long = 0L,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null,
) {
    val isBanned: Boolean get() = accountStatus == "banned"
    val isKicked: Boolean get() = accountStatus == "kicked"

    fun effectiveUsageTier(globalConfig: GlobalConfig?): String =
        usageTier ?: globalConfig?.defaultUsageTier ?: "unlimited"

    fun effectiveDailyLimit(globalConfig: GlobalConfig?): Long =
        dailyLimit ?: globalConfig?.defaultDailyLimit ?: DEFAULT_LIMITED_DAILY_QUOTA

    fun usedTodayCount(today: String = todayUtcDateString()): Long =
        if (usageResetDate == today) usageCountToday else 0L
}

@Keep
@IgnoreExtraProperties
data class GlobalConfig(
    @DocumentId val id: String = "",
    val defaultUsageTier: String = "unlimited",
    val defaultDailyLimit: Long = DEFAULT_LIMITED_DAILY_QUOTA,
    val updatedBy: String = "",
    val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class AdminLog(
    @DocumentId val id: String = "",
    val action: String = "",
    val target: String = "",
    val detail: String = "",
    val adminEmail: String = "",
    val createdAt: Timestamp? = null,
)

class UserAccountRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String {
        return auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("User must sign in with Google or Gmail before accessing cloud account data.")
    }

    private fun requireAdminUser(): FirebaseUser {
        val user = auth.currentUser
            ?: throw IllegalStateException("Admin must be signed in.")
        if (!isLunarAdminUser(user)) {
            throw SecurityException("Admin privileges required.")
        }
        return user
    }

    fun observeAccount(userId: String): Flow<UserAccount?> = flow {
        val uid = requireUserId()
        require(uid == userId) { "Refusing cross-user account observation." }
        val docRef = db.collection("users").document(uid)
        emitAll(
            docRef.snapshots()
                .map { snapshot ->
                    if (!snapshot.exists()) null
                    else snapshot.toObject(UserAccount::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, docRef.path)
                    }
                    throw error
                }
        )
    }

    fun observeGlobalConfig(): Flow<GlobalConfig?> = flow {
        val uid = requireUserId()
        val docRef = db.collection("system").document("config")
        emitAll(
            docRef.snapshots()
                .map { snapshot ->
                    if (!snapshot.exists()) null
                    else snapshot.toObject(GlobalConfig::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, docRef.path)
                    }
                    throw error
                }
        )
    }

    fun observeAllUsers(): Flow<List<UserAccount>> = flow {
        val admin = requireAdminUser()
        val collectionRef = db.collection("users")
        emitAll(
            collectionRef.snapshots()
                .map { snapshot ->
                    snapshot.toObjects(UserAccount::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.email.lowercase(Locale.US) }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == admin.uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, "users")
                    }
                    throw error
                }
        )
    }

    fun observeAdminLogs(): Flow<List<AdminLog>> = flow {
        val admin = requireAdminUser()
        val query = db.collection("admin_logs")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(40)
        emitAll(
            query.snapshots()
                .map { snapshot ->
                    snapshot.toObjects(AdminLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == admin.uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, "admin_logs")
                    }
                    throw error
                }
        )
    }

    /**
     * Ensures a Firestore account document exists at /users/{uid} after Google/Gmail login
     * and returns the synced account state. Also resets a temporary "kicked" flag back to "active"
     * upon fresh interactive sign-in (never overrides a "banned" account).
     */
    suspend fun syncOnGoogleSignIn(
        user: FirebaseUser,
        fallbackDisplayName: String,
        fallbackHandle: String,
        fallbackBio: String,
    ): Result<UserAccount> {
        val uid = user.uid
        val docRef = db.collection("users").document(uid)
        return try {
            require(uid == requireUserId()) { "Signed-in user mismatch." }
            val snapshot = docRef.get().await()
            val googleEmail = (user.email ?: "").trim().take(120)
            val googleName = (user.displayName ?: "").trim().take(60)
            val googlePhoto = user.photoUrl?.toString()?.trim()?.takeIf { it.isNotBlank() }?.take(500)

            if (!snapshot.exists()) {
                val resolvedName = (googleName.ifBlank { fallbackDisplayName.ifBlank { "Lunar Explorer" } }).take(60)
                val emailLocal = googleEmail.substringBefore("@").replace(Regex("[^a-zA-Z0-9_.]"), "")
                val resolvedHandle = when {
                    fallbackHandle.isNotBlank() && fallbackHandle != "@explorer" -> fallbackHandle
                    emailLocal.isNotBlank() -> "@${emailLocal.take(36)}"
                    else -> "@explorer"
                }.take(40)
                val resolvedBio = fallbackBio.trim().take(240)

                val createPayload = mutableMapOf<String, Any?>(
                    "userId" to uid,
                    "displayName" to resolvedName,
                    "handle" to resolvedHandle,
                    "email" to googleEmail,
                    "bio" to resolvedBio.takeIf { it.isNotEmpty() },
                    "photoUrl" to googlePhoto,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ).filterValues { it != null } as Map<String, Any>

                docRef.set(createPayload).await()
                Result.success(
                    UserAccount(
                        id = uid,
                        userId = uid,
                        displayName = resolvedName,
                        handle = resolvedHandle,
                        email = googleEmail,
                        bio = resolvedBio,
                        photoUrl = googlePhoto,
                    )
                )
            } else {
                var existing = snapshot.toObject(
                    UserAccount::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                ) ?: UserAccount(id = uid, userId = uid)

                // If the user was temporarily kicked earlier and is signing back in now, reactivate.
                if (existing.accountStatus == "kicked") {
                    docRef.update(
                        mapOf(
                            "accountStatus" to "active",
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    ).await()
                    existing = existing.copy(accountStatus = "active")
                }

                val patch = mutableMapOf<String, Any>()
                if (googleEmail.isNotBlank() && existing.email != googleEmail) {
                    patch["email"] = googleEmail
                }
                if (googlePhoto != null && existing.photoUrl != googlePhoto) {
                    patch["photoUrl"] = googlePhoto
                }
                if (patch.isNotEmpty()) {
                    patch["updatedAt"] = FieldValue.serverTimestamp()
                    docRef.update(patch).await()
                }
                Result.success(
                    existing.copy(
                        email = googleEmail.ifBlank { existing.email },
                        photoUrl = googlePhoto ?: existing.photoUrl,
                    )
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun updateAccountProfile(
        displayName: String,
        handle: String,
        email: String,
        bio: String,
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid)
            docPath = docRef.path
            val cleanName = displayName.trim().ifBlank { "Lunar Explorer" }.take(60)
            val cleanHandle = handle.trim().let { raw ->
                val prefixed = if (raw.startsWith("@") || raw.isBlank()) raw else "@$raw"
                prefixed.ifBlank { "@explorer" }.take(40)
            }
            val cleanEmail = email.trim().take(120)
            val cleanBio = bio.trim().take(240)

            val updates = mutableMapOf<String, Any>(
                "displayName" to cleanName,
                "handle" to cleanHandle,
                "email" to cleanEmail,
                "bio" to cleanBio,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            docRef.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    /**
     * Records one AI turn against the user's daily usage counter in Firestore.
     * Matches firestore.rules isValidOwnerUsageIncrement().
     */
    suspend fun recordDailyTurnUsage(currentAccount: UserAccount?): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid)
            docPath = docRef.path
            val today = todayUtcDateString()
            val nextCount = if (currentAccount?.usageResetDate == today) {
                currentAccount.usageCountToday + 1L
            } else {
                1L
            }
            docRef.update(
                mapOf(
                    "usageCountToday" to nextCount,
                    "usageResetDate" to today,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    // --- ADMIN MODERATION & USAGE COMMANDS ---

    suspend fun setAccountStatus(
        targetUser: UserAccount,
        newStatus: String,
        reason: String,
    ): Result<Unit> {
        val docPath = "users/${targetUser.userId}"
        return try {
            val admin = requireAdminUser()
            require(newStatus in setOf("active", "kicked", "banned")) { "Invalid status: $newStatus" }
            if (targetUser.email.equals(LUNAR_OWNER_ADMIN_EMAIL, ignoreCase = true) && newStatus != "active") {
                return Result.failure(IllegalArgumentException("You cannot ban or kick the owner admin account."))
            }
            val cleanReason = reason.trim().take(240)
            val updates = mutableMapOf<String, Any>(
                "accountStatus" to newStatus,
                "moderationReason" to cleanReason,
                "moderatedAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            if (newStatus == "kicked") {
                updates["sessionVersion"] = (targetUser.sessionVersion + 1L).coerceAtMost(999_999L)
            }
            db.collection("users").document(targetUser.userId).update(updates).await()
            val actionName = when (newStatus) {
                "banned" -> "ban"
                "kicked" -> "kick"
                else -> "unban"
            }
            val detail = buildString {
                append(actionName.replaceFirstChar { it.uppercase() })
                append(" ")
                append(targetUser.email.ifBlank { targetUser.userId })
                if (cleanReason.isNotBlank()) append(" — $cleanReason")
            }.take(240)
            writeAdminLog(admin, actionName, targetUser.email.ifBlank { targetUser.userId }, detail)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun setUserUsageTier(
        targetUser: UserAccount,
        tier: String,
        dailyLimit: Long = DEFAULT_LIMITED_DAILY_QUOTA,
    ): Result<Unit> {
        val docPath = "users/${targetUser.userId}"
        return try {
            val admin = requireAdminUser()
            require(tier in setOf("unlimited", "limited")) { "Invalid usage tier: $tier" }
            val clampedLimit = dailyLimit.coerceIn(1L, 10_000L)
            val updates = mapOf<String, Any>(
                "usageTier" to tier,
                "dailyLimit" to clampedLimit,
                "moderatedAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            db.collection("users").document(targetUser.userId).update(updates).await()
            val detail = if (tier == "unlimited") {
                "Granted Unlimited usage to ${targetUser.email.ifBlank { targetUser.userId }}"
            } else {
                "Set Limited usage ($clampedLimit/day) for ${targetUser.email.ifBlank { targetUser.userId }}"
            }.take(240)
            writeAdminLog(admin, tier, targetUser.email.ifBlank { targetUser.userId }, detail)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun resetUserUsage(targetUser: UserAccount): Result<Unit> {
        val docPath = "users/${targetUser.userId}"
        return try {
            val admin = requireAdminUser()
            db.collection("users").document(targetUser.userId).update(
                mapOf(
                    "usageCountToday" to 0L,
                    "usageResetDate" to todayUtcDateString(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            writeAdminLog(
                admin,
                "reset_usage",
                targetUser.email.ifBlank { targetUser.userId },
                "Reset today's usage counter for ${targetUser.email.ifBlank { targetUser.userId }}",
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    /**
     * Mass-updates every existing user account AND updates /system/config so future sign-ups
     * automatically inherit the chosen tier.
     */
    suspend fun giveAllUsageTier(
        tier: String,
        dailyLimit: Long = DEFAULT_LIMITED_DAILY_QUOTA,
    ): Result<Int> {
        return try {
            val admin = requireAdminUser()
            require(tier in setOf("unlimited", "limited")) { "Invalid tier: $tier" }
            val clampedLimit = dailyLimit.coerceIn(1L, 10_000L)

            // 1. Update global config for new/default users
            db.collection("system").document("config").set(
                mapOf(
                    "defaultUsageTier" to tier,
                    "defaultDailyLimit" to clampedLimit,
                    "updatedBy" to (admin.email ?: LUNAR_OWNER_ADMIN_EMAIL).take(120),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()

            // 2. Batch update all existing users (chunked at 400 per Firestore batch limit)
            val usersSnap = db.collection("users").get().await()
            val docs = usersSnap.documents
            var updatedCount = 0
            docs.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { doc ->
                    batch.update(
                        doc.reference,
                        mapOf(
                            "usageTier" to tier,
                            "dailyLimit" to clampedLimit,
                            "moderatedAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    )
                    updatedCount++
                }
                batch.commit().await()
            }

            val detail = if (tier == "unlimited") {
                "Give All: Granted Unlimited usage to $updatedCount user(s) + global default"
            } else {
                "Give All: Set Limited ($clampedLimit/day) for $updatedCount user(s) + global default"
            }.take(240)
            writeAdminLog(admin, "give_all_$tier", "all", detail)
            Result.success(updatedCount)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "system/config")
            Result.failure(e)
        }
    }

    suspend fun resetAllUsageToday(): Result<Int> {
        return try {
            val admin = requireAdminUser()
            val today = todayUtcDateString()
            val docs = db.collection("users").get().await().documents
            var updatedCount = 0
            docs.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { doc ->
                    batch.update(
                        doc.reference,
                        mapOf(
                            "usageCountToday" to 0L,
                            "usageResetDate" to today,
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    )
                    updatedCount++
                }
                batch.commit().await()
            }
            writeAdminLog(admin, "reset_usage_all", "all", "Reset today's usage for $updatedCount user(s)")
            Result.success(updatedCount)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "users")
            Result.failure(e)
        }
    }

    private suspend fun writeAdminLog(
        admin: FirebaseUser,
        action: String,
        target: String,
        detail: String,
    ) {
        try {
            db.collection("admin_logs").document().set(
                mapOf(
                    "action" to action.take(60),
                    "target" to target.ifBlank { "unknown" }.take(160),
                    "detail" to detail.take(240),
                    "adminEmail" to (admin.email ?: LUNAR_OWNER_ADMIN_EMAIL).take(120),
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            ).await()
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            handleFirestoreError(e, OperationType.CREATE, "admin_logs")
        }
    }
}
