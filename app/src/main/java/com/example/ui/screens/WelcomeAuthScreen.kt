package com.example.ui.screens

import android.util.Patterns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddAPhoto
import androidx.compose.material.icons.rounded.AutoGraph
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import coil.compose.AsyncImage
import com.example.R
import com.example.data.LocalUserAccountState
import com.example.data.UserAccountStore
import com.example.ui.auth.BiometricLockHelper
import com.example.ui.auth.attemptAutoSignIn
import com.example.ui.auth.onGoogleSignInClicked
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import java.io.File

/**
 * Mandatory User Login, Profile Face/Avatar Setup, Biometric Fingerprint Activation,
 * Legal Financial Responsibility Shield & Personal Data Authorization Screen.
 *
 * Works BOTH when Firebase Google Sign-In is available AND in standalone APK builds
 * (always requires creating/signing into a user profile with name + email or Google).
 */
@Composable
fun WelcomeAuthScreen(
    firebaseAvailable: Boolean = true,
    onAuthSuccess: (LocalUserAccountState) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val accountStore = remember(context) { UserAccountStore(context) }
    val initialAccount = remember(accountStore) { accountStore.read() }
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val biometricCapable = remember(context) { BiometricLockHelper.isDeviceBiometricCapable(context) }

    var isLoading by remember { mutableStateOf(false) }
    var autoChecking by remember { mutableStateOf(firebaseAvailable) }
    var displayName by remember { mutableStateOf(initialAccount.displayName) }
    var emailInput by remember { mutableStateOf(initialAccount.email) }
    var avatarLocalPath by remember { mutableStateOf(initialAccount.avatarLocalPath) }
    var enableBiometric by remember { mutableStateOf(initialAccount.biometricEnabled) }
    var disclaimerAccepted by remember { mutableStateOf(false) }
    var personalDataAccepted by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    // Zero-permission Android Photo Picker for user face / profile photo
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            val savedPath = accountStore.saveAvatarFromPickerUri(uri)
            if (savedPath != null) {
                avatarLocalPath = savedPath
            }
        }
    }

    LaunchedEffect(firebaseAvailable) {
        if (!firebaseAvailable) {
            autoChecking = false
            return@LaunchedEffect
        }
        attemptAutoSignIn(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = {
                autoChecking = false
                val fbUser = runCatching { Firebase.auth.currentUser }.getOrNull()
                if (fbUser != null && initialAccount.hasLegalAndDataConsent) {
                    val synced = accountStore.syncGoogleSignInProfile(
                        uid = fbUser.uid,
                        displayName = fbUser.displayName,
                        email = fbUser.email,
                        photoUrl = fbUser.photoUrl?.toString()
                    )
                    onAuthSuccess(synced)
                }
            },
            onUnauthenticated = {
                autoChecking = false
            },
            scope = scope
        )
    }

    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_onboarding_radar_1798508034864)
    } else {
        null
    }
    val consentsReady = disclaimerAccepted && personalDataAccepted
    val avatarModel: Any? = remember(avatarLocalPath, initialAccount.photoUrl) {
        if (avatarLocalPath.isNotBlank() && File(avatarLocalPath).exists()) {
            File(avatarLocalPath)
        } else {
            initialAccount.photoUrl.takeIf { it.isNotBlank() }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF0A0F1E),
                        Color(0xFF0E162B),
                        Color(0xFF0B0F17)
                    )
                )
            )
            .safeDrawingPadding(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 560.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Brand Header
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xFF10B981).copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, Color(0xFF10B981).copy(alpha = 0.45f))
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoGraph,
                        contentDescription = null,
                        tint = Color(0xFF34D399),
                        modifier = Modifier.padding(10.dp).size(22.dp)
                    )
                }
                Column {
                    Text(
                        text = "Radar Pro · Acceso de Usuario",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = Color(0xFFF8FAFC)
                    )
                    Text(
                        text = "Cuenta personal · Protección legal y huella",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFF94A3B8)
                    )
                }
            }

            // Compact Hero Banner
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                color = Color(0xFF111827),
                border = BorderStroke(1.dp, Color(0xFF1E293B))
            ) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    AsyncImage(
                        model = R.drawable.img_onboarding_radar_1798508034864,
                        contentDescription = "Radar cuantitativo con proyección estadística",
                        placeholder = previewPainter,
                        error = previewPainter,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(2.2f)
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(2.2f)
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        Color(0x220A0F1E),
                                        Color(0xDD0A0F1E)
                                    )
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(14.dp)
                    ) {
                        Text(
                            text = "Crea tu perfil o inicia sesión",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = Color.White
                        )
                        Text(
                            text = "Tu foto, nombre, preferencias, bitácora financiera y análisis quedan protegidos bajo tu cuenta.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFCBD5E1)
                        )
                    }
                }
            }

            // Profile Face / Avatar Selector Card
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = Color(0xFF131C30),
                border = BorderStroke(1.dp, Color(0xFF23324D))
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .size(88.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF1E293B))
                            .clickable {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            }
                            .testTag("auth_avatar_picker"),
                        contentAlignment = Alignment.Center
                    ) {
                        if (avatarModel != null) {
                            AsyncImage(
                                model = avatarModel,
                                contentDescription = "Foto de perfil del usuario",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Person,
                                contentDescription = "Elegir foto de rostro",
                                tint = Color(0xFF94A3B8),
                                modifier = Modifier.size(44.dp)
                            )
                        }
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF10B981)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AddAPhoto,
                                contentDescription = "Cambiar foto",
                                tint = Color(0xFF031F16),
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                    Text(
                        text = "Toca el círculo para poner tu foto de rostro (opcional)",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFF94A3B8),
                        textAlign = TextAlign.Center
                    )

                    val fieldColors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color(0xFFE2E8F0),
                        focusedBorderColor = Color(0xFF10B981),
                        unfocusedBorderColor = Color(0xFF334155),
                        focusedLabelColor = Color(0xFF34D399),
                        unfocusedLabelColor = Color(0xFF94A3B8),
                        focusedLeadingIconColor = Color(0xFF34D399),
                        unfocusedLeadingIconColor = Color(0xFF94A3B8)
                    )

                    OutlinedTextField(
                        value = displayName,
                        onValueChange = { displayName = it; errorMessage = null },
                        label = { Text("Nombre completo") },
                        placeholder = { Text("Ej: Juan Kamilo", color = Color(0xFF64748B)) },
                        leadingIcon = { Icon(Icons.Rounded.Person, contentDescription = null) },
                        singleLine = true,
                        colors = fieldColors,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("auth_name_input")
                    )

                    OutlinedTextField(
                        value = emailInput,
                        onValueChange = { emailInput = it; errorMessage = null },
                        label = { Text("Correo electrónico") },
                        placeholder = { Text("tu.correo@gmail.com", color = Color(0xFF64748B)) },
                        leadingIcon = { Icon(Icons.Rounded.Email, contentDescription = null) },
                        singleLine = true,
                        colors = fieldColors,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("auth_email_input")
                    )

                    // Optional Biometric Fingerprint Activation right during login
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        color = Color(0xFF0E1728),
                        border = BorderStroke(1.dp, Color(0xFF1E2B44))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Fingerprint,
                                contentDescription = null,
                                tint = Color(0xFF38BDF8),
                                modifier = Modifier.size(24.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Proteger acceso con huella digital",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                    color = Color(0xFFF1F5F9)
                                )
                                Text(
                                    text = if (biometricCapable) {
                                        "Pide tu huella o clave del teléfono al abrir la app."
                                    } else {
                                        "Configura huella o PIN en tu teléfono para activarlo."
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFF94A3B8)
                                )
                            }
                            Switch(
                                checked = enableBiometric,
                                enabled = biometricCapable,
                                onCheckedChange = { enableBiometric = it },
                                modifier = Modifier.testTag("auth_biometric_switch")
                            )
                        }
                    }
                }
            }

            // Mandatory Legal Shield #1: Financial Responsibility & Non-Advisory
            ConsentCheckCard(
                checked = disclaimerAccepted,
                onCheckedChange = { disclaimerAccepted = it; errorMessage = null },
                icon = Icons.Rounded.Shield,
                iconTint = Color(0xFFFBBF24),
                title = "1. Responsabilidad financiera y uso educativo (obligatorio)",
                body = "Declaro que esta app es una herramienta de análisis técnico y formación. No ofrece asesoría financiera personalizada, no garantiza ganancias ni ejecuta órdenes. Toda decisión u operación en brókeres es bajo mi exclusiva responsabilidad.",
                cardTag = "auth_disclaimer_card",
                checkTag = "auth_disclaimer_checkbox"
            )

            // Mandatory Legal Shield #2: Personal Data & Privacy Authorization
            ConsentCheckCard(
                checked = personalDataAccepted,
                onCheckedChange = { personalDataAccepted = it; errorMessage = null },
                icon = Icons.Rounded.PrivacyTip,
                iconTint = Color(0xFF38BDF8),
                title = "2. Permiso de datos personales y privacidad (obligatorio)",
                body = "Autorizo el tratamiento privado de mi perfil (nombre, correo, foto), preferencias y registros financieros personales exclusivamente para el funcionamiento de mi cuenta, pudiendo exportar o eliminar mis datos cuando desee.",
                cardTag = "auth_privacy_card",
                checkTag = "auth_privacy_checkbox"
            )

            if (errorMessage != null) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xFF4C1120),
                    border = BorderStroke(1.dp, Color(0xFFF43F5E).copy(alpha = 0.6f))
                ) {
                    Text(
                        text = errorMessage ?: "",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFFFD5DF),
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            // Primary CTA 1: Google Sign-In (when Firebase configured)
            if (firebaseAvailable) {
                Button(
                    onClick = {
                        if (!consentsReady) {
                            errorMessage = "Debes aceptar ambos permisos legales (responsabilidad financiera y datos personales) para continuar."
                            return@Button
                        }
                        errorMessage = null
                        isLoading = true
                        onGoogleSignInClicked(
                            context = context,
                            credentialManager = credentialManager,
                            onAuthSuccess = {
                                isLoading = false
                                val fbUser = runCatching { Firebase.auth.currentUser }.getOrNull()
                                val synced = accountStore.syncGoogleSignInProfile(
                                    uid = fbUser?.uid ?: "google_user",
                                    displayName = displayName.ifBlank { fbUser?.displayName },
                                    email = fbUser?.email ?: emailInput,
                                    photoUrl = fbUser?.photoUrl?.toString(),
                                    enableBiometric = enableBiometric
                                )
                                onAuthSuccess(synced)
                            },
                            onAuthError = { msg ->
                                isLoading = false
                                errorMessage = msg
                            },
                            scope = scope,
                            onAuthCancelled = {
                                isLoading = false
                            }
                        )
                    },
                    enabled = !isLoading && !autoChecking && consentsReady,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("btn_google_sign_in"),
                    shape = RoundedCornerShape(18.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF10B981),
                        contentColor = Color(0xFF031F16)
                    )
                ) {
                    if (isLoading || autoChecking) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = Color(0xFF031F16),
                            strokeWidth = 2.5.dp
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = if (autoChecking) "Verificando sesión..." else "Conectando con Google...",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.VerifiedUser,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = "Continuar con cuenta de Google",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    HorizontalDivider(modifier = Modifier.weight(1f), color = Color(0xFF1E293B))
                    Text(
                        text = "o ingresa con tu correo",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFF94A3B8)
                    )
                    HorizontalDivider(modifier = Modifier.weight(1f), color = Color(0xFF1E293B))
                }
            }

            // Primary / Secondary CTA 2: Create / Sign In with Name + Email (always works!)
            val submitEmailLogin = {
                val cleanName = displayName.trim()
                val cleanEmail = emailInput.trim()
                when {
                    !consentsReady -> {
                        errorMessage = "Debes aceptar ambos permisos legales (responsabilidad financiera y datos personales)."
                    }
                    cleanName.length < 2 -> {
                        errorMessage = "Escribe tu nombre para crear o abrir tu perfil."
                    }
                    !Patterns.EMAIL_ADDRESS.matcher(cleanEmail).matches() -> {
                        errorMessage = "Ingresa un correo electrónico válido (ejemplo@correo.com)."
                    }
                    else -> {
                        errorMessage = null
                        val saved = accountStore.signInWithEmailProfile(
                            displayName = cleanName,
                            email = cleanEmail,
                            avatarLocalPath = avatarLocalPath,
                            enableBiometric = enableBiometric
                        )
                        onAuthSuccess(saved)
                    }
                }
            }

            if (firebaseAvailable) {
                OutlinedButton(
                    onClick = submitEmailLogin,
                    enabled = !isLoading && consentsReady,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("btn_email_sign_in"),
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, Color(0xFF34D399))
                ) {
                    Icon(Icons.Rounded.Email, contentDescription = null, tint = Color(0xFF34D399))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Crear / Iniciar sesión con correo",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = Color(0xFF34D399)
                    )
                }
            } else {
                Button(
                    onClick = submitEmailLogin,
                    enabled = consentsReady,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .testTag("btn_email_sign_in"),
                    shape = RoundedCornerShape(18.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF10B981),
                        contentColor = Color(0xFF031F16)
                    )
                ) {
                    Icon(Icons.Rounded.VerifiedUser, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = "Crear perfil e iniciar sesión",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.Lock,
                    contentDescription = null,
                    tint = Color(0xFF64748B),
                    modifier = Modifier.size(14.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "Acceso privado por usuario · Puedes cerrar sesión o borrar tus datos en Ajustes",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFF94A3B8),
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

/**
 * Full-screen Fingerprint / Biometric Unlock Gate shown on app open when the user enabled fingerprint lock.
 */
@Composable
fun BiometricUnlockGateScreen(
    account: LocalUserAccountState,
    onUnlocked: () -> Unit,
    onSignOutFallback: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var errorMsg by remember { mutableStateOf<String?>(null) }

    fun triggerPrompt() {
        errorMsg = null
        BiometricLockHelper.authenticate(
            context = context,
            title = "Hola, ${account.displayName.ifBlank { "Trader" }}",
            subtitle = "Confirma tu huella digital o clave del dispositivo para abrir Radar Pro",
            onSuccess = onUnlocked,
            onError = { err -> errorMsg = err }
        )
    }

    LaunchedEffect(Unit) {
        triggerPrompt()
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color(0xFF0A0F1E), Color(0xFF101B33), Color(0xFF0A0F1E))
                )
            )
            .safeDrawingPadding(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 420.dp)
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(92.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF1E293B)),
                contentAlignment = Alignment.Center
            ) {
                val model = account.effectiveAvatarModel
                if (model != null) {
                    AsyncImage(
                        model = model,
                        contentDescription = "Foto de perfil",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.Person,
                        contentDescription = null,
                        tint = Color(0xFF34D399),
                        modifier = Modifier.size(46.dp)
                    )
                }
            }
            Text(
                text = account.displayName.ifBlank { "Usuario Radar Pro" },
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                color = Color.White
            )
            if (account.email.isNotBlank()) {
                Text(
                    text = account.email,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFF94A3B8)
                )
            }
            Surface(
                shape = CircleShape,
                color = Color(0xFF10B981).copy(alpha = 0.16f),
                border = BorderStroke(1.dp, Color(0xFF10B981).copy(alpha = 0.5f)),
                modifier = Modifier
                    .size(72.dp)
                    .clip(CircleShape)
                    .clickable { triggerPrompt() }
                    .testTag("btn_biometric_unlock_circle")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Fingerprint,
                        contentDescription = "Desbloquear con huella",
                        tint = Color(0xFF34D399),
                        modifier = Modifier.size(40.dp)
                    )
                }
            }
            Text(
                text = errorMsg ?: "Toca el ícono de huella para desbloquear tu cuenta.",
                style = MaterialTheme.typography.bodySmall,
                color = if (errorMsg != null) Color(0xFFFCA5A5) else Color(0xFFCBD5E1),
                textAlign = TextAlign.Center
            )
            Button(
                onClick = { triggerPrompt() },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("btn_biometric_unlock"),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFF10B981),
                    contentColor = Color(0xFF031F16)
                )
            ) {
                Icon(Icons.Rounded.Fingerprint, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Desbloquear con huella", fontWeight = FontWeight.Bold)
            }
            OutlinedButton(
                onClick = onSignOutFallback,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, Color(0xFF334155))
            ) {
                Text("Cambiar de usuario", color = Color(0xFFCBD5E1))
            }
        }
    }
}

@Composable
private fun ConsentCheckCard(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    iconTint: Color,
    title: String,
    body: String,
    cardTag: String,
    checkTag: String
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable { onCheckedChange(!checked) }
            .testTag(cardTag),
        shape = RoundedCornerShape(18.dp),
        color = Color(0xFF141D30),
        border = BorderStroke(
            width = 1.dp,
            color = if (checked) Color(0xFF10B981).copy(alpha = 0.55f) else Color(0xFFF59E0B).copy(alpha = 0.8f)
        )
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Checkbox(
                checked = checked,
                onCheckedChange = onCheckedChange,
                modifier = Modifier.testTag(checkTag)
            )
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = iconTint,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = title,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = if (checked) Color(0xFF6EE7B7) else Color(0xFFFDE68A)
                    )
                }
                Text(
                    text = body,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFFCBD5E1)
                )
            }
        }
    }
}
