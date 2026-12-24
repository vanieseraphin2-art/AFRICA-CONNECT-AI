package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class Sector(val apiValue: String, val labelFr: String) {
    TECH("TECH", "Tech & IA"),
    BUSINESS("BUSINESS", "Business"),
    CULTURE("CULTURE", "Culture"),
    EDUCATION("EDUCATION", "Éducation"),
    IMPACT("IMPACT", "Impact");

    companion object {
        fun fromApi(raw: String?): Sector =
            entries.firstOrNull { it.apiValue == raw?.uppercase() } ?: TECH
    }
}

enum class ProjectStatus(val apiValue: String, val labelFr: String) {
    IDEA("IDEA", "Idée"),
    IN_PROGRESS("IN_PROGRESS", "En cours"),
    ACTIVE("ACTIVE", "Actif");

    companion object {
        fun fromApi(raw: String?): ProjectStatus =
            entries.firstOrNull { it.apiValue == raw?.uppercase() } ?: IDEA
    }
}

enum class ChatMode(
    val apiValue: String,
    val labelFr: String,
    val descriptionFr: String,
    val systemPrompt: String
) {
    GENERAL(
        apiValue = "GENERAL",
        labelFr = "Général",
        descriptionFr = "Conseils quotidiens, idées et productivité panafricaine.",
        systemPrompt = "Tu es Afro Connect AI, un assistant intelligent, bienveillant et pragmatique dédié aux talents, créateurs et entrepreneurs d'Afrique et de la diaspora. Réponds en français clair et structuré (sauf si l'utilisateur demande une autre langue comme l'anglais, le swahili, le wolof, le lingala, le yoruba, etc.). Donne des conseils concrets et adaptés aux réalités du continent et internationales."
    ),
    BUSINESS(
        apiValue = "BUSINESS",
        labelFr = "Business & Pitch",
        descriptionFr = "Modèles économiques, pitch deck et financement.",
        systemPrompt = "Tu es Afro Connect AI en mode Business & Stratégie. Aide les entrepreneurs africains et de la diaspora à clarifier leur proposition de valeur, rédiger des pitchs convaincants, structurer leur modèle économique (Mobile Money, distribution locale, export) et préparer des dossiers d'investissement. Réponds en français avec des étapes actionnables."
    ),
    CAREER(
        apiValue = "CAREER",
        labelFr = "Carrière & CV",
        descriptionFr = "Bio LinkedIn, entretiens, bourses et candidatures.",
        systemPrompt = "Tu es Afro Connect AI en mode Carrière & Mentorship. Aide à améliorer un CV, rédiger une lettre de motivation, préparer un entretien ou postuler à une bourse internationale. Sois encourageant, précis et propose des reformulations prêtes à l'emploi en français."
    ),
    CULTURE(
        apiValue = "CULTURE",
        labelFr = "Langues & Culture",
        descriptionFr = "Traduction, storytelling et contenus créatifs.",
        systemPrompt = "Tu es Afro Connect AI en mode Langues, Culture & Création. Aide à traduire ou adapter des messages (français, anglais, swahili, wolof, lingala, bambara, haoussa, arabe, etc.), écrire du storytelling culturel authentique et imaginer des contenus créatifs respectueux des diversités africaines."
    );

    companion object {
        fun fromApi(raw: String?): ChatMode =
            entries.firstOrNull { it.apiValue == raw?.uppercase() } ?: GENERAL
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val headline: String = "",
    val country: String = "",
    val sector: String = Sector.TECH.apiValue,
    val bio: String = "",
    val photoData: String = "",
    val avatarKey: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ProjectCard(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val summary: String = "",
    val category: String = Sector.TECH.apiValue,
    val status: String = ProjectStatus.IDEA.apiValue,
    val targetAudience: String = "",
    val nextSteps: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ChatMessage(
    @DocumentId val id: String = "",
    val userId: String = "",
    val role: String = "USER",
    val mode: String = ChatMode.GENERAL.apiValue,
    val text: String = "",
    val attachedImageFlag: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null
)

data class GeneratedProjectPlan(
    val title: String,
    val summary: String,
    val category: Sector,
    val targetAudience: String,
    val nextSteps: List<String>
)

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

sealed interface AiStreamState {
    data object Idle : AiStreamState
    data object Thinking : AiStreamState
    data class Streaming(val text: String) : AiStreamState
    data class Error(val message: String) : AiStreamState
}

sealed interface PlanGeneratorState {
    data object Idle : PlanGeneratorState
    data object Generating : PlanGeneratorState
    data class Ready(val plan: GeneratedProjectPlan) : PlanGeneratorState
    data class Error(val message: String) : PlanGeneratorState
}
