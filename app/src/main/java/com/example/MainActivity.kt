package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.TelegramFinderRepository
import com.example.data.ThemePreferences
import com.example.ui.MainAppShell
import com.example.ui.screens.AuthScreen
import com.example.ui.theme.TelegramFinderTheme
import com.example.ui.theme.ThemePreference
import com.example.viewmodel.TelegramFinderViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            AppRoot()
        }
    }
}

private fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
    val listener = FirebaseAuth.AuthStateListener { auth ->
        trySend(auth.currentUser)
    }
    addAuthStateListener(listener)
    awaitClose { removeAuthStateListener(listener) }
}

@Composable
private fun AppRoot(auth: FirebaseAuth = Firebase.auth) {
    val context = LocalContext.current
    val themePreferences = remember(context) { ThemePreferences(context.applicationContext) }
    val globalTheme by themePreferences.themePreference.collectAsStateWithLifecycle(initialValue = ThemePreference.DARK)
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)

    TelegramFinderTheme(themePreference = globalTheme) {
        val user = currentUser
        if (user == null) {
            AuthScreen(onAuthSuccess = {})
        } else {
            key(user.uid) {
                val vm: TelegramFinderViewModel = viewModel(
                    key = user.uid,
                    factory = viewModelFactory {
                        initializer {
                            val app = checkNotNull(this[APPLICATION_KEY]) {
                                "APPLICATION_KEY missing from CreationExtras"
                            }
                            val dbId = app.getString(R.string.firestore_database_id)
                            val db = FirebaseFirestore.getInstance(dbId)
                            TelegramFinderViewModel(
                                repository = TelegramFinderRepository(db),
                                themePreferences = ThemePreferences(app.applicationContext),
                                currentUserId = user.uid,
                                currentUserName = user.displayName ?: "Miembro",
                                currentUserEmail = user.email ?: "",
                                currentUserPhotoUrl = user.photoUrl?.toString(),
                            )
                        }
                    },
                )
                val themePref by vm.themePreference.collectAsStateWithLifecycle()
                TelegramFinderTheme(themePreference = themePref) {
                    MainAppShell(
                        viewModel = vm,
                        themePreference = themePref,
                    )
                }
            }
        }
    }
}
