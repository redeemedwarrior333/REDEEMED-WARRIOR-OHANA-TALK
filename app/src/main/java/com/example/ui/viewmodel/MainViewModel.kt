package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ai.AiPricingRecommendation
import com.example.data.ai.OhanaAiRepository
import com.example.data.model.ChatMessage
import com.example.data.model.CommunityComment
import com.example.data.model.CommunityPost
import com.example.data.model.CreatorReview
import com.example.data.model.DurationTier
import com.example.data.model.PaidConversation
import com.example.data.model.PlatformConfig
import com.example.data.model.PrivateUserAccount
import com.example.data.model.PublicCreatorProfile
import com.example.data.model.SafetyReport
import com.example.data.model.UiState
import com.example.data.model.WalletTransaction
import com.example.data.model.formatMoney
import com.example.data.network.PayPalBackendClient
import com.example.data.network.PayPalCaptureRequest
import com.example.data.network.PayPalOnboardingRequest
import com.example.data.network.PayPalOrderRequest
import com.example.data.network.PayPalPayoutRequest
import com.example.data.network.PayPalRefundRequest
import com.example.data.repository.OhanaMarketplaceRepository
import com.example.data.repository.OhanaMessagingAndAdminRepository
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

private const val TAG = "OhanaMainVM"

data class DiscoveryFilters(
    val query: String = "",
    val selectedCategory: String = "All",
    val countryFilter: String = "",
    val languageFilter: String = "All",
    val maxHourlyUsd: Int = 500,
    val verifiedOnly: Boolean = false,
    val availableOnly: Boolean = false,
    val favoritesOnly: Boolean = false
)

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModel(
    private val marketplaceRepo: OhanaMarketplaceRepository,
    private val messagingRepo: OhanaMessagingAndAdminRepository,
    private val aiRepo: OhanaAiRepository,
    val paypalClient: PayPalBackendClient,
    val currentUserId: String
) : ViewModel() {

    private fun <T> Flow<T>.toUiStateFlow(initialError: String): Flow<UiState<T>> =
        this.map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, initialError, rootError)
                emit(UiState.Error(rootError.message ?: initialError))
            }

    val myPublicProfile: StateFlow<UiState<PublicCreatorProfile?>> =
        marketplaceRepo.observeMyPublicProfile(currentUserId)
            .toUiStateFlow("Unable to load your profile")
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val myPrivateAccount: StateFlow<PrivateUserAccount?> =
        marketplaceRepo.observeMyPrivateAccount(currentUserId)
            .catch { error ->
                if (error is CancellationException) throw error
                Log.w(TAG, "Private account error", error)
                emit(null)
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val creatorsState: StateFlow<UiState<List<PublicCreatorProfile>>> =
        marketplaceRepo.observePublicCreators()
            .toUiStateFlow("Failed to load creators")
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val conversationsState: StateFlow<UiState<List<PaidConversation>>> =
        messagingRepo.observeMyConversations(currentUserId)
            .toUiStateFlow("Failed to load conversations")
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val communityPostsState: StateFlow<UiState<List<CommunityPost>>> =
        marketplaceRepo.observeCommunityPosts()
            .toUiStateFlow("Failed to load community feed")
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val platformConfig: StateFlow<PlatformConfig> =
        marketplaceRepo.observePlatformConfig()
            .catch { error ->
                if (error is CancellationException) throw error
                emit(PlatformConfig())
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), PlatformConfig())

    val transactions: StateFlow<List<WalletTransaction>> =
        messagingRepo.observeMyTransactions(currentUserId)
            .catch { error ->
                if (error is CancellationException) throw error
                emit(emptyList())
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val myReports: StateFlow<List<SafetyReport>> =
        messagingRepo.observeMyReports(currentUserId)
            .catch { error ->
                if (error is CancellationException) throw error
                emit(emptyList())
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    private val _isAdmin = MutableStateFlow(false)
    val isAdmin: StateFlow<Boolean> = _isAdmin.asStateFlow()

    val adminReports: StateFlow<List<SafetyReport>> = _isAdmin
        .flatMapLatest { admin ->
            if (!admin) flowOf(emptyList())
            else messagingRepo.observeAllReportsForAdmin().catch { e ->
                if (e is CancellationException) throw e
                emit(emptyList())
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val adminPrivateAccounts: StateFlow<List<PrivateUserAccount>> = _isAdmin
        .flatMapLatest { admin ->
            if (!admin) flowOf(emptyList())
            else messagingRepo.observeAllPrivateAccountsForAdmin().catch { e ->
                if (e is CancellationException) throw e
                emit(emptyList())
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val adminTransactions: StateFlow<List<WalletTransaction>> = _isAdmin
        .flatMapLatest { admin ->
            if (!admin) flowOf(emptyList())
            else messagingRepo.observeAllTransactionsForAdmin().catch { e ->
                if (e is CancellationException) throw e
                emit(emptyList())
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    private val _filters = MutableStateFlow(DiscoveryFilters())
    val filters: StateFlow<DiscoveryFilters> = _filters.asStateFlow()

    private val _selectedCreatorId = MutableStateFlow<String?>(null)
    val selectedCreatorReviews: StateFlow<List<CreatorReview>> = _selectedCreatorId
        .flatMapLatest { id ->
            if (id.isNullOrBlank()) flowOf(emptyList())
            else marketplaceRepo.observeReviewsForCreator(id).catch { e ->
                if (e is CancellationException) throw e
                emit(emptyList())
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    private val _selectedConversationId = MutableStateFlow<String?>(null)
    val activeMessages: StateFlow<List<ChatMessage>> = _selectedConversationId
        .flatMapLatest { convId ->
            if (convId.isNullOrBlank()) flowOf(emptyList())
            else messagingRepo.observeMessages(convId, currentUserId).catch { e ->
                if (e is CancellationException) throw e
                emit(emptyList())
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    private val _selectedPostId = MutableStateFlow<String?>(null)
    val activeComments: StateFlow<List<CommunityComment>> = _selectedPostId
        .flatMapLatest { postId ->
            if (postId.isNullOrBlank()) flowOf(emptyList())
            else marketplaceRepo.observeComments(postId).catch { e ->
                if (e is CancellationException) throw e
                emit(emptyList())
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    // AI Assistant States
    private val _aiCoachState = MutableStateFlow<UiState<String>>(UiState.Success(""))
    val aiCoachState: StateFlow<UiState<String>> = _aiCoachState.asStateFlow()

    private val _aiPricingState = MutableStateFlow<UiState<AiPricingRecommendation?>>(UiState.Success(null))
    val aiPricingState: StateFlow<UiState<AiPricingRecommendation?>> = _aiPricingState.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private val _externalUrlToOpen = MutableStateFlow<String?>(null)
    val externalUrlToOpen: StateFlow<String?> = _externalUrlToOpen.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    init {
        viewModelScope.launch {
            _isAdmin.value = messagingRepo.checkIsAdmin(currentUserId)
        }
    }

    fun clearStatusBanner() { _statusBanner.value = null }
    fun clearExternalUrl() { _externalUrlToOpen.value = null }
    fun updateFilters(update: (DiscoveryFilters) -> DiscoveryFilters) { _filters.value = update(_filters.value) }
    fun selectCreatorForReviews(creatorId: String?) { _selectedCreatorId.value = creatorId }
    fun selectConversation(conversationId: String?) { _selectedConversationId.value = conversationId }
    fun selectPostForComments(postId: String?) { _selectedPostId.value = postId }

    fun completeOnboarding(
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
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = marketplaceRepo.completeRegistration(
                username, displayName, country, city, bio, specialties,
                categories, languages, birthYear, photoUrl,
                adviceDisclaimerType, submitIdVerification, verificationNote
            )
            _isBusy.value = false
            res.onSuccess { _statusBanner.value = "Welcome to Ohana Talk! Your creator profile is live." }
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Registration failed." }
        }
    }

    fun updateProfileAndPricing(updates: Map<String, Any?>, successMessage: String) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = marketplaceRepo.updateCreatorProfileAndPricing(updates)
            _isBusy.value = false
            res.onSuccess { _statusBanner.value = successMessage }
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Update failed." }
        }
    }

    fun updatePrivateSettings(updates: Map<String, Any?>, successMessage: String) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = marketplaceRepo.updatePrivateSettings(updates)
            _isBusy.value = false
            res.onSuccess { _statusBanner.value = successMessage }
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Settings update failed." }
        }
    }

    fun toggleFavorite(creatorId: String) {
        val priv = myPrivateAccount.value ?: return
        viewModelScope.launch {
            marketplaceRepo.toggleFavoriteOrFollow(
                creatorId = creatorId,
                currentFavorites = priv.favoriteCreatorIds,
                currentFollowing = priv.followingCreatorIds,
                isFavoriteAction = true
            )
        }
    }

    fun toggleFollow(creatorId: String) {
        val priv = myPrivateAccount.value ?: return
        viewModelScope.launch {
            marketplaceRepo.toggleFavoriteOrFollow(
                creatorId = creatorId,
                currentFavorites = priv.favoriteCreatorIds,
                currentFollowing = priv.followingCreatorIds,
                isFavoriteAction = false
            )
        }
    }

    fun sendPaidChatRequest(
        creator: PublicCreatorProfile,
        tier: DurationTier,
        topic: String,
        introMessage: String,
        onCreated: (String) -> Unit
    ) {
        val myProfile = (myPublicProfile.value as? UiState.Success)?.data ?: return
        val myPriv = myPrivateAccount.value ?: return
        val config = platformConfig.value
        viewModelScope.launch {
            _isBusy.value = true
            val grossCents = creator.effectivePriceForTier(tier)
            val isExempt = tier == DurationTier.EXEMPT_FREE || grossCents == 0L
            var paypalOrderId = ""
            if (!isExempt && paypalClient.isConfigured) {
                val idToken = try {
                    Firebase.auth.currentUser?.getIdToken(false)?.await()?.token.orEmpty()
                } catch (_: Exception) { "" }
                val orderRes = paypalClient.createOrder(
                    idToken,
                    PayPalOrderRequest(
                        conversationId = "pending",
                        creatorId = creator.userId,
                        requesterId = currentUserId,
                        amountCents = grossCents,
                        currency = myPriv.preferredCurrency,
                        durationTier = tier.name,
                        intent = "AUTHORIZE"
                    )
                )
                orderRes.onSuccess {
                    paypalOrderId = it.orderId
                    if (it.approvalUrl.isNotBlank()) {
                        _externalUrlToOpen.value = it.approvalUrl
                    }
                }.onFailure {
                    _statusBanner.value = it.localizedMessage ?: "PayPal checkout creation failed."
                    _isBusy.value = false
                    return@launch
                }
            }

            val res = messagingRepo.createPaidConversationRequest(
                requesterName = myProfile.displayName,
                requesterPhotoUrl = myProfile.photoUrl,
                creatorId = creator.userId,
                creatorName = creator.displayName,
                creatorPhotoUrl = creator.photoUrl,
                topic = topic,
                introMessage = introMessage,
                durationTier = tier,
                grossPriceCents = grossCents,
                platformFeePercent = config.commissionPercent,
                currency = myPriv.preferredCurrency,
                isExemptFriend = isExempt,
                paypalOrderId = paypalOrderId
            )
            _isBusy.value = false
            res.onSuccess { convId ->
                _statusBanner.value = if (!isExempt && !paypalClient.isConfigured) {
                    "Request sent! Add PAYPAL_BACKEND_URL in Secrets to collect live PayPal payments."
                } else {
                    "PayPal conversation request sent to ${creator.displayName}."
                }
                onCreated(convId)
            }.onFailure {
                _statusBanner.value = it.localizedMessage ?: "Could not create request."
            }
        }
    }

    fun respondToRequest(conversation: PaidConversation, accept: Boolean, blockSender: Boolean = false) {
        viewModelScope.launch {
            _isBusy.value = true
            val orderId = conversation.paypalOrderId
            if (orderId.isNotBlank() && paypalClient.isConfigured) {
                val idToken = try {
                    Firebase.auth.currentUser?.getIdToken(false)?.await()?.token.orEmpty()
                } catch (_: Exception) { "" }
                if (accept) {
                    val capRes = paypalClient.captureOrder(
                        idToken,
                        PayPalCaptureRequest(conversation.id, orderId)
                    )
                    if (capRes.isFailure) {
                        _statusBanner.value = capRes.exceptionOrNull()?.localizedMessage
                            ?: "PayPal capture failed; please try again."
                        _isBusy.value = false
                        return@launch
                    }
                } else {
                    paypalClient.triggerRefund(
                        idToken,
                        PayPalRefundRequest(conversation.id, orderId)
                    )
                }
            }
            val res = messagingRepo.respondToConversationRequest(conversation, accept, blockSender)
            if (blockSender) {
                val priv = myPrivateAccount.value
                if (priv != null) {
                    marketplaceRepo.updatePrivateSettings(
                        mapOf("blockedUserIds" to (priv.blockedUserIds + conversation.requesterId).distinct())
                    )
                }
            }
            _isBusy.value = false
            res.onSuccess {
                _statusBanner.value = when {
                    blockSender -> "Sender blocked and request closed."
                    accept -> "Conversation accepted! Session timer is now active."
                    else -> "Request declined. Automatic PayPal refund policy triggered."
                }
            }.onFailure {
                _statusBanner.value = it.localizedMessage ?: "Action failed."
            }
        }
    }

    fun sendChatMessage(
        conversation: PaidConversation,
        messageType: String,
        textBody: String,
        mediaUrl: String = "",
        mediaDurationSec: Long = 0L,
        callDurationSec: Long = 0L,
        priceChargedCents: Long = 0L
    ) {
        val myName = (myPublicProfile.value as? UiState.Success)?.data?.displayName ?: "Member"
        viewModelScope.launch {
            val res = messagingRepo.sendMessage(
                conversation = conversation,
                senderName = myName,
                messageType = messageType,
                textBody = textBody,
                mediaUrl = mediaUrl,
                mediaDurationSec = mediaDurationSec,
                callDurationSec = callDurationSec,
                priceChargedCents = priceChargedCents
            )
            res.onFailure { _statusBanner.value = it.localizedMessage ?: "Failed to send message." }
        }
    }

    fun setTyping(conversation: PaidConversation, isTyping: Boolean) {
        viewModelScope.launch {
            messagingRepo.setTypingIndicator(conversation, isTyping)
        }
    }

    fun markMessageRead(conversationId: String, messageId: String) {
        viewModelScope.launch {
            messagingRepo.markMessageReadAndTranslated(conversationId, messageId, markRead = true, translatedText = null)
        }
    }

    fun translateMessage(conversationId: String, message: ChatMessage, targetLanguage: String) {
        viewModelScope.launch {
            val res = aiRepo.translateOrDraftReply(message.textBody, targetLanguage, isDraftingReply = false)
            res.onSuccess { translated ->
                messagingRepo.markMessageReadAndTranslated(
                    conversationId, message.id, markRead = false, translatedText = translated
                )
            }.onFailure {
                _statusBanner.value = it.localizedMessage ?: "Translation failed."
            }
        }
    }

    fun draftAiReply(lastIncomingText: String, language: String, onDraftReady: (String) -> Unit) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = aiRepo.translateOrDraftReply(lastIncomingText, language, isDraftingReply = true)
            _isBusy.value = false
            res.onSuccess(onDraftReady)
                .onFailure { _statusBanner.value = it.localizedMessage ?: "AI reply failed." }
        }
    }

    fun savePayPalEmail(email: String) {
        val clean = email.trim()
        val emailRegex = Regex("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")
        if (clean.isNotEmpty() && !emailRegex.matches(clean)) {
            _statusBanner.value = "Please enter a valid PayPal email address."
            return
        }
        updatePrivateSettings(
            mapOf("paypalEmail" to clean),
            if (clean.isEmpty()) "PayPal payout email cleared." else "PayPal payout email saved: $clean"
        )
    }

    fun launchPayPalOnboarding() {
        val priv = myPrivateAccount.value ?: return
        val pub = (myPublicProfile.value as? UiState.Success)?.data
        viewModelScope.launch {
            _isBusy.value = true
            val idToken = try {
                Firebase.auth.currentUser?.getIdToken(false)?.await()?.token.orEmpty()
            } catch (_: Exception) { "" }
            val res = paypalClient.createOnboardingLink(
                idToken,
                PayPalOnboardingRequest(
                    userId = currentUserId,
                    paypalEmail = priv.paypalEmail.ifBlank { priv.email },
                    country = pub?.country?.ifBlank { "US" } ?: "US"
                )
            )
            _isBusy.value = false
            res.onSuccess { _externalUrlToOpen.value = it.onboardingUrl }
                .onFailure { _statusBanner.value = it.localizedMessage ?: "PayPal backend is not configured yet." }
        }
    }

    fun requestWalletPayout(amountCents: Long, recipientPaypalEmail: String, method: String) {
        val priv = myPrivateAccount.value ?: return
        val minCents = platformConfig.value.minWithdrawalCents
        val cleanEmail = recipientPaypalEmail.trim()
        val emailRegex = Regex("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")
        viewModelScope.launch {
            if (!emailRegex.matches(cleanEmail)) {
                _statusBanner.value = "Enter a valid PayPal recipient email before withdrawing."
                return@launch
            }
            if (amountCents < minCents) {
                _statusBanner.value = "Minimum PayPal withdrawal is ${formatMoney(minCents, priv.preferredCurrency)}."
                return@launch
            }
            if (amountCents > priv.availableBalanceCents) {
                _statusBanner.value = "Eligible available balance is ${formatMoney(priv.availableBalanceCents, priv.preferredCurrency)}."
                return@launch
            }
            _isBusy.value = true
            val idToken = try {
                Firebase.auth.currentUser?.getIdToken(false)?.await()?.token.orEmpty()
            } catch (_: Exception) { "" }
            val res = paypalClient.requestPayout(
                idToken,
                PayPalPayoutRequest(currentUserId, cleanEmail, amountCents, priv.preferredCurrency, method)
            )
            _isBusy.value = false
            res.onSuccess { _statusBanner.value = "PayPal payout batch ${it.payoutBatchId} submitted (${it.status})." }
                .onFailure { _statusBanner.value = it.localizedMessage ?: "PayPal payout request failed." }
        }
    }

    fun submitReview(creatorId: String, conversationId: String, rating: Long, quality: Long, comment: String) {
        val myName = (myPublicProfile.value as? UiState.Success)?.data?.displayName ?: "Member"
        viewModelScope.launch {
            _isBusy.value = true
            val res = marketplaceRepo.submitReview(creatorId, myName, conversationId, rating, quality, comment)
            _isBusy.value = false
            res.onSuccess { _statusBanner.value = "Review published! Thank you for building trust." }
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Review failed." }
        }
    }

    fun createCommunityPost(postType: String, group: String, title: String, body: String) {
        val myProfile = (myPublicProfile.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            _isBusy.value = true
            val res = marketplaceRepo.createCommunityPost(
                authorName = myProfile.displayName,
                authorPhotoUrl = myProfile.photoUrl,
                authorVerified = myProfile.verifiedBadge,
                postType = postType,
                interestGroup = group,
                title = title,
                body = body
            )
            _isBusy.value = false
            res.onSuccess { _statusBanner.value = "Published to Ohana Community!" }
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Post failed." }
        }
    }

    fun togglePostLike(post: CommunityPost) {
        viewModelScope.launch { marketplaceRepo.toggleCommunityLike(post) }
    }

    fun addComment(postId: String, body: String) {
        val myProfile = (myPublicProfile.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            val res = marketplaceRepo.addCommunityComment(postId, myProfile.displayName, myProfile.photoUrl, body)
            res.onFailure { _statusBanner.value = it.localizedMessage ?: "Comment failed." }
        }
    }

    fun submitReport(targetUserId: String, targetContentId: String, reportType: String, reason: String) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = marketplaceRepo.submitSafetyReport(targetUserId, targetContentId, reportType, reason)
            _isBusy.value = false
            res.onSuccess { _statusBanner.value = "Report submitted to Redeemed Warrior Trust & Safety." }
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Report submission failed." }
        }
    }

    // --- AI Assistant ---

    fun askAiBusinessCoach(prompt: String) {
        val profile = (myPublicProfile.value as? UiState.Success)?.data
        val priv = myPrivateAccount.value
        val contextSummary = buildString {
            append("Name: ${profile?.displayName ?: "Creator"}. ")
            append("Categories: ${profile?.categories?.joinToString() ?: "General"}. ")
            append("Hourly rate: ${formatMoney(profile?.pricePerHourCents ?: 2500L, priv?.preferredCurrency ?: "USD")}. ")
            append("Completed chats: ${profile?.completedConversations ?: 0}. ")
            append("Lifetime earnings: ${formatMoney(priv?.lifetimeEarningsCents ?: 0L, priv?.preferredCurrency ?: "USD")}.")
        }
        viewModelScope.launch {
            _aiCoachState.value = UiState.Loading
            aiRepo.streamBusinessCoachReply(prompt, contextSummary)
                .catch { error ->
                    if (error is CancellationException) throw error
                    _aiCoachState.value = UiState.Error(error.localizedMessage ?: "AI Coach error.")
                }
                .collect { partial ->
                    _aiCoachState.value = UiState.Success(partial)
                }
        }
    }

    fun generateAiBio(tone: String, onGenerated: (String) -> Unit) {
        val profile = (myPublicProfile.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            _isBusy.value = true
            val res = aiRepo.generateProfileBio(profile.displayName, profile.specialties, profile.categories, tone)
            _isBusy.value = false
            res.onSuccess(onGenerated)
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Bio generation failed." }
        }
    }

    fun generateAiPricing() {
        val profile = (myPublicProfile.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            _aiPricingState.value = UiState.Loading
            val res = aiRepo.suggestCompetitivePricing(
                profile.specialties, profile.categories, profile.completedConversations, profile.ratingAvg
            )
            res.onSuccess { _aiPricingState.value = UiState.Success(it) }
                .onFailure { _aiPricingState.value = UiState.Error(it.localizedMessage ?: "Pricing AI failed.") }
        }
    }

    fun generateAiPromoAndPublish(promoNote: String) {
        val profile = (myPublicProfile.value as? UiState.Success)?.data ?: return
        val currency = myPrivateAccount.value?.preferredCurrency ?: "USD"
        viewModelScope.launch {
            _isBusy.value = true
            val res = aiRepo.generatePromoPost(
                profile.displayName,
                profile.categories,
                formatMoney(profile.pricePerHourCents, currency),
                promoNote
            )
            res.onSuccess { (title, body) ->
                marketplaceRepo.createCommunityPost(
                    profile.displayName, profile.photoUrl, profile.verifiedBadge,
                    "ANNOUNCEMENT", profile.categories.firstOrNull() ?: "Creators", title, body
                ).onSuccess {
                    _statusBanner.value = "AI Promo Post published to Ohana Community!"
                }.onFailure {
                    _statusBanner.value = it.localizedMessage ?: "Publish failed."
                }
            }.onFailure {
                _statusBanner.value = it.localizedMessage ?: "AI Promo generation failed."
            }
            _isBusy.value = false
        }
    }

    // --- Admin Actions ---

    fun adminToggleFlags(targetUid: String, verified: Boolean, featured: Boolean, suspended: Boolean) {
        viewModelScope.launch {
            val res = messagingRepo.adminSetCreatorFlags(targetUid, verified, featured, suspended)
            res.onSuccess { _statusBanner.value = "Creator status updated." }
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Admin update failed." }
        }
    }

    fun adminResolveReport(reportId: String, status: String, notes: String) {
        viewModelScope.launch {
            val res = messagingRepo.adminResolveReport(reportId, status, notes)
            res.onSuccess { _statusBanner.value = "Report updated to $status." }
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Report update failed." }
        }
    }

    fun adminSaveConfig(config: PlatformConfig) {
        viewModelScope.launch {
            val res = messagingRepo.adminSavePlatformConfig(config)
            res.onSuccess { _statusBanner.value = "Platform policy & revenue settings saved." }
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Config save failed." }
        }
    }
}
