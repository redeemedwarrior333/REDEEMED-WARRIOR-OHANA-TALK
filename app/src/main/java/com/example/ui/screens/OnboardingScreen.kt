package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.CONVERSATION_CATEGORIES
import com.example.data.model.SUPPORTED_LANGUAGES
import com.example.ui.components.CreatorAvatar
import com.example.ui.components.LuxuryGradientButton
import com.google.firebase.Firebase
import com.google.firebase.auth.auth

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OnboardingScreen(
    isBusy: Boolean,
    statusMessage: String?,
    onCompleteRegistration: (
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
    ) -> Unit
) {
    val authUser = Firebase.auth.currentUser
    var displayName by remember { mutableStateOf(authUser?.displayName ?: "") }
    var username by remember {
        mutableStateOf(
            (authUser?.email?.substringBefore("@") ?: "ohana_member")
                .lowercase()
                .replace(Regex("[^a-z0-9_]"), "_")
                .take(24)
        )
    }
    var country by remember { mutableStateOf("United States") }
    var city by remember { mutableStateOf("") }
    var birthYearText by remember { mutableStateOf("1995") }
    var age18Checked by remember { mutableStateOf(false) }
    var bio by remember { mutableStateOf("") }
    var specialties by remember { mutableStateOf("") }
    var photoUrl by remember { mutableStateOf(authUser?.photoUrl?.toString().orEmpty()) }
    var adviceType by remember { mutableStateOf("CASUAL") }
    var requestVerification by remember { mutableStateOf(false) }
    var verificationNote by remember { mutableStateOf("") }

    val selectedCategories = remember { mutableStateListOf("Friendly conversations", "Motivation") }
    val selectedLanguages = remember { mutableStateListOf("English") }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            photoUrl = uri.toString()
        }
    }

    val parsedYear = birthYearText.toLongOrNull() ?: 0L
    val isAdult = parsedYear in 1900L..2008L && age18Checked
    val isValidForm = username.trim().length >= 3 && displayName.trim().length >= 2 && isAdult

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp)
                .widthIn(max = 600.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "Create Your Ohana Profile",
                style = MaterialTheme.typography.headlineLarge,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = "Every member can earn money hosting conversations and discover inspiring voices worldwide. 18+ age verification is mandatory.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (!statusMessage.isNullOrBlank()) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
                ) {
                    Text(
                        text = statusMessage,
                        modifier = Modifier.padding(12.dp),
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                CreatorAvatar(name = displayName.ifBlank { "Ohana" }, photoUrl = photoUrl, size = 68.dp)
                OutlinedButton(
                    onClick = {
                        photoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    }
                ) {
                    Text("Choose Profile Photo")
                }
            }

            OutlinedTextField(
                value = displayName,
                onValueChange = { displayName = it },
                label = { Text("Display Name *") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("onboarding_display_name")
            )

            OutlinedTextField(
                value = username,
                onValueChange = { username = it.lowercase().replace(Regex("[^a-z0-9_]"), "") },
                label = { Text("Username (min 3 chars) *") },
                prefix = { Text("@") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("onboarding_username")
            )

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = country,
                    onValueChange = { country = it },
                    label = { Text("Country") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = city,
                    onValueChange = { city = it },
                    label = { Text("City / Region") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }

            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Age & Safety Verification (18+)", style = MaterialTheme.typography.titleMedium)
                    OutlinedTextField(
                        value = birthYearText,
                        onValueChange = { if (it.length <= 4) birthYearText = it.filter(Char::isDigit) },
                        label = { Text("Birth Year (must be 2008 or earlier) *") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("onboarding_birth_year")
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(
                            checked = age18Checked,
                            onCheckedChange = { age18Checked = it },
                            modifier = Modifier.testTag("onboarding_age_checkbox")
                        )
                        Text(
                            text = "I confirm I am at least 18 years old and agree to Ohana Talk safety & anti-harassment standards.",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }

            OutlinedTextField(
                value = specialties,
                onValueChange = { specialties = it },
                label = { Text("Skills & Expertise (e.g. Brand Strategy, Wellness)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = bio,
                onValueChange = { bio = it },
                label = { Text("Biography (What conversations do you love?)") },
                minLines = 3,
                maxLines = 4,
                modifier = Modifier.fillMaxWidth()
            )

            Text("Conversation Categories", style = MaterialTheme.typography.titleMedium)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                CONVERSATION_CATEGORIES.forEach { cat ->
                    val selected = cat in selectedCategories
                    FilterChip(
                        selected = selected,
                        onClick = {
                            if (selected && selectedCategories.size > 1) selectedCategories.remove(cat)
                            else if (!selected && selectedCategories.size < 14) selectedCategories.add(cat)
                        },
                        label = { Text(cat) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer
                        )
                    )
                }
            }

            Text("Languages Spoken", style = MaterialTheme.typography.titleMedium)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                SUPPORTED_LANGUAGES.forEach { lang ->
                    val selected = lang in selectedLanguages
                    FilterChip(
                        selected = selected,
                        onClick = {
                            if (selected && selectedLanguages.size > 1) selectedLanguages.remove(lang)
                            else if (!selected && selectedLanguages.size < 8) selectedLanguages.add(lang)
                        },
                        label = { Text(lang) }
                    )
                }
            }

            Text("Conversation Scope Disclosure", style = MaterialTheme.typography.titleMedium)
            listOf(
                "CASUAL" to "Casual & Friendly Conversations",
                "COACHING_NON_LICENSED" to "Business / Life Coaching (Non-Licensed)",
                "MENTORSHIP" to "Peer Mentorship (Not medical/legal/financial advice)"
            ).forEach { (key, label) ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(selected = adviceType == key, onClick = { adviceType = key })
                    Text(label, style = MaterialTheme.typography.bodyMedium)
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = requestVerification, onCheckedChange = { requestVerification = it })
                Text("Request Verified Creator Badge review", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            }
            if (requestVerification) {
                OutlinedTextField(
                    value = verificationNote,
                    onValueChange = { verificationNote = it },
                    label = { Text("Social link or portfolio note for admin verification") },
                    modifier = Modifier.fillMaxWidth()
                )
            }

            LuxuryGradientButton(
                text = if (isBusy) "Creating Profile..." else "Complete Registration",
                enabled = isValidForm && !isBusy,
                onClick = {
                    onCompleteRegistration(
                        username, displayName, country, city, bio, specialties,
                        selectedCategories.toList(), selectedLanguages.toList(),
                        parsedYear, photoUrl, adviceType, requestVerification, verificationNote
                    )
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("complete_registration_button")
            )
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
