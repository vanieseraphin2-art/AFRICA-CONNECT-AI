package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BusinessCenter
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.DynamicFeed
import androidx.compose.material.icons.rounded.FolderCopy
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.PersonAddAlt1
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.WorkOutline
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ChatMessage
import com.example.data.ChatMode
import com.example.data.ProjectCard
import com.example.data.ProjectStatus
import com.example.data.Sector
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.ui.components.AfroBrandMark
import com.example.ui.components.CoilDrawableImage
import com.example.ui.components.UserAvatar
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.MetricCard
import com.example.ui.components.SectorBadge
import com.example.ui.components.StatusPill

@Composable
fun HomeScreen(
    displayName: String,
    profileState: UiState<UserProfile?>,
    projectsState: UiState<List<ProjectCard>>,
    chatsState: UiState<List<ChatMessage>>,
    followersCount: Int,
    followingCount: Int,
    postsCount: Int,
    activeLivesCount: Int,
    coinsBalance: Long,
    onOpenFeed: () -> Unit,
    onOpenNewPost: () -> Unit,
    onOpenLive: () -> Unit,
    onOpenStartLive: () -> Unit,
    onOpenNetwork: () -> Unit,
    onOpenMonetization: () -> Unit,
    onOpenAssistantMode: (ChatMode) -> Unit,
    onOpenProjects: () -> Unit,
    onOpenAiProjectGenerator: () -> Unit,
    modifier: Modifier = Modifier
) {
    val profile = (profileState as? UiState.Success)?.data
    val firstName = (profile?.displayName?.ifBlank { displayName } ?: displayName)
        .substringBefore(" ")
        .ifBlank { "Créateur" }
    val projects = (projectsState as? UiState.Success)?.data.orEmpty()
    val chatsCount = (chatsState as? UiState.Success)?.data?.size ?: 0

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Greeting header
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                UserAvatar(
                    displayName = profile?.displayName?.ifBlank { displayName } ?: displayName,
                    photoData = profile?.photoData.orEmpty(),
                    avatarKey = profile?.avatarKey.orEmpty(),
                    size = 46.dp,
                    contentDescription = "Votre photo de profil"
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Bonjour, $firstName",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = profile?.headline?.takeIf { it.isNotBlank() }
                            ?: "Communauté panafricaine • $chatsCount échanges IA",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // Social & Community Spaces — immediately visible above the fold
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Espace Communauté",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    CommunityShortcutCard(
                        title = "Publications",
                        subtitle = "$postsCount post(s) • Fil & IA",
                        icon = Icons.Rounded.DynamicFeed,
                        accentColor = MaterialTheme.colorScheme.primaryContainer,
                        onAccentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        badgeText = null,
                        onClick = onOpenFeed,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("home_shortcut_feed")
                    )
                    CommunityShortcutCard(
                        title = "Salons Live",
                        subtitle = if (activeLivesCount > 0) "$activeLivesCount en direct maintenant" else "Chat & Q&A direct",
                        icon = Icons.Rounded.LiveTv,
                        accentColor = if (activeLivesCount > 0) MaterialTheme.colorScheme.errorContainer
                        else MaterialTheme.colorScheme.tertiaryContainer,
                        onAccentColor = if (activeLivesCount > 0) MaterialTheme.colorScheme.onErrorContainer
                        else MaterialTheme.colorScheme.onTertiaryContainer,
                        badgeText = if (activeLivesCount > 0) "DIRECT" else null,
                        onClick = onOpenLive,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("home_shortcut_live")
                    )
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    CommunityShortcutCard(
                        title = "Abonnés & Réseau",
                        subtitle = "$followersCount abonné(s) • $followingCount suivi(s)",
                        icon = Icons.Rounded.Groups,
                        accentColor = MaterialTheme.colorScheme.secondaryContainer,
                        onAccentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        badgeText = null,
                        onClick = onOpenNetwork,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("home_shortcut_network")
                    )
                    CommunityShortcutCard(
                        title = "Mes Projets",
                        subtitle = "${projects.size} projet(s) cloud",
                        icon = Icons.Rounded.FolderCopy,
                        accentColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                        onAccentColor = MaterialTheme.colorScheme.onSurface,
                        badgeText = null,
                        onClick = onOpenProjects,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("home_shortcut_projects")
                    )
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    FilledTonalButton(
                        onClick = onOpenNewPost,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("home_quick_new_post")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DynamicFeed,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Publier", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Button(
                        onClick = onOpenStartLive,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("home_quick_start_live")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.LiveTv,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Lancer Live", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onOpenMonetization)
                        .testTag("home_shortcut_monetization")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.padding(14.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(MaterialTheme.colorScheme.primary),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CardGiftcard,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "Cadeaux & Monétisation",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer
                                )
                                Text(
                                    text = "Portefeuille, cadeaux virtuels & revenus créateur",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.85f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(100.dp)
                        ) {
                            Text(
                                text = "$coinsBalance 🪙",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                }
            }
        }

        // Live Social Metrics Row
        item {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                MetricCard(
                    label = "Abonnés",
                    value = followersCount.toString(),
                    icon = Icons.Rounded.Groups,
                    modifier = Modifier
                        .weight(1f)
                        .clickable(onClick = onOpenNetwork)
                        .testTag("home_metric_followers")
                )
                MetricCard(
                    label = "Abonnements",
                    value = followingCount.toString(),
                    icon = Icons.Rounded.PersonAddAlt1,
                    modifier = Modifier
                        .weight(1f)
                        .clickable(onClick = onOpenNetwork)
                        .testTag("home_metric_following")
                )
                MetricCard(
                    label = "Posts",
                    value = postsCount.toString(),
                    icon = Icons.Rounded.DynamicFeed,
                    modifier = Modifier
                        .weight(1f)
                        .clickable(onClick = onOpenFeed)
                        .testTag("home_metric_posts")
                )
                MetricCard(
                    label = "Lives",
                    value = activeLivesCount.toString(),
                    icon = Icons.Rounded.LiveTv,
                    modifier = Modifier
                        .weight(1f)
                        .clickable(onClick = onOpenLive)
                        .testTag("home_metric_lives")
                )
            }
        }

        // Hero Banner
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .clip(MaterialTheme.shapes.large)
                    .clickable(onClick = onOpenAiProjectGenerator)
                    .testTag("home_hero_banner")
            ) {
                CoilDrawableImage(
                    drawableRes = R.drawable.img_hub_banner,
                    contentDescription = stringResource(R.string.cd_hub_banner),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.Black.copy(alpha = 0.12f),
                                    Color.Black.copy(alpha = 0.80f)
                                )
                            )
                        )
                )
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.secondary,
                        shape = RoundedCornerShape(100.dp)
                    ) {
                        Text(
                            text = "STUDIO IA PANAFRICAIN",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSecondary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                    Text(
                        text = "Structurez votre prochain projet en quelques secondes",
                        style = MaterialTheme.typography.titleLarge,
                        color = Color.White
                    )
                    Button(
                        onClick = onOpenAiProjectGenerator,
                        modifier = Modifier.testTag("home_generate_plan_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Générer un plan IA")
                    }
                }
            }
        }

        // Quick AI Assistants Grid
        item {
            Text(
                text = "Modes de l'Assistant IA",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(modifier = Modifier.height(10.dp))
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    QuickModeCard(
                        title = "Business & Pitch",
                        subtitle = "Stratégie & levée",
                        icon = Icons.Rounded.BusinessCenter,
                        onClick = { onOpenAssistantMode(ChatMode.BUSINESS) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("quick_mode_business")
                    )
                    QuickModeCard(
                        title = "Carrière & CV",
                        subtitle = "Entretiens & bourses",
                        icon = Icons.Rounded.WorkOutline,
                        onClick = { onOpenAssistantMode(ChatMode.CAREER) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("quick_mode_career")
                    )
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    QuickModeCard(
                        title = "Langues & Culture",
                        subtitle = "FR, EN, SW, WO, LN",
                        icon = Icons.Rounded.Translate,
                        onClick = { onOpenAssistantMode(ChatMode.CULTURE) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("quick_mode_culture")
                    )
                    QuickModeCard(
                        title = "Assistant Libre",
                        subtitle = "Texte & photo IA",
                        icon = Icons.Rounded.AutoAwesome,
                        onClick = { onOpenAssistantMode(ChatMode.GENERAL) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("quick_mode_general")
                    )
                }
            }
        }

        // Recent projects header
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Vos projets récents",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
                FilledTonalButton(
                    onClick = onOpenProjects,
                    modifier = Modifier.testTag("home_see_all_projects_button")
                ) {
                    Text("Voir tout")
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }

        when (projectsState) {
            is UiState.Loading -> {
                item {
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Synchronisation de vos projets...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(20.dp)
                        )
                    }
                }
            }
            is UiState.Error -> {
                item {
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = projectsState.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            }
            is UiState.Success -> {
                if (projects.isEmpty()) {
                    item {
                        EmptyStatePanel(
                            title = "Aucun projet enregistré",
                            description = "Créez votre première fiche de projet manuellement ou demandez à l'IA de structurer votre idée.",
                            action = {
                                Button(
                                    onClick = onOpenAiProjectGenerator,
                                    modifier = Modifier.testTag("home_empty_create_button")
                                ) {
                                    Text("Lancer le générateur IA")
                                }
                            }
                        )
                    }
                } else {
                    items(projects.take(3), key = { it.id }) { project ->
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(onClick = onOpenProjects)
                                .testTag("home_recent_project_${project.id}")
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    SectorBadge(Sector.fromApi(project.category))
                                    StatusPill(ProjectStatus.fromApi(project.status))
                                }
                                Text(
                                    text = project.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = project.summary,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(12.dp)) }
    }
}

@Composable
private fun QuickModeCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier.clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.secondaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.size(20.dp)
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun CommunityShortcutCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accentColor: Color,
    onAccentColor: Color,
    badgeText: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier.clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(accentColor),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = onAccentColor,
                        modifier = Modifier.size(22.dp)
                    )
                }
                if (!badgeText.isNullOrBlank()) {
                    Surface(
                        color = MaterialTheme.colorScheme.error,
                        shape = RoundedCornerShape(100.dp)
                    ) {
                        Text(
                            text = badgeText,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onError,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

