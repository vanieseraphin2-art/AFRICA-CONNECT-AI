package com.example

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.AfroConnectRepository
import com.example.data.AiRepository
import com.example.data.MonetizationRepository
import com.example.data.SocialRepository
import com.example.firebase.configureAppCheck
import com.example.ui.AfroConnectApp
import com.example.ui.AfroConnectViewModel
import com.example.ui.MonetizationViewModel
import com.example.ui.SocialViewModel
import com.example.ui.screens.AuthScreen
import com.example.ui.theme.AfroConnectTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        // Configure edge-to-edge before super/setContent so window bar insets settle in the first frame.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT)
        )
        super.onCreate(savedInstanceState)

        // STEP 1: Configure App Check with launch intent before UI, ViewModels, or Firebase calls.
        configureAppCheck(this, intent)

        setContent {
            AfroConnectTheme {
                AppRoot()
            }
        }
    }
}

@Composable
private fun AppRoot() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(
            onAuthSuccess = { currentUser = Firebase.auth.currentUser }
        )
    } else {
        val uid = user.uid
        val displayName = user.displayName.orEmpty().ifBlank { "Créateur" }
        key(uid) {
            val viewModel: AfroConnectViewModel = viewModel(
                key = uid,
                factory = viewModelFactory {
                    initializer {
                        val app = checkNotNull(this[APPLICATION_KEY]) {
                            "APPLICATION_KEY missing from CreationExtras"
                        }
                        val databaseId = app.getString(R.string.firestore_database_id)
                        val db = FirebaseFirestore.getInstance(databaseId)
                        AfroConnectViewModel(
                            repository = AfroConnectRepository(db),
                            aiRepository = AiRepository(),
                            currentUserId = uid,
                            initialDisplayName = displayName
                        )
                    }
                }
            )
            val socialViewModel: SocialViewModel = viewModel(
                key = "social_$uid",
                factory = viewModelFactory {
                    initializer {
                        val app = checkNotNull(this[APPLICATION_KEY]) {
                            "APPLICATION_KEY missing from CreationExtras"
                        }
                        val databaseId = app.getString(R.string.firestore_database_id)
                        val db = FirebaseFirestore.getInstance(databaseId)
                        SocialViewModel(
                            socialRepository = SocialRepository(db),
                            aiRepository = AiRepository(),
                            currentUserId = uid,
                            fallbackDisplayName = displayName
                        )
                    }
                }
            )
            val monetizationViewModel: MonetizationViewModel = viewModel(
                key = "wallet_$uid",
                factory = viewModelFactory {
                    initializer {
                        val app = checkNotNull(this[APPLICATION_KEY]) {
                            "APPLICATION_KEY missing from CreationExtras"
                        }
                        val databaseId = app.getString(R.string.firestore_database_id)
                        val db = FirebaseFirestore.getInstance(databaseId)
                        MonetizationViewModel(
                            repository = MonetizationRepository(db),
                            currentUserId = uid
                        )
                    }
                }
            )
            AfroConnectApp(
                viewModel = viewModel,
                socialViewModel = socialViewModel,
                monetizationViewModel = monetizationViewModel
            )
        }
    }
}
