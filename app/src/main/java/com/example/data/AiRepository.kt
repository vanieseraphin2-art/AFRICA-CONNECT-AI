package com.example.data

import android.graphics.Bitmap
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val AI_TAG = "AfroConnectAI"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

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

class AiRepository {

    private val projectPlanSchema = Schema.obj(
        properties = mapOf(
            "title" to Schema.string(description = "Titre court et percutant du projet en français (max 90 caractères)"),
            "summary" to Schema.string(description = "Résumé exécutif ou pitch clair en français (max 450 caractères)"),
            "category" to Schema.enumeration(
                values = listOf("TECH", "BUSINESS", "CULTURE", "EDUCATION", "IMPACT"),
                description = "Catégorie principale du projet"
            ),
            "targetAudience" to Schema.string(description = "Public cible concret en français (max 140 caractères)"),
            "nextSteps" to Schema.array(
                items = Schema.string(description = "Étape actionnable courte en français"),
                description = "3 à 5 prochaines étapes concrètes pour lancer le projet"
            )
        )
    )

    private fun createChatModel(
        modelName: String,
        level: ThinkingLevel,
        mode: ChatMode
    ): GenerativeModel = Firebase.ai.generativeModel(
        modelName = modelName,
        systemInstruction = content { text(mode.systemPrompt) },
        generationConfig = generationConfig {
            thinkingConfig = thinkingConfig {
                thinkingLevel = level
            }
        }
    )

    private fun planConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = projectPlanSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryPlanModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            systemInstruction = content {
                text("Tu es un mentor startup et innovation panafricain. Transforme chaque idée en un plan structuré, réaliste et concis en français.")
            },
            generationConfig = planConfig(ThinkingLevel.LOW)
        )
    }

    private val fallbackPlanModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            systemInstruction = content {
                text("Tu es un mentor startup et innovation panafricain. Transforme chaque idée en un plan structuré, réaliste et concis en français.")
            },
            generationConfig = planConfig(ThinkingLevel.MINIMAL)
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(AI_TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(AI_TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    suspend fun streamChatReply(
        mode: ChatMode,
        history: List<ChatMessage>,
        userText: String,
        attachedImage: Bitmap?,
        onDelta: (String) -> Unit
    ): String {
        val primary = createChatModel("gemini-4-hydrogen", ThinkingLevel.LOW, mode)
        val fallback = createChatModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, mode)

        val formattedHistory: List<Content> = history
            .filter { it.mode == mode.apiValue }
            .takeLast(12)
            .map { msg ->
                val role = if (msg.role == "MODEL") "model" else "user"
                content(role) { text(msg.text) }
            }

        val promptContent = content("user") {
            if (attachedImage != null) {
                image(attachedImage)
            }
            text(userText)
        }

        return runWithFallback(primary, fallback) { model ->
            val chat = model.startChat(history = formattedHistory)
            val accumulated = StringBuilder()
            chat.sendMessageStream(promptContent).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    accumulated.append(delta)
                    onDelta(accumulated.toString())
                }
            }
            accumulated.toString()
        }
    }

    suspend fun generateStructuredProjectPlan(ideaPrompt: String): GeneratedProjectPlan {
        val jsonString = runWithFallback(primaryPlanModel, fallbackPlanModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(
                "Structure cette idée de projet pour l'Afrique ou la diaspora : $ideaPrompt"
            ).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }

        if (jsonString.isBlank()) {
            throw IllegalStateException("L'assistant IA a retourné une réponse vide.")
        }

        val json = JSONObject(jsonString)
        val title = json.getString("title").trim().take(100)
        val summary = json.getString("summary").trim().take(500)
        val category = Sector.fromApi(json.optString("category", "TECH"))
        val targetAudience = json.optString("targetAudience", "").trim().take(160)
        val stepsArray = json.optJSONArray("nextSteps")
        val nextSteps = buildList {
            if (stepsArray != null) {
                for (i in 0 until minOf(stepsArray.length(), 6)) {
                    val item = stepsArray.optString(i).trim().take(160)
                    if (item.isNotEmpty()) add(item)
                }
            }
        }
        return GeneratedProjectPlan(
            title = title,
            summary = summary,
            category = category,
            targetAudience = targetAudience,
            nextSteps = nextSteps
        )
    }

    suspend fun generatePostDraft(topic: String, sector: Sector): String {
        val primary = Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            systemInstruction = content {
                text("Tu es un créateur de contenu professionnel panafricain. Rédige une publication engageante, authentique et concise en français (max 900 caractères) avec 2 ou 3 hashtags pertinents.")
            },
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.LOW }
            }
        )
        val fallback = Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            systemInstruction = content {
                text("Tu es un créateur de contenu professionnel panafricain. Rédige une publication engageante, authentique et concise en français (max 900 caractères) avec 2 ou 3 hashtags pertinents.")
            },
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.MINIMAL }
            }
        )
        return runWithFallback(primary, fallback) { model ->
            val buf = StringBuilder()
            model.generateContentStream(
                "Catégorie : ${sector.labelFr}. Sujet de la publication : $topic"
            ).collect { chunk -> buf.append(chunk.text.orEmpty()) }
            buf.toString().trim()
        }
    }

    suspend fun summarizeLiveMessages(title: String, messages: List<LiveMessage>): String {
        val transcript = messages.filter { it.kind == "CHAT" }
            .takeLast(30)
            .joinToString("\n") { "${it.senderName}: ${it.text}" }
        val primary = Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            systemInstruction = content {
                text("Tu es co-hôte IA d'un salon live communautaire. Fais un résumé clair et structuré en 3 points clés en français.")
            },
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.LOW }
            }
        )
        val fallback = Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            systemInstruction = content {
                text("Tu es co-hôte IA d'un salon live communautaire. Fais un résumé clair et structuré en 3 points clés en français.")
            },
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.MINIMAL }
            }
        )
        return runWithFallback(primary, fallback) { model ->
            val buf = StringBuilder()
            model.generateContentStream(
                "Live : $title\nMessages récents :\n$transcript"
            ).collect { chunk -> buf.append(chunk.text.orEmpty()) }
            buf.toString().trim()
        }
    }
}
