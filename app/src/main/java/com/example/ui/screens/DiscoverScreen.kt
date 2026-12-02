package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.CONVERSATION_CATEGORIES
import com.example.data.model.CreatorReview
import com.example.data.model.DurationTier
import com.example.data.model.PlatformConfig
import com.example.data.model.PrivateUserAccount
import com.example.data.model.PublicCreatorProfile
import com.example.data.model.SUPPORTED_LANGUAGES
import com.example.data.model.UiState
import com.example.data.model.formatMoney
import com.example.ui.components.AdviceScopeChip
import com.example.ui.components.CreatorAvatar
import com.example.ui.components.LuxuryGradientButton
import com.example.ui.components.SafetyReportDialog
import com.example.ui.components.TransparencyFeeBreakdownCard
import com.example.ui.components.VerifiedCreatorBadge
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.DeepMagenta
import com.example.ui.theme.HotPink
import com.example.ui.theme.ObsidianBlack
import com.example.ui.viewmodel.DiscoveryFilters

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun DiscoverScreen(
    creatorsState: UiState<List<PublicCreatorProfile>>,
    myPrivate: PrivateUserAccount?,
    currentUserId: String,
    filters: DiscoveryFilters,
    platformConfig: PlatformConfig,
    selectedCreatorReviews: List<CreatorReview>,
    onUpdateFilters: ((DiscoveryFilters) -> DiscoveryFilters) -> Unit,
    onSelectCreatorForReviews: (String?) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onToggleFollow: (String) -> Unit,
    onSendPaidRequest: (
        creator: PublicCreatorProfile,
        tier: DurationTier,
        topic: String,
        introMessage: String
    ) -> Unit,
    onSubmitReport: (targetUid: String, type: String, reason: String) -> Unit
) {
    var showFilterSheet by remember { mutableStateOf(false) }
    var activeCreator by remember { mutableStateOf<PublicCreatorProfile?>(null) }
    var reportTargetUid by remember { mutableStateOf<String?>(null) }

    val currency = myPrivate?.preferredCurrency ?: "USD"
    val favoriteIds = myPrivate?.favoriteCreatorIds.orEmpty()
    val followingIds = myPrivate?.followingCreatorIds.orEmpty()
    val blockedIds = myPrivate?.blockedUserIds.orEmpty()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .height(156.dp)
                    .clip(RoundedCornerShape(24.dp))
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_hero_ohana),
                    contentDescription = "Ohana Talk Marketplace",
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.horizontalGradient(
                                listOf(ObsidianBlack.copy(alpha = 0.84f), DeepMagenta.copy(alpha = 0.55f))
                            )
                        )
                )
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "REDEEMED WARRIOR · OHANA TALK",
                        style = MaterialTheme.typography.labelSmall,
                        color = ChampagneGold
                    )
                    Column {
                        Text(
                            text = "Discover Inspiring Voices",
                            style = MaterialTheme.typography.headlineMedium,
                            color = Color.White
                        )
                        Text(
                            text = platformConfig.activeCampaignTitle.ifBlank { "Your Time. Your Voice. Your Worth." },
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color(0xFFFFD6EA),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = filters.query,
                    onValueChange = { q -> onUpdateFilters { it.copy(query = q) } },
                    placeholder = { Text("Search name, expertise, country...") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("discover_search_input")
                )
                IconButton(
                    onClick = { showFilterSheet = true },
                    modifier = Modifier
                        .size(52.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer)
                        .testTag("discover_filter_button")
                ) {
                    Icon(
                        Icons.Filled.Tune,
                        contentDescription = "Open marketplace filters",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        item {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    FilterChip(
                        selected = filters.selectedCategory == "All",
                        onClick = { onUpdateFilters { it.copy(selectedCategory = "All") } },
                        label = { Text("All Topics") }
                    )
                }
                item {
                    FilterChip(
                        selected = filters.verifiedOnly,
                        onClick = { onUpdateFilters { it.copy(verifiedOnly = !it.verifiedOnly) } },
                        label = { Text("Verified") }
                    )
                }
                item {
                    FilterChip(
                        selected = filters.availableOnly,
                        onClick = { onUpdateFilters { it.copy(availableOnly = !it.availableOnly) } },
                        label = { Text("Available Now") }
                    )
                }
                item {
                    FilterChip(
                        selected = filters.favoritesOnly,
                        onClick = { onUpdateFilters { it.copy(favoritesOnly = !it.favoritesOnly) } },
                        label = { Text("Favorites") }
                    )
                }
                items(CONVERSATION_CATEGORIES) { cat ->
                    FilterChip(
                        selected = filters.selectedCategory == cat,
                        onClick = {
                            onUpdateFilters {
                                it.copy(selectedCategory = if (it.selectedCategory == cat) "All" else cat)
                            }
                        },
                        label = { Text(cat) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer
                        )
                    )
                }
            }
        }

        when (creatorsState) {
            is UiState.Loading -> {
                item {
                    Box(modifier = Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
            }
            is UiState.Error -> {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
                    ) {
                        Text(creatorsState.message, modifier = Modifier.padding(16.dp))
                    }
                }
            }
            is UiState.Success -> {
                val allOthers = creatorsState.data.filter {
                    it.userId != currentUserId && it.userId !in blockedIds
                }
                val filtered = allOthers.filter { c ->
                    val q = filters.query.trim().lowercase()
                    val matchesQ = q.isEmpty() ||
                        c.displayName.lowercase().contains(q) ||
                        c.username.lowercase().contains(q) ||
                        c.specialties.lowercase().contains(q) ||
                        c.bio.lowercase().contains(q) ||
                        c.country.lowercase().contains(q) ||
                        c.categories.any { it.lowercase().contains(q) }
                    val matchesCat = filters.selectedCategory == "All" ||
                        filters.selectedCategory in c.categories ||
                        filters.selectedCategory in c.interests
                    val matchesCountry = filters.countryFilter.isBlank() ||
                        c.country.contains(filters.countryFilter, ignoreCase = true)
                    val matchesLang = filters.languageFilter == "All" ||
                        filters.languageFilter in c.languages
                    val matchesPrice = c.pricePerHourCents <= filters.maxHourlyUsd * 100L
                    val matchesVerified = !filters.verifiedOnly || c.verifiedBadge
                    val matchesAvail = !filters.availableOnly || c.availableNow
                    val matchesFav = !filters.favoritesOnly || c.userId in favoriteIds
                    matchesQ && matchesCat && matchesCountry && matchesLang &&
                        matchesPrice && matchesVerified && matchesAvail && matchesFav
                }

                val featured = allOthers.filter { it.featuredCreator || it.verifiedBadge }.take(6)
                if (featured.isNotEmpty() && filters.query.isBlank() && filters.selectedCategory == "All") {
                    item {
                        Text(
                            text = "Featured & Recommended Creators",
                            style = MaterialTheme.typography.titleLarge,
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                    }
                    item {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(featured, key = { "feat_${it.userId}" }) { creator ->
                                FeaturedCreatorCard(
                                    creator = creator,
                                    currency = currency,
                                    onClick = {
                                        onSelectCreatorForReviews(creator.userId)
                                        activeCreator = creator
                                    }
                                )
                            }
                        }
                    }
                }

                item {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Marketplace (${filtered.size})",
                            style = MaterialTheme.typography.titleLarge
                        )
                        Text(
                            text = "Global · Verified & Emerging",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (filtered.isEmpty()) {
                    item {
                        Card(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                        ) {
                            Column(
                                modifier = Modifier.padding(24.dp).fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Filled.FilterList, contentDescription = null, modifier = Modifier.size(36.dp))
                                Text(
                                    text = if (allOthers.isEmpty()) {
                                        "No other creators have joined yet. Share Ohana Talk or switch accounts to connect!"
                                    } else {
                                        "No creators match your current search filters."
                                    },
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                        }
                    }
                } else {
                    items(filtered, key = { it.userId }) { creator ->
                        CreatorMarketplaceCard(
                            creator = creator,
                            currency = currency,
                            isFavorite = creator.userId in favoriteIds,
                            onToggleFavorite = { onToggleFavorite(creator.userId) },
                            onClick = {
                                onSelectCreatorForReviews(creator.userId)
                                activeCreator = creator
                            },
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                    }
                }
            }
        }
    }

    if (showFilterSheet) {
        ModalBottomSheet(onDismissRequest = { showFilterSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Refine Discovery", style = MaterialTheme.typography.headlineMedium)
                OutlinedTextField(
                    value = filters.countryFilter,
                    onValueChange = { c -> onUpdateFilters { it.copy(countryFilter = c) } },
                    label = { Text("Country") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Language", style = MaterialTheme.typography.titleMedium)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = filters.languageFilter == "All",
                            onClick = { onUpdateFilters { it.copy(languageFilter = "All") } },
                            label = { Text("Any Language") }
                        )
                    }
                    items(SUPPORTED_LANGUAGES) { lang ->
                        FilterChip(
                            selected = filters.languageFilter == lang,
                            onClick = { onUpdateFilters { it.copy(languageFilter = lang) } },
                            label = { Text(lang) }
                        )
                    }
                }
                Text("Max Hourly Rate: $${filters.maxHourlyUsd}", style = MaterialTheme.typography.titleMedium)
                Slider(
                    value = filters.maxHourlyUsd.toFloat(),
                    onValueChange = { v -> onUpdateFilters { it.copy(maxHourlyUsd = v.toInt()) } },
                    valueRange = 10f..500f
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    TextButton(onClick = { onUpdateFilters { DiscoveryFilters() } }) {
                        Text("Reset Filters")
                    }
                    LuxuryGradientButton(
                        text = "Apply",
                        onClick = { showFilterSheet = false },
                        modifier = Modifier.width(140.dp)
                    )
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }

    activeCreator?.let { creator ->
        CreatorDetailAndBookingSheet(
            creator = creator,
            currency = currency,
            platformConfig = platformConfig,
            reviews = selectedCreatorReviews,
            isFavorite = creator.userId in favoriteIds,
            isFollowing = creator.userId in followingIds,
            isExempt = false,
            onToggleFavorite = { onToggleFavorite(creator.userId) },
            onToggleFollow = { onToggleFollow(creator.userId) },
            onReport = { reportTargetUid = creator.userId },
            onDismiss = {
                activeCreator = null
                onSelectCreatorForReviews(null)
            },
            onSendRequest = { tier, topic, intro ->
                onSendPaidRequest(creator, tier, topic, intro)
                activeCreator = null
                onSelectCreatorForReviews(null)
            }
        )
    }

    reportTargetUid?.let { uid ->
        SafetyReportDialog(
            onDismiss = { reportTargetUid = null },
            onSubmit = { type, reason ->
                onSubmitReport(uid, type, reason)
                reportTargetUid = null
            }
        )
    }
}

@Composable
private fun FeaturedCreatorCard(
    creator: PublicCreatorProfile,
    currency: String,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .width(210.dp)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                CreatorAvatar(creator.displayName, creator.photoUrl, size = 48.dp, creator.availableNow, true)
                Column(modifier = Modifier.weight(1f)) {
                    Text(creator.displayName, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("@${creator.username}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            if (creator.verifiedBadge) VerifiedCreatorBadge()
            Text(
                text = creator.specialties.ifBlank { creator.categories.firstOrNull() ?: "Creator" },
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "${formatMoney(creator.effectivePriceForTier(DurationTier.ONE_HOUR), currency)}/hr",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Star, contentDescription = null, tint = ChampagneGold, modifier = Modifier.size(15.dp))
                    Text(
                        text = if (creator.reviewCount > 0) String.format("%.1f", creator.ratingAvg) else "New",
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            }
        }
    }
}

@Composable
private fun CreatorMarketplaceCard(
    creator: PublicCreatorProfile,
    currency: String,
    isFavorite: Boolean,
    onToggleFavorite: () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("creator_card_${creator.userId}"),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CreatorAvatar(creator.displayName, creator.photoUrl, size = 56.dp, creator.availableNow, true)
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(creator.displayName, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (creator.verifiedBadge) VerifiedCreatorBadge()
                    }
                    Text(
                        text = "@${creator.username} · ${listOf(creator.city, creator.country).filter { it.isNotBlank() }.joinToString(", ").ifBlank { "Global" }}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = creator.languages.joinToString(" · "),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                IconButton(onClick = onToggleFavorite) {
                    Icon(
                        imageVector = if (isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                        contentDescription = "Favorite creator",
                        tint = if (isFavorite) HotPink else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            if (creator.bio.isNotBlank()) {
                Text(creator.bio, style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                AdviceScopeChip(creator.adviceDisclaimerType)
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "${formatMoney(creator.effectivePriceForTier(DurationTier.ONE_HOUR), currency)} / hr",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    )
                    if (creator.promoDiscountPercent > 0) {
                        Text(
                            text = "${creator.promoDiscountPercent}% Promo Active",
                            style = MaterialTheme.typography.labelSmall,
                            color = HotPink
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun CreatorDetailAndBookingSheet(
    creator: PublicCreatorProfile,
    currency: String,
    platformConfig: PlatformConfig,
    reviews: List<CreatorReview>,
    isFavorite: Boolean,
    isFollowing: Boolean,
    isExempt: Boolean,
    onToggleFavorite: () -> Unit,
    onToggleFollow: () -> Unit,
    onReport: () -> Unit,
    onDismiss: () -> Unit,
    onSendRequest: (tier: DurationTier, topic: String, intro: String) -> Unit
) {
    var selectedTier by remember { mutableStateOf(DurationTier.ONE_HOUR) }
    var topic by remember { mutableStateOf(creator.categories.firstOrNull() ?: "1:1 Paid Conversation") }
    var intro by remember { mutableStateOf("") }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                CreatorAvatar(creator.displayName, creator.photoUrl, size = 64.dp, creator.availableNow, true)
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(creator.displayName, style = MaterialTheme.typography.headlineMedium)
                        if (creator.verifiedBadge) VerifiedCreatorBadge()
                    }
                    Text("@${creator.username} · ${creator.availabilityHours}", style = MaterialTheme.typography.labelSmall)
                    Text("${creator.followersCount} followers · ${creator.completedConversations} paid chats", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onToggleFollow, modifier = Modifier.weight(1f)) {
                    Text(if (isFollowing) "Following" else "Follow")
                }
                OutlinedButton(onClick = onToggleFavorite, modifier = Modifier.weight(1f)) {
                    Text(if (isFavorite) "Favorited" else "Favorite")
                }
                TextButton(onClick = onReport) { Text("Report") }
            }

            AdviceScopeChip(creator.adviceDisclaimerType)
            if (creator.bio.isNotBlank()) Text(creator.bio, style = MaterialTheme.typography.bodyLarge)

            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                creator.categories.forEach { cat ->
                    AssistChip(onClick = { topic = cat }, label = { Text(cat) })
                }
            }

            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f))
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Media & Calling Add-on Rates", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Voice Note: ${formatMoney(creator.voiceNotePriceCents, currency)} · Photo: ${formatMoney(creator.photoMessagePriceCents, currency)} · Video: ${formatMoney(creator.videoMessagePriceCents, currency)}",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        "Voice Call: ${formatMoney(creator.voiceCallPerMinCents, currency)}/min · Video Call: ${formatMoney(creator.videoCallPerMinCents, currency)}/min",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }

            HorizontalDivider()
            Text("Book Paid Conversation", style = MaterialTheme.typography.titleLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(
                    DurationTier.ONE_HOUR,
                    DurationTier.ONE_DAY,
                    DurationTier.THREE_DAYS,
                    DurationTier.SEVEN_DAYS
                ).forEach { tier ->
                    FilterChip(
                        selected = selectedTier == tier,
                        onClick = { selectedTier = tier },
                        label = { Text("${tier.label} · ${formatMoney(creator.effectivePriceForTier(tier), currency)}") }
                    )
                }
            }

            OutlinedTextField(
                value = topic,
                onValueChange = { topic = it },
                label = { Text("Conversation Topic") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = intro,
                onValueChange = { intro = it },
                label = { Text("Introductory Message to Creator") },
                minLines = 2,
                modifier = Modifier.fillMaxWidth()
            )

            TransparencyFeeBreakdownCard(
                grossPriceCents = creator.effectivePriceForTier(selectedTier),
                commissionPercent = platformConfig.commissionPercent,
                currency = currency,
                durationLabel = selectedTier.label,
                isExempt = isExempt
            )

            LuxuryGradientButton(
                text = if (creator.acceptingPaidRequests) "Pay with PayPal & Request" else "Creator Currently Paused",
                enabled = creator.acceptingPaidRequests && topic.isNotBlank(),
                onClick = { onSendRequest(selectedTier, topic, intro) },
                modifier = Modifier.fillMaxWidth().testTag("send_paid_request_button")
            )

            if (reviews.isNotEmpty()) {
                HorizontalDivider()
                Text("Verified Reviews (${reviews.size})", style = MaterialTheme.typography.titleMedium)
                reviews.take(5).forEach { r ->
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(r.reviewerName, fontWeight = FontWeight.SemiBold)
                                Text("★ ${r.rating}/5", color = ChampagneGold)
                            }
                            Text(r.comment, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(20.dp))
        }
    }
}
