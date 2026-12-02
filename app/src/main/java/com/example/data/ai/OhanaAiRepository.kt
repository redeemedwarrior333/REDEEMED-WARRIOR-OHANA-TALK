package com.example.data.ai

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "OhanaAiRepo"

data class AiPricingRecommendation(
    val hourlyUsd: Int,
    val dailyUsd: Int,
    val threeDayUsd: Int,
    val sevenDayUsd: Int,
    val rationale: String,
    val suggestedPackageTitle: String
)

class OhanaAiRepository {

    private val coachModel by lazy {
        Firebase.ai.generativeModel("gemini-3.8-flash")
    }

    private val pricingSchema = Schema.obj(
        properties = mapOf(
            "hourlyUsd" to Schema.integer(description = "Recommended 1-hour chat rate in USD"),
            "dailyUsd" to Schema.integer(description = "Recommended 24-hour chat rate in USD"),
            "threeDayUsd" to Schema.integer(description = "Recommended 3-day chat rate in USD"),
            "sevenDayUsd" to Schema.integer(description = "Recommended 7-day chat rate in USD"),
            "rationale" to Schema.string(description = "Clear explanation of why these rates fit the creator"),
            "suggestedPackageTitle" to Schema.string(description = "Catchy luxury package name for the creator")
        )
    )

    private val pricingModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = pricingSchema
            }
        )
    }

    fun streamBusinessCoachReply(
        prompt: String,
        creatorContext: String
    ): Flow<String> = flow {
        val fullPrompt = """
            You are the Ohana Talk AI Business Coach (by Redeemed Warrior).
            Platform mission: "Your Time. Your Voice. Your Worth."
            Help creators grow their paid conversation business ethically, set healthy availability boundaries,
            distinguish casual/coaching conversations from licensed services, write high-converting bios,
            and understand earnings strategy.
            Creator context: $creatorContext
            User request: $prompt
        """.trimIndent()

        val accumulated = StringBuilder()
        try {
            withTimeout(60_000L) {
                coachModel.generateContentStream(fullPrompt).collect { chunk ->
                    val chunkText = chunk.text.orEmpty()
                    if (chunkText.isNotEmpty()) {
                        accumulated.append(chunkText)
                        emit(accumulated.toString())
                    }
                }
            }
            if (accumulated.isBlank()) {
                throw IllegalStateException("AI Coach returned an empty response.")
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "AI Coach streaming timed out", e)
            throw IllegalStateException("AI Coach timed out after 60 seconds. Please try again.")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "AI Coach failed", e)
            throw e
        }
    }

    suspend fun generateProfileBio(
        displayName: String,
        specialties: String,
        categories: List<String>,
        tone: String
    ): Result<String> {
        return try {
            val prompt = """
                Write a magnetic, warm, luxury creator profile bio (max 380 characters) for Ohana Talk by Redeemed Warrior.
                Creator: $displayName
                Specialties: $specialties
                Categories: ${categories.joinToString(", ")}
                Desired tone: $tone
                Note clearly that conversations are mentorship/casual support (not licensed medical/legal/financial advice if applicable).
                Return only the bio text with no quotes.
            """.trimIndent()
            val response = withTimeout(60_000L) {
                coachModel.generateContent(prompt)
            }
            val text = response.text?.trim()
            if (text.isNullOrBlank()) {
                Result.failure(IllegalStateException("AI returned an empty bio."))
            } else {
                Result.success(text.take(580))
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Bio generation timed out", e)
            Result.failure(IllegalStateException("Bio generation timed out. Please retry."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Bio generation failed", e)
            Result.failure(e)
        }
    }

    suspend fun suggestCompetitivePricing(
        specialties: String,
        categories: List<String>,
        completedConversations: Long,
        ratingAvg: Double
    ): Result<AiPricingRecommendation> {
        return try {
            val prompt = """
                Recommend competitive USD pricing tiers for an Ohana Talk creator.
                Specialties: $specialties
                Categories: ${categories.joinToString(", ")}
                Completed paid conversations: $completedConversations
                Average rating: $ratingAvg
                Keep rates realistic ($10-$250/hr) and fair for a mobile creator marketplace.
            """.trimIndent()
            val response = withTimeout(60_000L) {
                pricingModel.generateContent(prompt)
            }
            val raw = response.text ?: throw IllegalStateException("Empty pricing JSON from Gemini.")
            val json = JSONObject(raw)
            Result.success(
                AiPricingRecommendation(
                    hourlyUsd = json.getInt("hourlyUsd").coerceIn(5, 500),
                    dailyUsd = json.getInt("dailyUsd").coerceIn(10, 1500),
                    threeDayUsd = json.getInt("threeDayUsd").coerceIn(20, 3500),
                    sevenDayUsd = json.getInt("sevenDayUsd").coerceIn(30, 7000),
                    rationale = json.getString("rationale"),
                    suggestedPackageTitle = json.getString("suggestedPackageTitle")
                )
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Pricing recommendation timed out", e)
            Result.failure(IllegalStateException("Pricing analysis timed out. Please retry."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Pricing recommendation failed", e)
            Result.failure(e)
        }
    }

    suspend fun generatePromoPost(
        displayName: String,
        categories: List<String>,
        hourlyRateFormatted: String,
        promoNote: String
    ): Result<Pair<String, String>> {
        return try {
            val prompt = """
                Create an engaging Ohana Community announcement post for creator $displayName.
                Topics: ${categories.joinToString(", ")}
                Rate: $hourlyRateFormatted
                Offer/Note: $promoNote
                First line: catchy title (under 90 chars).
                Remaining lines: engaging 2-3 sentence post body inviting community members to connect.
            """.trimIndent()
            val response = withTimeout(60_000L) {
                coachModel.generateContent(prompt)
            }
            val lines = response.text.orEmpty().lines().filter { it.isNotBlank() }
            if (lines.isEmpty()) {
                Result.failure(IllegalStateException("AI returned an empty promotional post."))
            } else {
                val title = lines.first().removePrefix("#").trim().take(120)
                val body = lines.drop(1).joinToString("\n").ifBlank { title }.take(1800)
                Result.success(title to body)
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Promo post generation timed out", e)
            Result.failure(IllegalStateException("Promo post generation timed out."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Promo post generation failed", e)
            Result.failure(e)
        }
    }

    suspend fun translateOrDraftReply(
        messageText: String,
        targetLanguage: String,
        isDraftingReply: Boolean
    ): Result<String> {
        return try {
            val prompt = if (isDraftingReply) {
                "Draft a warm, articulate, professional creator reply in $targetLanguage to this message: \"$messageText\". Keep it under 3 sentences."
            } else {
                "Translate this message naturally into $targetLanguage. Return only the translated text: \"$messageText\""
            }
            val response = withTimeout(60_000L) {
                coachModel.generateContent(prompt)
            }
            val resultText = response.text?.trim()
            if (resultText.isNullOrBlank()) {
                Result.failure(IllegalStateException("AI returned empty text."))
            } else {
                Result.success(resultText)
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Translation/draft timed out", e)
            Result.failure(IllegalStateException("AI request timed out. Please retry."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Translation/draft failed", e)
            Result.failure(e)
        }
    }
}
