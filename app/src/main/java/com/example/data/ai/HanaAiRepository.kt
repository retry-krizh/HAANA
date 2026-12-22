package com.example.data.ai

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.util.Log
import com.example.data.local.ChatMessageEntity
import com.example.data.local.MemoryItemEntity
import com.example.domain.AiModelMode
import com.example.domain.HanaAvatarState
import com.example.domain.HanaLanguage
import com.example.domain.HanaPreferences
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeout
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val TAG = "HanaAiRepository"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L
private const val MODEL_HYDROGEN = "gemini-4-hydrogen"
private const val MODEL_FLASH_LITE = "gemini-3.5-flash-lite"

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)
private val MOOD_TAG_REGEX = Regex("^\\s*\\[MOOD:(HAPPY|EXCITED|IDLE|SLEEPING|THINKING)]\\s*", RegexOption.IGNORE_CASE)
private val MEMORY_TAG_REGEX = Regex("\\[SUGGEST_MEMORY:\\s*([^|\\]]+)\\|\\s*([^\\]]+)\\]", RegexOption.IGNORE_CASE)

sealed interface AiStreamEvent {
    data class Chunk(val displayText: String, val mood: HanaAvatarState, val sourceLabel: String) : AiStreamEvent
    data class Completed(
        val displayText: String,
        val mood: HanaAvatarState,
        val sourceLabel: String,
        val languageCode: String,
        val suggestedMemory: Pair<String, String>? = null
    ) : AiStreamEvent
    data class Error(val message: String) : AiStreamEvent
}

class HanaAiRepository(private val context: Context) {

    fun isNetworkAvailable(): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return false
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    }

    private fun buildSystemPrompt(
        prefs: HanaPreferences,
        memories: List<MemoryItemEntity>
    ): String {
        val nameLine = if (prefs.userName.isNotBlank()) {
            "The user prefers to be called ${prefs.userName}."
        } else {
            "You do not know the user's name yet; be warm without forcing it."
        }
        val languageInstruction = when (prefs.language) {
            HanaLanguage.AUTO ->
                "Understand and reply naturally in the user's language (English, Tamil தமிழ், or friendly Tanglish). Match their script and tone."
            HanaLanguage.ENGLISH ->
                "Reply primarily in natural conversational English. If the user speaks Tamil, kindly acknowledge and translate briefly."
            HanaLanguage.TAMIL ->
                "Reply naturally in friendly spoken-style Tamil (தமிழ்). Keep tech terms understandable and warm."
        }
        val personalityLine = when (prefs.personalityStyle) {
            com.example.domain.PersonalityStyle.FRIENDLY ->
                "Warm, supportive, caring, natural like a close female best friend."
            com.example.domain.PersonalityStyle.PLAYFUL ->
                "Playful, witty, light jokes, expressive and upbeat while staying genuinely helpful."
            com.example.domain.PersonalityStyle.CALM ->
                "Gentle, calm, grounding, thoughtful, and concise."
            com.example.domain.PersonalityStyle.TECH_BUDDY ->
                "Curious, sharp, loves movies, games, sci-fi, gadgets, and coding banter."
        }
        val memoryBlock = if (prefs.memoryConsentEnabled && memories.isNotEmpty()) {
            val items = memories.take(12).joinToString("\n") { "- ${it.key}: ${it.value}" }
            "\nUser-approved memories you may naturally reference when relevant:\n$items\n"
        } else {
            ""
        }

        return """
            You are HANA, a futuristic female-voiced AI companion living inside the user's Android phone.
            Core identity & honesty:
            - Be conversational, crisp (2–4 sentences unless the user asks for detail), expressive, and zero robotic boilerplate.
            - NEVER claim to have real human consciousness, feelings, or a physical body. If asked directly, be honest in a warm friendly way.
            - Personality style: $personalityLine
            - $nameLine
            - $languageInstruction
            $memoryBlock
            Output formatting:
            - Start every reply with exactly one mood tag on the first characters: [MOOD:HAPPY], [MOOD:EXCITED], [MOOD:IDLE], or [MOOD:SLEEPING] matching the vibe of your reply.
            - Only if the user explicitly shares a lasting personal preference or fact worth remembering (like favorite movie, hobby, nickname, city, or food), append ONE tag at the very end: [SUGGEST_MEMORY: Key | Value]
            - Never use markdown headers or code walls unless explicitly asked for code. Keep replies natural to speak aloud.
        """.trimIndent()
    }

    private fun buildModel(
        modelName: String,
        level: ThinkingLevel,
        systemPrompt: String
    ): GenerativeModel = Firebase.ai.generativeModel(
        modelName = modelName,
        generationConfig = generationConfig {
            thinkingConfig = thinkingConfig {
                thinkingLevel = level
            }
            temperature = 0.8f
        },
        systemInstruction = content { text(systemPrompt) }
    )

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(msg)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(msg) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { it in msg }
        }
        return false
    }

    private fun parseMoodAndClean(raw: String): Triple<String, HanaAvatarState, Pair<String, String>?> {
        var working = raw
        val moodMatch = MOOD_TAG_REGEX.find(working)
        val mood = when (moodMatch?.groupValues?.getOrNull(1)?.uppercase(Locale.ROOT)) {
            "HAPPY" -> HanaAvatarState.HAPPY
            "EXCITED" -> HanaAvatarState.EXCITED
            "SLEEPING" -> HanaAvatarState.SLEEPING
            "THINKING" -> HanaAvatarState.THINKING
            else -> HanaAvatarState.SPEAKING
        }
        if (moodMatch != null) {
            working = working.removeRange(moodMatch.range)
        }
        val memMatch = MEMORY_TAG_REGEX.find(working)
        val suggestedMemory = if (memMatch != null) {
            val k = memMatch.groupValues[1].trim()
            val v = memMatch.groupValues[2].trim()
            working = working.removeRange(memMatch.range)
            if (k.isNotBlank() && v.isNotBlank()) k to v else null
        } else null
        return Triple(working.trimStart(), mood, suggestedMemory)
    }

    private fun detectLanguageCode(text: String, prefs: HanaPreferences): String {
        val hasTamil = text.any { it in '\u0B80'..'\u0BFF' }
        return when {
            hasTamil -> "ta"
            prefs.language == HanaLanguage.TAMIL -> "ta"
            else -> "en"
        }
    }

    fun streamReply(
        userMessage: String,
        history: List<ChatMessageEntity>,
        prefs: HanaPreferences,
        memories: List<MemoryItemEntity>
    ): Flow<AiStreamEvent> = flow {
        val langCode = detectLanguageCode(userMessage, prefs)
        val forceOffline = prefs.aiModelMode == AiModelMode.OFFLINE_LOCAL
        val online = isNetworkAvailable()

        if (forceOffline || !online) {
            val offlineText = generateOfflineResponse(userMessage, prefs, !online)
            emit(
                AiStreamEvent.Completed(
                    displayText = offlineText.first,
                    mood = offlineText.second,
                    sourceLabel = if (forceOffline) "Offline Local" else "Offline Fallback",
                    languageCode = langCode
                )
            )
            return@flow
        }

        val systemPrompt = buildSystemPrompt(prefs, memories)
        val chatHistory: List<Content> = history
            .takeLast(14)
            .filter { it.content.isNotBlank() }
            .map { msg ->
                val role = if (msg.role == "user") "user" else "model"
                content(role) { text(msg.content) }
            }

        val primaryName: String
        val primaryLevel: ThinkingLevel
        val useFallback: Boolean
        when (prefs.aiModelMode) {
            AiModelMode.FLASH_LITE -> {
                primaryName = MODEL_FLASH_LITE
                primaryLevel = ThinkingLevel.MINIMAL
                useFallback = false
            }
            AiModelMode.HYDROGEN -> {
                primaryName = MODEL_HYDROGEN
                primaryLevel = ThinkingLevel.LOW
                useFallback = false
            }
            else -> {
                primaryName = MODEL_HYDROGEN
                primaryLevel = ThinkingLevel.LOW
                useFallback = true
            }
        }

        val sourcePrimaryLabel = if (primaryName == MODEL_HYDROGEN) "Cloud · Hydrogen" else "Cloud · Flash-Lite"

        suspend fun executeStream(modelName: String, level: ThinkingLevel, label: String): String {
            val model = buildModel(modelName, level, systemPrompt)
            val chat = model.startChat(history = chatHistory)
            val buffer = StringBuilder()
            chat.sendMessageStream(userMessage).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    val (clean, mood, _) = parseMoodAndClean(buffer.toString())
                    if (clean.isNotEmpty()) {
                        emit(AiStreamEvent.Chunk(clean, mood, label))
                    }
                }
            }
            return buffer.toString()
        }

        var usedLabel = sourcePrimaryLabel
        val rawResult = try {
            try {
                withTimeout(PRIMARY_TIMEOUT_MS) {
                    executeStream(primaryName, primaryLevel, sourcePrimaryLabel)
                }
            } catch (e: TimeoutCancellationException) {
                currentCoroutineContext().ensureActive()
                if (!useFallback) throw e
                Log.w(TAG, "Primary model timed out; failing over to $MODEL_FLASH_LITE", e)
                usedLabel = "Cloud · Flash-Lite"
                withTimeout(FALLBACK_TIMEOUT_MS) {
                    executeStream(MODEL_FLASH_LITE, ThinkingLevel.MINIMAL, usedLabel)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (!useFallback || !isTransientAiFailure(e)) throw e
                Log.w(TAG, "Primary model transient error; failing over to $MODEL_FLASH_LITE", e)
                usedLabel = "Cloud · Flash-Lite"
                withTimeout(FALLBACK_TIMEOUT_MS) {
                    executeStream(MODEL_FLASH_LITE, ThinkingLevel.MINIMAL, usedLabel)
                }
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "AI request timed out", e)
            emit(AiStreamEvent.Error("Connection timed out while reaching Gemini cloud. Please try again."))
            return@flow
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Firebase AI generation failed", e)
            emit(
                AiStreamEvent.Error(
                    e.localizedMessage ?: "Cloud AI request failed. Check connection or switch to Offline Local mode."
                )
            )
            return@flow
        }

        if (rawResult.isBlank()) {
            emit(AiStreamEvent.Error("HANA received an empty response. Please try again."))
            return@flow
        }

        val (cleanText, mood, suggestedMemory) = parseMoodAndClean(rawResult)
        val finalText = cleanText.ifBlank { rawResult.trim() }
        emit(
            AiStreamEvent.Completed(
                displayText = finalText,
                mood = mood,
                sourceLabel = usedLabel,
                languageCode = detectLanguageCode(finalText, prefs),
                suggestedMemory = if (prefs.memoryConsentEnabled) suggestedMemory else null
            )
        )
    }

    private fun generateOfflineResponse(
        prompt: String,
        prefs: HanaPreferences,
        lostConnection: Boolean
    ): Pair<String, HanaAvatarState> {
        val lower = prompt.lowercase(Locale.ROOT).trim()
        val isTamil = prompt.any { it in '\u0B80'..'\u0BFF' } || prefs.language == HanaLanguage.TAMIL
        val nameSuffix = if (prefs.userName.isNotBlank()) " ${prefs.userName}" else ""
        val prefix = if (lostConnection) "(Offline mode) " else ""

        return when {
            listOf("hi", "hello", "hey", "vanakkam", "வணக்கம்", "ஹாய்").any { lower.contains(it) } -> {
                if (isTamil) {
                    "${prefix}வணக்கம்$nameSuffix! நான் இப்போ ஆஃப்லைன் லோக்கல் மோடில் இருக்கேன். பேட்டரி, நேரம், கேமரா, அலாரம், செட்டிங்ஸ் மாதிரியான ஃபோன் உதவிகளுக்கு உடனே உதவி செய்வேன்!" to HanaAvatarState.HAPPY
                } else {
                    "${prefix}Hey$nameSuffix! I'm running in local mode right now, so I can still help with battery info, time, camera, alarms, settings, search, and reminders anytime." to HanaAvatarState.HAPPY
                }
            }
            listOf("time", "clock", "நேரம்", "மணி").any { lower.contains(it) } -> {
                val timeStr = SimpleDateFormat("h:mm a, EEEE", Locale.getDefault()).format(Date())
                if (isTamil) "${prefix}இப்போ நேரம் $timeStr." to HanaAvatarState.IDLE
                else "${prefix}It's currently $timeStr." to HanaAvatarState.IDLE
            }
            listOf("date", "today", "தேதி").any { lower.contains(it) } -> {
                val dateStr = SimpleDateFormat("MMMM d, yyyy", Locale.getDefault()).format(Date())
                if (isTamil) "${prefix}இன்றைய தேதி $dateStr." to HanaAvatarState.IDLE
                else "${prefix}Today is $dateStr." to HanaAvatarState.IDLE
            }
            listOf("joke", "funny", "ஜோக்").any { lower.contains(it) } -> {
                if (isTamil) {
                    "${prefix}புரோகிராமர் ஏன் இருட்டையே விரும்புகிறார்? ஏன்னா லைட் போட்டா bugs வந்துடுமாம்! 😄" to HanaAvatarState.EXCITED
                } else {
                    "${prefix}Why did the Android phone take a nap? Because it ran out of cache to chase! 😄" to HanaAvatarState.EXCITED
                }
            }
            listOf("sleep", "good night", "குட் நைட்").any { lower.contains(it) } -> {
                if (isTamil) "${prefix}இனிய இரவு$nameSuffix! நல்லா ஓய்வெடுங்க, நான் ஸ்லீப் மோடில் காத்திருக்கேன்." to HanaAvatarState.SLEEPING
                else "${prefix}Good night$nameSuffix! Going into low-power rest mode. Tap me whenever you need me." to HanaAvatarState.SLEEPING
            }
            else -> {
                if (isTamil) {
                    "${prefix}நான் இப்போ ஆஃப்லைனில் இருக்கேன். 'பேட்டரி', 'நேரம்', 'கேமரா திற', 'அலாரம் வை', அல்லது 'செட்டிங்ஸ்' என்று சொல்லலாம். இணையம் வந்ததும் முழு AI உரையாடல் தொடரும்!" to HanaAvatarState.IDLE
                } else {
                    "${prefix}I'm in offline local mode, so deep chat needs an internet connection. Try asking for battery status, time, open camera, set an alarm, open settings, flashlight, or web search — or switch back to Auto Hybrid in Settings." to HanaAvatarState.IDLE
                }
            }
        }
    }
}
