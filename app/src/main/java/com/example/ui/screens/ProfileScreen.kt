package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ExitToApp
import androidx.compose.material.icons.rounded.AddAPhoto
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.BuildConfig
import com.example.R
import com.example.data.Sector
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.firebase.clearCredentialAndSignOut
import com.example.firebase.signOut
import com.example.ui.components.AvatarPreset
import com.example.ui.components.PrivacyPolicyDialog
import com.example.ui.components.TermsOfUseDialog
import com.example.ui.components.UserAvatar
import com.example.ui.components.encodeProfilePhotoToBase64
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuthRecentLoginRequiredException
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

@Composable
fun ProfileScreen(
    initialDisplayName: String,
    profileState: UiState<UserProfile?>,
    isBusy: Boolean,
    onSaveProfile: (String, String, String, Sector, String, String, String) -> Unit,
    onRequestDataExport: () -> Unit,
    onDeleteAllCloudData: suspend () -> Result<Unit>,
    onNotify: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }

    val loadedProfile = (profileState as? UiState.Success)?.data
    var displayName by remember { mutableStateOf(initialDisplayName) }
    var headline by remember { mutableStateOf("") }
    var country by remember { mutableStateOf("") }
    var sector by remember { mutableStateOf(Sector.TECH) }
    var bio by remember { mutableStateOf("") }
    var photoData by remember { mutableStateOf("") }
    var avatarKey by remember { mutableStateOf("") }
    var isProcessingPhoto by remember { mutableStateOf(false) }
    var initializedFromProfile by remember { mutableStateOf(false) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                isProcessingPhoto = true
                val encoded = encodeProfilePhotoToBase64(context.contentResolver, uri)
                isProcessingPhoto = false
                if (encoded != null) {
                    photoData = encoded
                    avatarKey = ""
                    onNotify("Photo prête ! Appuyez sur « Enregistrer le profil » pour l'appliquer.")
                } else {
                    onNotify("Impossible de traiter cette image. Essayez une autre photo.")
                }
            }
        }
    }

    var showPrivacy by remember { mutableStateOf(false) }
    var showTerms by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var isDeletingAccount by remember { mutableStateOf(false) }

    LaunchedEffect(loadedProfile) {
        if (loadedProfile != null && !initializedFromProfile) {
            displayName = loadedProfile.displayName.ifBlank { initialDisplayName }
            headline = loadedProfile.headline
            country = loadedProfile.country
            sector = Sector.fromApi(loadedProfile.sector)
            bio = loadedProfile.bio
            photoData = loadedProfile.photoData
            avatarKey = loadedProfile.avatarKey
            initializedFromProfile = true
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Text(
                text = "Profil & Confidentialité",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
        }

        // User identity card with photo picker & avatar selector
        item {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Box(modifier = Modifier.size(76.dp)) {
                            UserAvatar(
                                displayName = displayName,
                                photoData = photoData,
                                avatarKey = avatarKey,
                                size = 76.dp,
                                contentDescription = "Photo de profil",
                                onClick = {
                                    photoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                modifier = Modifier.testTag("profile_avatar_preview")
                            )
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primary,
                                border = BorderStroke(2.dp, MaterialTheme.colorScheme.surfaceContainer),
                                modifier = Modifier
                                    .size(28.dp)
                                    .align(Alignment.BottomEnd)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    if (isProcessingPhoto) {
                                        CircularProgressIndicator(
                                            color = MaterialTheme.colorScheme.onPrimary,
                                            strokeWidth = 2.dp,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Rounded.AddAPhoto,
                                            contentDescription = "Changer la photo",
                                            tint = MaterialTheme.colorScheme.onPrimary,
                                            modifier = Modifier.size(15.dp)
                                        )
                                    }
                                }
                            }
                        }
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = displayName.ifBlank { "Membre Afro Connect" },
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = Firebase.auth.currentUser?.email ?: "Compte Google connecté",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            enabled = !isProcessingPhoto,
                            modifier = Modifier.testTag("profile_pick_photo_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AddAPhoto,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (photoData.isNotBlank()) "Changer photo" else "Choisir une photo")
                        }
                        if (photoData.isNotBlank() || avatarKey.isNotBlank()) {
                            TextButton(
                                onClick = {
                                    photoData = ""
                                    avatarKey = ""
                                },
                                modifier = Modifier.testTag("profile_remove_photo_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Retirer", color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }

                    Text(
                        text = "Ou choisissez un avatar Afro Connect",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(AvatarPreset.entries) { preset ->
                            val selected = photoData.isBlank() && avatarKey == preset.key
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier
                                    .clickable {
                                        photoData = ""
                                        avatarKey = preset.key
                                    }
                                    .testTag("avatar_preset_${preset.key}")
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    border = if (selected) BorderStroke(2.dp, MaterialTheme.colorScheme.primary)
                                    else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                                ) {
                                    UserAvatar(
                                        displayName = displayName,
                                        photoData = "",
                                        avatarKey = preset.key,
                                        size = 46.dp,
                                        contentDescription = "Avatar ${preset.labelFr}",
                                        modifier = Modifier.padding(2.dp)
                                    )
                                }
                                Text(
                                    text = preset.labelFr,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (selected) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }

        // Editable profile form
        item {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Informations professionnelles",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    OutlinedTextField(
                        value = displayName,
                        onValueChange = { if (it.length <= 80) displayName = it },
                        label = { Text("Nom affiché") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("profile_name_input")
                    )
                    OutlinedTextField(
                        value = headline,
                        onValueChange = { if (it.length <= 120) headline = it },
                        label = { Text("Titre / Activité") },
                        placeholder = { Text("Ex. : Fondateur Fintech, Designer UX...") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("profile_headline_input")
                    )
                    OutlinedTextField(
                        value = country,
                        onValueChange = { if (it.length <= 60) country = it },
                        label = { Text("Ville / Pays") },
                        placeholder = { Text("Ex. : Abidjan, Dakar, Paris, Kinshasa...") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("profile_country_input")
                    )
                    Text("Secteur principal", style = MaterialTheme.typography.labelMedium)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(Sector.entries) { item ->
                            FilterChip(
                                selected = sector == item,
                                onClick = { sector = item },
                                label = { Text(item.labelFr) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = bio,
                        onValueChange = { if (it.length <= 400) bio = it },
                        label = { Text("Bio courte") },
                        minLines = 2,
                        maxLines = 4,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("profile_bio_input")
                    )
                    Button(
                        onClick = { onSaveProfile(displayName, headline, country, sector, bio, photoData, avatarKey) },
                        enabled = !isBusy && !isProcessingPhoto && displayName.trim().isNotEmpty(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("profile_save_button")
                    ) {
                        if (isBusy) {
                            CircularProgressIndicator(
                                color = MaterialTheme.colorScheme.onPrimary,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                        }
                        Text("Enregistrer le profil")
                    }
                }
            }
        }

        // Google Play Compliance & Privacy Center
        item {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(vertical = 8.dp)) {
                    Text(
                        text = "Centre Google Play & Données",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                    )
                    SettingsRow(
                        icon = Icons.Rounded.VerifiedUser,
                        title = stringResource(R.string.privacy_policy_title),
                        subtitle = "Transparence, permissions et sécurité",
                        onClick = { showPrivacy = true },
                        modifier = Modifier.testTag("profile_privacy_row")
                    )
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    SettingsRow(
                        icon = Icons.Rounded.Description,
                        title = stringResource(R.string.terms_title),
                        subtitle = "Règles d'utilisation du service IA",
                        onClick = { showTerms = true },
                        modifier = Modifier.testTag("profile_terms_row")
                    )
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    SettingsRow(
                        icon = Icons.Rounded.Download,
                        title = stringResource(R.string.export_data),
                        subtitle = "Partager une copie JSON de votre profil et projets",
                        onClick = onRequestDataExport,
                        modifier = Modifier.testTag("profile_export_row")
                    )
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Info,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(14.dp))
                        Column {
                            Text(
                                text = "Version ${BuildConfig.VERSION_NAME}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = BuildConfig.APPLICATION_ID,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        // Session actions
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = { signOut(credentialManager, scope) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("sign_out_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ExitToApp,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.sign_out))
                }

                Button(
                    onClick = { showDeleteConfirm = true },
                    enabled = !isDeletingAccount,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.errorContainer,
                        contentColor = MaterialTheme.colorScheme.onErrorContainer
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("delete_account_button")
                ) {
                    if (isDeletingAccount) {
                        CircularProgressIndicator(
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.DeleteForever,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                    }
                    Text(stringResource(R.string.delete_account))
                }
            }
        }

        item { Spacer(modifier = Modifier.height(16.dp)) }
    }

    if (showPrivacy) {
        PrivacyPolicyDialog(onDismiss = { showPrivacy = false })
    }

    if (showTerms) {
        TermsOfUseDialog(onDismiss = { showTerms = false })
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { if (!isDeletingAccount) showDeleteConfirm = false },
            icon = {
                Icon(
                    imageVector = Icons.Rounded.DeleteForever,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error
                )
            },
            title = { Text("Supprimer votre compte ?") },
            text = {
                Text(
                    "Cette action est irréversible. Votre profil, tous vos projets, votre historique IA et votre accès seront définitivement supprimés conformément aux règles de confidentialité Google Play."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteConfirm = false
                        isDeletingAccount = true
                        scope.launch {
                            try {
                                val dataResult = onDeleteAllCloudData()
                                if (dataResult.isFailure) {
                                    onNotify("Impossible de supprimer toutes les données cloud. Réessayez.")
                                    return@launch
                                }
                                val user = Firebase.auth.currentUser
                                if (user != null) {
                                    user.delete().await()
                                }
                                clearCredentialAndSignOut(credentialManager)
                            } catch (e: CancellationException) {
                                throw e
                            } catch (e: FirebaseAuthRecentLoginRequiredException) {
                                onNotify("Vos données cloud ont été supprimées. Reconnectez-vous avec Google pour finaliser la suppression du compte.")
                            } catch (e: Exception) {
                                onNotify(e.localizedMessage ?: "Erreur lors de la suppression du compte.")
                            } finally {
                                isDeletingAccount = false
                            }
                        }
                    },
                    modifier = Modifier.testTag("confirm_delete_account_button")
                ) {
                    Text("Supprimer définitivement", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text("Annuler")
                }
            }
        )
    }
}

@Composable
private fun SettingsRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Icon(
            imageVector = Icons.Rounded.ChevronRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
