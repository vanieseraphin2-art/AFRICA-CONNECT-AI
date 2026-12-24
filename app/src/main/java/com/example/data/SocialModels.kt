package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class LiveStatus(val apiValue: String, val labelFr: String) {
    LIVE("LIVE", "En direct"),
    SCHEDULED("SCHEDULED", "Programmé"),
    ENDED("ENDED", "Terminé");

    companion object {
        fun fromApi(raw: String?): LiveStatus =
            entries.firstOrNull { it.apiValue == raw?.uppercase() } ?: LIVE
    }
}

@Keep
@IgnoreExtraProperties
data class PublicProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val headline: String = "",
    val country: String = "",
    val sector: String = Sector.TECH.apiValue,
    val bio: String = "",
    val photoData: String = "",
    val avatarKey: String = "",
    val followersCount: Long = 0L,
    val followingCount: Long = 0L,
    val postsCount: Long = 0L,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FollowRelation(
    @DocumentId val id: String = "",
    val followerId: String = "",
    val targetId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Publication(
    @DocumentId val id: String = "",
    val authorId: String = "",
    val authorName: String = "",
    val authorHeadline: String = "",
    val content: String = "",
    val category: String = Sector.TECH.apiValue,
    val tags: List<String> = emptyList(),
    val likesCount: Long = 0L,
    val commentsCount: Long = 0L,
    val visibility: String = "PUBLIC",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class LikedPostRef(
    @DocumentId val id: String = "",
    val userId: String = "",
    val postId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PostComment(
    @DocumentId val id: String = "",
    val postId: String = "",
    val authorId: String = "",
    val authorName: String = "",
    val text: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class LiveRoom(
    @DocumentId val id: String = "",
    val hostId: String = "",
    val hostName: String = "",
    val title: String = "",
    val topic: String = "",
    val category: String = Sector.TECH.apiValue,
    val status: String = LiveStatus.LIVE.apiValue,
    val visibility: String = "PUBLIC",
    val viewersCount: Long = 1L,
    val reactionsCount: Long = 0L,
    val cameraEnabled: Boolean = false,
    val cameraFacing: String = "FRONT",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class LiveCameraFrame(
    @DocumentId val id: String = "",
    val roomId: String = "",
    val hostId: String = "",
    val frameData: String = "",
    val cameraFacing: String = "FRONT",
    val active: Boolean = false,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class LiveMessage(
    @DocumentId val id: String = "",
    val roomId: String = "",
    val senderId: String = "",
    val senderName: String = "",
    val text: String = "",
    val kind: String = "CHAT",
    @ServerTimestamp val createdAt: Timestamp? = null
)
