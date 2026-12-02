package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.firebase.OperationType
import com.example.data.firebase.handleFirestoreError
import com.example.data.model.ChatMessage
import com.example.data.model.DurationTier
import com.example.data.model.PaidConversation
import com.example.data.model.PlatformConfig
import com.example.data.model.PrivateUserAccount
import com.example.data.model.SafetyReport
import com.example.data.model.WalletTransaction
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

class OhanaMessagingAndAdminRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("User must be signed in with Google.")
    }

    private fun <T> Flow<T>.handleStreamErrors(uid: String, path: String, op: OperationType): Flow<T> =
        catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val toLog = firestoreError ?: (error as? Exception)
            if (toLog != null && auth.currentUser?.uid == uid) {
                handleFirestoreError(toLog, op, path)
            }
            throw error
        }

    fun observeMyConversations(uid: String): Flow<List<PaidConversation>> =
        db.collection("conversations")
            .whereArrayContains("participantIds", uid)
            .snapshots()
            .map { snap ->
                snap.toObjects(
                    PaidConversation::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
            }
            .handleStreamErrors(uid, "conversations", OperationType.LIST)

    fun observeMessages(conversationId: String, uid: String): Flow<List<ChatMessage>> =
        db.collection("conversations").document(conversationId).collection("messages")
            .whereArrayContains("participantIds", uid)
            .snapshots()
            .map { snap ->
                snap.toObjects(
                    ChatMessage::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).sortedBy { it.createdAt ?: Timestamp(0, 0) }
            }
            .handleStreamErrors(uid, "conversations/$conversationId/messages", OperationType.LIST)

    suspend fun createPaidConversationRequest(
        requesterName: String,
        requesterPhotoUrl: String,
        creatorId: String,
        creatorName: String,
        creatorPhotoUrl: String,
        topic: String,
        introMessage: String,
        durationTier: DurationTier,
        grossPriceCents: Long,
        platformFeePercent: Long,
        currency: String,
        isExemptFriend: Boolean,
        paypalOrderId: String
    ): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        return try {
            require(creatorId != uid) { "You cannot send a paid request to yourself." }
            require(topic.trim().isNotEmpty()) { "Please add a conversation topic." }
            val docRef = db.collection("conversations").document()
            val effectiveGross = if (isExemptFriend) 0L else grossPriceCents.coerceAtLeast(0L)
            val feeCents = (effectiveGross * platformFeePercent.coerceIn(0L, 50L)) / 100L
            val netCents = (effectiveGross - feeCents).coerceAtLeast(0L)
            val paymentProvider = if (isExemptFriend || effectiveGross == 0L) "EXEMPT_FREE" else "PAYPAL"
            val paymentStatus = when {
                isExemptFriend || effectiveGross == 0L -> "EXEMPT_FREE"
                paypalOrderId.isNotBlank() -> "AUTHORIZED_HELD"
                else -> "UNPAID_AWAITING_CHECKOUT"
            }

            val payload = mapOf(
                "requesterId" to uid,
                "requesterName" to requesterName.trim().take(60),
                "requesterPhotoUrl" to requesterPhotoUrl.trim().take(500),
                "creatorId" to creatorId,
                "creatorName" to creatorName.trim().take(60),
                "creatorPhotoUrl" to creatorPhotoUrl.trim().take(500),
                "participantIds" to listOf(uid, creatorId),
                "topic" to topic.trim().take(120),
                "introMessage" to introMessage.trim().take(500),
                "durationTier" to if (isExemptFriend) DurationTier.EXEMPT_FREE.name else durationTier.name,
                "durationMillis" to durationTier.millis,
                "grossPriceCents" to effectiveGross,
                "platformFeePercent" to platformFeePercent,
                "platformFeeCents" to feeCents,
                "creatorNetCents" to netCents,
                "currency" to currency,
                "paymentStatus" to paymentStatus,
                "paymentProvider" to paymentProvider,
                "paypalOrderId" to paypalOrderId.take(200),
                "status" to "PENDING_CREATOR",
                "expiresAtMillis" to 0L,
                "lastMessagePreview" to introMessage.trim().ifBlank { topic.trim() }.take(200),
                "typingUserIds" to emptyList<String>(),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "conversations")
            Result.failure(e)
        }
    }

    suspend fun respondToConversationRequest(
        conversation: PaidConversation,
        accept: Boolean,
        blockSender: Boolean = false
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "conversations/${conversation.id}"
        return try {
            check(uid == conversation.creatorId) { "Only the creator can accept or decline this request." }
            val nextStatus = when {
                blockSender -> "BLOCKED"
                accept -> "ACTIVE"
                else -> "DECLINED"
            }
            val nextPayment = when {
                conversation.paymentStatus == "EXEMPT_FREE" -> "EXEMPT_FREE"
                accept && conversation.paymentStatus == "AUTHORIZED_HELD" -> "CAPTURED_PAID"
                !accept && conversation.paymentStatus == "AUTHORIZED_HELD" -> "REFUNDED"
                else -> conversation.paymentStatus
            }
            val expiresAt = if (accept) System.currentTimeMillis() + conversation.durationMillis else 0L

            val batch = db.batch()
            batch.update(
                db.collection("conversations").document(conversation.id),
                mapOf(
                    "status" to nextStatus,
                    "paymentStatus" to nextPayment,
                    "expiresAtMillis" to expiresAt,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            if (accept) {
                batch.update(
                    db.collection("users_public").document(uid),
                    mapOf(
                        "completedConversations" to FieldValue.increment(1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun sendMessage(
        conversation: PaidConversation,
        senderName: String,
        messageType: String,
        textBody: String,
        mediaUrl: String = "",
        mediaDurationSec: Long = 0L,
        callDurationSec: Long = 0L,
        priceChargedCents: Long = 0L
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "conversations/${conversation.id}/messages"
        return try {
            val convRef = db.collection("conversations").document(conversation.id)
            val msgRef = convRef.collection("messages").document()
            val preview = when (messageType) {
                "VOICE_NOTE" -> "Voice note (${mediaDurationSec}s)"
                "PHOTO" -> "Shared photo"
                "VIDEO" -> "Shared video"
                "VOICE_CALL_LOG" -> "Voice call (${callDurationSec}s)"
                "VIDEO_CALL_LOG" -> "Video call (${callDurationSec}s)"
                else -> textBody.trim().take(180)
            }
            val batch = db.batch()
            batch.set(
                msgRef,
                mapOf(
                    "participantIds" to conversation.participantIds,
                    "senderId" to uid,
                    "senderName" to senderName.trim().take(60),
                    "messageType" to messageType,
                    "textBody" to textBody.trim().take(2000),
                    "translatedText" to "",
                    "mediaUrl" to mediaUrl.take(500),
                    "mediaDurationSec" to mediaDurationSec.coerceIn(0L, 3600L),
                    "callDurationSec" to callDurationSec.coerceIn(0L, 7200L),
                    "readByRecipient" to false,
                    "priceChargedCents" to priceChargedCents.coerceAtLeast(0L),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                convRef,
                mapOf(
                    "lastMessagePreview" to preview,
                    "typingUserIds" to (conversation.typingUserIds - uid),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun setTypingIndicator(conversation: PaidConversation, isTyping: Boolean): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "conversations/${conversation.id}"
        return try {
            val nextTyping = if (isTyping) {
                (conversation.typingUserIds + uid).distinct().take(2)
            } else {
                conversation.typingUserIds - uid
            }
            if (nextTyping == conversation.typingUserIds) return Result.success(Unit)
            db.collection("conversations").document(conversation.id).update(
                mapOf(
                    "typingUserIds" to nextTyping,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun markMessageReadAndTranslated(
        conversationId: String,
        messageId: String,
        markRead: Boolean,
        translatedText: String?
    ): Result<Unit> {
        val path = "conversations/$conversationId/messages/$messageId"
        return try {
            val updates = mutableMapOf<String, Any>()
            if (markRead) updates["readByRecipient"] = true
            if (translatedText != null) updates["translatedText"] = translatedText.take(2000)
            if (updates.isNotEmpty()) {
                db.collection("conversations").document(conversationId)
                    .collection("messages").document(messageId)
                    .update(updates).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    fun observeMyTransactions(uid: String): Flow<List<WalletTransaction>> =
        db.collection("transactions")
            .whereEqualTo("userId", uid)
            .snapshots()
            .map { snap ->
                snap.toObjects(
                    WalletTransaction::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }
            .handleStreamErrors(uid, "transactions", OperationType.LIST)

    fun observeMyReports(uid: String): Flow<List<SafetyReport>> =
        db.collection("reports")
            .whereEqualTo("reporterId", uid)
            .snapshots()
            .map { snap ->
                snap.toObjects(
                    SafetyReport::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }
            .handleStreamErrors(uid, "reports", OperationType.LIST)

    // --- Admin Owner Controls (Protected by Firestore rules isAdmin()) ---

    suspend fun checkIsAdmin(uid: String): Boolean {
        val email = auth.currentUser?.email
        val verified = auth.currentUser?.isEmailVerified == true
        if (verified && email == "godsredeemedwarrior@gmail.com") return true
        return try {
            db.collection("admins").document(uid).get().await().exists()
        } catch (_: Exception) {
            false
        }
    }

    fun observeAllReportsForAdmin(): Flow<List<SafetyReport>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("reports")
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        SafetyReport::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .handleStreamErrors(uid, "reports", OperationType.LIST)
        )
    }

    fun observeAllPrivateAccountsForAdmin(): Flow<List<PrivateUserAccount>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("users_private")
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        PrivateUserAccount::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .handleStreamErrors(uid, "users_private", OperationType.LIST)
        )
    }

    fun observeAllTransactionsForAdmin(): Flow<List<WalletTransaction>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("transactions")
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        WalletTransaction::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .handleStreamErrors(uid, "transactions", OperationType.LIST)
        )
    }

    suspend fun adminSetCreatorFlags(
        targetUid: String,
        verifiedBadge: Boolean,
        featuredCreator: Boolean,
        suspendedAccount: Boolean
    ): Result<Unit> {
        return try {
            val batch = db.batch()
            batch.update(
                db.collection("users_public").document(targetUid),
                mapOf(
                    "verifiedBadge" to verifiedBadge,
                    "featuredCreator" to featuredCreator,
                    "suspendedAccount" to suspendedAccount,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            if (verifiedBadge) {
                val privRef = db.collection("users_private").document(targetUid)
                if (privRef.get().await().exists()) {
                    batch.update(
                        privRef,
                        mapOf(
                            "identityVerificationStatus" to "VERIFIED",
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users_public/$targetUid")
            Result.failure(e)
        }
    }

    suspend fun adminResolveReport(
        reportId: String,
        status: String,
        adminNotes: String
    ): Result<Unit> {
        return try {
            db.collection("reports").document(reportId).update(
                mapOf(
                    "status" to status,
                    "adminNotes" to adminNotes.trim().take(500),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "reports/$reportId")
            Result.failure(e)
        }
    }

    suspend fun adminSavePlatformConfig(config: PlatformConfig): Result<Unit> {
        return try {
            db.collection("platform_config").document("settings").set(
                mapOf(
                    "commissionPercent" to config.commissionPercent.coerceIn(0L, 50L),
                    "proMonthlyPriceCents" to config.proMonthlyPriceCents.coerceAtLeast(0L),
                    "eliteMonthlyPriceCents" to config.eliteMonthlyPriceCents.coerceAtLeast(0L),
                    "featuredBoostPriceCents" to config.featuredBoostPriceCents.coerceAtLeast(0L),
                    "activeCampaignTitle" to config.activeCampaignTitle.trim().take(140),
                    "activeCampaignDiscountPercent" to config.activeCampaignDiscountPercent.coerceIn(0L, 50L),
                    "safetyPolicySummary" to config.safetyPolicySummary.trim().take(1000),
                    "minWithdrawalCents" to config.minWithdrawalCents.coerceAtLeast(100L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "platform_config/settings")
            Result.failure(e)
        }
    }
}
