package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.CONVERSATION_CATEGORIES
import com.example.data.model.CommunityComment
import com.example.data.model.CommunityPost
import com.example.data.model.UiState
import com.example.ui.components.CreatorAvatar
import com.example.ui.components.SafetyReportDialog
import com.example.ui.components.VerifiedCreatorBadge
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.DeepMagenta
import com.example.ui.theme.HotPink
import com.example.ui.theme.ObsidianBlack

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CommunityScreen(
    postsState: UiState<List<CommunityPost>>,
    comments: List<CommunityComment>,
    currentUserId: String,
    onSelectPostForComments: (String?) -> Unit,
    onCreatePost: (postType: String, group: String, title: String, body: String) -> Unit,
    onToggleLike: (CommunityPost) -> Unit,
    onAddComment: (postId: String, body: String) -> Unit,
    onAiPublishPromo: (String) -> Unit,
    onReportPost: (authorUid: String, postId: String, type: String, reason: String) -> Unit
) {
    val postTypes = listOf("ALL", "DISCUSSION", "ANNOUNCEMENT", "ACHIEVEMENT", "CHALLENGE", "INTEREST_GROUP")
    var selectedType by remember { mutableStateOf("ALL") }
    var showCreateDialog by remember { mutableStateOf(false) }
    var activePostForComments by remember { mutableStateOf<CommunityPost?>(null) }
    var reportPostTarget by remember { mutableStateOf<CommunityPost?>(null) }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showCreateDialog = true },
                containerColor = HotPink,
                contentColor = Color.White,
                modifier = Modifier.testTag("new_community_post_fab")
            ) {
                Icon(Icons.Filled.Add, contentDescription = "New community post")
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(innerPadding),
            contentPadding = PaddingValues(bottom = 84.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                        .height(132.dp)
                        .clip(RoundedCornerShape(22.dp))
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_community_banner),
                        contentDescription = "Ohana Community Salon",
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.horizontalGradient(
                                    listOf(ObsidianBlack.copy(alpha = 0.8f), DeepMagenta.copy(alpha = 0.45f))
                                )
                            )
                    )
                    Column(
                        modifier = Modifier.fillMaxSize().padding(18.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("FREE SOCIAL SALON", style = MaterialTheme.typography.labelSmall, color = ChampagneGold)
                        Column {
                            Text("Ohana Community", style = MaterialTheme.typography.headlineMedium, color = Color.White)
                            Text("Discussions, creator wins, challenges & interest groups.", style = MaterialTheme.typography.bodyMedium, color = Color(0xFFFFD8EC))
                        }
                    }
                }
            }

            item {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(postTypes) { type ->
                        FilterChip(
                            selected = selectedType == type,
                            onClick = { selectedType = type },
                            label = {
                                Text(
                                    when (type) {
                                        "ALL" -> "All"
                                        "INTEREST_GROUP" -> "Groups"
                                        else -> type.lowercase().replaceFirstChar { it.uppercaseChar() }
                                    }
                                )
                            }
                        )
                    }
                }
            }

            when (postsState) {
                is UiState.Loading -> {
                    item {
                        Box(modifier = Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator()
                        }
                    }
                }
                is UiState.Error -> {
                    item {
                        Text(postsState.message, modifier = Modifier.padding(16.dp), color = MaterialTheme.colorScheme.error)
                    }
                }
                is UiState.Success -> {
                    val visible = postsState.data.filter {
                        selectedType == "ALL" || it.postType == selectedType
                    }
                    if (visible.isEmpty()) {
                        item {
                            Card(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f))
                            ) {
                                Text(
                                    text = "Start the conversation! Tap + to share a discussion, achievement, challenge, or creator announcement.",
                                    modifier = Modifier.padding(20.dp),
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                        }
                    } else {
                        items(visible, key = { it.id }) { post ->
                            val isLiked = currentUserId in post.likedByUids
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp)
                                    .clickable {
                                        onSelectPostForComments(post.id)
                                        activePostForComments = post
                                    },
                                shape = RoundedCornerShape(18.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                            ) {
                                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        CreatorAvatar(post.authorName, post.authorPhotoUrl, size = 40.dp)
                                        Column(modifier = Modifier.weight(1f)) {
                                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                Text(post.authorName, fontWeight = FontWeight.SemiBold)
                                                if (post.authorVerified) VerifiedCreatorBadge()
                                            }
                                            Text("${post.postType} · ${post.interestGroup}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                        }
                                        IconButton(onClick = { reportPostTarget = post }) {
                                            Icon(Icons.Filled.Flag, contentDescription = "Report post", modifier = Modifier.size(18.dp))
                                        }
                                    }
                                    Text(post.title, style = MaterialTheme.typography.titleMedium)
                                    Text(post.body, style = MaterialTheme.typography.bodyMedium)
                                    Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                                        TextButton(onClick = { onToggleLike(post) }) {
                                            Icon(
                                                imageVector = if (isLiked) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                                                contentDescription = "Like post",
                                                tint = if (isLiked) HotPink else MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Text(" ${post.likesCount}")
                                        }
                                        TextButton(onClick = {
                                            onSelectPostForComments(post.id)
                                            activePostForComments = post
                                        }) {
                                            Icon(Icons.Filled.ChatBubbleOutline, contentDescription = "Comments", modifier = Modifier.size(18.dp))
                                            Text(" ${post.commentsCount}")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        var postType by remember { mutableStateOf("DISCUSSION") }
        var group by remember { mutableStateOf(CONVERSATION_CATEGORIES.first()) }
        var title by remember { mutableStateOf("") }
        var body by remember { mutableStateOf("") }
        var aiPromoNote by remember { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            title = { Text("Share in Ohana Community") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(listOf("DISCUSSION", "ANNOUNCEMENT", "ACHIEVEMENT", "CHALLENGE", "INTEREST_GROUP")) { t ->
                            FilterChip(selected = postType == t, onClick = { postType = t }, label = { Text(t) })
                        }
                    }
                    OutlinedTextField(value = group, onValueChange = { group = it }, label = { Text("Interest Group") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Title") }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("community_post_title"))
                    OutlinedTextField(value = body, onValueChange = { body = it }, label = { Text("Share your thoughts...") }, minLines = 3, modifier = Modifier.fillMaxWidth().testTag("community_post_body"))
                    HorizontalDivider()
                    OutlinedTextField(
                        value = aiPromoNote,
                        onValueChange = { aiPromoNote = it },
                        label = { Text("Or let Gemini AI write & publish a promo") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedButton(
                        onClick = {
                            onAiPublishPromo(aiPromoNote.ifBlank { "Open for new 1:1 sessions today!" })
                            showCreateDialog = false
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                        Text(" Generate & Publish AI Promo")
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onCreatePost(postType, group, title, body)
                        showCreateDialog = false
                    },
                    enabled = title.trim().length >= 3 && body.trim().length >= 3,
                    modifier = Modifier.testTag("publish_community_post_button")
                ) { Text("Publish") }
            },
            dismissButton = {
                OutlinedButton(onClick = { showCreateDialog = false }) { Text("Cancel") }
            }
        )
    }

    activePostForComments?.let { post ->
        var commentText by remember { mutableStateOf("") }
        ModalBottomSheet(onDismissRequest = {
            activePostForComments = null
            onSelectPostForComments(null)
        }) {
            Column(modifier = Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(post.title, style = MaterialTheme.typography.titleLarge)
                Text(post.body, style = MaterialTheme.typography.bodyMedium)
                HorizontalDivider()
                Text("Comments (${comments.size})", style = MaterialTheme.typography.titleMedium)
                LazyColumn(modifier = Modifier.height(200.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(comments, key = { it.id }) { c ->
                        Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)) {
                            Column(modifier = Modifier.fillMaxWidth().padding(10.dp)) {
                                Text(c.authorName, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.labelLarge)
                                Text(c.body, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = commentText,
                        onValueChange = { commentText = it },
                        placeholder = { Text("Add a comment...") },
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = {
                            onAddComment(post.id, commentText)
                            commentText = ""
                        },
                        enabled = commentText.isNotBlank()
                    ) { Text("Post") }
                }
                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }

    reportPostTarget?.let { post ->
        SafetyReportDialog(
            onDismiss = { reportPostTarget = null },
            onSubmit = { type, reason ->
                onReportPost(post.authorId, post.id, type, reason)
                reportPostTarget = null
            }
        )
    }
}
