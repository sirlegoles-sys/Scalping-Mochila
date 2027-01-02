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
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.WorkspacePremium
import com.example.R
import com.example.data.LocalUserAccountState
import com.example.data.MembershipPlan
import com.example.data.UserAccountStore
import com.example.data.firebase.UserCloudRepository
import com.example.domain.CountryProjectEngine
import com.example.ui.auth.BiometricLockHelper
import com.example.ui.auth.attemptAutoSignIn
import com.example.ui.auth.checkEmailVerificationConfirmed
import com.example.ui.auth.onGoogleSignInClicked
import com.example.ui.auth.registerNewAccountAndSendVerification
import com.example.ui.auth.resendVerificationEmail
import com.example.ui.auth.signInExistingEmailAccount
import com.example.ui.components.MochilaBrandLockup
import com.example.ui.components.MochilaF1F2Backdrop
import com.example.ui.components.MochilaLionSecondarySeal
import com.example.ui.theme.LocalMochilaTokens
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch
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

    var isRegisterMode by remember { mutableStateOf(initialAccount.email.isBlank()) }
    var isLoading by remember { mutableStateOf(false) }
    var autoChecking by remember { mutableStateOf(firebaseAvailable && !requireEmailReverification) }
    var displayName by remember { mutableStateOf(initialAccount.displayName) }
    var emailInput by remember { mutableStateOf(initialAccount.email) }
    var passwordInput by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var verificationLinkSent by remember { mutableStateOf(false) }
    var pendingLocalVerifyEmail by remember { mutableStateOf<String?>(null) }
    var pendingLocalCode by remember { mutableStateOf("") }
    var enteredLocalCode by remember { mutableStateOf("") }
    var infoBanner by remember {
        mutableStateOf(
            if (requireEmailReverification) {
                "Verificación obligatoria de correo: selecciona Iniciar sesión o Registrarse para confirmar tu correo electrónico."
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
    var selectedPlan by remember { mutableStateOf(initialAccount.membershipPlan) }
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

    val brandTokens = LocalMochilaTokens.current

    MochilaF1F2Backdrop(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding()
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 560.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Approved MOCHILA Welcome Hero (proportional scale, exact slogan & secondary lion seal)
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("welcome_mochila_hero"),
                    shape = RoundedCornerShape(24.dp),
                    color = brandTokens.heroBannerBg,
                    shadowElevation = 3.dp,
                    border = BorderStroke(1.dp, Color(0xFF3A7259).copy(alpha = 0.55f))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            MochilaBrandLockup(
                                wordmarkTint = Color(0xFFF7F4EC),
                                descriptorColor = Color(0xFFBBD3C5),
                                emblemSize = 44.dp,
                                wordmarkHeight = 20.dp
                            )
                            MochilaLionSecondarySeal(size = 34.dp)
                        }
                        HorizontalDivider(color = Color(0xFF2D5F49))
                        Text(
                            text = "Cada decisión, un destino.",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = Color(0xFFF7F4EC),
                            textAlign = TextAlign.Center,
                            modifier = Modifier.testTag("welcome_slogan_primary")
                        )
                        Text(
                            text = "Porque los mercados son parte de tu viaje.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color(0xFFCDE0D5),
                            textAlign = TextAlign.Center,
                            modifier = Modifier.testTag("welcome_slogan_secondary")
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

            // Concise Account Access Note (light surface)
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "Acceder a mi cuenta",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Tu perfil, temas visuales, preferencias y registros quedan protegidos en tu cuenta.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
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
                    // Explicit Login vs Register Mode Selector
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = !isRegisterMode,
                            onClick = {
                                isRegisterMode = false
                                errorMessage = null
                                infoBanner = null
                                verificationLinkSent = false
                                pendingLocalVerifyEmail = null
                            },
                            label = {
                                Text(
                                    text = "Iniciar sesión",
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.fillMaxWidth(),
                                    textAlign = TextAlign.Center
                                )
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("auth_mode_login")
                        )
                        FilterChip(
                            selected = isRegisterMode,
                            onClick = {
                                isRegisterMode = true
                                errorMessage = null
                                infoBanner = null
                                verificationLinkSent = false
                                pendingLocalVerifyEmail = null
                            },
                            label = {
                                Text(
                                    text = "Registrarse",
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.fillMaxWidth(),
                                    textAlign = TextAlign.Center
                                )
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("auth_mode_register")
                        )
                    }
                    Text(
                        text = if (isRegisterMode) {
                            "Cuenta nueva: al registrarte te enviaremos una confirmación obligatoria a tu correo antes de ingresar."
                        } else {
                            "Ya tienes cuenta: ingresa con tu correo verificado o con Google."
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        textAlign = TextAlign.Center
                    )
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
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(44.dp)
                            )
                        }
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AddAPhoto,
                                contentDescription = "Cambiar foto",
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                    Text(
                        text = "Toca el círculo para poner tu foto de rostro (opcional)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )

                    val fieldColors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = MaterialTheme.colorScheme.onSurface,
                        unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                        focusedLabelColor = MaterialTheme.colorScheme.primary,
                        unfocusedLabelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        focusedLeadingIconColor = MaterialTheme.colorScheme.primary,
                        unfocusedLeadingIconColor = MaterialTheme.colorScheme.onSurfaceVariant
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

                    OutlinedTextField(
                        value = passwordInput,
                        onValueChange = { passwordInput = it; errorMessage = null },
                        label = {
                            Text(if (isRegisterMode) "Crea tu contraseña (mín. 6 caracteres)" else "Contraseña")
                        },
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
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Tu país (adapta Proyecto País, noticias e inversión)",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface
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
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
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
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(24.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Proteger acceso con huella digital",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = if (biometricCapable) {
                                        "Pide tu huella o clave del teléfono al abrir la app."
                                    } else {
                                        "Configura huella o PIN en tu teléfono para activarlo."
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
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

            // Explicit Membership Choice Card: Plan Gratis ($0) vs Plan Pro (Pago / Suscripción)
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("auth_plan_selector_card"),
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 2.dp,
                border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.55f))
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.WorkspacePremium,
                            contentDescription = "Seleccionar plan Gratis o Pro",
                            tint = Color(0xFFD99216),
                            modifier = Modifier.size(22.dp)
                        )
                        Column {
                            Text(
                                text = "¿Cómo deseas ingresar? Plan Gratis o Pro",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                                color = Color(0xFF263A4D)
                            )
                            Text(
                                text = "Elige tu modalidad antes de confirmar tu acceso. Podrás cambiarla después en Ajustes.",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFF53697D)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        val isFree = selectedPlan == MembershipPlan.FREE
                        val isPro = selectedPlan == MembershipPlan.PRO

                        // Plan Gratis Card
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 132.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .clickable { selectedPlan = MembershipPlan.FREE }
                                .testTag("auth_plan_free_card"),
                            shape = RoundedCornerShape(16.dp),
                            color = if (isFree) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(
                                width = if (isFree) 2.dp else 1.dp,
                                color = if (isFree) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                            )
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Plan Gratis",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    if (isFree) {
                                        Icon(
                                            imageVector = Icons.Rounded.CheckCircle,
                                            contentDescription = "Plan Gratis seleccionado",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = "$0 / mes",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = "• Radar en vivo y volatilidad\n• Noticias globales\n• Buscador y bitácora personal",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        // Plan Pro Card
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 132.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .clickable { selectedPlan = MembershipPlan.PRO }
                                .testTag("auth_plan_pro_card"),
                            shape = RoundedCornerShape(16.dp),
                            color = if (isPro) Color(0xFFFDF3DC) else Color(0xFFF8FAFC),
                            border = BorderStroke(
                                width = if (isPro) 2.dp else 1.dp,
                                color = if (isPro) Color(0xFFD99216) else Color(0xFFCBD8E4)
                            )
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Plan Pro",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                                        color = Color(0xFF6B4707)
                                    )
                                    if (isPro) {
                                        Icon(
                                            imageVector = Icons.Rounded.CheckCircle,
                                            contentDescription = "Plan Pro seleccionado",
                                            tint = Color(0xFFD99216),
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = "Suscripción Pro",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = Color(0xFFD99216)
                                )
                                Text(
                                    text = "• 8 estrategias (Rápidas + Swing)\n• Efectividad y comparador\n• Consultor IA y alertas VIP",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFF53697D)
                                )
                            }
                        }
                    }

                    if (selectedPlan == MembershipPlan.PRO) {
                        val canUseProNow = com.example.domain.ProAccessGate.canActivateProDirectly(
                            email = emailInput.ifBlank { initialAccount.email },
                            hasVerifiedPaidPro = initialAccount.hasVerifiedPaidPro
                        )
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            color = if (canUseProNow) Color(0xFFE2F4EC) else Color(0xFFFFF8E8),
                            border = BorderStroke(1.dp, if (canUseProNow) Color(0xFF3FA37C) else Color(0xFFE5A93C))
                        ) {
                            Text(
                                text = if (canUseProNow) {
                                    "Plan Pro verificado para esta cuenta: al iniciar sesión tendrás acceso completo a las herramientas Pro."
                                } else {
                                    "Plan Pro requiere suscripción paga activa en Google Play. Si aún no tienes suscripción activa, selecciona «Plan Gratis ($0)» para ingresar de inmediato."
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (canUseProNow) Color(0xFF1D6247) else Color(0xFF6B4707),
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }
                }
            }

            // Mandatory Legal Shield #1: Financial Responsibility & Educational Guide Terms
            ConsentCheckCard(
                checked = disclaimerAccepted,
                onCheckedChange = { disclaimerAccepted = it; errorMessage = null },
                icon = Icons.Rounded.Shield,
                iconTint = Color(0xFFD99216),
                title = "1. Guía educativa y aceptación total de condiciones (obligatorio)",
                body = "Declaro que MOCHILA es únicamente una guía educativa y herramienta de análisis técnico. Acepto todas las condiciones de uso: no ofrece asesoría financiera, no garantiza resultados ni ejecuta órdenes. Toda decisión en brókeres es bajo mi exclusiva responsabilidad y mi confirmación queda registrada con mi correo verificado.",
                cardTag = "auth_disclaimer_card",
                checkTag = "auth_disclaimer_checkbox"
            )

            // Mandatory Legal Shield #2: Personal Data & Privacy Authorization
            ConsentCheckCard(
                checked = personalDataAccepted,
                onCheckedChange = { personalDataAccepted = it; errorMessage = null },
                icon = Icons.Rounded.PrivacyTip,
                iconTint = MaterialTheme.colorScheme.primary,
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
                                val googleEmail = fbUser?.email ?: emailInput
                                if (selectedPlan == MembershipPlan.PRO && !com.example.domain.ProAccessGate.canActivateProDirectly(
                                        email = googleEmail,
                                        hasVerifiedPaidPro = initialAccount.hasVerifiedPaidPro
                                    )
                                ) {
                                    errorMessage = "Esta cuenta aún no tiene suscripción Plan Pro paga activa. Selecciona «Plan Gratis ($0)» arriba para ingresar de inmediato."
                                    return@onGoogleSignInClicked
                                }
                                val synced = accountStore.syncGoogleSignInProfile(
                                    uid = fbUser?.uid ?: "google_user",
                                    displayName = displayName.ifBlank { fbUser?.displayName },
                                    email = googleEmail,
                                    photoUrl = fbUser?.photoUrl?.toString(),
                                    enableBiometric = enableBiometric,
                                    membershipPlan = selectedPlan
                                )
                                if (fbUser != null) {
                                    scope.launch {
                                        runCatching {
                                            UserCloudRepository(context).ensureUserProfile(
                                                displayName = synced.displayName,
                                                email = synced.email,
                                                themeStyle = "CLARIDAD",
                                                riskBaseUsd = 20.0,
                                                alertsPaused = false,
                                                viableOnlyNotifications = true,
                                                scanIntervalSeconds = 180,
                                                aiServiceEnabled = true,
                                                disclaimerAccepted = true,
                                                enabledWindows = listOf("EUROPE", "NEW_YORK", "CRYPTO"),
                                                favoriteSymbols = emptyList(),
                                                countryCode = selectedCountry,
                                                languageCode = selectedLanguage,
                                                timezoneId = java.util.TimeZone.getDefault().id
                                            )
                                        }
                                    }
                                }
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
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    )
                ) {
                    if (isLoading || autoChecking) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = MaterialTheme.colorScheme.onPrimary,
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
                            text = "Inicia tu viaje · Google",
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

            // Primary / Secondary CTA 2: Explicit Login vs Register with Mandatory Email Verification
            val submitEmailAuth = {
                val cleanName = displayName.trim()
                val cleanEmail = emailInput.trim()
                when {
                    !consentsReady -> {
                        errorMessage = "Debes aceptar ambos permisos legales (responsabilidad financiera y datos personales)."
                    }
                    isRegisterMode && cleanName.length < 2 -> {
                        errorMessage = "Escribe tu nombre completo para registrar tu cuenta."
                    }
                    !Patterns.EMAIL_ADDRESS.matcher(cleanEmail).matches() -> {
                        errorMessage = "Ingresa un correo electrónico válido (ejemplo@correo.com)."
                    }
                    passwordInput.length < 6 -> {
                        errorMessage = "Ingresa una contraseña de al menos 6 caracteres."
                    }
                    selectedPlan == MembershipPlan.PRO && !com.example.domain.ProAccessGate.canActivateProDirectly(
                        email = cleanEmail,
                        hasVerifiedPaidPro = initialAccount.hasVerifiedPaidPro
                    ) -> {
                        errorMessage = "Plan Pro requiere suscripción paga activa en Google Play. Selecciona «Plan Gratis ($0)» arriba para crear tu cuenta o ingresar de inmediato."
                    }
                    firebaseAvailable && isRegisterMode && verificationLinkSent -> {
                        errorMessage = null
                        infoBanner = null
                        isLoading = true
                        resendVerificationEmail(
                            languageCode = selectedLanguage,
                            onSent = { msg ->
                                isLoading = false
                                infoBanner = msg
                            },
                            onError = { err ->
                                isLoading = false
                                errorMessage = err
                            },
                            scope = scope
                        )
                    }
                    firebaseAvailable && isRegisterMode -> {
                        errorMessage = null
                        infoBanner = null
                        isLoading = true
                        registerNewAccountAndSendVerification(
                            context = context,
                            email = cleanEmail,
                            password = passwordInput,
                            displayName = cleanName,
                            languageCode = selectedLanguage,
                            onVerificationEmailSent = { msg ->
                                isLoading = false
                                verificationLinkSent = true
                                infoBanner = msg
                            },
                            onAlreadyExists = { msg ->
                                isLoading = false
                                isRegisterMode = false
                                errorMessage = msg
                            },
                            onError = { err ->
                                isLoading = false
                                errorMessage = err
                            },
                            scope = scope
                        )
                    }
                    firebaseAvailable && !isRegisterMode -> {
                        errorMessage = null
                        infoBanner = null
                        isLoading = true
                        signInExistingEmailAccount(
                            context = context,
                            email = cleanEmail,
                            password = passwordInput,
                            languageCode = selectedLanguage,
                            onVerifiedSignIn = { uid, verifiedEmail, verifiedName ->
                                isLoading = false
                                onSelectCountry(selectedCountry)
                                onSelectLanguage(selectedLanguage)
                                val saved = accountStore.signInWithEmailProfile(
                                    displayName = verifiedName.ifBlank { cleanName.ifBlank { verifiedEmail.substringBefore("@") } },
                                    email = verifiedEmail.ifBlank { cleanEmail },
                                    avatarLocalPath = avatarLocalPath,
                                    enableBiometric = enableBiometric,
                                    membershipPlan = selectedPlan
                                )
                                if (uid.isNotBlank()) {
                                    scope.launch {
                                        runCatching {
                                            UserCloudRepository(context).ensureUserProfile(
                                                displayName = saved.displayName,
                                                email = saved.email,
                                                themeStyle = "CLARIDAD",
                                                riskBaseUsd = 20.0,
                                                alertsPaused = false,
                                                viableOnlyNotifications = true,
                                                scanIntervalSeconds = 180,
                                                aiServiceEnabled = true,
                                                disclaimerAccepted = true,
                                                enabledWindows = listOf("EUROPE", "NEW_YORK", "CRYPTO"),
                                                favoriteSymbols = emptyList(),
                                                countryCode = selectedCountry,
                                                languageCode = selectedLanguage,
                                                timezoneId = java.util.TimeZone.getDefault().id
                                            )
                                        }
                                    }
                                }
                                onAuthSuccess(saved)
                            },
                            onNeedsEmailVerification = { msg ->
                                isLoading = false
                                verificationLinkSent = true
                                infoBanner = msg
                            },
                            onNotRegistered = { msg ->
                                isLoading = false
                                isRegisterMode = true
                                errorMessage = msg
                            },
                            onError = { err ->
                                isLoading = false
                                errorMessage = err
                            },
                            scope = scope
                        )
                    }
                    !isRegisterMode -> {
                        // Standalone fallback (no Firebase config bundled): only allow previously verified local email
                        if (initialAccount.email.equals(cleanEmail, ignoreCase = true) && initialAccount.isEmailVerificationUpToDate) {
                            errorMessage = null
                            onSelectCountry(selectedCountry)
                            onSelectLanguage(selectedLanguage)
                            val saved = accountStore.signInWithEmailProfile(
                                displayName = cleanName.ifBlank { initialAccount.displayName.ifBlank { cleanEmail.substringBefore("@") } },
                                email = cleanEmail,
                                avatarLocalPath = avatarLocalPath,
                                enableBiometric = enableBiometric,
                                membershipPlan = selectedPlan
                            )
                            onAuthSuccess(saved)
                        } else {
                            errorMessage = "Este correo aún no está registrado ni confirmado en este dispositivo. Cambia a «Registrarse» para confirmar tu correo."
                        }
                    }
                    else -> {
                        // Standalone Register fallback: NEVER skip straight in — require explicit confirmation step!
                        errorMessage = null
                        val generated = ((cleanEmail.hashCode().toLong() and 0x7FFFFFFFL) % 900_000L + 100_000L).toString()
                        pendingLocalCode = generated
                        pendingLocalVerifyEmail = cleanEmail
                        enteredLocalCode = ""
                        infoBanner = "Esta compilación no incluye servidor Firebase activo para correo automático. Confirma tu registro ingresando el código de verificación $generated para $cleanEmail (o usa una versión conectada a Firebase para enlace por correo)."
                    }
                }
            }

            if (firebaseAvailable) {
                OutlinedButton(
                    onClick = submitEmailAuth,
                    enabled = !isLoading && consentsReady,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("btn_email_sign_in"),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.2.dp, Color(0xFF3FA37C))
                ) {
                    Icon(Icons.Rounded.Email, contentDescription = null, tint = Color(0xFF3FA37C))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = when {
                            verificationLinkSent -> "Reenviar enlace de confirmación al correo"
                            isRegisterMode -> "Registrarse y enviar correo de confirmación"
                            else -> "Iniciar sesión con correo verificado"
                        },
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
                                onVerified = { uid, verifiedEmail, verifiedName ->
                                    isLoading = false
                                    onSelectCountry(selectedCountry)
                                    onSelectLanguage(selectedLanguage)
                                    val saved = accountStore.signInWithEmailProfile(
                                        displayName = verifiedName.ifBlank { displayName.trim().ifBlank { verifiedEmail.substringBefore("@") } },
                                        email = verifiedEmail.ifBlank { emailInput.trim() },
                                        avatarLocalPath = avatarLocalPath,
                                        enableBiometric = enableBiometric,
                                        membershipPlan = selectedPlan
                                    )
                                    if (uid.isNotBlank()) {
                                        scope.launch {
                                            runCatching {
                                                UserCloudRepository(context).ensureUserProfile(
                                                    displayName = saved.displayName,
                                                    email = saved.email,
                                                    themeStyle = "CLARIDAD",
                                                    riskBaseUsd = 20.0,
                                                    alertsPaused = false,
                                                    viableOnlyNotifications = true,
                                                    scanIntervalSeconds = 180,
                                                    aiServiceEnabled = true,
                                                    disclaimerAccepted = true,
                                                    enabledWindows = listOf("EUROPE", "NEW_YORK", "CRYPTO"),
                                                    favoriteSymbols = emptyList(),
                                                    countryCode = selectedCountry,
                                                    languageCode = selectedLanguage,
                                                    timezoneId = java.util.TimeZone.getDefault().id
                                                )
                                            }
                                        }
                                    }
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
                            containerColor = Color(0xFF0F8A5F),
                            contentColor = Color.White
                        )
                    ) {
                        Icon(Icons.Rounded.MarkEmailRead, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Ya confirmé mi correo · Entrar",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                        )
                    }

                    OutlinedButton(
                        onClick = {
                            val cleanEmail = emailInput.trim()
                            val receiptSubject = Uri.encode("Confirmación de registro y condiciones · MOCHILA")
                            val receiptBody = Uri.encode(
                                "Hola ${displayName.trim().ifBlank { "Trader" }},\n\n" +
                                    "Confirmo que me registré en MOCHILA con el correo $cleanEmail " +
                                    "y acepto que la aplicación es una guía educativa y de análisis técnico bajo mi exclusiva responsabilidad."
                            )
                            val mailIntent = Intent(Intent.ACTION_SENDTO).apply {
                                data = Uri.parse("mailto:$cleanEmail?subject=$receiptSubject&body=$receiptBody")
                            }
                            runCatching { context.startActivity(mailIntent) }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("btn_send_legal_receipt_email"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Rounded.Email, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Guardar copia de aceptación en mi correo",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                        )
                    }
                }
            } else {
                Button(
                    onClick = submitEmailAuth,
                    enabled = consentsReady,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("btn_email_sign_in"),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    )
                ) {
                    Icon(Icons.Rounded.Email, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = if (isRegisterMode) "Inicia tu viaje" else "Acceder a mi cuenta",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                    )
                }

                if (pendingLocalVerifyEmail != null) {
                    OutlinedTextField(
                        value = enteredLocalCode,
                        onValueChange = { enteredLocalCode = it.filter { ch -> ch.isDigit() }.take(6); errorMessage = null },
                        label = { Text("Código de confirmación (6 dígitos)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("auth_local_code_input")
                    )
                    Button(
                        onClick = {
                            if (enteredLocalCode == pendingLocalCode && pendingLocalCode.isNotBlank()) {
                                errorMessage = null
                                onSelectCountry(selectedCountry)
                                onSelectLanguage(selectedLanguage)
                                val saved = accountStore.signInWithEmailProfile(
                                    displayName = displayName.trim().ifBlank { pendingLocalVerifyEmail!!.substringBefore("@") },
                                    email = pendingLocalVerifyEmail!!,
                                    avatarLocalPath = avatarLocalPath,
                                    enableBiometric = enableBiometric,
                                    membershipPlan = selectedPlan
                                )
                                onAuthSuccess(saved)
                            } else {
                                errorMessage = "Código incorrecto. Ingresa los 6 dígitos de confirmación para validar tu correo."
                            }
                        },
                        modifier = Modifier.fillMaxWidth().height(50.dp).testTag("btn_confirm_local_code"),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF3FA37C), contentColor = Color.White)
                    ) {
                        Text("Confirmar registro y entrar", fontWeight = FontWeight.Bold)
                    }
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
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.8f),
                    textAlign = TextAlign.Center
                )
            }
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
            subtitle = "Confirma tu huella digital o clave del dispositivo para abrir MOCHILA",
            onSuccess = onUnlocked,
            onError = { err -> errorMsg = err }
        )
    }

    LaunchedEffect(Unit) {
        triggerPrompt()
    }

    val brandTokens = LocalMochilaTokens.current
    val primaryBtnContainer = if (brandTokens.isDarkCanvas) Color(0xFFF6F2E9) else MaterialTheme.colorScheme.primary
    val primaryBtnContent = if (brandTokens.isDarkCanvas) Color(0xFF153B2C) else MaterialTheme.colorScheme.onPrimary
    val subtleTextColor = if (brandTokens.isDarkCanvas) Color(0xFFD5E6DC) else MaterialTheme.colorScheme.onSurfaceVariant
    val errorTextColor = if (brandTokens.isDarkCanvas) Color(0xFFFFB4AB) else MaterialTheme.colorScheme.error
    val outlineBorderColor = if (brandTokens.isDarkCanvas) Color(0xFF7CB496) else MaterialTheme.colorScheme.outline

    MochilaF1F2Backdrop(
        modifier = modifier
            .fillMaxSize()
            .testTag("biometric_lock_screen")
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding(),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 420.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp, vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = Color(0xFF153B2C),
                    border = BorderStroke(
                        1.5.dp,
                        if (brandTokens.isDarkCanvas) Color(0xFF4C8A6D) else MaterialTheme.colorScheme.outlineVariant
                    ),
                    modifier = Modifier.size(72.dp)
                ) {
                    androidx.compose.foundation.Image(
                        painter = painterResource(id = R.drawable.ic_mochila_emblem),
                        contentDescription = "Emblema MOCHILA",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                Box(
                    modifier = Modifier
                        .size(84.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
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
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(44.dp)
                        )
                    }
                }
                Text(
                    text = account.displayName.ifBlank { "Usuario MOCHILA" },
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onBackground,
                    textAlign = TextAlign.Center
                )
                if (account.email.isNotBlank()) {
                    Text(
                        text = account.email,
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                        color = subtleTextColor,
                        textAlign = TextAlign.Center
                    )
                }
                Surface(
                    shape = CircleShape,
                    color = if (brandTokens.isDarkCanvas) Color(0xFF1F4E3C) else MaterialTheme.colorScheme.primaryContainer,
                    border = BorderStroke(
                        1.5.dp,
                        if (brandTokens.isDarkCanvas) Color(0xFF8CC4A6) else MaterialTheme.colorScheme.primary
                    ),
                    modifier = Modifier
                        .size(74.dp)
                        .clip(CircleShape)
                        .clickable { triggerPrompt() }
                        .testTag("btn_biometric_unlock_circle")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Fingerprint,
                            contentDescription = "Desbloquear con huella",
                            tint = if (brandTokens.isDarkCanvas) Color(0xFFF6F2E9) else MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(40.dp)
                        )
                    }
                }
                Text(
                    text = errorMsg ?: "Toca el ícono de huella para desbloquear tu cuenta.",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (errorMsg != null) errorTextColor else subtleTextColor,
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
                        containerColor = primaryBtnContainer,
                        contentColor = primaryBtnContent
                    )
                ) {
                    Icon(Icons.Rounded.Fingerprint, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Desbloquear con huella", fontWeight = FontWeight.Bold)
                }
                OutlinedButton(
                    onClick = onSignOutFallback,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("btn_biometric_switch_user"),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.2.dp, outlineBorderColor)
                ) {
                    Text(
                        text = "Cambiar de usuario",
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }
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
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 1.dp,
        border = BorderStroke(
            width = 1.dp,
            color = if (checked) MaterialTheme.colorScheme.primary.copy(alpha = 0.55f) else MaterialTheme.colorScheme.outlineVariant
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
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Text(
                    text = body,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
