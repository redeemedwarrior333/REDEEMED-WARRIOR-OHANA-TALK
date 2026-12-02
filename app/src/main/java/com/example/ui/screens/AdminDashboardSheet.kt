package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.PlatformConfig
import com.example.data.model.PrivateUserAccount
import com.example.data.model.PublicCreatorProfile
import com.example.data.model.SafetyReport
import com.example.data.model.WalletTransaction
import com.example.data.model.formatMoney
import com.example.ui.components.LuxuryGradientButton

@Composable
fun AdminDashboardPanel(
    creators: List<PublicCreatorProfile>,
    privateAccounts: List<PrivateUserAccount>,
    reports: List<SafetyReport>,
    transactions: List<WalletTransaction>,
    config: PlatformConfig,
    onSetCreatorFlags: (uid: String, verified: Boolean, featured: Boolean, suspended: Boolean) -> Unit,
    onResolveReport: (reportId: String, status: String, notes: String) -> Unit,
    onSaveConfig: (PlatformConfig) -> Unit
) {
    var commissionText by remember(config.commissionPercent) { mutableStateOf(config.commissionPercent.toString()) }
    var proPriceText by remember(config.proMonthlyPriceCents) { mutableStateOf((config.proMonthlyPriceCents / 100).toString()) }
    var elitePriceText by remember(config.eliteMonthlyPriceCents) { mutableStateOf((config.eliteMonthlyPriceCents / 100).toString()) }
    var boostPriceText by remember(config.featuredBoostPriceCents) { mutableStateOf((config.featuredBoostPriceCents / 100).toString()) }
    var campaignTitle by remember(config.activeCampaignTitle) { mutableStateOf(config.activeCampaignTitle) }
    var campaignDiscount by remember(config.activeCampaignDiscountPercent) { mutableStateOf(config.activeCampaignDiscountPercent.toString()) }
    var minWithdrawText by remember(config.minWithdrawalCents) { mutableStateOf((config.minWithdrawalCents / 100).toString()) }
    var policySummary by remember(config.safetyPolicySummary) { mutableStateOf(config.safetyPolicySummary) }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                shape = RoundedCornerShape(18.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Owner Administrator Command Center", style = MaterialTheme.typography.titleLarge)
                    Text(
                        "Members: ${creators.size} · Verified: ${creators.count { it.verifiedBadge }} · Open Reports: ${reports.count { it.status == "OPEN" }} · Ledger Tx: ${transactions.size}",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        "Pending ID Reviews: ${privateAccounts.count { it.identityVerificationStatus == "PENDING" }}",
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }

        item {
            Card(shape = RoundedCornerShape(18.dp)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Revenue Model, Commissions & Campaigns", style = MaterialTheme.typography.titleMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = commissionText, onValueChange = { commissionText = it.filter(Char::isDigit) }, label = { Text("Fee %") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                        OutlinedTextField(value = minWithdrawText, onValueChange = { minWithdrawText = it.filter(Char::isDigit) }, label = { Text("Min Payout $") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = proPriceText, onValueChange = { proPriceText = it.filter(Char::isDigit) }, label = { Text("Pro $/mo") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                        OutlinedTextField(value = elitePriceText, onValueChange = { elitePriceText = it.filter(Char::isDigit) }, label = { Text("Elite $/mo") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                        OutlinedTextField(value = boostPriceText, onValueChange = { boostPriceText = it.filter(Char::isDigit) }, label = { Text("Boost $") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                    }
                    OutlinedTextField(value = campaignTitle, onValueChange = { campaignTitle = it }, label = { Text("Promotional Campaign Title") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = campaignDiscount, onValueChange = { campaignDiscount = it.filter(Char::isDigit) }, label = { Text("Campaign Discount %") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = policySummary, onValueChange = { policySummary = it }, label = { Text("Platform Safety Policy") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                    LuxuryGradientButton(
                        text = "Save Owner Platform Config",
                        onClick = {
                            onSaveConfig(
                                PlatformConfig(
                                    commissionPercent = (commissionText.toLongOrNull() ?: 15L).coerceIn(0L, 50L),
                                    proMonthlyPriceCents = (proPriceText.toLongOrNull() ?: 19L) * 100L,
                                    eliteMonthlyPriceCents = (elitePriceText.toLongOrNull() ?: 49L) * 100L,
                                    featuredBoostPriceCents = (boostPriceText.toLongOrNull() ?: 14L) * 100L,
                                    activeCampaignTitle = campaignTitle,
                                    activeCampaignDiscountPercent = (campaignDiscount.toLongOrNull() ?: 0L).coerceIn(0L, 50L),
                                    safetyPolicySummary = policySummary,
                                    minWithdrawalCents = ((minWithdrawText.toLongOrNull() ?: 20L) * 100L).coerceAtLeast(100L)
                                )
                            )
                        },
                        modifier = Modifier.fillMaxWidth().testTag("admin_save_config_button")
                    )
                }
            }
        }

        item {
            Text("Reports, Disputes & Support (${reports.size})", style = MaterialTheme.typography.titleLarge)
        }
        items(reports, key = { it.id }) { report ->
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(report.reportType.replace('_', ' '), fontWeight = FontWeight.Bold)
                        Text(report.status, color = MaterialTheme.colorScheme.primary)
                    }
                    Text(report.reason, style = MaterialTheme.typography.bodyMedium)
                    if (report.status == "OPEN" || report.status == "UNDER_REVIEW") {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = { onResolveReport(report.id, "RESOLVED", "Reviewed and actioned by owner.") }) {
                                Text("Resolve")
                            }
                            OutlinedButton(onClick = { onResolveReport(report.id, "DISMISSED", "Dismissed after review.") }) {
                                Text("Dismiss")
                            }
                        }
                    }
                }
            }
        }

        item {
            Text("Manage Members (${creators.size})", style = MaterialTheme.typography.titleLarge)
        }
        items(creators, key = { "admin_${it.userId}" }) { member ->
            val priv = privateAccounts.firstOrNull { it.userId == member.userId }
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("${member.displayName} (@${member.username})", fontWeight = FontWeight.Bold)
                    Text(
                        "ID Status: ${priv?.identityVerificationStatus ?: "Unknown"} · Gross Wallet: ${formatMoney(priv?.availableBalanceCents ?: 0L)}",
                        style = MaterialTheme.typography.labelSmall
                    )
                    HorizontalDivider()
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Verified Badge")
                        Switch(checked = member.verifiedBadge, onCheckedChange = { onSetCreatorFlags(member.userId, it, member.featuredCreator, member.suspendedAccount) })
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Featured on Marketplace")
                        Switch(checked = member.featuredCreator, onCheckedChange = { onSetCreatorFlags(member.userId, member.verifiedBadge, it, member.suspendedAccount) })
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Suspend Account")
                        Switch(checked = member.suspendedAccount, onCheckedChange = { onSetCreatorFlags(member.userId, member.verifiedBadge, member.featuredCreator, it) })
                    }
                }
            }
        }
    }
}
