package com.example.ui.screens

import android.content.Intent
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.GiftTarget
import com.example.data.PostComment
import com.example.data.PublicProfile
import com.example.data.Publication
import com.example.data.Sector
import com.example.data.UiState
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.SectorBadge
import com.example.ui.components.UserAvatar

@Composable
fun FeedScreen(
    currentUserId: String,
    currentUserName: String,
    currentUserHeadline: String,
    profilesById: Map<String, PublicProfile>,
    publicationsState: UiState<List<Publication>>,
    likedPostIds: Set<String>,
    followingIds: Set<String>,
    commentsState: UiState<List<PostComment>>,
    aiDraftLoading: Boolean,
    openComposerInitially: Boolean,
    onConsumedInitialComposer: () -> Unit,
    onToggleLike: (String) -> Unit,
    onToggleFollow: (String, Boolean) -> Unit,
    onCreatePublication: (String, String, String, Sector, String, () -> Unit) -> Unit,
    onDeletePublication: (String) -> Unit,
    onOpenComments: (String?) -> Unit,
    onAddComment: (String, String, String, () -> Unit) -> Unit,
    onGenerateAiDraft: (String, Sector, (String) -> Unit) -> Unit,
    onReportPost: (String, String) -> Unit,
    onGiftPost: (GiftTarget) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var selectedFeedTab by remember { mutableIntStateOf(0) } // 0 = Découvrir, 1 = Abonnements
    var showComposer by remember { mutableStateOf(openComposerInitially) }
    var commentPost by remember { mutableStateOf<Publication?>(null) }
    var reportingPost by remember { mutableStateOf<Publication?>(null) }

    LaunchedEffect(openComposerInitially) {
        if (openComposerInitially) {
            showComposer = true
            onConsumedInitialComposer()
        }
    }

    val allPosts = (publicationsState as? UiState.Success)?.data.orEmpty()
    val visiblePosts = remember(allPosts, selectedFeedTab, followingIds, currentUserId) {
        if (selectedFeedTab == 0) allPosts
        else allPosts.filter { it.authorId in followingIds || it.authorId == currentUserId }
    }

    Box(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            Text(
                text = "Publications",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
            )

            PrimaryTabRow(selectedTabIndex = selectedFeedTab) {
                Tab(
                    selected = selectedFeedTab == 0,
                    onClick = { selectedFeedTab = 0 },
                    text = { Text("Découvrir") },
                    modifier = Modifier.testTag("feed_tab_discover")
                )
                Tab(
                    selected = selectedFeedTab == 1,
                    onClick = { selectedFeedTab = 1 },
                    text = { Text("Abonnements") },
                    modifier = Modifier.testTag("feed_tab_following")
                )
            }

            when (publicationsState) {
                is UiState.Loading -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
                is UiState.Error -> {
                    Box(Modifier.fillMaxSize().padding(16.dp)) {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = publicationsState.message,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    }
                }
                is UiState.Success -> {
                    if (visiblePosts.isEmpty()) {
                        Box(Modifier.fillMaxSize().padding(16.dp)) {
                            EmptyStatePanel(
                                title = if (selectedFeedTab == 0)
                                    "Aucune publication pour l'instant"
                                else
                                    "Fil Abonnements vide",
                                description = if (selectedFeedTab == 0)
                                    "Partagez une actualité, une opportunité ou un conseil avec la communauté."
                                else
                                    "Abonnez-vous à des créateurs dans l'onglet Réseau pour voir leurs publications ici.",
                                action = {
                                    Button(
                                        onClick = { showComposer = true },
                                        modifier = Modifier.testTag("feed_empty_publish_button")
                                    ) {
                                        Text("Publier maintenant")
                                    }
                                }
                            )
                        }
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(
                                start = 16.dp,
                                end = 16.dp,
                                top = 12.dp,
                                bottom = 92.dp
                            ),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(visiblePosts, key = { it.id }) { post ->
                                val isMine = post.authorId == currentUserId
                                val isFollowing = post.authorId in followingIds
                                val isLiked = post.id in likedPostIds
                                val authorProfile = profilesById[post.authorId]
                                PublicationCard(
                                    post = post,
                                    authorPhotoData = authorProfile?.photoData.orEmpty(),
                                    authorAvatarKey = authorProfile?.avatarKey.orEmpty(),
                                    isMine = isMine,
                                    isFollowing = isFollowing,
                                    isLiked = isLiked,
                                    onToggleFollow = { onToggleFollow(post.authorId, isFollowing) },
                                    onToggleLike = { onToggleLike(post.id) },
                                    onOpenComments = {
                                        commentPost = post
                                        onOpenComments(post.id)
                                    },
                                    onShare = {
                                        val intent = Intent(Intent.ACTION_SEND).apply {
                                            type = "text/plain"
                                            putExtra(Intent.EXTRA_TEXT, "${post.authorName} sur Afro Connect AI :\n\n${post.content}")
                                        }
                                        context.startActivity(Intent.createChooser(intent, "Partager la publication"))
                                    },
                                    onDelete = { onDeletePublication(post.id) },
                                    onReport = { reportingPost = post },
                                    onGift = {
                                        onGiftPost(
                                            GiftTarget(
                                                recipientId = post.authorId,
                                                recipientName = post.authorName,
                                                contextType = "POST",
                                                contextId = post.id
                                            )
                                        )
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = { showComposer = true },
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
                .testTag("feed_new_post_fab")
        ) {
            Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = "Créer une publication"
            )
        }
    }

    if (showComposer) {
        PostComposerDialog(
            aiDraftLoading = aiDraftLoading,
            onGenerateAiDraft = onGenerateAiDraft,
            onPublish = { content, category, tags ->
                onCreatePublication(currentUserName, currentUserHeadline, content, category, tags) {
                    showComposer = false
                }
            },
            onDismiss = { showComposer = false }
        )
    }

    if (commentPost != null) {
        CommentsDialog(
            post = commentPost!!,
            commentsState = commentsState,
            onAddComment = { text, onDone ->
                onAddComment(commentPost!!.id, currentUserName, text, onDone)
            },
            onDismiss = {
                commentPost = null
                onOpenComments(null)
            }
        )
    }

    if (reportingPost != null) {
        ReportDialog(
            title = "Signaler cette publication",
            onSubmit = { reason ->
                onReportPost(reportingPost!!.id, reason)
                reportingPost = null
            },
            onDismiss = { reportingPost = null }
        )
    }
}

@Composable
private fun PublicationCard(
    post: Publication,
    authorPhotoData: String,
    authorAvatarKey: String,
    isMine: Boolean,
    isFollowing: Boolean,
    isLiked: Boolean,
    onToggleFollow: () -> Unit,
    onToggleLike: () -> Unit,
    onOpenComments: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit,
    onReport: () -> Unit,
    onGift: () -> Unit
) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("publication_card_${post.id}")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                UserAvatar(
                    displayName = post.authorName,
                    photoData = authorPhotoData,
                    avatarKey = authorAvatarKey,
                    size = 42.dp
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = post.authorName,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (post.authorHeadline.isNotBlank()) {
                        Text(
                            text = post.authorHeadline,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                if (!isMine) {
                    TextButton(
                        onClick = onToggleFollow,
                        modifier = Modifier.testTag("post_follow_${post.id}")
                    ) {
                        Text(if (isFollowing) "Abonné" else "S'abonner")
                    }
                }
            }

            SectorBadge(Sector.fromApi(post.category))

            Text(
                text = post.content,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )

            if (post.tags.isNotEmpty()) {
                Text(
                    text = post.tags.joinToString(" ") { "#$it" },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onToggleLike,
                        modifier = Modifier.testTag("like_post_${post.id}")
                    ) {
                        Icon(
                            imageVector = if (isLiked) Icons.Rounded.Favorite else Icons.Outlined.FavoriteBorder,
                            contentDescription = "Aimer la publication",
                            tint = if (isLiked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Text(
                        text = post.likesCount.toString(),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    IconButton(
                        onClick = onOpenComments,
                        modifier = Modifier.testTag("comment_post_${post.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ChatBubbleOutline,
                            contentDescription = "Commentaires",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Text(
                        text = post.commentsCount.toString(),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (!isMine) {
                        IconButton(
                            onClick = onGift,
                            modifier = Modifier.testTag("gift_post_${post.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CardGiftcard,
                                contentDescription = "Offrir un cadeau",
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    IconButton(onClick = onShare) {
                        Icon(
                            imageVector = Icons.Rounded.Share,
                            contentDescription = "Partager",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    if (isMine) {
                        IconButton(onClick = onDelete) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = "Supprimer",
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    } else {
                        IconButton(onClick = onReport) {
                            Icon(
                                imageVector = Icons.Rounded.Flag,
                                contentDescription = "Signaler",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PostComposerDialog(
    aiDraftLoading: Boolean,
    onGenerateAiDraft: (String, Sector, (String) -> Unit) -> Unit,
    onPublish: (String, Sector, String) -> Unit,
    onDismiss: () -> Unit
) {
    var content by remember { mutableStateOf("") }
    var tagsRaw by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(Sector.TECH) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Nouvelle publication") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = content,
                    onValueChange = { if (it.length <= 1500) content = it },
                    label = { Text("Exprimez-vous ou décrivez un sujet") },
                    placeholder = { Text("Actualité, opportunité, recherche de co-fondateur...") },
                    minLines = 4,
                    maxLines = 7,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("composer_content_input")
                )
                TextButton(
                    onClick = {
                        onGenerateAiDraft(content, category) { generated ->
                            content = generated.take(1500)
                        }
                    },
                    enabled = !aiDraftLoading && content.trim().length >= 3,
                    modifier = Modifier.testTag("composer_ai_draft_button")
                ) {
                    if (aiDraftLoading) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        Spacer(modifier = Modifier.width(8.dp))
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                    }
                    Text("Améliorer / rédiger avec l'IA")
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(Sector.entries) { item ->
                        FilterChip(
                            selected = category == item,
                            onClick = { category = item },
                            label = { Text(item.labelFr) }
                        )
                    }
                }
                OutlinedTextField(
                    value = tagsRaw,
                    onValueChange = { tagsRaw = it },
                    label = { Text("Hashtags (séparés par des virgules)") },
                    placeholder = { Text("IA, Startup, Afrique") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onPublish(content, category, tagsRaw) },
                enabled = content.trim().length >= 2 && !aiDraftLoading,
                modifier = Modifier.testTag("composer_publish_button")
            ) {
                Text("Publier")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Annuler")
            }
        }
    )
}

@Composable
private fun CommentsDialog(
    post: Publication,
    commentsState: UiState<List<PostComment>>,
    onAddComment: (String, () -> Unit) -> Unit,
    onDismiss: () -> Unit
) {
    var draft by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Commentaires (${post.commentsCount})") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                when (commentsState) {
                    is UiState.Loading -> CircularProgressIndicator(modifier = Modifier.size(24.dp))
                    is UiState.Error -> Text(commentsState.message, color = MaterialTheme.colorScheme.error)
                    is UiState.Success -> {
                        if (commentsState.data.isEmpty()) {
                            Text(
                                "Soyez le premier à commenter.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            Column(
                                modifier = Modifier
                                    .height(220.dp)
                                    .verticalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                commentsState.data.forEach { comment ->
                                    Surface(
                                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(modifier = Modifier.padding(10.dp)) {
                                            Text(
                                                text = comment.authorName,
                                                style = MaterialTheme.typography.labelLarge
                                            )
                                            Text(
                                                text = comment.text,
                                                style = MaterialTheme.typography.bodySmall
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedTextField(
                        value = draft,
                        onValueChange = { if (it.length <= 600) draft = it },
                        placeholder = { Text("Écrire un commentaire...") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = {
                            if (draft.isNotBlank()) {
                                onAddComment(draft) { draft = "" }
                            }
                        },
                        enabled = draft.isNotBlank()
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Send,
                            contentDescription = "Envoyer"
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Fermer") }
        }
    )
}

@Composable
fun ReportDialog(
    title: String,
    onSubmit: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var reason by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = reason,
                onValueChange = { if (it.length <= 300) reason = it },
                label = { Text("Motif du signalement") },
                placeholder = { Text("Spam, contenu inapproprié, harcèlement...") },
                minLines = 2,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            Button(
                onClick = { onSubmit(reason) },
                enabled = reason.trim().length >= 3
            ) {
                Text("Envoyer")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Annuler") }
        }
    )
}
