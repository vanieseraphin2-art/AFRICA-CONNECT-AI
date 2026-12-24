package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.StopCircle
import androidx.compose.material.icons.rounded.VideoCall
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.GiftTarget
import com.example.data.LiveCameraFrame
import com.example.data.LiveMessage
import com.example.data.LiveRoom
import com.example.data.LiveStatus
import com.example.data.PublicProfile
import com.example.data.Sector
import com.example.data.UiState
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.HostLiveCameraStage
import com.example.ui.components.SectorBadge
import com.example.ui.components.UserAvatar
import com.example.ui.components.ViewerLiveCameraStage

private val QUICK_REACTIONS = listOf("👏", "🔥", "❤️", "🚀")

@Composable
fun LiveScreen(
    currentUserId: String,
    currentUserName: String,
    profilesById: Map<String, PublicProfile>,
    liveRoomsState: UiState<List<LiveRoom>>,
    activeRoomId: String?,
    activeRoomMessages: UiState<List<LiveMessage>>,
    activeRoomFrame: LiveCameraFrame?,
    liveSummary: String?,
    liveSummaryLoading: Boolean,
    openCreateInitially: Boolean,
    onConsumedInitialCreate: () -> Unit,
    onCreateRoom: (String, String, Sector, Boolean, Boolean, (String) -> Unit) -> Unit,
    onEnterRoom: (String, Boolean) -> Unit,
    onLeaveRoom: (Boolean) -> Unit,
    onUpdateRoomStatus: (String, LiveStatus) -> Unit,
    onUpdateCameraState: (String, Boolean, String) -> Unit,
    onPublishCameraFrame: (String, String, String, Boolean) -> Unit,
    onClearCameraFrame: (String) -> Unit,
    onSendLiveMessage: (String, String, String) -> Unit,
    onSummarizeLive: (String) -> Unit,
    onClearSummary: () -> Unit,
    onReportRoom: (String, String) -> Unit,
    onGiftHost: (GiftTarget) -> Unit,
    modifier: Modifier = Modifier
) {
    var statusFilter by remember { mutableStateOf<LiveStatus?>(null) }
    var showCreateDialog by remember { mutableStateOf(openCreateInitially) }
    var reportingRoom by remember { mutableStateOf<LiveRoom?>(null) }

    LaunchedEffect(openCreateInitially) {
        if (openCreateInitially) {
            showCreateDialog = true
            onConsumedInitialCreate()
        }
    }

    val allRooms = (liveRoomsState as? UiState.Success)?.data.orEmpty()
    val activeRoom = remember(allRooms, activeRoomId) {
        allRooms.firstOrNull { it.id == activeRoomId }
    }

    if (activeRoom != null) {
        val isHost = activeRoom.hostId == currentUserId
        val hostProfile = profilesById[activeRoom.hostId]
        BackHandler { onLeaveRoom(isHost) }
        LiveRoomView(
            room = activeRoom,
            hostPhotoData = hostProfile?.photoData.orEmpty(),
            hostAvatarKey = hostProfile?.avatarKey.orEmpty(),
            isHost = isHost,
            messagesState = activeRoomMessages,
            liveFrame = activeRoomFrame,
            liveSummary = liveSummary,
            liveSummaryLoading = liveSummaryLoading,
            onBack = { onLeaveRoom(isHost) },
            onToggleStatus = { target -> onUpdateRoomStatus(activeRoom.id, target) },
            onUpdateCameraState = { enabled, facing ->
                onUpdateCameraState(activeRoom.id, enabled, facing)
            },
            onPublishCameraFrame = { frameData, facing, active ->
                onPublishCameraFrame(activeRoom.id, frameData, facing, active)
            },
            onClearCameraFrame = { onClearCameraFrame(activeRoom.id) },
            onSendMessage = { text, kind -> onSendLiveMessage(activeRoom.id, text, kind) },
            onSummarize = { onSummarizeLive(activeRoom.title) },
            onClearSummary = onClearSummary,
            onReport = { reportingRoom = activeRoom },
            onGift = {
                onGiftHost(
                    GiftTarget(
                        recipientId = activeRoom.hostId,
                        recipientName = activeRoom.hostName,
                        contextType = "LIVE",
                        contextId = activeRoom.id
                    )
                )
            },
            modifier = modifier
        )
    } else {
        val filtered = remember(allRooms, statusFilter) {
            if (statusFilter == null) allRooms
            else allRooms.filter { it.status == statusFilter?.apiValue }
        }

        Box(modifier = modifier.fillMaxSize()) {
            Column(modifier = Modifier.fillMaxSize()) {
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                    Text(
                        text = "Salons Live en direct",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Caméra en direct, chat temps réel, cadeaux et résumé IA.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    item {
                        FilterChip(
                            selected = statusFilter == null,
                            onClick = { statusFilter = null },
                            label = { Text("Tous") }
                        )
                    }
                    items(LiveStatus.entries) { status ->
                        FilterChip(
                            selected = statusFilter == status,
                            onClick = { statusFilter = if (statusFilter == status) null else status },
                            label = { Text(status.labelFr) }
                        )
                    }
                }

                when (liveRoomsState) {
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
                                    text = liveRoomsState.message,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.padding(16.dp)
                                )
                            }
                        }
                    }
                    is UiState.Success -> {
                        if (filtered.isEmpty()) {
                            Box(Modifier.fillMaxSize().padding(16.dp)) {
                                EmptyStatePanel(
                                    title = "Aucun salon Live actif",
                                    description = "Lancez un salon communautaire en direct pour discuter avec vos abonnés et répondre aux questions en temps réel.",
                                    icon = Icons.Rounded.LiveTv,
                                    action = {
                                        Button(
                                            onClick = { showCreateDialog = true },
                                            modifier = Modifier.testTag("live_empty_start_button")
                                        ) {
                                            Text("Démarrer un Live")
                                        }
                                    }
                                )
                            }
                        } else {
                            LazyColumn(
                                contentPadding = PaddingValues(
                                    start = 16.dp,
                                    end = 16.dp,
                                    top = 10.dp,
                                    bottom = 92.dp
                                ),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.fillMaxSize()
                            ) {
                                items(filtered, key = { it.id }) { room ->
                                    val hostProfile = profilesById[room.hostId]
                                    LiveRoomCard(
                                        room = room,
                                        hostPhotoData = hostProfile?.photoData.orEmpty(),
                                        hostAvatarKey = hostProfile?.avatarKey.orEmpty(),
                                        isHost = room.hostId == currentUserId,
                                        onJoin = { onEnterRoom(room.id, room.hostId == currentUserId) }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            FloatingActionButton(
                onClick = { showCreateDialog = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(16.dp)
                    .testTag("live_create_fab")
            ) {
                Icon(
                    imageVector = Icons.Rounded.VideoCall,
                    contentDescription = "Démarrer un Live"
                )
            }
        }
    }

    if (showCreateDialog) {
        CreateLiveDialog(
            onCreate = { title, topic, sector, startNow, cameraOn ->
                onCreateRoom(title, topic, sector, startNow, cameraOn) { roomId ->
                    showCreateDialog = false
                    onEnterRoom(roomId, true)
                }
            },
            onDismiss = { showCreateDialog = false }
        )
    }

    if (reportingRoom != null) {
        ReportDialog(
            title = "Signaler ce salon Live",
            onSubmit = { reason ->
                onReportRoom(reportingRoom!!.id, reason)
                reportingRoom = null
            },
            onDismiss = { reportingRoom = null }
        )
    }
}

@Composable
private fun LiveRoomCard(
    room: LiveRoom,
    hostPhotoData: String,
    hostAvatarKey: String,
    isHost: Boolean,
    onJoin: () -> Unit
) {
    val status = LiveStatus.fromApi(room.status)
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onJoin)
            .testTag("live_room_card_${room.id}")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        color = when (status) {
                            LiveStatus.LIVE -> MaterialTheme.colorScheme.error
                            LiveStatus.SCHEDULED -> MaterialTheme.colorScheme.secondaryContainer
                            LiveStatus.ENDED -> MaterialTheme.colorScheme.surfaceContainerHighest
                        },
                        shape = RoundedCornerShape(100.dp)
                    ) {
                        Text(
                            text = if (status == LiveStatus.LIVE) "● EN DIRECT" else status.labelFr.uppercase(),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = when (status) {
                                LiveStatus.LIVE -> MaterialTheme.colorScheme.onError
                                LiveStatus.SCHEDULED -> MaterialTheme.colorScheme.onSecondaryContainer
                                LiveStatus.ENDED -> MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                    SectorBadge(Sector.fromApi(room.category))
                    if (room.cameraEnabled && status == LiveStatus.LIVE) {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = RoundedCornerShape(100.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Videocam,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(13.dp)
                                )
                                Spacer(modifier = Modifier.width(3.dp))
                                Text(
                                    text = stringResource(R.string.live_camera_badge),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.People,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = room.viewersCount.toString(),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Text(
                text = room.title,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = room.topic,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    UserAvatar(
                        displayName = room.hostName,
                        photoData = hostPhotoData,
                        avatarKey = hostAvatarKey,
                        size = 30.dp
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Hôte : ${room.hostName}${if (isHost) " (vous)" else ""}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
                FilledTonalButton(onClick = onJoin) {
                    Text(if (status == LiveStatus.LIVE) "Rejoindre" else "Ouvrir")
                }
            }
        }
    }
}

@Composable
private fun LiveRoomView(
    room: LiveRoom,
    hostPhotoData: String,
    hostAvatarKey: String,
    isHost: Boolean,
    messagesState: UiState<List<LiveMessage>>,
    liveFrame: LiveCameraFrame?,
    liveSummary: String?,
    liveSummaryLoading: Boolean,
    onBack: () -> Unit,
    onToggleStatus: (LiveStatus) -> Unit,
    onUpdateCameraState: (Boolean, String) -> Unit,
    onPublishCameraFrame: (String, String, Boolean) -> Unit,
    onClearCameraFrame: () -> Unit,
    onSendMessage: (String, String) -> Unit,
    onSummarize: () -> Unit,
    onClearSummary: () -> Unit,
    onReport: () -> Unit,
    onGift: () -> Unit,
    modifier: Modifier = Modifier
) {
    var draft by remember { mutableStateOf("") }
    val status = LiveStatus.fromApi(room.status)
    val messages = (messagesState as? UiState.Success)?.data.orEmpty()
    val listState = rememberLazyListState()

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.size - 1)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .imePadding()
    ) {
        // Room header
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Retour")
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = room.title,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1
                        )
                        Text(
                            text = "${status.labelFr} • ${room.viewersCount} présents • ${room.reactionsCount} réactions",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = onSummarize, enabled = !liveSummaryLoading) {
                        if (liveSummaryLoading) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = "Résumé IA du Live",
                                tint = MaterialTheme.colorScheme.secondary
                            )
                        }
                    }
                    if (!isHost) {
                        IconButton(
                            onClick = onGift,
                            modifier = Modifier.testTag("live_send_gift_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CardGiftcard,
                                contentDescription = "Offrir un cadeau à l'hôte",
                                tint = MaterialTheme.colorScheme.secondary
                            )
                        }
                        IconButton(onClick = onReport) {
                            Icon(Icons.Rounded.Flag, contentDescription = "Signaler")
                        }
                    }
                }
                if (isHost && status != LiveStatus.ENDED) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                    ) {
                        if (status == LiveStatus.SCHEDULED) {
                            Button(onClick = { onToggleStatus(LiveStatus.LIVE) }) {
                                Text("Passer EN DIRECT")
                            }
                        } else {
                            Button(
                                onClick = { onToggleStatus(LiveStatus.ENDED) },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.errorContainer,
                                    contentColor = MaterialTheme.colorScheme.onErrorContainer
                                )
                            ) {
                                Icon(Icons.Rounded.StopCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Terminer le Live")
                            }
                        }
                    }
                }
            }
        }

        // Live camera stage (Host uses real CameraX preview; Viewers see shared live camera snapshot)
        if (isHost) {
            HostLiveCameraStage(
                room = room,
                hostPhotoData = hostPhotoData,
                hostAvatarKey = hostAvatarKey,
                onCameraStateChanged = onUpdateCameraState,
                onPublishFrame = onPublishCameraFrame,
                onClearFrame = onClearCameraFrame
            )
        } else {
            ViewerLiveCameraStage(
                room = room,
                hostPhotoData = hostPhotoData,
                hostAvatarKey = hostAvatarKey,
                liveFrame = liveFrame
            )
        }

        // Messages stream
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.weight(1f).fillMaxWidth()
        ) {
            item {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Sujet : ${room.topic}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }
            items(messages, key = { it.id }) { msg ->
                when (msg.kind) {
                    "GIFT" -> {
                        Surface(
                            color = MaterialTheme.colorScheme.tertiaryContainer,
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CardGiftcard,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "${msg.senderName} ${msg.text}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer
                                )
                            }
                        }
                    }
                    "REACTION" -> {
                        Text(
                            text = "${msg.senderName} a réagi ${msg.text}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                    else -> {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                                Text(
                                    text = msg.senderName,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = msg.text,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                        }
                    }
                }
            }
        }

        // Reaction strip
        Row(
            horizontalArrangement = Arrangement.SpaceEvenly,
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceContainerLowest)
                .padding(vertical = 4.dp)
        ) {
            QUICK_REACTIONS.forEach { emoji ->
                TextButton(
                    onClick = { onSendMessage(emoji, "REACTION") },
                    enabled = status != LiveStatus.ENDED
                ) {
                    Text(emoji, style = MaterialTheme.typography.titleMedium)
                }
            }
        }

        // Chat composer
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(8.dp)
            ) {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { if (it.length <= 400) draft = it },
                    placeholder = {
                        Text(
                            if (status == LiveStatus.ENDED) "Ce Live est terminé"
                            else "Participer au Live..."
                        )
                    },
                    enabled = status != LiveStatus.ENDED,
                    singleLine = true,
                    shape = RoundedCornerShape(22.dp),
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = {
                        if (draft.isNotBlank()) {
                            onSendMessage(draft.trim(), "CHAT")
                            draft = ""
                        }
                    },
                    enabled = status != LiveStatus.ENDED && draft.isNotBlank()
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Send,
                        contentDescription = "Envoyer"
                    )
                }
            }
        }
    }

    if (liveSummary != null) {
        AlertDialog(
            onDismissRequest = onClearSummary,
            title = { Text("Résumé IA du Live") },
            text = { Text(liveSummary, style = MaterialTheme.typography.bodyMedium) },
            confirmButton = {
                TextButton(onClick = onClearSummary) { Text("Fermer") }
            }
        )
    }
}

@Composable
private fun CreateLiveDialog(
    onCreate: (String, String, Sector, Boolean, Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    var title by remember { mutableStateOf("") }
    var topic by remember { mutableStateOf("") }
    var sector by remember { mutableStateOf(Sector.BUSINESS) }
    var startNow by remember { mutableStateOf(true) }
    var enableCamera by remember { mutableStateOf(true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Créer un salon Live") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { if (it.length <= 100) title = it },
                    label = { Text("Titre du Live") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("live_title_input")
                )
                OutlinedTextField(
                    value = topic,
                    onValueChange = { if (it.length <= 300) topic = it },
                    label = { Text("Thème / Programme") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth().testTag("live_topic_input")
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(Sector.entries) { item ->
                        FilterChip(
                            selected = sector == item,
                            onClick = { sector = item },
                            label = { Text(item.labelFr) }
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Démarrer immédiatement", style = MaterialTheme.typography.bodyMedium)
                    Switch(
                        checked = startNow,
                        onCheckedChange = {
                            startNow = it
                            if (!it) enableCamera = false
                        }
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Activer la caméra", style = MaterialTheme.typography.bodyMedium)
                        Text(
                            text = "Aperçu en direct partagé avec les spectateurs.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = enableCamera,
                        onCheckedChange = { enableCamera = it },
                        enabled = startNow,
                        modifier = Modifier.testTag("live_create_camera_switch")
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onCreate(title, topic, sector, startNow, startNow && enableCamera) },
                enabled = title.trim().length >= 3 && topic.trim().length >= 2,
                modifier = Modifier.testTag("live_confirm_create_button")
            ) {
                Text(if (startNow) "Lancer le Live" else "Programmer")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Annuler") }
        }
    )
}
