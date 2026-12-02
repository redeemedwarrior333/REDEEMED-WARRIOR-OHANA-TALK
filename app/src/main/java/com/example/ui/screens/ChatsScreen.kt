package com.example.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.MarkChatUnread
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.PaidConversation
import com.example.data.model.UiState
import com.example.data.model.formatMoney
import com.example.ui.components.CreatorAvatar
import com.example.ui.components.SafetyReportDialog
import com.example.ui.theme.EmeraldVerified
import com.example.ui.theme.HotPink
import java.util.concurrent.TimeUnit

@Composable
fun ChatsScreen(
    conversationsState: UiState<List<PaidConversation>>,
    currentUserId: String,
    onOpenConversation: (PaidConversation) -> Unit,
    onRespondToRequest: (conversation: PaidConversation, accept: Boolean, block: Boolean) -> Unit,
    onReportUser: (targetUid: String, type: String, reason: String) -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var reportTarget by remember { mutableStateOf<String?>(null) }
    val tabs = listOf("Active", "Requests", "Archive")

    Column(modifier = Modifier.fillMaxSize()) {
        TabRow(selectedTabIndex = selectedTab) {
            tabs.forEachIndexed { index, title ->
                Tab(
                    selected = selectedTab == index,
                    onClick = { selectedTab = index },
                    text = { Text(title) }
                )
            }
        }

        when (conversationsState) {
            is UiState.Loading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }
            is UiState.Error -> {
                Text(conversationsState.message, modifier = Modifier.padding(16.dp), color = MaterialTheme.colorScheme.error)
            }
            is UiState.Success -> {
                val all = conversationsState.data
                val filtered = when (selectedTab) {
                    0 -> all.filter { it.status == "ACTIVE" }
                    1 -> all.filter { it.status == "PENDING_CREATOR" }
                    else -> all.filter { it.status in listOf("DECLINED", "EXPIRED", "COMPLETED", "BLOCKED") }
                }

                if (filtered.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Filled.MarkChatUnread, contentDescription = null, modifier = Modifier.size(42.dp), tint = HotPink)
                            Text(
                                text = when (selectedTab) {
                                    0 -> "No active paid conversations yet. Discover creators or accept an incoming request."
                                    1 -> "No pending conversation requests."
                                    else -> "No declined or completed conversations."
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(filtered, key = { it.id }) { conv ->
                            val amCreator = conv.creatorId == currentUserId
                            val otherName = if (amCreator) conv.requesterName else conv.creatorName
                            val otherPhoto = if (amCreator) conv.requesterPhotoUrl else conv.creatorPhotoUrl
                            val otherId = if (amCreator) conv.requesterId else conv.creatorId

                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        if (conv.status == "ACTIVE" || conv.status == "COMPLETED" || conv.status == "EXPIRED") {
                                            onOpenConversation(conv)
                                        }
                                    }
                                    .testTag("conversation_card_${conv.id}"),
                                shape = RoundedCornerShape(18.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                            ) {
                                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                        CreatorAvatar(otherName, otherPhoto, size = 48.dp)
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(otherName, style = MaterialTheme.typography.titleMedium)
                                            Text(conv.topic, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
                                            if (conv.lastMessagePreview.isNotBlank()) {
                                                Text(
                                                    conv.lastMessagePreview,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                        Column(horizontalAlignment = Alignment.End) {
                                            val displayMoney = if (conv.grossPriceCents == 0L) "FREE" else formatMoney(
                                                if (amCreator) conv.creatorNetCents else conv.grossPriceCents,
                                                conv.currency
                                            )
                                            Text(displayMoney, fontWeight = FontWeight.Bold, color = HotPink)
                                            Surface(
                                                shape = RoundedCornerShape(8.dp),
                                                color = MaterialTheme.colorScheme.primaryContainer
                                            ) {
                                                Text(
                                                    text = formatRemaining(conv),
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                                    style = MaterialTheme.typography.labelSmall
                                                )
                                            }
                                        }
                                    }

                                    if (conv.status == "PENDING_CREATOR" && amCreator) {
                                        if (conv.introMessage.isNotBlank()) {
                                            Text("\"${conv.introMessage}\"", style = MaterialTheme.typography.bodyMedium)
                                        }
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                            Button(
                                                onClick = { onRespondToRequest(conv, true, false) },
                                                colors = ButtonDefaults.buttonColors(containerColor = EmeraldVerified),
                                                modifier = Modifier.weight(1f).testTag("accept_request_${conv.id}")
                                            ) {
                                                Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(modifier = Modifier.size(4.dp))
                                                Text("Accept")
                                            }
                                            OutlinedButton(
                                                onClick = { onRespondToRequest(conv, false, false) },
                                                modifier = Modifier.weight(1f).testTag("decline_request_${conv.id}")
                                            ) {
                                                Icon(Icons.Filled.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(modifier = Modifier.size(4.dp))
                                                Text("Decline")
                                            }
                                            IconButton(onClick = { onRespondToRequest(conv, false, true) }) {
                                                Icon(Icons.Filled.Block, contentDescription = "Block sender", tint = MaterialTheme.colorScheme.error)
                                            }
                                            IconButton(onClick = { reportTarget = otherId }) {
                                                Icon(Icons.Filled.Flag, contentDescription = "Report user", tint = MaterialTheme.colorScheme.error)
                                            }
                                        }
                                    } else if (conv.status == "PENDING_CREATOR" && !amCreator) {
                                        Text(
                                            "Waiting for ${conv.creatorName} to accept. Automatic refund if declined.",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    reportTarget?.let { uid ->
        SafetyReportDialog(
            onDismiss = { reportTarget = null },
            onSubmit = { type, reason ->
                onReportUser(uid, type, reason)
                reportTarget = null
            }
        )
    }
}

private fun formatRemaining(conv: PaidConversation): String {
    if (conv.status != "ACTIVE") return conv.status.replace('_', ' ')
    val diff = conv.expiresAtMillis - System.currentTimeMillis()
    if (diff <= 0L) return "Expired"
    val days = TimeUnit.MILLISECONDS.toDays(diff)
    val hours = TimeUnit.MILLISECONDS.toHours(diff) % 24
    val mins = TimeUnit.MILLISECONDS.toMinutes(diff) % 60
    return when {
        days > 0 -> "${days}d ${hours}h left"
        hours > 0 -> "${hours}h ${mins}m left"
        else -> "${mins}m left"
    }
}
