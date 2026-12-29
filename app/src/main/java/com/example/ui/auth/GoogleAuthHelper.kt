package com.example.ui.auth

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

/**
 * Resolves default_web_client_id dynamically so builds compiled in GitHub CI without
 * app/google-services.json never fail Kotlin compilation with Unresolved reference.
 */
private fun resolveDefaultWebClientId(context: Context): String? {
    val resId = context.resources.getIdentifier("default_web_client_id", "string", context.packageName)
    if (resId == 0) return null
    return runCatching { context.getString(resId) }.getOrNull()?.takeIf { it.isNotBlank() }
}

fun isFirebaseConfigured(context: Context): Boolean {
    if (FirebaseApp.getApps(context).isNotEmpty()) return true
    return runCatching { FirebaseApp.initializeApp(context) != null }.getOrDefault(false) ||
        FirebaseApp.getApps(context).isNotEmpty()
}

/**
 * Recursively unwraps ContextWrapper (e.g., Compose AlertDialog / ModalBottomSheet ContextThemeWrapper)
 * to retrieve the host Activity cleanly without unsafe direct casts.
 */
tailrec fun Context?.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

/**
 * Silent Auto-Sign-In on startup using GetGoogleIdOption exclusively (1 option per request).
 */
fun attemptAutoSignIn(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onUnauthenticated: () -> Unit,
    scope: CoroutineScope
) {
    if (!isFirebaseConfigured(context)) {
        onUnauthenticated()
        return
    }
    if (Firebase.auth.currentUser != null) {
        onAuthSuccess()
        return
    }
    val activity = context.findActivity() ?: run {
        onUnauthenticated()
        return
    }
    val clientId = resolveDefaultWebClientId(context) ?: run {
        onUnauthenticated()
        return
    }
    val googleIdOption = GetGoogleIdOption.Builder()
        .setFilterByAuthorizedAccounts(true)
        .setServerClientId(clientId)
        .setAutoSelectEnabled(true)
        .build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(googleIdOption)
        .build()

    scope.launch {
        try {
            val cred = credentialManager.getCredential(activity, request).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                onAuthSuccess()
            } else {
                onUnauthenticated()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            onUnauthenticated()
        }
    }
}

/**
 * Interactive Google Sign-In flow using GetSignInWithGoogleOption exclusively (1 option per request).
 */
fun onGoogleSignInClicked(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit,
    scope: CoroutineScope,
    onAuthCancelled: () -> Unit = {}
) {
    if (!isFirebaseConfigured(context)) {
        onAuthError("Esta APK no incluye configuración de Firebase (google-services.json).")
        return
    }
    val activity = context.findActivity() ?: run {
        onAuthError("No se encontró una ventana activa para iniciar sesión con Google.")
        return
    }
    val clientId = resolveDefaultWebClientId(context) ?: run {
        onAuthError("Falta configuración de Google Sign-In en esta compilación (default_web_client_id).")
        return
    }
    val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(signInOption)
        .build()

    scope.launch {
        try {
            val cred = credentialManager.getCredential(activity, request).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                onAuthSuccess()
            } else {
                onAuthError("Tipo de credencial inesperado de Google.")
            }
        } catch (e: GetCredentialCancellationException) {
            Log.w("Auth", "Google Sign-In cancelled or dismissed: ${e.message}", e)
            onAuthCancelled()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e("Auth", "Google Sign-In failed", e)
            onAuthError(e.localizedMessage ?: "No se pudo completar el inicio de sesión con Google.")
        }
    }
}

/**
 * Safe sign-out wrapping credential state teardown in NonCancellable before Firebase.auth.signOut().
 */
fun signOutUser(
    credentialManager: CredentialManager,
    scope: CoroutineScope,
    onSignOutComplete: () -> Unit = {}
) {
    scope.launch {
        withContext(NonCancellable) {
            try {
                credentialManager.clearCredentialState(ClearCredentialStateRequest())
            } catch (e: Exception) {
                Log.w("Auth", "Failed to clear credential state: ${e.message}")
            } finally {
                runCatching { Firebase.auth.signOut() }
                onSignOutComplete()
            }
        }
    }
}

/**
 * Registers or signs in with Email + Password in Firebase Auth and sends a REAL verification link
 * email to the user's inbox in the user's chosen/default language (ES, EN, PT, FR).
 * Access is only granted once `user.isEmailVerified == true`.
 */
fun registerOrSendEmailVerificationLink(
    context: Context,
    email: String,
    password: String,
    displayName: String,
    languageCode: String = java.util.Locale.getDefault().language,
    onAlreadyVerified: (uid: String, email: String, name: String) -> Unit,
    onVerificationEmailSent: (String) -> Unit,
    onError: (String) -> Unit,
    scope: CoroutineScope
) {
    val lang = com.example.domain.AppLanguage.fromCode(languageCode)
    if (!isFirebaseConfigured(context)) {
        onError(
            when (lang) {
                com.example.domain.AppLanguage.EN -> "This build does not have active Firebase Auth for automated verification emails."
                com.example.domain.AppLanguage.PT -> "Esta compilação não inclui Firebase Auth ativo para envio automático de verificação."
                com.example.domain.AppLanguage.FR -> "Cette version ne dispose pas de Firebase Auth actif pour l'envoi automatique de vérification."
                com.example.domain.AppLanguage.ES -> "Esta compilación no incluye Firebase Auth activo para envío automático de correo de verificación."
            }
        )
        return
    }
    scope.launch {
        try {
            val auth = Firebase.auth
            val cleanEmail = email.trim()
            val result = try {
                auth.createUserWithEmailAndPassword(cleanEmail, password).await()
            } catch (_: com.google.firebase.auth.FirebaseAuthUserCollisionException) {
                auth.signInWithEmailAndPassword(cleanEmail, password).await()
            }
            val user = result.user ?: run {
                onError(
                    when (lang) {
                        com.example.domain.AppLanguage.EN -> "Could not create or recover your email account."
                        com.example.domain.AppLanguage.PT -> "Não foi possível criar ou recuperar sua conta de e-mail."
                        com.example.domain.AppLanguage.FR -> "Impossible de créer ou récupérer votre compte e-mail."
                        com.example.domain.AppLanguage.ES -> "No se pudo crear o recuperar tu cuenta de correo."
                    }
                )
                return@launch
            }
            if (displayName.isNotBlank() && user.displayName.isNullOrBlank()) {
                runCatching {
                    val req = com.google.firebase.auth.UserProfileChangeRequest.Builder()
                        .setDisplayName(displayName.trim())
                        .build()
                    user.updateProfile(req).await()
                }
            }
            user.reload().await()
            if (user.isEmailVerified) {
                onAlreadyVerified(user.uid, user.email ?: cleanEmail, user.displayName ?: displayName)
            } else {
                auth.setLanguageCode(lang.code)
                user.sendEmailVerification().await()
                onVerificationEmailSent(
                    when (lang) {
                        com.example.domain.AppLanguage.EN ->
                            "We sent an automated verification link in English to $cleanEmail. Open your email, tap the approval link, then tap «I approved the link»."
                        com.example.domain.AppLanguage.PT ->
                            "Enviamos um link automático de verificação em português para $cleanEmail. Abra seu e-mail, toque no link de aprovação e depois pressione «Já aprovei o link»."
                        com.example.domain.AppLanguage.FR ->
                            "Nous avons envoyé un lien de vérification automatique en français à $cleanEmail. Ouvrez votre e-mail, appuyez sur le lien d'approbation puis sur «J'ai validé le lien»."
                        com.example.domain.AppLanguage.ES ->
                            "Enviamos un enlace de verificación automático en español a $cleanEmail. Abre tu correo, toca el enlace de aprobación y luego presiona «Ya aprobé el enlace»."
                    }
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val msg = e.localizedMessage.orEmpty()
            val friendly = when {
                msg.contains("CONFIGURATION_NOT_FOUND", ignoreCase = true) ||
                    msg.contains("OPERATION_NOT_ALLOWED", ignoreCase = true) ->
                    "El proveedor Correo/Contraseña aún no está activado en Firebase Console. Usa «Continuar con cuenta de Google» (verificación inmediata) o activa Email/Password en Firebase Authentication."
                msg.contains("WRONG_PASSWORD", ignoreCase = true) ||
                    msg.contains("INVALID_CREDENTIAL", ignoreCase = true) ->
                    "La contraseña no coincide con la cuenta registrada para este correo."
                msg.contains("WEAK_PASSWORD", ignoreCase = true) ->
                    "La contraseña debe tener al menos 6 caracteres."
                else -> msg.ifBlank { "No se pudo enviar el correo de verificación." }
            }
            onError(friendly)
        }
    }
}

/**
 * Reloads the signed-in Firebase user to confirm whether they clicked the email verification approval link.
 */
fun checkEmailVerificationConfirmed(
    languageCode: String = java.util.Locale.getDefault().language,
    onVerified: (uid: String, email: String, name: String) -> Unit,
    onStillPending: (String) -> Unit,
    scope: CoroutineScope
) {
    val lang = com.example.domain.AppLanguage.fromCode(languageCode)
    scope.launch {
        try {
            val user = Firebase.auth.currentUser
            if (user == null) {
                onStillPending(
                    when (lang) {
                        com.example.domain.AppLanguage.EN -> "First request the verification link by entering your email and password."
                        com.example.domain.AppLanguage.PT -> "Primeiro solicite o link de verificação informando seu e-mail e senha."
                        com.example.domain.AppLanguage.FR -> "Demandez d'abord le lien de vérification en saisissant votre e-mail et mot de passe."
                        com.example.domain.AppLanguage.ES -> "Primero solicita el enlace de verificación ingresando tu correo y contraseña."
                    }
                )
                return@launch
            }
            user.reload().await()
            if (user.isEmailVerified) {
                onVerified(user.uid, user.email.orEmpty(), user.displayName.orEmpty())
            } else {
                onStillPending(
                    when (lang) {
                        com.example.domain.AppLanguage.EN -> "Your email (${user.email}) is still pending. Check your inbox or spam folder, tap the link, and press this button again."
                        com.example.domain.AppLanguage.PT -> "Seu e-mail (${user.email}) ainda está pendente. Verifique sua caixa de entrada ou spam, toque no link e tente novamente."
                        com.example.domain.AppLanguage.FR -> "Votre e-mail (${user.email}) est toujours en attente. Vérifiez votre boîte de réception ou spam, cliquez sur le lien puis réessayez."
                        com.example.domain.AppLanguage.ES -> "Tu correo (${user.email}) aún figura pendiente. Revisa tu bandeja de entrada o spam, toca el enlace de aprobación y vuelve a presionar este botón."
                    }
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            onStillPending(e.localizedMessage ?: "No se pudo comprobar el estado de verificación.")
        }
    }
}

