package com.lokiva.ai

import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.credentials.*
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.auth.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

private suspend fun googleCredential(context: Context): AuthCredential {
    val option = GetSignInWithGoogleOption.Builder(context.getString(R.string.default_web_client_id)).build()
    val request = GetCredentialRequest.Builder().addCredentialOption(option).build()
    val result = CredentialManager.create(context).getCredential(context, request)
    val credential = result.credential
    check(credential is CustomCredential && credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
        "That wasn’t a Google account."
    }
    val token = GoogleIdTokenCredential.createFrom(credential.data).idToken
    return GoogleAuthProvider.getCredential(token, null)
}

@Composable
fun SignIn(onDone: (FirebaseUser) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    Column(Modifier.fillMaxSize(), Arrangement.Center) {
        Text("Sign in to LOKIVA AI", style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(8.dp))
        Text("Google shares your name, email and photo to create your account.", color = Mist)
        Spacer(Modifier.height(24.dp))
        NeonButton(if (busy) "Signing in…" else "Continue with Google") {
            if (!busy) scope.launch {
                busy = true
                error = ""
                runCatching {
                    FirebaseAuth.getInstance().signInWithCredential(googleCredential(context)).await().user!!
                }.onSuccess(onDone).onFailure { error = "Sign-in didn’t finish. ${it.message}" }
                busy = false
            }
        }
        Text(error, color = Mist)
    }
}

@Composable
fun Account(user: FirebaseUser, onSignedOut: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var confirm by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }

    suspend fun leave() {
        FirebaseAuth.getInstance().signOut()
        runCatching { CredentialManager.create(context).clearCredentialState(ClearCredentialStateRequest()) }
        onSignedOut()
    }

    Column {
        Text(user.email ?: "", color = Mist)
        Row {
            TextButton({ scope.launch { leave() } }) { Text("Log out") }
            TextButton({ confirm = true }) { Text("Delete account") }
        }
        if (error.isNotEmpty()) Text(error, color = Mist)
    }
    if (confirm) AlertDialog(
        onDismissRequest = { confirm = false },
        title = { Text("Delete your account?") },
        text = { Text("This can’t be undone. You’ll choose your Google account again to confirm.") },
        confirmButton = {
            TextButton({
                confirm = false
                scope.launch {
                    runCatching {
                        user.reauthenticate(googleCredential(context)).await()
                        user.delete().await()
                    }.onSuccess { leave() }.onFailure { error = "Account not deleted. ${it.message}" }
                }
            }) { Text("Delete") }
        },
        dismissButton = { TextButton({ confirm = false }) { Text("Cancel") } },
    )
}
