package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.firebase.OperationType
import com.example.data.firebase.handleFirestoreError
import com.example.data.model.CommunityComment
import com.example.data.model.CommunityPost
import com.example.data.model.CreatorReview
import com.example.data.model.PlatformConfig
import com.example.data.model.PrivateUserAccount
import com.example.data.model.PublicCreatorProfile
import com.example.data.model.SafetyReport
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

class OhanaMarketplaceRepository(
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

    fun observePublicCreators(): Flow<List<PublicCreatorProfile>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("users_public")
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        PublicCreatorProfile::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).filter { !it.suspendedAccount }
                        .sortedWith(
                            compareByDescending<PublicCreatorProfile> { it.featuredCreator }
                                .thenByDescending { it.availableNow }
                                .thenByDescending { it.ratingAvg }
                                .thenByDescending { it.completedConversations }
                        )
                }
                .handleStreamErrors(uid, "users_public", OperationType.LIST)
        )
    }

    fun observeMyPublicProfile(uid: String): Flow<PublicCreatorProfile?> =
        db.collection("users_public").document(uid)
            .snapshots()
            .map { snap ->
                if (!snap.exists()) null
                else snap.toObject(
                    PublicCreatorProfile::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            }
            .handleStreamErrors(uid, "users_public/$uid", OperationType.GET)

    fun observeMyPrivateAccount(uid: String): Flow<PrivateUserAccount?> =
        db.collection("users_private").document(uid)
            .snapshots()
            .map { snap ->
                if (!snap.exists()) null
                else snap.toObject(
                    PrivateUserAccount::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            }
            .handleStreamErrors(uid, "users_private/$uid", OperationType.GET)

    fun observePlatformConfig(): Flow<PlatformConfig> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("platform_config").document("settings")
                .snapshots()
                .map { snap ->
                    if (!snap.exists()) PlatformConfig()
                    else snap.toObject(
                        PlatformConfig::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ) ?: PlatformConfig()
                }
                .handleStreamErrors(uid, "platform_config/settings", OperationType.GET)
        )
    }

    suspend fun completeRegistration(
        username: String,
        displayName: String,
        country: String,
        city: String,
        bio: String,
        specialties: String,
        categories: List<String>,
        languages: List<String>,
        birthYear: Long,
        photoUrl: String,
        adviceDisclaimerType: String,
        submitIdVerification: Boolean,
        verificationNote: String
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val email = auth.currentUser?.email.orEmpty()
        return try {
            val cleanUsername = username.trim().lowercase().replace(Regex("[^a-z0-9_]"), "").take(30)
            require(cleanUsername.length >= 3) { "Username must be at least 3 characters." }
            require(displayName.trim().length >= 2) { "Display name must be at least 2 characters." }
            require(birthYear in 1900L..2008L) { "You must be at least 18 years old to join Ohana Talk." }

            val publicRef = db.collection("users_public").document(uid)
            val privateRef = db.collection("users_private").document(uid)

            val publicPayload = mapOf(
                "userId" to uid,
                "username" to cleanUsername,
                "displayName" to displayName.trim().take(60),
                "photoUrl" to photoUrl.trim().take(500),
                "coverPhotoUrl" to "",
                "country" to country.trim().take(60),
                "city" to city.trim().take(60),
                "bio" to bio.trim().take(600),
                "specialties" to specialties.trim().take(200),
                "interests" to categories.take(14),
                "categories" to categories.take(14),
                "languages" to languages.ifEmpty { listOf("English") }.take(8),
                "verifiedBadge" to false,
                "featuredCreator" to false,
                "availableNow" to true,
                "acceptingPaidRequests" to true,
                "suspendedAccount" to false,
                "pricePerHourCents" to 2500L,
                "pricePerDayCents" to 6500L,
                "priceThreeDaysCents" to 15000L,
                "priceSevenDaysCents" to 29000L,
                "voiceNotePriceCents" to 500L,
                "photoMessagePriceCents" to 500L,
                "videoMessagePriceCents" to 1000L,
                "voiceCallPerMinCents" to 300L,
                "videoCallPerMinCents" to 500L,
                "promoDiscountPercent" to 0L,
                "availabilityHours" to "Mon–Fri · 9:00 AM – 7:00 PM",
                "dailyRequestLimit" to 12L,
                "ratingAvg" to 0.0,
                "reviewCount" to 0L,
                "completedConversations" to 0L,
                "followersCount" to 0L,
                "adviceDisclaimerType" to adviceDisclaimerType,
                "membershipTier" to "FREE",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )

            val privatePayload = mapOf(
                "userId" to uid,
                "email" to email.take(120),
                "birthYear" to birthYear,
                "age18Confirmed" to true,
                "identityVerificationStatus" to if (submitIdVerification) "PENDING" else "UNVERIFIED",
                "identityDocumentNote" to verificationNote.trim().take(200),
                "twoFactorPreferred" to true,
                "allowDirectMessagesFromFollowers" to true,
                "hideOnlineStatus" to false,
                "exemptUserIds" to emptyList<String>(),
                "blockedUserIds" to emptyList<String>(),
                "favoriteCreatorIds" to emptyList<String>(),
                "followingCreatorIds" to emptyList<String>(),
                "paypalEmail" to "",
                "paypalMerchantId" to "",
                "paypalConnected" to false,
                "preferredCurrency" to "USD",
                "availableBalanceCents" to 0L,
                "pendingBalanceCents" to 0L,
                "lifetimeEarningsCents" to 0L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )

            val batch = db.batch()
            batch.set(publicRef, publicPayload)
            batch.set(privateRef, privatePayload)
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "users_public/$uid")
            Result.failure(e)
        }
    }

    suspend fun updateCreatorProfileAndPricing(updates: Map<String, Any?>): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users_public/$uid"
        return try {
            val clean = updates.filterValues { it != null }.toMutableMap()
            clean["updatedAt"] = FieldValue.serverTimestamp()
            db.collection("users_public").document(uid).update(clean).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updatePrivateSettings(updates: Map<String, Any?>): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users_private/$uid"
        return try {
            val clean = updates.filterValues { it != null }.toMutableMap()
            clean["updatedAt"] = FieldValue.serverTimestamp()
            db.collection("users_private").document(uid).update(clean).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleFavoriteOrFollow(
        creatorId: String,
        currentFavorites: List<String>,
        currentFollowing: List<String>,
        isFavoriteAction: Boolean
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        return try {
            if (isFavoriteAction) {
                val updated = if (creatorId in currentFavorites) {
                    currentFavorites - creatorId
                } else {
                    (currentFavorites + creatorId).distinct().take(100)
                }
                db.collection("users_private").document(uid).update(
                    mapOf("favoriteCreatorIds" to updated, "updatedAt" to FieldValue.serverTimestamp())
                ).await()
            } else {
                val adding = creatorId !in currentFollowing
                val updated = if (adding) {
                    (currentFollowing + creatorId).distinct().take(100)
                } else {
                    currentFollowing - creatorId
                }
                val batch = db.batch()
                batch.update(
                    db.collection("users_private").document(uid),
                    mapOf("followingCreatorIds" to updated, "updatedAt" to FieldValue.serverTimestamp())
                )
                batch.update(
                    db.collection("users_public").document(creatorId),
                    mapOf(
                        "followersCount" to FieldValue.increment(if (adding) 1L else -1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users_private/$uid")
            Result.failure(e)
        }
    }

    fun observeReviewsForCreator(creatorId: String): Flow<List<CreatorReview>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("reviews")
                .whereEqualTo("creatorId", creatorId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        CreatorReview::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).filter { it.moderationStatus == "APPROVED" }
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .handleStreamErrors(uid, "reviews", OperationType.LIST)
        )
    }

    suspend fun submitReview(
        creatorId: String,
        reviewerName: String,
        conversationId: String,
        rating: Long,
        qualityScore: Long,
        comment: String
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        return try {
            require(creatorId != uid) { "You cannot review yourself." }
            require(comment.trim().length >= 3) { "Please write at least 3 characters." }
            val docRef = db.collection("reviews").document()
            val payload = mapOf(
                "creatorId" to creatorId,
                "reviewerId" to uid,
                "reviewerName" to reviewerName.trim().take(60),
                "conversationId" to conversationId,
                "rating" to rating.coerceIn(1L, 5L),
                "qualityScore" to qualityScore.coerceIn(1L, 5L),
                "comment" to comment.trim().take(600),
                "moderationStatus" to "APPROVED",
                "createdAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "reviews")
            Result.failure(e)
        }
    }

    fun observeCommunityPosts(): Flow<List<CommunityPost>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("community_posts")
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        CommunityPost::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).filter { it.moderationStatus == "ACTIVE" }
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .handleStreamErrors(uid, "community_posts", OperationType.LIST)
        )
    }

    suspend fun createCommunityPost(
        authorName: String,
        authorPhotoUrl: String,
        authorVerified: Boolean,
        postType: String,
        interestGroup: String,
        title: String,
        body: String
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        return try {
            require(title.trim().length >= 3) { "Post title must be at least 3 characters." }
            require(body.trim().length >= 3) { "Post content must be at least 3 characters." }
            val docRef = db.collection("community_posts").document()
            val payload = mapOf(
                "authorId" to uid,
                "authorName" to authorName.trim().take(60),
                "authorPhotoUrl" to authorPhotoUrl.trim().take(500),
                "authorVerified" to authorVerified,
                "postType" to postType,
                "interestGroup" to interestGroup.trim().take(60),
                "title" to title.trim().take(140),
                "body" to body.trim().take(2000),
                "likesCount" to 0L,
                "commentsCount" to 0L,
                "likedByUids" to emptyList<String>(),
                "moderationStatus" to "ACTIVE",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "community_posts")
            Result.failure(e)
        }
    }

    suspend fun toggleCommunityLike(post: CommunityPost): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "community_posts/${post.id}"
        return try {
            val liked = uid in post.likedByUids
            val updatedUids = if (liked) post.likedByUids - uid else (post.likedByUids + uid).distinct().take(200)
            db.collection("community_posts").document(post.id).update(
                mapOf(
                    "likesCount" to updatedUids.size.toLong(),
                    "likedByUids" to updatedUids,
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

    fun observeComments(postId: String): Flow<List<CommunityComment>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("community_posts").document(postId).collection("comments")
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        CommunityComment::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedBy { it.createdAt ?: Timestamp(0, 0) }
                }
                .handleStreamErrors(uid, "community_posts/$postId/comments", OperationType.LIST)
        )
    }

    suspend fun addCommunityComment(
        postId: String,
        authorName: String,
        authorPhotoUrl: String,
        body: String
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        return try {
            require(body.trim().isNotEmpty()) { "Comment cannot be empty." }
            val postRef = db.collection("community_posts").document(postId)
            val commentRef = postRef.collection("comments").document()
            val batch = db.batch()
            batch.set(
                commentRef,
                mapOf(
                    "postId" to postId,
                    "authorId" to uid,
                    "authorName" to authorName.trim().take(60),
                    "authorPhotoUrl" to authorPhotoUrl.trim().take(500),
                    "body" to body.trim().take(600),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                postRef,
                mapOf(
                    "commentsCount" to FieldValue.increment(1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "community_posts/$postId/comments")
            Result.failure(e)
        }
    }

    suspend fun submitSafetyReport(
        targetUserId: String,
        targetContentId: String,
        reportType: String,
        reason: String
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        return try {
            require(reason.trim().length >= 5) { "Please provide at least 5 characters explaining the issue." }
            db.collection("reports").document().set(
                mapOf(
                    "reporterId" to uid,
                    "targetUserId" to targetUserId.take(128),
                    "targetContentId" to targetContentId.take(128),
                    "reportType" to reportType,
                    "reason" to reason.trim().take(1000),
                    "status" to "OPEN",
                    "adminNotes" to "",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "reports")
            Result.failure(e)
        }
    }
}
