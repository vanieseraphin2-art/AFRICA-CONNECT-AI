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
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.MonetizationOn
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.GiftItem
import com.example.data.GiftTarget
import com.example.data.GiftTransaction
import com.example.data.MIN_PAYOUT_COINS
import com.example.data.PLAY_COIN_PACKS
import com.example.data.PayoutMethod
import com.example.data.PayoutRequestRecord
import com.example.data.UiState
import com.example.data.WalletAccount
import com.example.ui.components.EmptyStatePanel

@Composable
fun MonetizationScreen(
    walletState: UiState<WalletAccount?>,
    receivedGiftsState: UiState<List<GiftTransaction>>,
    sentGiftsState: UiState<List<GiftTransaction>>,
    payoutRequestsState: UiState<List<PayoutRequestRecord>>,
    isSavingSettings: Boolean,
    onSaveSettings: (Boolean, String) -> Unit,
    onSubmitPayout: (Long, PayoutMethod, String, () -> Unit) -> Unit,
    onNotify: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val wallet = (walletState as? UiState.Success)?.data
    val receivedGifts = (receivedGiftsState as? UiState.Success)?.data.orEmpty()
    val sentGifts = (sentGiftsState as? UiState.Success)?.data.orEmpty()
    val payoutRequests = (payoutRequestsState as? UiState.Success)?.data.orEmpty()

    val coinsBalance = wallet?.coinsBalance ?: 0L
    val earnedTotal = remember(receivedGifts) { receivedGifts.sumOf { it.amount } }
    val sentTotal = remember(sentGifts) { sentGifts.sumOf { it.amount } }

    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Cadeaux, 1 = Boutique & Pro, 2 = Revenus

    Column(modifier = modifier.fillMaxSize()) {
        // Balance Hero Header
        Surface(
            color = MaterialTheme.colorScheme.primaryContainer,
            shape = RoundedCornerShape(24.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp)
                .testTag("monetization_wallet_card")
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AccountBalanceWallet,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "Portefeuille Jetons",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                            )
                            Text(
                                text = if (walletState is UiState.Loading) "Chargement..." else "$coinsBalance jetons",
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                    Surface(
                        color = MaterialTheme.colorScheme.secondary,
                        shape = RoundedCornerShape(100.dp)
                    ) {
                        Text(
                            text = if (wallet?.tier == "PRO") "PRO" else "BONUS +100",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSecondary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    WalletStatPill(
                        label = "Reçus",
                        value = "$earnedTotal",
                        modifier = Modifier.weight(1f)
                    )
                    WalletStatPill(
                        label = "Envoyés",
                        value = "$sentTotal",
                        modifier = Modifier.weight(1f)
                    )
                    WalletStatPill(
                        label = "Seuil retrait",
                        value = "$MIN_PAYOUT_COINS",
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        PrimaryTabRow(selectedTabIndex = selectedTab) {
            Tab(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                text = { Text("Cadeaux", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                modifier = Modifier.testTag("monetization_tab_gifts")
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                text = { Text("Boutique & Pro", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                modifier = Modifier.testTag("monetization_tab_shop")
            )
            Tab(
                selected = selectedTab == 2,
                onClick = { selectedTab = 2 },
                text = { Text("Revenus", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                modifier = Modifier.testTag("monetization_tab_earnings")
            )
        }

        when (selectedTab) {
            0 -> GiftHistoryTab(
                receivedGifts = receivedGifts,
                sentGifts = sentGifts,
                isLoading = receivedGiftsState is UiState.Loading || sentGiftsState is UiState.Loading
            )
            1 -> ShopAndProTab(onNotify = onNotify)
            2 -> CreatorEarningsTab(
                wallet = wallet,
                earnedTotal = earnedTotal,
                payoutRequests = payoutRequests,
                isSaving = isSavingSettings,
                onSaveSettings = onSaveSettings,
                onSubmitPayout = onSubmitPayout
            )
        }
    }
}

@Composable
private fun WalletStatPill(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.7f),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun GiftHistoryTab(
    receivedGifts: List<GiftTransaction>,
    sentGifts: List<GiftTransaction>,
    isLoading: Boolean
) {
    var showReceived by remember { mutableStateOf(true) }
    val activeList = if (showReceived) receivedGifts else sentGifts

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            FilterChip(
                selected = showReceived,
                onClick = { showReceived = true },
                label = { Text("Reçus (${receivedGifts.size})") },
                modifier = Modifier.testTag("gifts_filter_received")
            )
            FilterChip(
                selected = !showReceived,
                onClick = { showReceived = false },
                label = { Text("Envoyés (${sentGifts.size})") },
                modifier = Modifier.testTag("gifts_filter_sent")
            )
        }

        if (isLoading) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        } else if (activeList.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(16.dp)) {
                EmptyStatePanel(
                    title = if (showReceived) "Aucun cadeau reçu" else "Aucun cadeau envoyé",
                    description = if (showReceived)
                        "Animez des salons Live et publiez du contenu inspirant pour recevoir des cadeaux de la communauté."
                    else
                        "Soutenez vos créateurs préférés depuis le Fil, un salon Live ou l'onglet Réseau.",
                    icon = Icons.Rounded.CardGiftcard
                )
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(activeList, key = { it.id }) { gift ->
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(14.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.secondaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(gift.giftEmoji, style = MaterialTheme.typography.titleLarge)
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = if (showReceived)
                                        "${gift.senderName} → ${gift.giftLabel}"
                                    else
                                        "${gift.giftLabel} → ${gift.recipientName}",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = when (gift.contextType) {
                                        "LIVE" -> "Pendant un salon Live"
                                        "POST" -> "Sur une publication"
                                        else -> "Depuis le profil"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (gift.note.isNotBlank()) {
                                    Text(
                                        text = "« ${gift.note} »",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.secondary
                                    )
                                }
                            }
                            Surface(
                                color = if (showReceived) MaterialTheme.colorScheme.tertiaryContainer
                                else MaterialTheme.colorScheme.surfaceContainerHighest,
                                shape = RoundedCornerShape(100.dp)
                            ) {
                                Text(
                                    text = if (showReceived) "+${gift.amount}" else "-${gift.amount}",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = if (showReceived) MaterialTheme.colorScheme.onTertiaryContainer
                                    else MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ShopAndProTab(onNotify: (String) -> Unit) {
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.secondaryContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.Top,
                    modifier = Modifier.padding(14.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Info,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "Aucun paiement réel n'est débité ici. Les packs de jetons et l'abonnement Pro sont prêts pour activation via Google Play Billing dans la Google Play Console.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
            }
        }

        item {
            Text(
                text = "Catalogue Cadeaux virtuels",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(modifier = Modifier.height(6.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(GiftItem.entries) { gift ->
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                        ) {
                            Text(gift.emoji, style = MaterialTheme.typography.headlineSmall)
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(gift.labelFr, style = MaterialTheme.typography.labelMedium)
                            Text(
                                "${gift.costCoins} jetons",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }

        item {
            Text(
                text = "Packs de jetons (Google Play)",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
        }

        items(PLAY_COIN_PACKS, key = { it.skuId }) { pack ->
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(16.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MonetizationOn,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(pack.title, style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = "${pack.coins} jetons • ${pack.bonusLabel}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    OutlinedButton(
                        onClick = {
                            onNotify("Activez le produit « ${pack.skuId} » dans Google Play Console pour ouvrir le paiement réel.")
                        },
                        modifier = Modifier.testTag("pack_preview_${pack.skuId}")
                    ) {
                        Text(pack.suggestedPrice.substringBefore(" ("))
                    }
                }
            }
        }

        item {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.tertiaryContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.WorkspacePremium,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onTertiaryContainer
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Afro Connect Pro",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onTertiaryContainer
                        )
                    }
                    listOf(
                        "Badge Créateur vérifié sur le Fil et le Réseau",
                        "Mise en avant des salons Live auprès de la communauté",
                        "Quotas étendus pour le Studio IA et résumés de Lives",
                        "Statistiques avancées d'engagement et de cadeaux"
                    ).forEach { benefit ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = benefit,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                        }
                    }
                    Button(
                        onClick = {
                            onNotify("L'abonnement Pro sera disponible dès l'activation dans Google Play Billing.")
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("pro_plan_preview_button")
                    ) {
                        Icon(Icons.Rounded.Storefront, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Configurer dans Google Play Billing")
                    }
                }
            }
        }
    }
}

@Composable
private fun CreatorEarningsTab(
    wallet: WalletAccount?,
    earnedTotal: Long,
    payoutRequests: List<PayoutRequestRecord>,
    isSaving: Boolean,
    onSaveSettings: (Boolean, String) -> Unit,
    onSubmitPayout: (Long, PayoutMethod, String, () -> Unit) -> Unit
) {
    var enabled by remember(wallet?.monetizationEnabled) { mutableStateOf(wallet?.monetizationEnabled ?: true) }
    var supportGoal by remember(wallet?.supportGoal) { mutableStateOf(wallet?.supportGoal.orEmpty()) }
    var selectedMethod by remember { mutableStateOf(PayoutMethod.MOBILE_MONEY) }
    var contactHandle by remember { mutableStateOf("") }

    val progress = (earnedTotal.toFloat() / MIN_PAYOUT_COINS.toFloat()).coerceIn(0f, 1f)
    val canRequestPayout = earnedTotal >= MIN_PAYOUT_COINS

    LaunchedEffect(wallet?.id) {
        if (wallet != null && supportGoal.isBlank() && wallet.supportGoal.isNotBlank()) {
            supportGoal = wallet.supportGoal
        }
    }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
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
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Monétisation créateur", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Autoriser les cadeaux sur mes publications et lives",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = enabled,
                            onCheckedChange = { enabled = it },
                            modifier = Modifier.testTag("monetization_enabled_switch")
                        )
                    }
                    OutlinedTextField(
                        value = supportGoal,
                        onValueChange = { if (it.length <= 160) supportGoal = it },
                        label = { Text("Objectif de soutien (optionnel)") },
                        placeholder = { Text("Ex : Financer nos ateliers IA gratuits") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = { onSaveSettings(enabled, supportGoal) },
                        enabled = !isSaving && wallet != null,
                        modifier = Modifier.testTag("save_monetization_settings_button")
                    ) {
                        Text("Enregistrer les préférences")
                    }
                }
            }
        }

        item {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Payments,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Demande de retrait créateur", style = MaterialTheme.typography.titleMedium)
                    }
                    Text(
                        text = "$earnedTotal / $MIN_PAYOUT_COINS jetons reçus avant déblocage du retrait.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(100.dp))
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(PayoutMethod.entries) { method ->
                            FilterChip(
                                selected = selectedMethod == method,
                                onClick = { selectedMethod = method },
                                label = { Text(method.labelFr) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = contactHandle,
                        onValueChange = { if (it.length <= 120) contactHandle = it },
                        label = { Text("Coordonnées de versement") },
                        placeholder = { Text(selectedMethod.hintFr) },
                        enabled = canRequestPayout,
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        text = "Toute demande est vérifiée manuellement avant versement réel.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(
                        onClick = {
                            onSubmitPayout(earnedTotal, selectedMethod, contactHandle) {
                                contactHandle = ""
                            }
                        },
                        enabled = canRequestPayout && contactHandle.trim().length >= 4 && !isSaving,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("submit_payout_request_button")
                    ) {
                        Text(
                            if (canRequestPayout) "Demander un retrait ($earnedTotal jetons)"
                            else "Encore ${MIN_PAYOUT_COINS - earnedTotal} jetons requis"
                        )
                    }
                }
            }
        }

        if (payoutRequests.isNotEmpty()) {
            item {
                Text("Vos demandes récentes", style = MaterialTheme.typography.titleMedium)
            }
            items(payoutRequests, key = { it.id }) { req ->
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.padding(14.dp)
                    ) {
                        Column {
                            Text(
                                text = "${req.amountCoins} jetons • ${req.payoutMethod}",
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = "En attente de vérification",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                        Icon(
                            imageVector = Icons.Rounded.Verified,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun GiftPickerDialog(
    target: GiftTarget,
    coinsBalance: Long,
    isSending: Boolean,
    onSendGift: (GiftItem, String) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedGift by remember { mutableStateOf(GiftItem.GOLDEN_HEART) }
    var note by remember { mutableStateOf("") }
    val canAfford = coinsBalance >= selectedGift.costCoins

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.CardGiftcard,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Offrir à ${target.recipientName}",
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Votre solde : $coinsBalance jetons",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }

                GiftItem.entries.forEach { gift ->
                    val selected = selectedGift == gift
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (selected) MaterialTheme.colorScheme.secondaryContainer
                        else MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(
                            width = if (selected) 2.dp else 1.dp,
                            color = if (selected) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { selectedGift = gift }
                            .testTag("gift_option_${gift.apiValue}")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            Text(gift.emoji, style = MaterialTheme.typography.headlineSmall)
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(gift.labelFr, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    gift.taglineFr,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = "${gift.costCoins} 🪙",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = if (coinsBalance >= gift.costCoins)
                                    MaterialTheme.colorScheme.primary
                                else
                                    MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = note,
                    onValueChange = { if (it.length <= 160) note = it },
                    label = { Text("Mot d'encouragement (optionnel)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (!canAfford) {
                    Text(
                        text = "Solde insuffisant pour ce cadeau.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSendGift(selectedGift, note) },
                enabled = canAfford && !isSending,
                modifier = Modifier.testTag("confirm_send_gift_button")
            ) {
                if (isSending) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    Spacer(modifier = Modifier.width(8.dp))
                }
                Text("Envoyer (${selectedGift.costCoins})")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isSending) {
                Text("Annuler")
            }
        }
    )
}
