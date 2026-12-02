package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.ai.AiPricingRecommendation
import com.example.data.model.PlatformConfig
import com.example.data.model.PrivateUserAccount
import com.example.data.model.PublicCreatorProfile
import com.example.data.model.SafetyReport
import com.example.data.model.UiState
import com.example.data.model.WalletTransaction
import com.example.ui.components.AdviceScopeChip
import com.example.ui.components.CreatorAvatar
import com.example.ui.components.LuxuryGradientButton
import com.example.ui.components.SafetyReportDialog
import com.example.ui.components.VerifiedCreatorBadge
import com.example.ui.theme.HotPink

@Composable
fun ProfileAndAiScreen(
    myPublic: PublicCreatorProfile?,
    myPrivate: PrivateUserAccount?,
    isAdmin: Boolean,
    allCreators: List<PublicCreatorProfile>,
    adminPrivateAccounts: List<PrivateUserAccount>,
    adminReports: List<SafetyReport>,
    adminTransactions: List<WalletTransaction>,
    myReports: List<SafetyReport>,
    platformConfig: PlatformConfig,
    aiCoachState: UiState<String>,
    aiPricingState: UiState<AiPricingRecommendation?>,
    onAskAiCoach: (String) -> Unit,
    onGenerateAiBio: (String, (String) -> Unit) -> Unit,
    onGenerateAiPricing: () -> Unit,
    onUpdateProfile: (Map<String, Any?>, String) -> Unit,
    onUpdatePrivateSettings: (Map<String, Any?>, String) -> Unit,
    onSubmitSupportOrReport: (String, String, String, String) -> Unit,
    onAdminFlags: (String, Boolean, Boolean, Boolean) -> Unit,
    onAdminResolveReport: (String, String, String) -> Unit,
    onAdminSaveConfig: (PlatformConfig) -> Unit,
    onSignOut: () -> Unit
) {
    var tabIndex by remember { mutableIntStateOf(0) }
    val tabs = if (isAdmin) {
        listOf("Profile", "AI Coach", "Safety", "Owner Admin")
    } else {
        listOf("Profile", "AI Coach", "Safety")
    }

    Column(modifier = Modifier.fillMaxSize()) {
        TabRow(selectedTabIndex = tabIndex) {
            tabs.forEachIndexed { i, title ->
                Tab(selected = tabIndex == i, onClick = { tabIndex = i }, text = { Text(title) })
            }
        }

        when (tabIndex) {
            0 -> ProfileEditorTab(myPublic, onGenerateAiBio, onUpdateProfile, onSignOut)
            1 -> AiCoachStudioTab(aiCoachState, aiPricingState, onAskAiCoach, onGenerateAiPricing, onUpdateProfile)
            2 -> SafetyAndSecurityTab(myPrivate, myReports, platformConfig, onUpdatePrivateSettings, onSubmitSupportOrReport, onSignOut)
            3 -> if (isAdmin) {
                AdminDashboardPanel(
                    creators = allCreators,
                    privateAccounts = adminPrivateAccounts,
                    reports = adminReports,
                    transactions = adminTransactions,
                    config = platformConfig,
                    onSetCreatorFlags = onAdminFlags,
                    onResolveReport = onAdminResolveReport,
                    onSaveConfig = onAdminSaveConfig
                )
            }
        }
    }
}

@Composable
private fun ProfileEditorTab(
    myPublic: PublicCreatorProfile?,
    onGenerateAiBio: (String, (String) -> Unit) -> Unit,
    onUpdateProfile: (Map<String, Any?>, String) -> Unit,
    onSignOut: () -> Unit
) {
    if (myPublic == null) return
    var displayName by remember(myPublic.displayName) { mutableStateOf(myPublic.displayName) }
    var specialties by remember(myPublic.specialties) { mutableStateOf(myPublic.specialties) }
    var bio by remember(myPublic.bio) { mutableStateOf(myPublic.bio) }
    var country by remember(myPublic.country) { mutableStateOf(myPublic.country) }
    var city by remember(myPublic.city) { mutableStateOf(myPublic.city) }

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Card(shape = RoundedCornerShape(20.dp)) {
                Row(
                    modifier = Modifier.padding(16.dp).fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    CreatorAvatar(myPublic.displayName, myPublic.photoUrl, size = 64.dp, myPublic.availableNow, true)
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(myPublic.displayName, style = MaterialTheme.typography.titleLarge)
                            if (myPublic.verifiedBadge) VerifiedCreatorBadge()
                        }
                        Text("@${myPublic.username} · Tier: ${myPublic.membershipTier}", style = MaterialTheme.typography.labelSmall)
                        Spacer(modifier = Modifier.height(4.dp))
                        AdviceScopeChip(myPublic.adviceDisclaimerType)
                    }
                }
            }
        }

        item {
            OutlinedTextField(value = displayName, onValueChange = { displayName = it }, label = { Text("Display Name") }, modifier = Modifier.fillMaxWidth())
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = country, onValueChange = { country = it }, label = { Text("Country") }, modifier = Modifier.weight(1f))
                OutlinedTextField(value = city, onValueChange = { city = it }, label = { Text("City") }, modifier = Modifier.weight(1f))
            }
        }
        item {
            OutlinedTextField(value = specialties, onValueChange = { specialties = it }, label = { Text("Specialties & Topics") }, modifier = Modifier.fillMaxWidth())
        }
        item {
            OutlinedTextField(value = bio, onValueChange = { bio = it }, label = { Text("Biography") }, minLines = 3, modifier = Modifier.fillMaxWidth())
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = { onGenerateAiBio("Warm, magnetic, confident luxury mentor") { generated -> bio = generated } },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp), tint = HotPink)
                    Text(" AI Polish Bio")
                }
                LuxuryGradientButton(
                    text = "Save Profile",
                    onClick = {
                        onUpdateProfile(
                            mapOf(
                                "displayName" to displayName.trim().take(60),
                                "country" to country.trim().take(60),
                                "city" to city.trim().take(60),
                                "specialties" to specialties.trim().take(200),
                                "bio" to bio.trim().take(600)
                            ),
                            "Profile saved!"
                        )
                    },
                    modifier = Modifier.weight(1f)
                )
            }
        }
        item {
            OutlinedButton(
                onClick = onSignOut,
                modifier = Modifier.fillMaxWidth().testTag("sign_out_button")
            ) {
                Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null)
                Text(" Sign Out")
            }
        }
    }
}

@Composable
private fun AiCoachStudioTab(
    aiCoachState: UiState<String>,
    aiPricingState: UiState<AiPricingRecommendation?>,
    onAskAiCoach: (String) -> Unit,
    onGenerateAiPricing: () -> Unit,
    onUpdateProfile: (Map<String, Any?>, String) -> Unit
) {
    var coachPrompt by remember { mutableStateOf("") }

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item {
            Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f))) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = HotPink)
                        Text("Ohana AI Business Coach (Gemini)", style = MaterialTheme.typography.titleMedium)
                    }
                    Text(
                        "Ask for growth strategies, availability tips, package ideas, or earnings coaching.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    OutlinedTextField(
                        value = coachPrompt,
                        onValueChange = { coachPrompt = it },
                        label = { Text("Ask your AI Business Coach...") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth().testTag("ai_coach_prompt_input")
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        LuxuryGradientButton(
                            text = "Ask Coach",
                            enabled = coachPrompt.isNotBlank() && aiCoachState !is UiState.Loading,
                            onClick = { onAskAiCoach(coachPrompt) },
                            modifier = Modifier.weight(1f).testTag("ask_ai_coach_button")
                        )
                        OutlinedButton(
                            onClick = { onAskAiCoach("How can I attract more 3-day and 7-day mentorship bookings this week?") },
                            modifier = Modifier.weight(1f)
                        ) { Text("Growth Ideas") }
                    }
                }
            }
        }

        item {
            when (aiCoachState) {
                is UiState.Loading -> CircularProgressIndicator()
                is UiState.Error -> Text(aiCoachState.message, color = MaterialTheme.colorScheme.error)
                is UiState.Success -> {
                    if (aiCoachState.data.isNotBlank()) {
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Text(aiCoachState.data, modifier = Modifier.padding(16.dp), style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }
            }
        }

        item {
            Card(shape = RoundedCornerShape(18.dp)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("AI Competitive Pricing Strategist", style = MaterialTheme.typography.titleMedium)
                    OutlinedButton(
                        onClick = onGenerateAiPricing,
                        modifier = Modifier.fillMaxWidth().testTag("ai_pricing_button")
                    ) {
                        Text("Analyze My Niche & Recommend Rates")
                    }
                    when (aiPricingState) {
                        is UiState.Loading -> CircularProgressIndicator()
                        is UiState.Error -> Text(aiPricingState.message, color = MaterialTheme.colorScheme.error)
                        is UiState.Success -> {
                            aiPricingState.data?.let { rec ->
                                HorizontalDivider()
                                Text(rec.suggestedPackageTitle, fontWeight = FontWeight.Bold, color = HotPink)
                                Text("1hr: $${rec.hourlyUsd} · 24h: $${rec.dailyUsd} · 3d: $${rec.threeDayUsd} · 7d: $${rec.sevenDayUsd}", fontWeight = FontWeight.SemiBold)
                                Text(rec.rationale, style = MaterialTheme.typography.bodyMedium)
                                Button(
                                    onClick = {
                                        onUpdateProfile(
                                            mapOf(
                                                "pricePerHourCents" to rec.hourlyUsd * 100L,
                                                "pricePerDayCents" to rec.dailyUsd * 100L,
                                                "priceThreeDaysCents" to rec.threeDayUsd * 100L,
                                                "priceSevenDaysCents" to rec.sevenDayUsd * 100L
                                            ),
                                            "Applied AI pricing recommendations!"
                                        )
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                ) { Text("Apply Suggested Rates") }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SafetyAndSecurityTab(
    myPrivate: PrivateUserAccount?,
    myReports: List<SafetyReport>,
    platformConfig: PlatformConfig,
    onUpdatePrivateSettings: (Map<String, Any?>, String) -> Unit,
    onSubmitSupportOrReport: (String, String, String, String) -> Unit,
    onSignOut: () -> Unit
) {
    if (myPrivate == null) return
    var showSupportDialog by remember { mutableStateOf(false) }

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Card(shape = RoundedCornerShape(18.dp)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.Security, contentDescription = null, tint = HotPink)
                        Text("Account Security & Privacy", style = MaterialTheme.typography.titleMedium)
                    }
                    Text("Age 18+ Status: Verified (${myPrivate.birthYear}) · Identity Badge: ${myPrivate.identityVerificationStatus}", style = MaterialTheme.typography.bodyMedium)
                    if (myPrivate.identityVerificationStatus == "UNVERIFIED") {
                        OutlinedButton(onClick = {
                            onUpdatePrivateSettings(
                                mapOf("identityVerificationStatus" to "PENDING"),
                                "Identity verification request submitted for owner review."
                            )
                        }) { Text("Request Identity Verification") }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Require 2-Step Verification")
                        Switch(checked = myPrivate.twoFactorPreferred, onCheckedChange = {
                            onUpdatePrivateSettings(mapOf("twoFactorPreferred" to it), "Security preference saved.")
                        })
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Hide Live Online Status")
                        Switch(checked = myPrivate.hideOnlineStatus, onCheckedChange = {
                            onUpdatePrivateSettings(mapOf("hideOnlineStatus" to it), "Privacy setting saved.")
                        })
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Allow Messages from Followers")
                        Switch(checked = myPrivate.allowDirectMessagesFromFollowers, onCheckedChange = {
                            onUpdatePrivateSettings(mapOf("allowDirectMessagesFromFollowers" to it), "Privacy setting saved.")
                        })
                    }
                }
            }
        }

        item {
            Card(shape = RoundedCornerShape(18.dp)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Trust, Policy & Support", style = MaterialTheme.typography.titleMedium)
                    Text(platformConfig.safetyPolicySummary, style = MaterialTheme.typography.bodyMedium)
                    OutlinedButton(onClick = { showSupportDialog = true }, modifier = Modifier.fillMaxWidth()) {
                        Text("Contact Support or Report Abuse")
                    }
                    OutlinedButton(onClick = onSignOut, modifier = Modifier.fillMaxWidth()) {
                        Text("Sign Out")
                    }
                }
            }
        }

        if (myReports.isNotEmpty()) {
            item { Text("Your Safety & Support Tickets (${myReports.size})", style = MaterialTheme.typography.titleMedium) }
            items(myReports, key = { it.id }) { rep ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(rep.reportType, fontWeight = FontWeight.SemiBold)
                            Text(rep.status, color = HotPink)
                        }
                        Text(rep.reason, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }
    }

    if (showSupportDialog) {
        SafetyReportDialog(
            title = "User Support & Safety Report",
            defaultType = "SUPPORT_TICKET",
            onDismiss = { showSupportDialog = false },
            onSubmit = { type, reason ->
                onSubmitSupportOrReport("", "", type, reason)
                showSupportDialog = false
            }
        )
    }
}
