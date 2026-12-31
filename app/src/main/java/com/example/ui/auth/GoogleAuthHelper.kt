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
 * Explicitly registers a NEW account with Email + Password in Firebase Auth and ALWAYS sends
 * a real verification email link before allowing access. If the email already exists, informs
 * the user to switch to "Iniciar sesión".
 */
fun registerNewAccountAndSendVerification(
    context: Context,
    email: String,
    password: String,
    displayName: String,
    languageCode: String = java.util.Locale.getDefault().language,
    onVerificationEmailSent: (String) -> Unit,
    onAlreadyExists: (String) -> Unit,
    onError: (String) -> Unit,
    scope: CoroutineScope
) {
    val lang = com.example.domain.AppLanguage.fromCode(languageCode)
    if (!isFirebaseConfigured(context)) {
        onError("Esta compilación no incluye Firebase Auth activo para envío automático de correo de verificación.")
        return
    }
    scope.launch {
        try {
            val auth = Firebase.auth
            val cleanEmail = email.trim()
            val result = auth.createUserWithEmailAndPassword(cleanEmail, password).await()
            val user = result.user ?: run {
                onError("No se pudo crear tu cuenta de correo.")
                return@launch
            }
            if (displayName.isNotBlank()) {
                runCatching {
                    val req = com.google.firebase.auth.UserProfileChangeRequest.Builder()
                        .setDisplayName(displayName.trim())
                        .build()
                    user.updateProfile(req).await()
                }
            }
            auth.setLanguageCode(lang.code)
            user.sendEmailVerification().await()
            onVerificationEmailSent(
                "Cuenta creada. Enviamos un correo de confirmación a $cleanEmail. Abre tu bandeja de entrada (o spam), toca el enlace de verificación y luego presiona «Ya confirmé mi correo · Entrar»."
            )
        } catch (e: CancellationException) {
            throw e
        } catch (_: com.google.firebase.auth.FirebaseAuthUserCollisionException) {
            onAlreadyExists("Este correo ya está registrado. Cambia a la pestaña «Iniciar sesión» para ingresar o reenviar tu confirmación.")
        } catch (e: Exception) {
            val msg = e.localizedMessage.orEmpty()
            val friendly = when {
                msg.contains("CONFIGURATION_NOT_FOUND", ignoreCase = true) ||
                    msg.contains("OPERATION_NOT_ALLOWED", ignoreCase = true) ->
                    "El proveedor Correo/Contraseña aún no está activado en Firebase Console. Usa «Continuar con cuenta de Google» o activa Email/Password en Firebase."
                msg.contains("WEAK_PASSWORD", ignoreCase = true) ->
                    "La contraseña debe tener al menos 6 caracteres."
                else -> msg.ifBlank { "No se pudo crear la cuenta ni enviar el correo de confirmación." }
            }
            onError(friendly)
        }
    }
}

/**
 * Resends the Firebase email verification link to the currently registered (unverified) Firebase user.
 */
fun resendVerificationEmail(
    languageCode: String = java.util.Locale.getDefault().language,
    onSent: (String) -> Unit,
    onError: (String) -> Unit,
    scope: CoroutineScope
) {
    val lang = com.example.domain.AppLanguage.fromCode(languageCode)
    scope.launch {
        try {
            val auth = Firebase.auth
            val user = auth.currentUser
            if (user == null) {
                onError("Primero ingresa tu correo y contraseña y toca «Registrarse y enviar correo de confirmación».")
                return@launch
            }
            user.reload().await()
            if (user.isEmailVerified) {
                onSent("Tu correo (${user.email}) ya está confirmado. Pulsa «Ya confirmé mi correo · Entrar».")
                return@launch
            }
            auth.setLanguageCode(lang.code)
            user.sendEmailVerification().await()
            onSent("Reenviamos un nuevo enlace de confirmación a ${user.email}. Revisa tu bandeja de entrada o carpeta Spam y toca el enlace.")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val msg = e.localizedMessage.orEmpty()
            val friendly = if (msg.contains("TOO_MANY_REQUESTS", ignoreCase = true) || msg.contains("unusual activity", ignoreCase = true)) {
                "Espera 1 minuto antes de pedir otro reenvío y revisa tu bandeja de entrada o Spam."
            } else {
                msg.ifBlank { "No se pudo reenviar el correo de confirmación." }
            }
            onError(friendly)
        }
    }
}

/**
 * Signs in an EXISTING account with Email + Password in Firebase Auth.
 * If the account exists but its email has NOT been verified yet, blocks entry and sends
 * a fresh verification email link.
 */
fun signInExistingEmailAccount(
    context: Context,
    email: String,
    password: String,
    languageCode: String = java.util.Locale.getDefault().language,
    onVerifiedSignIn: (uid: String, email: String, name: String) -> Unit,
    onNeedsEmailVerification: (String) -> Unit,
    onNotRegistered: (String) -> Unit,
    onError: (String) -> Unit,
    scope: CoroutineScope
) {
    val lang = com.example.domain.AppLanguage.fromCode(languageCode)
    if (!isFirebaseConfigured(context)) {
        onError("Esta compilación no incluye Firebase Auth activo.")
        return
    }
    scope.launch {
        try {
            val auth = Firebase.auth
            val cleanEmail = email.trim()
            val result = auth.signInWithEmailAndPassword(cleanEmail, password).await()
            val user = result.user ?: run {
                onError("No se pudo iniciar sesión.")
                return@launch
            }
            user.reload().await()
            if (user.isEmailVerified) {
                onVerifiedSignIn(user.uid, user.email ?: cleanEmail, user.displayName.orEmpty())
            } else {
                auth.setLanguageCode(lang.code)
                runCatching { user.sendEmailVerification().await() }
                onNeedsEmailVerification(
                    "Tu correo ($cleanEmail) aún no ha sido confirmado. Te reenviamos el enlace de verificación: revísalo en tu bandeja de entrada o spam y luego pulsa «Ya confirmé mi correo · Entrar»."
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val msg = e.localizedMessage.orEmpty()
            when {
                msg.contains("USER_NOT_FOUND", ignoreCase = true) ||
                    msg.contains("no user record", ignoreCase = true) ->
                    onNotRegistered("No encontramos una cuenta con ese correo. Cambia a «Registrarse» para crear tu cuenta y confirmar tu correo.")
                msg.contains("WRONG_PASSWORD", ignoreCase = true) ||
                    msg.contains("INVALID_CREDENTIAL", ignoreCase = true) ->
                    onError("Correo o contraseña incorrectos. Si es tu primera vez, selecciona «Registrarse».")
                else -> onError(msg.ifBlank { "No se pudo iniciar sesión con este correo." })
            }
        }
    }
}

/**
 * Legacy helper kept for source compatibility — delegates to explicit register/sign-in flow.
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
    registerNewAccountAndSendVerification(
        context = context,
        email = email,
        password = password,
        displayName = displayName,
        languageCode = languageCode,
        onVerificationEmailSent = onVerificationEmailSent,
        onAlreadyExists = {
            signInExistingEmailAccount(
                context = context,
                email = email,
                password = password,
                languageCode = languageCode,
                onVerifiedSignIn = onAlreadyVerified,
                onNeedsEmailVerification = onVerificationEmailSent,
                onNotRegistered = onError,
                onError = onError,
                scope = scope
            )
        },
        onError = onError,
        scope = scope
    )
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

