package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.authStateFlow
import com.example.auth.signOut
import com.example.data.AppLanguage
import com.example.data.CommitteeRepository
import com.example.data.LocalAppLanguage
import com.example.data.SessionRepository
import com.example.data.SuperAdminRepository
import com.example.data.ThemePreferences
import com.example.data.UiState
import com.example.ui.components.MadinahBrandLogo
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.CommitteeDashboardScreen
import com.example.ui.screens.CommitteeOnboardingScreen
import com.example.ui.screens.SuperAdminScreen
import com.example.ui.theme.MosqueCemeteryTheme
import com.example.viewmodel.ActiveWorkspaceMode
import com.example.viewmodel.AppViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val context = LocalContext.current
            val themePrefs = remember { ThemePreferences(context.applicationContext) }
            val userDarkPref by themePrefs.darkModeFlow.collectAsStateWithLifecycle(initialValue = null)
            val appLang by themePrefs.languageFlow.collectAsStateWithLifecycle(initialValue = AppLanguage.BN)
            val isDark = userDarkPref ?: isSystemInDarkTheme()

            CompositionLocalProvider(LocalAppLanguage provides appLang) {
                MosqueCemeteryTheme(darkTheme = isDark) {
                    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                        AppNavigation(
                            themePrefs = themePrefs,
                            isDark = isDark
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun AppNavigation(
    themePrefs: ThemePreferences,
    isDark: Boolean,
    auth: FirebaseAuth = Firebase.auth
) {
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
    val user = currentUser

    if (user == null) {
        AuthScreen(onAuthSuccess = { /* authStateFlow reacts automatically */ })
    } else {
        key(user.uid) {
            AuthenticatedRoot(
                currentUserId = user.uid,
                themePrefs = themePrefs,
                isDark = isDark
            )
        }
    }
}

@Composable
private fun AuthenticatedRoot(
    currentUserId: String,
    themePrefs: ThemePreferences,
    isDark: Boolean
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: AppViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                AppViewModel(
                    sessionRepo = SessionRepository(db),
                    superRepo = SuperAdminRepository(db),
                    committeeRepo = CommitteeRepository(db),
                    themePrefs = themePrefs,
                    currentUserId = currentUserId
                )
            }
        }
    )

    val sessionState by viewModel.sessionState.collectAsStateWithLifecycle()
    val workspaceMode by viewModel.workspaceMode.collectAsStateWithLifecycle()
    val selectedCommitteeId by viewModel.selectedCommitteeId.collectAsStateWithLifecycle()
    val settings by viewModel.platformSettings.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()

    val performSignOut: () -> Unit = {
        signOut(credentialManager = credentialManager, scope = scope)
    }

    when (val state = sessionState) {
        is UiState.Loading -> {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    MadinahBrandLogo(size = 72.dp)
                    Spacer(modifier = Modifier.height(16.dp))
                    CircularProgressIndicator()
                    Spacer(modifier = Modifier.height(10.dp))
                    Text("মসজিদ কেয়ার প্ল্যাটফর্ম লোড হচ্ছে...", style = MaterialTheme.typography.bodyMedium)
                }
            }
        }

        is UiState.Error -> {
            Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(state.message, color = MaterialTheme.colorScheme.error, textAlign = TextAlign.Center)
                    Button(onClick = viewModel::refreshSession) { Text("আবার চেষ্টা করুন") }
                    Button(onClick = performSignOut) { Text("সাইন আউট") }
                }
            }
        }

        is UiState.Success -> {
            val session = state.data
            if (settings.maintenanceMode && !session.isSuperAdmin) {
                Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        MadinahBrandLogo(size = 72.dp)
                        Text("সিস্টেম রক্ষণাবেক্ষণ চলছে", style = MaterialTheme.typography.headlineSmall)
                        Text(
                            settings.maintenanceMessage.ifBlank { "সাময়িক রক্ষণাবেক্ষণ কাজ চলছে। অনুগ্রহ করে কিছুক্ষণ পর চেষ্টা করুন।" },
                            textAlign = TextAlign.Center
                        )
                        Button(onClick = performSignOut) { Text("লগআউট") }
                    }
                }
            } else if (session.isSuperAdmin && workspaceMode == ActiveWorkspaceMode.SUPER_ADMIN) {
                SuperAdminScreen(
                    viewModel = viewModel,
                    session = session,
                    isDark = isDark,
                    onSignOut = performSignOut
                )
            } else if (selectedCommitteeId.isNullOrBlank()) {
                CommitteeOnboardingScreen(
                    session = session,
                    isBusy = isBusy,
                    onRegisterTrialCommittee = viewModel::registerNewTrialCommittee,
                    onRefreshSession = viewModel::refreshSession,
                    onSignOut = performSignOut
                )
            } else {
                CommitteeDashboardScreen(
                    viewModel = viewModel,
                    session = session,
                    isDark = isDark,
                    onSignOut = performSignOut
                )
            }
        }
    }
}
