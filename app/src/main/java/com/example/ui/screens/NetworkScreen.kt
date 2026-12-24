package com.example.ui.screens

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.FollowRelation
import com.example.data.GiftTarget
import com.example.data.PublicProfile
import com.example.data.Sector
import com.example.data.UiState
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.SectorBadge
import com.example.ui.components.UserAvatar

@Composable
fun NetworkScreen(
    currentUserId: String,
    profilesState: UiState<List<PublicProfile>>,
    followersState: UiState<List<FollowRelation>>,
    followingState: UiState<List<FollowRelation>>,
    onToggleFollow: (String, Boolean) -> Unit,
    onGiftCreator: (GiftTarget) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Découvrir, 1 = Abonnés, 2 = Abonnements
    var query by remember { mutableStateOf("") }
    var sectorFilter by remember { mutableStateOf<Sector?>(null) }

    val allProfiles = (profilesState as? UiState.Success)?.data.orEmpty()
    val followerIds = remember(followersState) {
        (followersState as? UiState.Success)?.data?.map { it.followerId }?.toSet().orEmpty()
    }
    val followingIds = remember(followingState) {
        (followingState as? UiState.Success)?.data?.map { it.targetId }?.toSet().orEmpty()
    }

    val filteredProfiles = remember(allProfiles, selectedTab, query, sectorFilter, followerIds, followingIds, currentUserId) {
        val base = when (selectedTab) {
            1 -> allProfiles.filter { it.userId in followerIds }
            2 -> allProfiles.filter { it.userId in followingIds }
            else -> allProfiles.filter { it.userId != currentUserId }
        }
        val q = query.trim().lowercase()
        base.filter { profile ->
            val matchesSector = sectorFilter == null || profile.sector == sectorFilter?.apiValue
            val matchesQuery = q.isEmpty() ||
                profile.displayName.lowercase().contains(q) ||
                profile.headline.lowercase().contains(q) ||
                profile.country.lowercase().contains(q)
            matchesSector && matchesQuery
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            Text(
                text = "Réseau & Abonnés",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = "${followerIds.size} abonné(s) • ${followingIds.size} abonnement(s)",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.secondary
            )
        }

        PrimaryTabRow(selectedTabIndex = selectedTab) {
            Tab(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                text = { Text("Découvrir") },
                modifier = Modifier.testTag("network_tab_discover")
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                text = { Text("Abonnés (${followerIds.size})") },
                modifier = Modifier.testTag("network_tab_followers")
            )
            Tab(
                selected = selectedTab == 2,
                onClick = { selectedTab = 2 },
                text = { Text("Abonnements (${followingIds.size})") },
                modifier = Modifier.testTag("network_tab_following")
            )
        }

        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text("Rechercher un talent, ville ou métier...") },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp)
                .testTag("network_search_input")
        )

        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item {
                FilterChip(
                    selected = sectorFilter == null,
                    onClick = { sectorFilter = null },
                    label = { Text("Tous") }
                )
            }
            items(Sector.entries) { sector ->
                FilterChip(
                    selected = sectorFilter == sector,
                    onClick = { sectorFilter = if (sectorFilter == sector) null else sector },
                    label = { Text(sector.labelFr) }
                )
            }
        }

        when (profilesState) {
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
                            text = profilesState.message,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            }
            is UiState.Success -> {
                if (filteredProfiles.isEmpty()) {
                    Box(Modifier.fillMaxSize().padding(16.dp)) {
                        EmptyStatePanel(
                            title = when (selectedTab) {
                                1 -> "Aucun abonné pour le moment"
                                2 -> "Aucun abonnement pour le moment"
                                else -> "Aucun autre profil trouvé"
                            },
                            description = when (selectedTab) {
                                1 -> "Partagez des publications ou animez un salon Live pour attirer vos premiers abonnés."
                                2 -> "Explorez l'onglet Découvrir pour suivre des talents et entrepreneurs."
                                else -> "Dès que de nouveaux membres se connectent, leurs profils apparaîtront ici."
                            },
                            icon = Icons.Rounded.Group
                        )
                    }
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(filteredProfiles, key = { it.userId }) { profile ->
                            val isFollowing = profile.userId in followingIds
                            CreatorProfileCard(
                                profile = profile,
                                isFollowing = isFollowing,
                                onToggleFollow = { onToggleFollow(profile.userId, isFollowing) },
                                onGift = {
                                    onGiftCreator(
                                        GiftTarget(
                                            recipientId = profile.userId,
                                            recipientName = profile.displayName,
                                            contextType = "PROFILE",
                                            contextId = profile.userId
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
}

@Composable
private fun CreatorProfileCard(
    profile: PublicProfile,
    isFollowing: Boolean,
    onToggleFollow: () -> Unit,
    onGift: () -> Unit
) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("creator_card_${profile.userId}")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(14.dp)
        ) {
            UserAvatar(
                displayName = profile.displayName,
                photoData = profile.photoData,
                avatarKey = profile.avatarKey,
                size = 48.dp
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = profile.displayName,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val meta = listOf(profile.headline, profile.country).filter { it.isNotBlank() }.joinToString(" • ")
                if (meta.isNotBlank()) {
                    Text(
                        text = meta,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SectorBadge(Sector.fromApi(profile.sector))
                    Text(
                        text = "${profile.followersCount} abonnés",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Spacer(modifier = Modifier.width(4.dp))
            IconButton(
                onClick = onGift,
                modifier = Modifier.testTag("gift_creator_${profile.userId}")
            ) {
                Icon(
                    imageVector = Icons.Rounded.CardGiftcard,
                    contentDescription = "Envoyer un cadeau",
                    tint = MaterialTheme.colorScheme.secondary
                )
            }
            if (isFollowing) {
                OutlinedButton(
                    onClick = onToggleFollow,
                    modifier = Modifier.testTag("follow_toggle_${profile.userId}")
                ) {
                    Text("Abonné")
                }
            } else {
                Button(
                    onClick = onToggleFollow,
                    modifier = Modifier.testTag("follow_toggle_${profile.userId}")
                ) {
                    Text("Suivre")
                }
            }
        }
    }
}
