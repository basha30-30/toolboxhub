package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.AppPreferences
import com.example.firebase.FirebaseAiRepository
import com.example.firebase.ToolBoxCloudRepository
import com.example.firebase.authStateFlow
import com.example.firebase.configureAppCheck
import com.example.firebase.signOutFromFirebase
import com.example.navigation.ToolBoxNavHost
import com.example.ui.auth.AuthScreen
import com.example.ui.theme.ToolBoxHubTheme
import com.example.viewmodel.ToolBoxViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure App Check with launch intent before any UI, ViewModels, or Firebase calls
        configureAppCheck(this, intent)

        enableEdgeToEdge()
        setContent {
            val auth = remember { Firebase.auth }
            val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
            val systemDark = isSystemInDarkTheme()

            val user = currentUser
            if (user == null) {
                LaunchedEffect(systemDark) {
                    applyEdgeToEdge(systemDark)
                }
                ToolBoxHubTheme(darkTheme = systemDark) {
                    AuthScreen(onAuthSuccess = {})
                }
            } else {
                val uid = user.uid
                val context = LocalContext.current
                val scope = rememberCoroutineScope()
                val credentialManager = remember(context) { CredentialManager.create(context) }

                key(uid) {
                    val viewModel: ToolBoxViewModel = viewModel(
                        key = uid,
                        factory = viewModelFactory {
                            initializer {
                                val app = checkNotNull(this[APPLICATION_KEY]) {
                                    "APPLICATION_KEY missing from CreationExtras"
                                }
                                val databaseId = app.getString(R.string.firestore_database_id)
                                val db = FirebaseFirestore.getInstance(databaseId)
                                ToolBoxViewModel(
                                    preferences = AppPreferences(app),
                                    cloudRepository = ToolBoxCloudRepository(db = db),
                                    firebaseAiRepository = FirebaseAiRepository(),
                                    currentUserId = uid,
                                    userDisplayName = user.displayName.orEmpty().ifBlank { "ToolBoxHub User" },
                                    userEmail = user.email,
                                )
                            }
                        },
                    )
                    val darkModeOverride by viewModel.darkModeOverride.collectAsStateWithLifecycle()
                    val isDark = darkModeOverride ?: systemDark

                    LaunchedEffect(isDark) {
                        applyEdgeToEdge(isDark)
                    }

                    ToolBoxHubTheme(darkTheme = isDark) {
                        ToolBoxNavHost(
                            viewModel = viewModel,
                            isDarkTheme = isDark,
                            onSignOut = {
                                signOutFromFirebase(
                                    credentialManager = credentialManager,
                                    scope = scope,
                                )
                            },
                        )
                    }
                }
            }
        }
    }

    private fun applyEdgeToEdge(isDark: Boolean) {
        enableEdgeToEdge(
            statusBarStyle = if (isDark) {
                SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
            } else {
                SystemBarStyle.light(
                    android.graphics.Color.TRANSPARENT,
                    android.graphics.Color.TRANSPARENT,
                )
            },
            navigationBarStyle = if (isDark) {
                SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
            } else {
                SystemBarStyle.light(
                    android.graphics.Color.TRANSPARENT,
                    android.graphics.Color.TRANSPARENT,
                )
            },
        )
    }
}
