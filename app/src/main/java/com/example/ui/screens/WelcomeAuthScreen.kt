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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.MarkEmailRead
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.FilterChip
import androidx.compose.material3.IconButton
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import com.example.R
import com.example.data.LocalUserAccountState
import com.example.data.UserAccountStore
import com.example.domain.CountryProjectEngine
import com.example.ui.auth.BiometricLockHelper
import com.example.ui.auth.attemptAutoSignIn
import com.example.ui.auth.checkEmailVerificationConfirmed
import com.example.ui.auth.onGoogleSignInClicked
import com.example.ui.auth.registerOrSendEmailVerificationLink
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import java.io.File

/**
 * Mandatory User Login, Profile Face/Avatar Setup, Biometric Fingerprint Activation,
 * Legal Financial Responsibility Shield & Personal Data Authorization Screen.
 *
 * Supports:
 * 1) Google Sign-In (instant verified Google account), AND
 * 2) Email + Password with REAL automated Firebase verification link (sendEmailVerification + reload check).
 */
@Composable
fun WelcomeAuthScreen(
    firebaseAvailable: Boolean = true,
    requireEmailReverification: Boolean = false,
    onAuthSuccess: (LocalUserAccountState) -> Unit,
    initialCountryCode: String = "CO",
    onSelectCountry: (String) -> Unit = {},
    initialLanguageCode: String = java.util.Locale.getDefault().language,
    onSelectLanguage: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val accountStore = remember(context) { UserAccountStore(context) }
    val initialAccount = remember(accountStore) { accountStore.read() }
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val biometricCapable = remember(context) { BiometricLockHelper.isDeviceBiometricCapable(context) }

    var isLoading by remember { mutableStateOf(false) }
    var autoChecking by remember { mutableStateOf(firebaseAvailable && !requireEmailReverification) }
    var displayName by remember { mutableStateOf(initialAccount.displayName) }
    var emailInput by remember { mutableStateOf(initialAccount.email) }
    var passwordInput by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var verificationLinkSent by remember { mutableStateOf(false) }
    var infoBanner by remember {
        mutableStateOf(
            if (requireEmailReverification) {
                "Verificación obligatoria de correo: ingresa tu correo y contraseña abajo para recibir el enlace automático de confirmación y validar tu bandeja de entrada."
            } else {
                null
            }
        )
    }
    var selectedCountry by remember { mutableStateOf(initialCountryCode) }
    var selectedLanguage by remember {
        mutableStateOf(com.example.domain.AppLanguage.fromCode(initialLanguageCode).code)
    }
    var avatarLocalPath by remember { mutableStateOf(initialAccount.avatarLocalPath) }
    var enableBiometric by remember { mutableStateOf(initialAccount.biometricEnabled) }
    var disclaimerAccepted by remember { mutableStateOf(initialAccount.hasLegalAndDataConsent) }
    var personalDataAccepted by remember { mutableStateOf(initialAccount.hasLegalAndDataConsent) }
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

    LaunchedEffect(firebaseAvailable, requireEmailReverification) {
        if (!firebaseAvailable || requireEmailReverification) {
            autoChecking = false
            return@LaunchedEffect
        }
        attemptAutoSignIn(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = {
                autoChecking = false
                val fbUser = runCatching { Firebase.auth.currentUser }.getOrNull()
                if (fbUser != null && fbUser.isEmailVerified && initialAccount.hasLegalAndDataConsent && initialAccount.isEmailVerificationUpToDate) {
                    val synced = accountStore.syncGoogleSignInProfile(
                        uid = fbUser.uid,
                        displayName = fbUser.displayName,
                        email = fbUser.email,
                        photoUrl = fbUser.photoUrl?.toString(),
                        markEmailVerified = true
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
                        Color(0xFFF8FAFC),
                        Color(0xFFEEF5FA),
                        Color(0xFFF8FAFC)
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
            // Iconic Brand Header with memorable Lion Backpack Shield
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = Color.White,
                    shadowElevation = 3.dp,
                    border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                    modifier = Modifier.size(64.dp)
                ) {
                    AsyncImage(
                        model = R.drawable.ic_lion_shield_logo,
                        contentDescription = "Escudo León Mochilero Scalping Mochila",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(5.dp)
                    )
                }
                Column {
                    Text(
                        text = "Scalping Mochila",
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold),
                        color = Color(0xFF263A4D)
                    )
                    Text(
                        text = "Swing & Scalping · Acceso seguro y huella",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = Color(0xFF4A90B8)
                    )
                }
            }

            if (requireEmailReverification) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("mandatory_email_reverification_banner"),
                    shape = RoundedCornerShape(18.dp),
                    color = Color(0xFFFDF3DC),
                    border = BorderStroke(1.2.dp, Color(0xFFE5A93C))
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MarkEmailRead,
                            contentDescription = null,
                            tint = Color(0xFF8C600C),
                            modifier = Modifier.size(24.dp)
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "Verificación de correo obligatoria",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                                color = Color(0xFF8C600C)
                            )
                            Text(
                                text = "Para continuar después de actualizar la app, confirma tu correo electrónico. Toca «Enviar enlace de verificación al correo» (o vincula tu cuenta de Google) y aprueba el enlace que llega a tu bandeja de entrada.",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFF263A4D)
                            )
                        }
                    }
                }
            }

            // Clean Light Hero Welcome Card
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = Color(0xFFE7F2F8),
                border = BorderStroke(1.dp, Color(0xFF4A90B8).copy(alpha = 0.28f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "Crea tu perfil o inicia sesión",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = Color(0xFF263A4D)
                        )
                        Text(
                            text = "Tu foto, nombre, preferencias, bitácora financiera y análisis quedan protegidos bajo tu cuenta.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFF53697D)
                        )
                    }
                }
            }

            // Profile Face / Avatar Selector Card (Pure White)
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = Color.White,
                shadowElevation = 2.dp,
                border = BorderStroke(1.dp, Color(0xFFE2E8F0))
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
                            .background(Color(0xFFF1F5F9))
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
                                tint = Color(0xFF4A90B8),
                                modifier = Modifier.size(44.dp)
                            )
                        }
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF3FA37C)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AddAPhoto,
                                contentDescription = "Cambiar foto",
                                tint = Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                    Text(
                        text = "Toca el círculo para poner tu foto de rostro (opcional)",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFF53697D),
                        textAlign = TextAlign.Center
                    )

                    val fieldColors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color(0xFF263A4D),
                        unfocusedTextColor = Color(0xFF263A4D),
                        focusedBorderColor = Color(0xFF4A90B8),
                        unfocusedBorderColor = Color(0xFFCBD8E4),
                        focusedLabelColor = Color(0xFF4A90B8),
                        unfocusedLabelColor = Color(0xFF53697D),
                        focusedLeadingIconColor = Color(0xFF4A90B8),
                        unfocusedLeadingIconColor = Color(0xFF7D91A3)
                    )

                    OutlinedTextField(
                        value = displayName,
                        onValueChange = { displayName = it; errorMessage = null },
                        label = { Text("Nombre completo") },
                        placeholder = { Text("Ej: Juan Kamilo", color = Color(0xFF7D91A3)) },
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
                        onValueChange = { emailInput = it; errorMessage = null; infoBanner = null },
                        label = { Text("Correo electrónico") },
                        placeholder = { Text("tu.correo@gmail.com", color = Color(0xFF7D91A3)) },
                        leadingIcon = { Icon(Icons.Rounded.Email, contentDescription = null) },
                        singleLine = true,
                        colors = fieldColors,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("auth_email_input")
                    )

                    if (firebaseAvailable) {
                        OutlinedTextField(
                            value = passwordInput,
                            onValueChange = { passwordInput = it; errorMessage = null },
                            label = { Text("Contraseña (mín. 6 caracteres, para correo)") },
                            placeholder = { Text("Tu clave segura", color = Color(0xFF7D91A3)) },
                            leadingIcon = { Icon(Icons.Rounded.Key, contentDescription = null) },
                            trailingIcon = {
                                IconButton(onClick = { showPassword = !showPassword }) {
                                    Icon(
                                        imageVector = if (showPassword) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                        contentDescription = "Mostrar u ocultar contraseña",
                                        tint = Color(0xFF53697D)
                                    )
                                }
                            },
                            visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                            singleLine = true,
                            colors = fieldColors,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("auth_password_input")
                        )
                    }

                    // Country quick selector for Proyecto País
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Public,
                                contentDescription = null,
                                tint = Color(0xFF4A90B8),
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Tu país (adapta Proyecto País, noticias e inversión)",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = Color(0xFF263A4D)
                            )
                        }
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(CountryProjectEngine.allCountries) { profile ->
                                FilterChip(
                                    selected = selectedCountry.equals(profile.code, ignoreCase = true),
                                    onClick = {
                                        selectedCountry = profile.code
                                        onSelectCountry(profile.code)
                                    },
                                    label = { Text("${profile.flag} ${profile.nameEs}", style = MaterialTheme.typography.labelSmall) }
                                )
                            }
                        }

                        // Preferred language selector (also sets automatic verification email language!)
                        Text(
                            text = "Idioma predeterminado (app y correo de verificación)",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = Color(0xFF263A4D),
                            modifier = Modifier.padding(top = 4.dp)
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(com.example.domain.AppLanguage.entries) { lang ->
                                FilterChip(
                                    selected = selectedLanguage.equals(lang.code, ignoreCase = true),
                                    onClick = {
                                        selectedLanguage = lang.code
                                        onSelectLanguage(lang.code)
                                    },
                                    label = {
                                        val langFlag = when (lang) {
                                            com.example.domain.AppLanguage.ES -> "🇪🇸"
                                            com.example.domain.AppLanguage.EN -> "🇺🇸"
                                            com.example.domain.AppLanguage.PT -> "🇧🇷"
                                            com.example.domain.AppLanguage.FR -> "🇫🇷"
                                        }
                                        Text("$langFlag ${lang.nativeLabel}", style = MaterialTheme.typography.labelSmall)
                                    }
                                )
                            }
                        }
                    }

                    // Optional Biometric Fingerprint Activation right during login
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        color = Color(0xFFF8FAFC),
                        border = BorderStroke(1.dp, Color(0xFFE2E8F0))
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
                                tint = Color(0xFF4A90B8),
                                modifier = Modifier.size(24.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Proteger acceso con huella digital",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                    color = Color(0xFF263A4D)
                                )
                                Text(
                                    text = if (biometricCapable) {
                                        "Pide tu huella o clave del teléfono al abrir la app."
                                    } else {
                                        "Configura huella o PIN en tu teléfono para activarlo."
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFF53697D)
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
                iconTint = Color(0xFFE5A93C),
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
                iconTint = Color(0xFF4A90B8),
                title = "2. Permiso de datos personales y privacidad (obligatorio)",
                body = "Autorizo el tratamiento privado de mi perfil (nombre, correo, foto), preferencias y registros financieros personales exclusivamente para el funcionamiento de mi cuenta, pudiendo exportar o eliminar mis datos cuando desee.",
                cardTag = "auth_privacy_card",
                checkTag = "auth_privacy_checkbox"
            )

            if (infoBanner != null) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xFFE2F4EC),
                    border = BorderStroke(1.dp, Color(0xFF3FA37C).copy(alpha = 0.65f))
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MarkEmailRead,
                            contentDescription = null,
                            tint = Color(0xFF1D6247),
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = infoBanner ?: "",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFF1D6247)
                        )
                    }
                }
            }

            if (errorMessage != null) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xFFFCECEC),
                    border = BorderStroke(1.dp, Color(0xFFD96B6B).copy(alpha = 0.6f))
                ) {
                    Text(
                        text = errorMessage ?: "",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFF913333),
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
                                onSelectCountry(selectedCountry)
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
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF4A90B8),
                        contentColor = Color.White
                    )
                ) {
                    if (isLoading || autoChecking) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = Color.White,
                            strokeWidth = 2.5.dp
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = if (autoChecking) "Verificando sesión..." else "Conectando...",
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
                    HorizontalDivider(modifier = Modifier.weight(1f), color = Color(0xFFE2E8F0))
                    Text(
                        text = "o verifica tu correo con enlace automático",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFF53697D)
                    )
                    HorizontalDivider(modifier = Modifier.weight(1f), color = Color(0xFFE2E8F0))
                }
            }

            // Primary / Secondary CTA 2: Email + Real Verification Link (Firebase) or Local Profile (standalone)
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
                    firebaseAvailable && passwordInput.length < 6 -> {
                        errorMessage = "Crea o ingresa una contraseña de al menos 6 caracteres para enviarte el enlace de verificación al correo."
                    }
                    firebaseAvailable -> {
                        errorMessage = null
                        infoBanner = null
                        isLoading = true
                        registerOrSendEmailVerificationLink(
                            context = context,
                            email = cleanEmail,
                            password = passwordInput,
                            displayName = cleanName,
                            languageCode = selectedLanguage,
                            onAlreadyVerified = { _, verifiedEmail, verifiedName ->
                                isLoading = false
                                onSelectCountry(selectedCountry)
                                onSelectLanguage(selectedLanguage)
                                val saved = accountStore.signInWithEmailProfile(
                                    displayName = verifiedName.ifBlank { cleanName },
                                    email = verifiedEmail.ifBlank { cleanEmail },
                                    avatarLocalPath = avatarLocalPath,
                                    enableBiometric = enableBiometric
                                )
                                onAuthSuccess(saved)
                            },
                            onVerificationEmailSent = { msg ->
                                isLoading = false
                                verificationLinkSent = true
                                infoBanner = msg
                            },
                            onError = { err ->
                                isLoading = false
                                errorMessage = err
                            },
                            scope = scope
                        )
                    }
                    else -> {
                        errorMessage = null
                        onSelectCountry(selectedCountry)
                        onSelectLanguage(selectedLanguage)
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
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, Color(0xFF3FA37C))
                ) {
                    Icon(Icons.Rounded.Email, contentDescription = null, tint = Color(0xFF3FA37C))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (verificationLinkSent) "Reenviar enlace de verificación" else "Enviar enlace de verificación al correo",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = Color(0xFF1D6247)
                    )
                }

                if (verificationLinkSent) {
                    Button(
                        onClick = {
                            isLoading = true
                            errorMessage = null
                            checkEmailVerificationConfirmed(
                                languageCode = selectedLanguage,
                                onVerified = { _, verifiedEmail, verifiedName ->
                                    isLoading = false
                                    onSelectCountry(selectedCountry)
                                    onSelectLanguage(selectedLanguage)
                                    val saved = accountStore.signInWithEmailProfile(
                                        displayName = verifiedName.ifBlank { displayName.trim() },
                                        email = verifiedEmail.ifBlank { emailInput.trim() },
                                        avatarLocalPath = avatarLocalPath,
                                        enableBiometric = enableBiometric
                                    )
                                    onAuthSuccess(saved)
                                },
                                onStillPending = { msg ->
                                    isLoading = false
                                    errorMessage = msg
                                },
                                scope = scope
                            )
                        },
                        enabled = !isLoading,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("btn_check_email_verified"),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF3FA37C),
                            contentColor = Color.White
                        )
                    ) {
                        Icon(Icons.Rounded.MarkEmailRead, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Ya aprobé el enlace en mi correo · Entrar",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                        )
                    }
                }
            } else {
                Button(
                    onClick = submitEmailLogin,
                    enabled = consentsReady,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("btn_email_sign_in"),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF4A90B8),
                        contentColor = Color.White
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
                    tint = Color(0xFF7D91A3),
                    modifier = Modifier.size(14.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "Acceso privado por usuario · Puedes cerrar sesión o borrar tus datos en Ajustes",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFF53697D),
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

/**
 * Clean Daylight Fingerprint / Biometric Unlock Gate shown on app open when enabled.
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
            subtitle = "Confirma tu huella digital o clave del dispositivo para abrir Scalping Mochila",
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
            .background(Color(0xFFF8FAFC))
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
            AsyncImage(
                model = R.drawable.ic_lion_shield_logo,
                contentDescription = "Escudo Scalping Mochila",
                contentScale = ContentScale.Fit,
                modifier = Modifier.size(72.dp)
            )
            Box(
                modifier = Modifier
                    .size(84.dp)
                    .clip(CircleShape)
                    .background(Color(0xFFE7F2F8)),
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
                        tint = Color(0xFF4A90B8),
                        modifier = Modifier.size(44.dp)
                    )
                }
            }
            Text(
                text = account.displayName.ifBlank { "Usuario Scalping Mochila" },
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                color = Color(0xFF263A4D)
            )
            if (account.email.isNotBlank()) {
                Text(
                    text = account.email,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFF53697D)
                )
            }
            Surface(
                shape = CircleShape,
                color = Color(0xFFE7F2F8),
                border = BorderStroke(1.2.dp, Color(0xFF4A90B8)),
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
                        tint = Color(0xFF4A90B8),
                        modifier = Modifier.size(40.dp)
                    )
                }
            }
            Text(
                text = errorMsg ?: "Toca el ícono de huella para desbloquear tu cuenta.",
                style = MaterialTheme.typography.bodySmall,
                color = if (errorMsg != null) Color(0xFFD96B6B) else Color(0xFF53697D),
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
                    containerColor = Color(0xFF4A90B8),
                    contentColor = Color.White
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
                border = BorderStroke(1.dp, Color(0xFFCBD8E4))
            ) {
                Text("Cambiar de usuario", color = Color(0xFF263A4D))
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
            .clip(RoundedCornerShape(16.dp))
            .clickable { onCheckedChange(!checked) }
            .testTag(cardTag),
        shape = RoundedCornerShape(16.dp),
        color = Color.White,
        shadowElevation = 1.dp,
        border = BorderStroke(
            width = 1.dp,
            color = if (checked) Color(0xFF3FA37C).copy(alpha = 0.55f) else Color(0xFFE5A93C).copy(alpha = 0.75f)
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
                        color = Color(0xFF263A4D)
                    )
                }
                Text(
                    text = body,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFF53697D)
                )
            }
        }
    }
}
