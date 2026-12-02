package com.example.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.PlatformConfig
import com.example.data.model.PrivateUserAccount
import com.example.data.model.PublicCreatorProfile
import com.example.data.model.SUPPORTED_CURRENCIES
import com.example.data.model.WalletTransaction
import com.example.data.model.formatMoney
import com.example.ui.components.LuxuryGradientButton
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.DeepMagenta
import com.example.ui.theme.HotPink
import com.example.ui.theme.ObsidianBlack

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WalletScreen(
    myPublic: PublicCreatorProfile?,
    myPrivate: PrivateUserAccount?,
    platformConfig: PlatformConfig,
    transactions: List<WalletTransaction>,
    paypalConfigured: Boolean,
    onSavePayPalEmail: (String) -> Unit,
    onLaunchPayPalOnboarding: () -> Unit,
    onRequestPayout: (amountCents: Long, recipientPaypalEmail: String, method: String) -> Unit,
    onUpdateCurrency: (String) -> Unit,
    onUpdateCreatorPricing: (Map<String, Any?>, String) -> Unit,
    onUpdateExemptUsers: (List<String>) -> Unit
) {
    var tabIndex by remember { mutableIntStateOf(0) }
    var showPayoutDialog by remember { mutableStateOf(false) }

    val currency = myPrivate?.preferredCurrency ?: "USD"

    Column(modifier = Modifier.fillMaxSize()) {
        TabRow(selectedTabIndex = tabIndex) {
            Tab(selected = tabIndex == 0, onClick = { tabIndex = 0 }, text = { Text("Digital Wallet") })
            Tab(selected = tabIndex == 1, onClick = { tabIndex = 1 }, text = { Text("Pricing & Time") })
        }

        if (tabIndex == 0) {
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(24.dp))
                            .background(Brush.linearGradient(listOf(ObsidianBlack, DeepMagenta, HotPink)))
                            .padding(20.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("AVAILABLE BALANCE", style = MaterialTheme.typography.labelSmall, color = ChampagneGold)
                            Text(
                                text = formatMoney(myPrivate?.availableBalanceCents ?: 0L, currency),
                                style = MaterialTheme.typography.displayLarge,
                                color = Color.White
                            )
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Column {
                                    Text("Pending", style = MaterialTheme.typography.labelSmall, color = Color(0xFFFFCBE3))
                                    Text(formatMoney(myPrivate?.pendingBalanceCents ?: 0L, currency), color = Color.White, fontWeight = FontWeight.SemiBold)
                                }
                                Column {
                                    Text("Lifetime Earned", style = MaterialTheme.typography.labelSmall, color = Color(0xFFFFCBE3))
                                    Text(formatMoney(myPrivate?.lifetimeEarningsCents ?: 0L, currency), color = Color.White, fontWeight = FontWeight.SemiBold)
                                }
                                Column {
                                    Text("Paid Chats", style = MaterialTheme.typography.labelSmall, color = Color(0xFFFFCBE3))
                                    Text("${myPublic?.completedConversations ?: 0}", color = Color.White, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                }

                item {
                    var paypalEmailInput by remember(myPrivate?.paypalEmail) {
                        mutableStateOf(myPrivate?.paypalEmail.orEmpty())
                    }
                    Card(shape = RoundedCornerShape(18.dp)) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("PayPal Payouts & Merchant Link", style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = if (paypalConfigured) {
                                    if (myPrivate?.paypalConnected == true) {
                                        "PayPal Merchant active (${myPrivate.paypalMerchantId}). Min payout: ${formatMoney(platformConfig.minWithdrawalCents, currency)}."
                                    } else {
                                        "Save your PayPal email and complete PayPal Commerce onboarding to receive payouts."
                                    }
                                } else {
                                    "PayPal Checkout & Payouts ready. Add PAYPAL_BACKEND_URL and PAYPAL_CLIENT_ID in AI Studio Secrets with your PayPal REST server to process live payouts and buyer checkouts."
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                OutlinedTextField(
                                    value = paypalEmailInput,
                                    onValueChange = { paypalEmailInput = it },
                                    label = { Text("PayPal Payout Email") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                                    modifier = Modifier.weight(1f).testTag("paypal_email_input")
                                )
                                Button(
                                    onClick = { onSavePayPalEmail(paypalEmailInput) },
                                    modifier = Modifier.testTag("save_paypal_email_button")
                                ) {
                                    Text("Save")
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                                OutlinedButton(
                                    onClick = onLaunchPayPalOnboarding,
                                    modifier = Modifier.weight(1f).testTag("paypal_connect_button")
                                ) { Text("Link PayPal") }
                                LuxuryGradientButton(
                                    text = "Withdraw",
                                    onClick = { showPayoutDialog = true },
                                    modifier = Modifier.weight(1f).testTag("withdraw_button")
                                )
                            }
                        }
                    }
                }

                item {
                    Card(shape = RoundedCornerShape(18.dp)) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Platform Transparency & Currency", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Current platform commission: ${platformConfig.commissionPercent}%. You keep ${100 - platformConfig.commissionPercent}% of every paid conversation.",
                                style = MaterialTheme.typography.bodyMedium
                            )
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                SUPPORTED_CURRENCIES.forEach { cur ->
                                    FilterChip(
                                        selected = currency == cur,
                                        onClick = { onUpdateCurrency(cur) },
                                        label = { Text(cur) }
                                    )
                                }
                            }
                        }
                    }
                }

                item {
                    Text("Verified Transaction History (${transactions.size})", style = MaterialTheme.typography.titleLarge)
                }

                if (transactions.isEmpty()) {
                    item {
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f))) {
                            Text(
                                "No verified transactions yet. Completed PayPal-verified conversations and payouts appear here.",
                                modifier = Modifier.padding(16.dp),
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                } else {
                    items(transactions, key = { it.id }) { tx ->
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.padding(14.dp).fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(tx.txType.replace('_', ' '), fontWeight = FontWeight.SemiBold)
                                    Text("${tx.counterpartyName} · ${tx.status}", style = MaterialTheme.typography.labelSmall)
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(formatMoney(tx.netAmountCents, tx.currency), fontWeight = FontWeight.Bold, color = HotPink)
                                    Text("Fee: ${formatMoney(tx.platformFeeCents, tx.currency)}", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                }
            }
        } else {
            PricingAndAvailabilityPanel(
                myPublic = myPublic,
                myPrivate = myPrivate,
                onSave = onUpdateCreatorPricing,
                onUpdateExemptUsers = onUpdateExemptUsers
            )
        }
    }

    if (showPayoutDialog) {
        var amountDollars by remember { mutableStateOf("25") }
        var recipientEmail by remember(myPrivate?.paypalEmail) {
            mutableStateOf(myPrivate?.paypalEmail?.ifBlank { myPrivate.email }.orEmpty())
        }
        var method by remember { mutableStateOf("PayPal Wallet") }
        AlertDialog(
            onDismissRequest = { showPayoutDialog = false },
            title = { Text("Withdraw via PayPal") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Available: ${formatMoney(myPrivate?.availableBalanceCents ?: 0L, currency)}")
                    OutlinedTextField(
                        value = recipientEmail,
                        onValueChange = { recipientEmail = it },
                        label = { Text("PayPal Recipient Email") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = amountDollars,
                        onValueChange = { amountDollars = it.filter(Char::isDigit) },
                        label = { Text("Amount ($currency)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth()
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("PayPal Wallet", "PayPal Instant Bank").forEach { option ->
                            FilterChip(
                                selected = method == option,
                                onClick = { method = option },
                                label = { Text(option) }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val cents = (amountDollars.toLongOrNull() ?: 0L) * 100L
                        onRequestPayout(cents, recipientEmail, method)
                        showPayoutDialog = false
                    }
                ) { Text("Send PayPal Payout") }
            },
            dismissButton = {
                OutlinedButton(onClick = { showPayoutDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun PricingAndAvailabilityPanel(
    myPublic: PublicCreatorProfile?,
    myPrivate: PrivateUserAccount?,
    onSave: (Map<String, Any?>, String) -> Unit,
    onUpdateExemptUsers: (List<String>) -> Unit
) {
    if (myPublic == null) return
    var availableNow by remember(myPublic.availableNow) { mutableStateOf(myPublic.availableNow) }
    var acceptingRequests by remember(myPublic.acceptingPaidRequests) { mutableStateOf(myPublic.acceptingPaidRequests) }
    var availabilityHours by remember(myPublic.availabilityHours) { mutableStateOf(myPublic.availabilityHours) }
    var dailyLimit by remember(myPublic.dailyRequestLimit) { mutableStateOf(myPublic.dailyRequestLimit.toString()) }
    var hourUsd by remember(myPublic.pricePerHourCents) { mutableStateOf((myPublic.pricePerHourCents / 100).toString()) }
    var dayUsd by remember(myPublic.pricePerDayCents) { mutableStateOf((myPublic.pricePerDayCents / 100).toString()) }
    var threeDaysUsd by remember(myPublic.priceThreeDaysCents) { mutableStateOf((myPublic.priceThreeDaysCents / 100).toString()) }
    var sevenDaysUsd by remember(myPublic.priceSevenDaysCents) { mutableStateOf((myPublic.priceSevenDaysCents / 100).toString()) }
    var voiceNoteUsd by remember(myPublic.voiceNotePriceCents) { mutableStateOf((myPublic.voiceNotePriceCents / 100).toString()) }
    var photoUsd by remember(myPublic.photoMessagePriceCents) { mutableStateOf((myPublic.photoMessagePriceCents / 100).toString()) }
    var videoUsd by remember(myPublic.videoMessagePriceCents) { mutableStateOf((myPublic.videoMessagePriceCents / 100).toString()) }
    var voiceCallMinUsd by remember(myPublic.voiceCallPerMinCents) { mutableStateOf((myPublic.voiceCallPerMinCents / 100).toString()) }
    var videoCallMinUsd by remember(myPublic.videoCallPerMinCents) { mutableStateOf((myPublic.videoCallPerMinCents / 100).toString()) }
    var promoPercent by remember(myPublic.promoDiscountPercent) { mutableStateOf(myPublic.promoDiscountPercent.toString()) }
    var exemptInput by remember { mutableStateOf("") }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(shape = RoundedCornerShape(18.dp)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Availability & Boundaries", style = MaterialTheme.typography.titleMedium)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Show Available Now Badge")
                        Switch(checked = availableNow, onCheckedChange = { availableNow = it })
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Accept Paid Chat Requests")
                        Switch(checked = acceptingRequests, onCheckedChange = { acceptingRequests = it })
                    }
                    OutlinedTextField(value = availabilityHours, onValueChange = { availabilityHours = it }, label = { Text("Availability Hours") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = dailyLimit, onValueChange = { dailyLimit = it.filter(Char::isDigit) }, label = { Text("Daily Conversation Limit (1-100)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth())
                }
            }
        }

        item {
            Card(shape = RoundedCornerShape(18.dp)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Conversation Package Rates (USD)", style = MaterialTheme.typography.titleMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = hourUsd, onValueChange = { hourUsd = it.filter(Char::isDigit) }, label = { Text("1 Hour $") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                        OutlinedTextField(value = dayUsd, onValueChange = { dayUsd = it.filter(Char::isDigit) }, label = { Text("24 Hours $") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = threeDaysUsd, onValueChange = { threeDaysUsd = it.filter(Char::isDigit) }, label = { Text("3 Days $") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                        OutlinedTextField(value = sevenDaysUsd, onValueChange = { sevenDaysUsd = it.filter(Char::isDigit) }, label = { Text("7 Days $") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = voiceNoteUsd, onValueChange = { voiceNoteUsd = it.filter(Char::isDigit) }, label = { Text("Voice Note $") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                        OutlinedTextField(value = photoUsd, onValueChange = { photoUsd = it.filter(Char::isDigit) }, label = { Text("Photo $") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                        OutlinedTextField(value = videoUsd, onValueChange = { videoUsd = it.filter(Char::isDigit) }, label = { Text("Video $") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = voiceCallMinUsd, onValueChange = { voiceCallMinUsd = it.filter(Char::isDigit) }, label = { Text("Audio Call/m $") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                        OutlinedTextField(value = videoCallMinUsd, onValueChange = { videoCallMinUsd = it.filter(Char::isDigit) }, label = { Text("Video Call/m $") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                        OutlinedTextField(value = promoPercent, onValueChange = { promoPercent = it.filter(Char::isDigit) }, label = { Text("Promo %") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                    }
                    LuxuryGradientButton(
                        text = "Save Pricing & Availability",
                        onClick = {
                            onSave(
                                mapOf(
                                    "availableNow" to availableNow,
                                    "acceptingPaidRequests" to acceptingRequests,
                                    "availabilityHours" to availabilityHours.take(120),
                                    "dailyRequestLimit" to (dailyLimit.toLongOrNull() ?: 12L).coerceIn(1L, 100L),
                                    "pricePerHourCents" to ((hourUsd.toLongOrNull() ?: 25L) * 100L).coerceIn(0L, 500000L),
                                    "pricePerDayCents" to ((dayUsd.toLongOrNull() ?: 65L) * 100L).coerceIn(0L, 2000000L),
                                    "priceThreeDaysCents" to ((threeDaysUsd.toLongOrNull() ?: 150L) * 100L).coerceIn(0L, 5000000L),
                                    "priceSevenDaysCents" to ((sevenDaysUsd.toLongOrNull() ?: 290L) * 100L).coerceIn(0L, 10000000L),
                                    "voiceNotePriceCents" to ((voiceNoteUsd.toLongOrNull() ?: 5L) * 100L).coerceIn(0L, 100000L),
                                    "photoMessagePriceCents" to ((photoUsd.toLongOrNull() ?: 5L) * 100L).coerceIn(0L, 100000L),
                                    "videoMessagePriceCents" to ((videoUsd.toLongOrNull() ?: 10L) * 100L).coerceIn(0L, 200000L),
                                    "voiceCallPerMinCents" to ((voiceCallMinUsd.toLongOrNull() ?: 3L) * 100L).coerceIn(0L, 50000L),
                                    "videoCallPerMinCents" to ((videoCallMinUsd.toLongOrNull() ?: 5L) * 100L).coerceIn(0L, 100000L),
                                    "promoDiscountPercent" to (promoPercent.toLongOrNull() ?: 0L).coerceIn(0L, 80L)
                                ),
                                "Pricing and availability updated!"
                            )
                        },
                        modifier = Modifier.fillMaxWidth().testTag("save_pricing_button")
                    )
                }
            }
        }

        item {
            Card(shape = RoundedCornerShape(18.dp)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Friends & Family Fee-Exempt List", style = MaterialTheme.typography.titleMedium)
                    Text("Exempt selected user IDs from paid chat charges.", style = MaterialTheme.typography.bodyMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(value = exemptInput, onValueChange = { exemptInput = it }, label = { Text("Friend User ID") }, modifier = Modifier.weight(1f))
                        Button(
                            onClick = {
                                val list = (myPrivate?.exemptUserIds.orEmpty() + exemptInput.trim()).distinct().take(50)
                                onUpdateExemptUsers(list)
                                exemptInput = ""
                            },
                            enabled = exemptInput.isNotBlank()
                        ) { Text("Add") }
                    }
                    val exempts = myPrivate?.exemptUserIds.orEmpty()
                    if (exempts.isNotEmpty()) {
                        HorizontalDivider()
                        exempts.forEach { uid ->
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text(uid, style = MaterialTheme.typography.bodyMedium)
                                OutlinedButton(onClick = { onUpdateExemptUsers(exempts - uid) }) { Text("Remove") }
                            }
                        }
                    }
                }
            }
        }
    }
}
