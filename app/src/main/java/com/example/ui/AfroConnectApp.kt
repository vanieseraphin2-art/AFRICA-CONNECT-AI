package com.example.ui

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.DynamicFeed
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LiveTv
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.DynamicFeed
import androidx.compose.material.icons.rounded.FolderCopy
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.GiftTarget
import com.example.data.LiveStatus
import com.example.data.UiState
import com.example.ui.components.AfroBrandMark
import com.example.ui.components.UserAvatar
import com.example.ui.screens.AssistantScreen
import com.example.ui.screens.FeedScreen
import com.example.ui.screens.GiftPickerDialog
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.LiveScreen
import com.example.ui.screens.MonetizationScreen
import com.example.ui.screens.NetworkScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.ProjectsScreen

enum class AppTab(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    HOME("home", R.string.nav_home, Icons.Rounded.Home, Icons.Outlined.Home),
    FEED("feed", R.string.nav_feed, Icons.Rounded.DynamicFeed, Icons.Outlined.DynamicFeed),
    LIVE("live", R.string.nav_live, Icons.Rounded.LiveTv, Icons.Outlined.LiveTv),
    NETWORK("network", R.string.nav_network, Icons.Rounded.Groups, Icons.Outlined.Groups),
    ASSISTANT("assistant", R.string.nav_assistant, Icons.Rounded.AutoAwesome, Icons.Outlined.AutoAwesome)
}

private enum class SecondaryScreen {
    NONE,
    PROJECTS,
    MONETIZATION,
    PROFILE
}

@Composable
fun AfroConnectApp(
    viewModel: AfroConnectViewModel,
    socialViewModel: SocialViewModel,
    monetizationViewModel: MonetizationViewModel
) {
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val projectsState by viewModel.projectsState.collectAsStateWithLifecycle()
    val chatsState by viewModel.chatsState.collectAsStateWithLifecycle()
    val selectedChatMode by viewModel.selectedChatMode.collectAsStateWithLifecycle()
    val aiStreamState by viewModel.aiStreamState.collectAsStateWithLifecycle()
    val planGeneratorState by viewModel.planGeneratorState.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()

    val publicProfilesState by socialViewModel.publicProfilesState.collectAsStateWithLifecycle()
    val followersState by socialViewModel.followersState.collectAsStateWithLifecycle()
    val followingState by socialViewModel.followingState.collectAsStateWithLifecycle()
    val publicationsState by socialViewModel.publicationsState.collectAsStateWithLifecycle()
    val likedPostIds by socialViewModel.likedPostIds.collectAsStateWithLifecycle()
    val liveRoomsState by socialViewModel.liveRoomsState.collectAsStateWithLifecycle()
    val activePostComments by socialViewModel.activePostComments.collectAsStateWithLifecycle()
    val activeLiveRoomId by socialViewModel.activeLiveRoomId.collectAsStateWithLifecycle()
    val activeLiveMessages by socialViewModel.activeLiveMessages.collectAsStateWithLifecycle()
    val activeLiveFrame by socialViewModel.activeLiveFrame.collectAsStateWithLifecycle()
    val aiDraftLoading by socialViewModel.aiDraftLoading.collectAsStateWithLifecycle()
    val liveSummary by socialViewModel.liveSummary.collectAsStateWithLifecycle()
    val liveSummaryLoading by socialViewModel.liveSummaryLoading.collectAsStateWithLifecycle()

    val currentUserProfile = (profileState as? UiState.Success)?.data
    val currentUserName = currentUserProfile?.displayName?.ifBlank { viewModel.initialDisplayName }
        ?: viewModel.initialDisplayName
    val currentUserHeadline = currentUserProfile?.headline.orEmpty()
    val currentUserPhoto = currentUserProfile?.photoData.orEmpty()
    val currentUserAvatar = currentUserProfile?.avatarKey.orEmpty()
    val profilesById = remember(publicProfilesState) {
        (publicProfilesState as? UiState.Success)?.data?.associateBy { it.userId }.orEmpty()
    }

    val followingIds = remember(followingState) {
        (followingState as? UiState.Success)?.data?.map { it.targetId }?.toSet().orEmpty()
    }
    val followersCount = (followersState as? UiState.Success)?.data?.size ?: 0
    val followingCount = followingIds.size
    val postsCount = (publicationsState as? UiState.Success)?.data?.size ?: 0
    val activeLivesCount = remember(liveRoomsState) {
        (liveRoomsState as? UiState.Success)?.data?.count { it.status == LiveStatus.LIVE.apiValue } ?: 0
    }

    val walletState by monetizationViewModel.walletState.collectAsStateWithLifecycle()
    val receivedGiftsState by monetizationViewModel.receivedGiftsState.collectAsStateWithLifecycle()
    val sentGiftsState by monetizationViewModel.sentGiftsState.collectAsStateWithLifecycle()
    val payoutRequestsState by monetizationViewModel.payoutRequestsState.collectAsStateWithLifecycle()
    val isSendingGift by monetizationViewModel.isSendingGift.collectAsStateWithLifecycle()
    val isSavingSettings by monetizationViewModel.isSavingSettings.collectAsStateWithLifecycle()
    val coinsBalance = (walletState as? UiState.Success)?.data?.coinsBalance ?: 0L

    var activeGiftTarget by remember { mutableStateOf<GiftTarget?>(null) }

    var currentTab by rememberSaveable { mutableStateOf(AppTab.HOME) }
    var secondaryScreen by rememberSaveable { mutableStateOf(SecondaryScreen.NONE) }
    var openGeneratorOnProjects by remember { mutableStateOf(false) }
    var openPostComposer by remember { mutableStateOf(false) }
    var openCreateLive by remember { mutableStateOf(false) }

    BackHandler(enabled = secondaryScreen != SecondaryScreen.NONE) {
        secondaryScreen = SecondaryScreen.NONE
    }
    BackHandler(enabled = secondaryScreen == SecondaryScreen.NONE && activeLiveRoomId == null && currentTab != AppTab.HOME) {
        currentTab = AppTab.HOME
    }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    LaunchedEffect(socialViewModel) {
        socialViewModel.events.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    LaunchedEffect(monetizationViewModel) {
        monetizationViewModel.events.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.exportJsonEvent.collect { json ->
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = "application/json"
                putExtra(Intent.EXTRA_SUBJECT, "Export Afro Connect AI")
                putExtra(Intent.EXTRA_TEXT, json)
            }
            context.startActivity(Intent.createChooser(sendIntent, "Exporter mes données"))
        }
    }

    val hideBottomChrome = secondaryScreen == SecondaryScreen.NONE && currentTab == AppTab.LIVE && activeLiveRoomId != null

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            containerColor = MaterialTheme.colorScheme.background,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (!useNavRail && !hideBottomChrome) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                    ) {
                        AppTab.entries.forEach { tab ->
                            val selected = secondaryScreen == SecondaryScreen.NONE && currentTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    secondaryScreen = SecondaryScreen.NONE
                                    currentTab = tab
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes)
                                    )
                                },
                                label = {
                                    Text(
                                        text = stringResource(tab.labelRes),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                modifier = Modifier.testTag("nav_tab_${tab.route}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useNavRail && !hideBottomChrome) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        AppTab.entries.forEach { tab ->
                            val selected = secondaryScreen == SecondaryScreen.NONE && currentTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = {
                                    secondaryScreen = SecondaryScreen.NONE
                                    currentTab = tab
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes)
                                    )
                                },
                                label = { Text(stringResource(tab.labelRes)) },
                                modifier = Modifier.testTag("rail_tab_${tab.route}")
                            )
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                ) {
                    // Persistent compact utility bar (hidden inside active Live chat room)
                    if (!hideBottomChrome) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerLowest,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                if (secondaryScreen != SecondaryScreen.NONE) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        IconButton(
                                            onClick = { secondaryScreen = SecondaryScreen.NONE },
                                            modifier = Modifier.testTag("topbar_back_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                                contentDescription = stringResource(R.string.cd_back)
                                            )
                                        }
                                        Text(
                                            text = when (secondaryScreen) {
                                                SecondaryScreen.PROJECTS -> stringResource(R.string.nav_projects)
                                                SecondaryScreen.MONETIZATION -> stringResource(R.string.nav_monetization)
                                                else -> stringResource(R.string.nav_profile)
                                            },
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                } else {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(start = 8.dp)
                                    ) {
                                        AfroBrandMark(size = 26.dp)
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = stringResource(R.string.app_name),
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }

                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(
                                        onClick = { secondaryScreen = SecondaryScreen.MONETIZATION },
                                        modifier = Modifier.testTag("topbar_monetization_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.CardGiftcard,
                                            contentDescription = stringResource(R.string.cd_open_monetization),
                                            tint = if (secondaryScreen == SecondaryScreen.MONETIZATION)
                                                MaterialTheme.colorScheme.primary
                                            else
                                                MaterialTheme.colorScheme.secondary
                                        )
                                    }
                                    IconButton(
                                        onClick = { secondaryScreen = SecondaryScreen.PROJECTS },
                                        modifier = Modifier.testTag("topbar_projects_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.FolderCopy,
                                            contentDescription = stringResource(R.string.cd_open_projects),
                                            tint = if (secondaryScreen == SecondaryScreen.PROJECTS)
                                                MaterialTheme.colorScheme.primary
                                            else
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    IconButton(
                                        onClick = { secondaryScreen = SecondaryScreen.PROFILE },
                                        modifier = Modifier.testTag("topbar_profile_button")
                                    ) {
                                        UserAvatar(
                                            displayName = currentUserName,
                                            photoData = currentUserPhoto,
                                            avatarKey = currentUserAvatar,
                                            size = 28.dp,
                                            contentDescription = stringResource(R.string.cd_open_profile)
                                        )
                                    }
                                }
                            }
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .widthIn(max = 780.dp)
                        ) {
                            when (secondaryScreen) {
                                SecondaryScreen.PROJECTS -> ProjectsScreen(
                                    projectsState = projectsState,
                                    planGeneratorState = planGeneratorState,
                                    openGeneratorInitially = openGeneratorOnProjects,
                                    onConsumedInitialGenerator = { openGeneratorOnProjects = false },
                                    onGeneratePlan = viewModel::generateProjectPlan,
                                    onResetGenerator = viewModel::resetPlanGenerator,
                                    onCreateProject = viewModel::createProject,
                                    onUpdateProject = viewModel::updateProject,
                                    onCycleStatus = viewModel::updateProjectStatus,
                                    onDeleteProject = viewModel::deleteProject
                                )
                                SecondaryScreen.MONETIZATION -> MonetizationScreen(
                                    walletState = walletState,
                                    receivedGiftsState = receivedGiftsState,
                                    sentGiftsState = sentGiftsState,
                                    payoutRequestsState = payoutRequestsState,
                                    isSavingSettings = isSavingSettings,
                                    onSaveSettings = monetizationViewModel::saveMonetizationSettings,
                                    onSubmitPayout = { amount, method, handle, onDone ->
                                        monetizationViewModel.submitPayoutRequest(amount, method, handle, onDone)
                                    },
                                    onNotify = monetizationViewModel::notifyMessage
                                )
                                SecondaryScreen.PROFILE -> ProfileScreen(
                                    initialDisplayName = viewModel.initialDisplayName,
                                    profileState = profileState,
                                    isBusy = isBusy,
                                    onSaveProfile = { name, headline, country, sector, bio, photoData, avatarKey ->
                                        viewModel.saveProfile(name, headline, country, sector, bio, photoData, avatarKey)
                                        socialViewModel.syncPublicProfile(name, headline, country, sector, bio, photoData, avatarKey)
                                    },
                                    onRequestDataExport = viewModel::requestDataExport,
                                    onDeleteAllCloudData = viewModel::deleteAllCloudData,
                                    onNotify = viewModel::notifyMessage
                                )
                                SecondaryScreen.NONE -> when (currentTab) {
                                    AppTab.HOME -> HomeScreen(
                                        displayName = viewModel.initialDisplayName,
                                        profileState = profileState,
                                        projectsState = projectsState,
                                        chatsState = chatsState,
                                        followersCount = followersCount,
                                        followingCount = followingCount,
                                        postsCount = postsCount,
                                        activeLivesCount = activeLivesCount,
                                        coinsBalance = coinsBalance,
                                        onOpenFeed = { currentTab = AppTab.FEED },
                                        onOpenNewPost = {
                                            openPostComposer = true
                                            currentTab = AppTab.FEED
                                        },
                                        onOpenLive = { currentTab = AppTab.LIVE },
                                        onOpenStartLive = {
                                            openCreateLive = true
                                            currentTab = AppTab.LIVE
                                        },
                                        onOpenNetwork = { currentTab = AppTab.NETWORK },
                                        onOpenMonetization = { secondaryScreen = SecondaryScreen.MONETIZATION },
                                        onOpenAssistantMode = { mode ->
                                            viewModel.selectChatMode(mode)
                                            currentTab = AppTab.ASSISTANT
                                        },
                                        onOpenProjects = { secondaryScreen = SecondaryScreen.PROJECTS },
                                        onOpenAiProjectGenerator = {
                                            openGeneratorOnProjects = true
                                            secondaryScreen = SecondaryScreen.PROJECTS
                                        }
                                    )
                                    AppTab.FEED -> FeedScreen(
                                        currentUserId = socialViewModel.currentUserId,
                                        currentUserName = currentUserName,
                                        currentUserHeadline = currentUserHeadline,
                                        profilesById = profilesById,
                                        publicationsState = publicationsState,
                                        likedPostIds = likedPostIds,
                                        followingIds = followingIds,
                                        commentsState = activePostComments,
                                        aiDraftLoading = aiDraftLoading,
                                        openComposerInitially = openPostComposer,
                                        onConsumedInitialComposer = { openPostComposer = false },
                                        onToggleLike = socialViewModel::toggleLike,
                                        onToggleFollow = socialViewModel::toggleFollow,
                                        onCreatePublication = socialViewModel::createPublication,
                                        onDeletePublication = socialViewModel::deletePublication,
                                        onOpenComments = socialViewModel::openComments,
                                        onAddComment = socialViewModel::addComment,
                                        onGenerateAiDraft = socialViewModel::generateAiPostDraft,
                                        onReportPost = { postId, reason ->
                                            socialViewModel.submitReport("POST", postId, reason)
                                        },
                                        onGiftPost = { target -> activeGiftTarget = target }
                                    )
                                    AppTab.LIVE -> LiveScreen(
                                        currentUserId = socialViewModel.currentUserId,
                                        currentUserName = currentUserName,
                                        profilesById = profilesById,
                                        liveRoomsState = liveRoomsState,
                                        activeRoomId = activeLiveRoomId,
                                        activeRoomMessages = activeLiveMessages,
                                        activeRoomFrame = activeLiveFrame,
                                        liveSummary = liveSummary,
                                        liveSummaryLoading = liveSummaryLoading,
                                        openCreateInitially = openCreateLive,
                                        onConsumedInitialCreate = { openCreateLive = false },
                                        onCreateRoom = { title, topic, sector, startNow, cameraOn, onCreated ->
                                            socialViewModel.createLiveRoom(
                                                hostName = currentUserName,
                                                title = title,
                                                topic = topic,
                                                category = sector,
                                                startImmediately = startNow,
                                                cameraEnabled = cameraOn,
                                                onCreated = onCreated
                                            )
                                        },
                                        onEnterRoom = socialViewModel::enterLiveRoom,
                                        onLeaveRoom = socialViewModel::leaveLiveRoom,
                                        onUpdateRoomStatus = socialViewModel::updateLiveStatus,
                                        onUpdateCameraState = socialViewModel::updateLiveCameraState,
                                        onPublishCameraFrame = socialViewModel::publishLiveCameraFrame,
                                        onClearCameraFrame = socialViewModel::clearLiveCameraFrame,
                                        onSendLiveMessage = { roomId, text, kind ->
                                            socialViewModel.sendLiveChatMessage(
                                                roomId = roomId,
                                                senderName = currentUserName,
                                                text = text,
                                                kind = kind
                                            )
                                        },
                                        onSummarizeLive = socialViewModel::summarizeActiveLive,
                                        onClearSummary = socialViewModel::clearLiveSummary,
                                        onReportRoom = { roomId, reason ->
                                            socialViewModel.submitReport("LIVE", roomId, reason)
                                        },
                                        onGiftHost = { target -> activeGiftTarget = target }
                                    )
                                    AppTab.NETWORK -> NetworkScreen(
                                        currentUserId = socialViewModel.currentUserId,
                                        profilesState = publicProfilesState,
                                        followersState = followersState,
                                        followingState = followingState,
                                        onToggleFollow = socialViewModel::toggleFollow,
                                        onGiftCreator = { target -> activeGiftTarget = target }
                                    )
                                    AppTab.ASSISTANT -> AssistantScreen(
                                        selectedMode = selectedChatMode,
                                        chatsState = chatsState,
                                        aiStreamState = aiStreamState,
                                        onSelectMode = viewModel::selectChatMode,
                                        onSendMessage = { text, uri ->
                                            viewModel.sendChatMessage(text, uri, context.contentResolver)
                                        },
                                        onClearHistory = viewModel::clearChatHistory,
                                        onDismissError = viewModel::dismissAiError
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    activeGiftTarget?.let { target ->
        GiftPickerDialog(
            target = target,
            coinsBalance = coinsBalance,
            isSending = isSendingGift,
            onSendGift = { gift, note ->
                monetizationViewModel.sendGift(
                    senderName = currentUserName,
                    target = target,
                    gift = gift,
                    note = note
                ) {
                    activeGiftTarget = null
                }
            },
            onDismiss = { activeGiftTarget = null }
        )
    }
}
