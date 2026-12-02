package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import com.example.data.model.ChatMessage
import com.example.data.model.PaidConversation
import com.example.media.VoiceNoteManager
import com.example.ui.components.CreatorAvatar
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.DeepMagenta
import com.example.ui.theme.EmeraldVerified
import com.example.ui.theme.HotPink
import com.example.ui.theme.ObsidianBlack
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatRoomScreen(
    conversation: PaidConversation,
    messages: List<ChatMessage>,
    currentUserId: String,
    onBack: () -> Unit,
    onSendMessage: (
        messageType: String,
        textBody: String,
        mediaUrl: String,
        mediaDurationSec: Long,
        callDurationSec: Long
    ) -> Unit,
    onTypingChanged: (Boolean) -> Unit,
    onMarkRead: (String) -> Unit,
    onTranslateMessage: (ChatMessage, String) -> Unit,
    onAiDraftReply: (String, String, (String) -> Unit) -> Unit,
    onSubmitReview: (creatorId: String, conversationId: String, rating: Long, quality: Long, comment: String) -> Unit
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    val voiceManager = remember { VoiceNoteManager(context) }
    DisposableEffect(Unit) { onDispose { voiceManager.release() } }

    var input by remember { mutableStateOf("") }
    var isRecordingVoice by remember { mutableStateOf(false) }
    var activeCallMode by remember { mutableStateOf<String?>(null) } // "VOICE" or "VIDEO"
    var callSeconds by remember { mutableLongStateOf(0L) }
    var isMuted by remember { mutableStateOf(false) }
    var showReviewDialog by remember { mutableStateOf(false) }

    val isCreator = conversation.creatorId == currentUserId
    val partnerName = if (isCreator) conversation.requesterName else conversation.creatorName
    val partnerPhoto = if (isCreator) conversation.requesterPhotoUrl else conversation.creatorPhotoUrl
    val partnerIsTyping = conversation.typingUserIds.any { it != currentUserId }

    val mediaPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            val mime = context.contentResolver.getType(uri).orEmpty()
            val type = if (mime.startsWith("video")) "VIDEO" else "PHOTO"
            onSendMessage(type, if (type == "VIDEO") "Shared video clip" else "Shared photo", uri.toString(), 0L, 0L)
        }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            if (voiceManager.startRecording().isSuccess) isRecordingVoice = true
        }
    }

    val callPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val audioOk = grants[Manifest.permission.RECORD_AUDIO] == true
        if (audioOk) {
            callSeconds = 0L
            activeCallMode = if (grants[Manifest.permission.CAMERA] == true) "VIDEO" else "VOICE"
        }
    }

    LaunchedEffect(activeCallMode) {
        while (activeCallMode != null) {
            delay(1000L)
            callSeconds += 1L
        }
    }

    LaunchedEffect(messages.size) {
        messages.filter { it.senderId != currentUserId && !it.readByRecipient }.forEach {
            onMarkRead(it.id)
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize().imePadding(),
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("chat_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        CreatorAvatar(partnerName, partnerPhoto, size = 38.dp)
                        Column {
                            Text(partnerName, style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = if (partnerIsTyping) "Typing..." else conversation.topic,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (partnerIsTyping) HotPink else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                },
                actions = {
                    IconButton(onClick = {
                        val hasAudio = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                        if (hasAudio) {
                            callSeconds = 0L
                            activeCallMode = "VOICE"
                        } else {
                            callPermissionLauncher.launch(arrayOf(Manifest.permission.RECORD_AUDIO))
                        }
                    }) {
                        Icon(Icons.Filled.Call, contentDescription = "Voice call")
                    }
                    IconButton(onClick = {
                        val hasAudio = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                        val hasCam = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
                        if (hasAudio && hasCam) {
                            callSeconds = 0L
                            activeCallMode = "VIDEO"
                        } else {
                            callPermissionLauncher.launch(arrayOf(Manifest.permission.RECORD_AUDIO, Manifest.permission.CAMERA))
                        }
                    }) {
                        Icon(Icons.Filled.Videocam, contentDescription = "Video call")
                    }
                    if (!isCreator) {
                        IconButton(onClick = { showReviewDialog = true }) {
                            Icon(Icons.Filled.Star, contentDescription = "Review creator", tint = ChampagneGold)
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            Column(modifier = Modifier.fillMaxSize()) {
                LazyColumn(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(messages, key = { it.id }) { msg ->
                        val isMine = msg.senderId == currentUserId
                        MessageBubble(
                            message = msg,
                            isMine = isMine,
                            onPlayVoice = { path -> voiceManager.playAudio(path, {}, {}) },
                            onTranslate = { onTranslateMessage(msg, "English") }
                        )
                    }
                }

                // Composer
                Surface(
                    tonalElevation = 3.dp,
                    modifier = Modifier.fillMaxWidth().navigationBarsPadding()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        IconButton(onClick = {
                            mediaPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                            )
                        }) {
                            Icon(Icons.Filled.AddPhotoAlternate, contentDescription = "Share photo or video")
                        }

                        IconButton(onClick = {
                            if (isRecordingVoice) {
                                val (file, durSec) = voiceManager.stopRecording()
                                isRecordingVoice = false
                                if (file != null) {
                                    onSendMessage("VOICE_NOTE", "Voice note", file.absolutePath, durSec, 0L)
                                }
                            } else {
                                val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                                if (granted) {
                                    if (voiceManager.startRecording().isSuccess) isRecordingVoice = true
                                } else {
                                    micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                }
                            }
                        }) {
                            Icon(
                                imageVector = if (isRecordingVoice) Icons.Filled.Stop else Icons.Filled.Mic,
                                contentDescription = if (isRecordingVoice) "Stop recording" else "Record voice note",
                                tint = if (isRecordingVoice) CrimsonAlert else MaterialTheme.colorScheme.onSurface
                            )
                        }

                        IconButton(onClick = {
                            val lastOther = messages.lastOrNull { it.senderId != currentUserId }?.textBody
                                ?: conversation.introMessage.ifBlank { conversation.topic }
                            onAiDraftReply(lastOther, "English") { draft -> input = draft }
                        }) {
                            Icon(Icons.Filled.AutoAwesome, contentDescription = "AI draft reply", tint = HotPink)
                        }

                        OutlinedTextField(
                            value = input,
                            onValueChange = {
                                input = it
                                onTypingChanged(it.isNotBlank())
                            },
                            placeholder = { Text(if (isRecordingVoice) "Recording audio..." else "Message...") },
                            singleLine = false,
                            maxLines = 4,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("chat_message_input")
                        )

                        IconButton(
                            onClick = {
                                val text = input.trim()
                                if (text.isNotEmpty()) {
                                    onSendMessage("TEXT", text, "", 0L, 0L)
                                    input = ""
                                    onTypingChanged(false)
                                }
                            },
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(HotPink)
                                .testTag("chat_send_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send", tint = Color.White)
                        }
                    }
                }
            }

            // Live Audio/Video Call Overlay
            activeCallMode?.let { mode ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Brush.verticalGradient(listOf(ObsidianBlack, DeepMagenta))),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        CreatorAvatar(partnerName, partnerPhoto, size = 96.dp)
                        Text(partnerName, style = MaterialTheme.typography.headlineMedium, color = Color.White)
                        Text(
                            text = "$mode CALL · ${String.format("%02d:%02d", callSeconds / 60, callSeconds % 60)}",
                            style = MaterialTheme.typography.titleMedium,
                            color = ChampagneGold
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                            IconButton(
                                onClick = { isMuted = !isMuted },
                                modifier = Modifier.size(56.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.2f))
                            ) {
                                Icon(
                                    imageVector = if (isMuted) Icons.Filled.MicOff else Icons.Filled.Mic,
                                    contentDescription = "Toggle mute",
                                    tint = Color.White
                                )
                            }
                            Button(
                                onClick = {
                                    val logType = if (mode == "VIDEO") "VIDEO_CALL_LOG" else "VOICE_CALL_LOG"
                                    onSendMessage(logType, "$mode call completed", "", 0L, callSeconds)
                                    activeCallMode = null
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = CrimsonAlert),
                                modifier = Modifier.size(56.dp),
                                shape = CircleShape,
                                contentPadding = PaddingValues(0.dp)
                            ) {
                                Icon(Icons.Filled.CallEnd, contentDescription = "End call", tint = Color.White)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showReviewDialog) {
        var rating by remember { mutableIntStateOf(5) }
        var quality by remember { mutableIntStateOf(5) }
        var comment by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showReviewDialog = false },
            title = { Text("Rate Your Conversation") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Overall Rating: $rating / 5", fontWeight = FontWeight.SemiBold)
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        (1..5).forEach { s ->
                            IconButton(onClick = { rating = s; quality = s }) {
                                Icon(
                                    Icons.Filled.Star,
                                    contentDescription = "$s stars",
                                    tint = if (s <= rating) ChampagneGold else Color.Gray
                                )
                            }
                        }
                    }
                    OutlinedTextField(
                        value = comment,
                        onValueChange = { comment = it },
                        label = { Text("Write a helpful review") },
                        minLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onSubmitReview(conversation.creatorId, conversation.id, rating.toLong(), quality.toLong(), comment)
                        showReviewDialog = false
                    },
                    enabled = comment.trim().length >= 3
                ) { Text("Publish Review") }
            },
            dismissButton = {
                OutlinedButton(onClick = { showReviewDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun MessageBubble(
    message: ChatMessage,
    isMine: Boolean,
    onPlayVoice: (String) -> Unit,
    onTranslate: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isMine) Arrangement.End else Arrangement.Start
    ) {
        Card(
            modifier = Modifier.widthIn(max = 290.dp),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(
                containerColor = if (isMine) DeepMagenta else MaterialTheme.colorScheme.surfaceVariant
            )
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                when (message.messageType) {
                    "PHOTO" -> {
                        if (message.mediaUrl.isNotBlank()) {
                            AsyncImage(
                                model = message.mediaUrl,
                                contentDescription = "Shared photo",
                                modifier = Modifier.fillMaxWidth().height(160.dp).clip(RoundedCornerShape(12.dp)),
                                contentScale = ContentScale.Crop
                            )
                        }
                        Text(message.textBody, color = if (isMine) Color.White else MaterialTheme.colorScheme.onSurface)
                    }
                    "VOICE_NOTE" -> {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            IconButton(
                                onClick = { if (message.mediaUrl.isNotBlank()) onPlayVoice(message.mediaUrl) },
                                modifier = Modifier.size(36.dp).clip(CircleShape).background(HotPink)
                            ) {
                                Icon(Icons.Filled.PlayArrow, contentDescription = "Play voice note", tint = Color.White)
                            }
                            Text(
                                "Voice Note · ${message.mediaDurationSec}s",
                                color = if (isMine) Color.White else MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                    else -> {
                        Text(
                            text = message.textBody,
                            color = if (isMine) Color.White else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                if (message.translatedText.isNotBlank()) {
                    Text(
                        text = "Translated: ${message.translatedText}",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isMine) ChampagneGold else MaterialTheme.colorScheme.primary
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (!isMine && message.messageType == "TEXT" && message.translatedText.isBlank()) {
                        TextButton(onClick = onTranslate, contentPadding = PaddingValues(0.dp)) {
                            Icon(Icons.Filled.Translate, contentDescription = null, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Translate", style = MaterialTheme.typography.labelSmall)
                        }
                    } else {
                        Spacer(modifier = Modifier.width(1.dp))
                    }
                    if (isMine) {
                        Text(
                            text = if (message.readByRecipient) "✓✓ Read" else "✓ Sent",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (message.readByRecipient) EmeraldVerified else Color.White.copy(alpha = 0.7f)
                        )
                    }
                }
            }
        }
    }
}
