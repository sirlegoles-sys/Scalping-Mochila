package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.domain.AppGovernanceRegistry
import com.example.domain.TaskInventoryStatus
import com.example.ui.ScalpingUiState
import com.example.ui.components.BrokerSelectorCard
import com.example.ui.components.NotificationControlsCard
import com.example.ui.components.SemanticPill
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberOnContainer
import com.example.ui.theme.CrimsonContainer
import com.example.ui.theme.CrimsonOnContainer
import com.example.ui.theme.CyanContainer
import com.example.ui.theme.CyanOnContainer
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.TextButton
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import coil.compose.AsyncImage
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.ViewCarousel
import com.example.data.CustomNavPreferencesStore
import com.example.domain.AppLanguage
import com.example.domain.AppLocalization
import com.example.ui.AppScreen
import com.example.ui.auth.BiometricLockHelper
import com.example.ui.theme.AppThemeStyle
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldOnContainer
import java.io.File

/**
 * PDF p.20: Ajustes — Clean 4-step user configuration at top;
 * technical Fixed Rules (R-01..R-12) and Master Inventory (39 IDs) collapsed by default.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AjustesScreen(
    state: ScalpingUiState,
    onBack: () -> Unit,
    onToggleAlertsPaused: (Boolean) -> Unit,
    onToggleViableOnly: (Boolean) -> Unit,
    onSetScanInterval: (Int) -> Unit,
    onToggleBackgroundService: (Boolean) -> Unit = {},
    onCheckUpdate: () -> Unit = {},
    onInstallUpdate: () -> Unit = {},
    onRequestPermissionRefresh: () -> Unit,
    onSendTestNotification: () -> Unit,
    onExportAuditJson: () -> Unit,
    onSelectThemeStyle: (AppThemeStyle) -> Unit = {},
    onSelectCountryLanguage: (String, String) -> Unit = { _, _ -> },
    onToggleAiServiceEnabled: (Boolean) -> Unit = {},
    onSavePersonalGeminiKey: (String) -> Unit = {},
    onClearPersonalGeminiKey: () -> Unit = {},
    onToggleAiPasswordLock: (Boolean) -> Unit = {},
    onUpdateAiPassword: (String, String) -> Unit = { _, _ -> },
    onPickProfileAvatarUri: (android.net.Uri) -> Unit = {},
    onToggleBiometricLock: (Boolean) -> Unit = {},
    onSignOut: () -> Unit = {},
    onDeleteAccount: () -> Unit = {},
    onSelectBroker: (String) -> Unit = {},
    onSetBrokerClockOffset: (Int) -> Unit = {},
    onOpenTechnicalLogs: () -> Unit = {},
    onOpenParityTests: () -> Unit = {},
    onOpenActivityHistory: () -> Unit = {},
    onToggleCustomNavScreen: (AppScreen) -> Unit = {},
    onMoveCustomNavScreen: (Int, Int) -> Unit = { _, _ -> },
    onResetCustomNavScreens: () -> Unit = {},
    onPlanChanged: (com.example.data.LocalUserAccountState) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val uiStrings = remember(state.languageCode) { AppLocalization.strings(state.languageCode) }
    val selectedCountry = remember(state.countryCode) { AppLocalization.countryFor(state.countryCode) }
    val localClockPreview = remember(state.timezoneId, selectedCountry.timezoneShortLabel) {
        AppLocalization.formatLocalClock12h(
            System.currentTimeMillis(),
            state.timezoneId,
            selectedCountry.timezoneShortLabel
        )
    }
    val context = androidx.compose.ui.platform.LocalContext.current
    val biometricCapable = remember(context) { BiometricLockHelper.isDeviceBiometricCapable(context) }
    val avatarPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) onPickProfileAvatarUri(uri)
    }
    val permLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {
        onRequestPermissionRefresh()
    }
    var showCreditsAndLogs by remember { mutableStateOf(false) }
    var showRules by remember { mutableStateOf(false) }
    var showInventory by remember { mutableStateOf(false) }
    var showAiKeyForm by remember { mutableStateOf(false) }
    var showAiPwdForm by remember { mutableStateOf(false) }
    var showDeleteAccountDialog by remember { mutableStateOf(false) }
    var planNoticeMessage by remember { mutableStateOf<String?>(null) }
    var geminiKeyDraft by remember { mutableStateOf("") }
    var emailConfirmDraft by remember(state.userEmail, state.aiSecurity.ownerEmail) {
        mutableStateOf(state.userEmail.ifBlank { state.aiSecurity.ownerEmail })
    }
    var newPasswordDraft by remember { mutableStateOf("") }

    if (showDeleteAccountDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteAccountDialog = false },
            title = { Text("¿Eliminar mi cuenta y todos mis datos?") },
            text = {
                Text(
                    "Esta acción eliminará permanentemente tu perfil en la nube privada, tus notas de bitácora sincronizadas y tu clave local de Gemini en este dispositivo, y cerrará tu sesión de inmediato."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteAccountDialog = false
                        onDeleteAccount()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    modifier = Modifier.testTag("btn_confirm_delete_account")
                ) {
                    Text("Sí, eliminar todo")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteAccountDialog = false }) {
                    Text("Cancelar")
                }
            }
        )
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Volver",
                        tint = MaterialTheme.colorScheme.onBackground
                    )
                }
                Column {
                    Text(
                        uiStrings.settingsTitle,
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        "Temas MOCHILA, barra personalizable, cuenta y avisos.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.78f)
                    )
                }
            }
        }

        // TU BRÓKER / PLATAFORMA DE TRADING (Personalizable: Pepperstone, IC Markets, OANDA, Binance, etc.)
        item {
            BrokerSelectorCard(
                selectedBroker = state.selectedBroker,
                onSelectBroker = onSelectBroker,
                brokerClockOffsetSec = state.brokerClockOffsetSec,
                onSetBrokerClockOffset = onSetBrokerClockOffset
            )
        }

        // CUENTA DE USUARIO Y NUBE PRIVADA (Google Sign-In + Firestore + Eliminación Play Store)
        item {
            Surface(
                modifier = Modifier.fillMaxWidth().testTag("ajustes_user_cloud_card"),
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f))
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            val avatarModel: Any? = remember(state.userAvatarPath, state.userPhotoUrl) {
                                if (state.userAvatarPath.isNotBlank() && File(state.userAvatarPath).exists()) {
                                    File(state.userAvatarPath)
                                } else {
                                    state.userPhotoUrl.takeIf { it.isNotBlank() }
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .size(54.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                    .clickable {
                                        avatarPickerLauncher.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    }
                                    .testTag("ajustes_avatar_picker"),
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
                                        imageVector = Icons.Filled.Person,
                                        contentDescription = "Cambiar foto de perfil",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(28.dp)
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .size(20.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primary),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.AddAPhoto,
                                        contentDescription = "Cambiar foto",
                                        tint = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.size(12.dp)
                                    )
                                }
                            }
                            Column {
                                Text(
                                    text = state.userDisplayName.ifBlank { "Cuenta de usuario" },
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                )
                                Text(
                                    text = state.userEmail.ifBlank { "Sesión activa" },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "Toca tu foto para cambiar rostro",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        SemanticPill(
                            text = state.cloudSyncStatus,
                            containerColor = EmeraldContainer.copy(alpha = 0.7f),
                            contentColor = EmeraldOnContainer
                        )
                    }

                    // Active Plan Selector: Gratis vs Pro (Enforced by ProAccessGate)
                    val accountStore = remember(context) { com.example.data.UserAccountStore(context) }
                    var storedAccount by remember { mutableStateOf(accountStore.read()) }
                    val activePlan = storedAccount.membershipPlan
                    val canActivatePro = remember(storedAccount.email, storedAccount.hasVerifiedPaidPro, state.userEmail) {
                        com.example.domain.ProAccessGate.canActivateProDirectly(
                            email = storedAccount.email.ifBlank { state.userEmail },
                            hasVerifiedPaidPro = storedAccount.hasVerifiedPaidPro
                        )
                    }
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("ajustes_membership_plan_card"),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Modalidad de acceso actual",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                                )
                                SemanticPill(
                                    text = if (storedAccount.isEffectivePro) "Plan Pro Activo" else "Plan Gratis ($0)",
                                    containerColor = if (storedAccount.isEffectivePro) AmberContainer else CyanContainer,
                                    contentColor = if (storedAccount.isEffectivePro) AmberOnContainer else CyanOnContainer
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                FilterChip(
                                    selected = activePlan == com.example.data.MembershipPlan.FREE,
                                    onClick = {
                                        val updated = accountStore.setMembershipPlan(com.example.data.MembershipPlan.FREE)
                                        storedAccount = updated
                                        planNoticeMessage = "Cambiaste a Plan Gratis ($0). Las herramientas Pro quedan bloqueadas."
                                        onPlanChanged(updated)
                                    },
                                    label = { Text("Plan Gratis ($0)") },
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("ajustes_plan_free")
                                )
                                FilterChip(
                                    selected = activePlan == com.example.data.MembershipPlan.PRO && storedAccount.isEffectivePro,
                                    onClick = {
                                        if (canActivatePro) {
                                            val updated = accountStore.setMembershipPlan(com.example.data.MembershipPlan.PRO)
                                            storedAccount = updated
                                            planNoticeMessage = "Plan Pro activado correctamente para tu cuenta."
                                            onPlanChanged(updated)
                                        } else {
                                            planNoticeMessage = "Plan Pro requiere suscripción paga activa en Google Play. Tu cuenta continúa en Plan Gratis ($0)."
                                        }
                                    },
                                    label = { Text(if (canActivatePro) "Plan Pro" else "Plan Pro (Suscripción)") },
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("ajustes_plan_pro")
                                )
                            }
                            planNoticeMessage?.let { note ->
                                Text(
                                    text = note,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = if (storedAccount.isEffectivePro) EmeraldOnContainer else AmberOnContainer
                                )
                            }
                            Text(
                                text = if (storedAccount.isEffectivePro) {
                                    "Plan Pro activo: acceso completo a Comparador multi-activo, Efectividad verificada, lectura IA de capturas/PDF y descarga de Informe Gerencial PDF."
                                } else {
                                    "Plan Gratis activo ($0/mes). Suscríbete a Plan Pro al lanzarse en Google Play para desbloquear análisis IA de adjuntos, comparador avanzado e informes gerenciales PDF."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    // Biometric Fingerprint Lock Switch
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Fingerprint,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Bloqueo con huella digital",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                                )
                                Text(
                                    text = if (biometricCapable) {
                                        "Pide huella o PIN del dispositivo al abrir tu cuenta."
                                    } else {
                                        "Configura huella o bloqueo de pantalla en Android para activarlo."
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = state.biometricLockEnabled,
                                enabled = biometricCapable,
                                onCheckedChange = onToggleBiometricLock,
                                modifier = Modifier.testTag("switch_biometric_lock")
                            )
                        }
                    }

                    Text(
                        text = "Tu configuración, estilo visual, filtros de mercado y bitácora se respaldan únicamente en tu espacio privado. Herramienta educativa y estadística; no ofrece asesoría financiera personalizada.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    state.cloudError?.let { err ->
                        Surface(
                            color = AmberContainer.copy(alpha = 0.55f),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = err,
                                style = MaterialTheme.typography.labelSmall,
                                color = AmberOnContainer,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        OutlinedButton(
                            onClick = onSignOut,
                            enabled = !state.isDeletingAccount,
                            modifier = Modifier.testTag("btn_sign_out")
                        ) {
                            Icon(Icons.Filled.Logout, contentDescription = null, modifier = Modifier.size(16.dp))
                            Text(" Cerrar sesión")
                        }
                        OutlinedButton(
                            onClick = { showDeleteAccountDialog = true },
                            enabled = !state.isDeletingAccount,
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = MaterialTheme.colorScheme.error
                            ),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
                            modifier = Modifier.testTag("btn_delete_account")
                        ) {
                            Icon(Icons.Filled.DeleteForever, contentDescription = null, modifier = Modifier.size(16.dp))
                            Text(if (state.isDeletingAccount) " Eliminando..." else " Eliminar mi cuenta y datos")
                        }
                    }
                }
            }
        }

        // PAÍS, IDIOMA Y ZONA HORARIA POR USUARIO (MULTI-IDIOMA + NUBE PRIVADA)
        item {
            Surface(
                modifier = Modifier.fillMaxWidth().testTag("ajustes_country_language_card"),
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Language,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Column {
                                Text(
                                    text = uiStrings.regionCardTitle,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                )
                                Text(
                                    text = uiStrings.regionCardSubtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        SemanticPill(
                            text = "${selectedCountry.flag} $localClockPreview",
                            containerColor = CyanContainer.copy(alpha = 0.72f),
                            contentColor = CyanOnContainer
                        )
                    }

                    Text(
                        text = uiStrings.languageLabel,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        AppLanguage.entries.forEach { lang ->
                            FilterChip(
                                selected = state.languageCode.equals(lang.code, ignoreCase = true),
                                onClick = { onSelectCountryLanguage(state.countryCode, lang.code) },
                                label = { Text(lang.nativeLabel, style = MaterialTheme.typography.labelMedium) },
                                modifier = Modifier.testTag("chip_lang_${lang.code}")
                            )
                        }
                    }

                    Text(
                        text = uiStrings.countryLabel,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        AppLocalization.countries.forEach { preset ->
                            FilterChip(
                                selected = state.countryCode.equals(preset.code, ignoreCase = true),
                                onClick = {
                                    onSelectCountryLanguage(preset.code, state.languageCode)
                                },
                                label = {
                                    Text(
                                        "${preset.flag} ${preset.name} (${preset.timezoneShortLabel})",
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                },
                                modifier = Modifier.testTag("chip_country_${preset.code.lowercase()}")
                            )
                        }
                    }
                }
            }
        }

        // ESTILO VISUAL (5 estilos de interfaz seleccionables)
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Palette,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Column {
                            Text(
                                "Estilo visual de la interfaz (${AppThemeStyle.entries.size} temas)",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                            )
                            Text(
                                "Toca cualquier estilo para cambiar colores al instante y guardarlo en tu nube.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        AppThemeStyle.entries.chunked(2).forEach { pair ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                pair.forEach { style ->
                                    val isSelected = state.themeStyle == style
                                    Surface(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clickable { onSelectThemeStyle(style) }
                                            .testTag("ajustes_theme_${style.id.lowercase()}"),
                                        color = if (isSelected) MaterialTheme.colorScheme.primaryContainer
                                        else MaterialTheme.colorScheme.surfaceContainerLow,
                                        shape = RoundedCornerShape(14.dp),
                                        border = BorderStroke(
                                            width = if (isSelected) 2.dp else 1.dp,
                                            color = if (isSelected) MaterialTheme.colorScheme.primary
                                            else MaterialTheme.colorScheme.outlineVariant
                                        )
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(28.dp)
                                                    .clip(CircleShape)
                                                    .background(style.previewBg),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(16.dp)
                                                        .clip(CircleShape)
                                                        .background(style.previewPrimary),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    if (isSelected) {
                                                        Icon(
                                                            imageVector = Icons.Filled.Check,
                                                            contentDescription = "Seleccionado",
                                                            tint = androidx.compose.ui.graphics.Color.White,
                                                            modifier = Modifier.size(11.dp)
                                                        )
                                                    }
                                                }
                                            }
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = style.label,
                                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                                    color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer
                                                    else MaterialTheme.colorScheme.onSurface
                                                )
                                                Text(
                                                    text = style.subtitle,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // PERSONALIZAR BARRA DE ACCESOS INFERIOR (M-04 / NAV-02)
        item {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("ajustes_custom_nav_card"),
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.ViewCarousel,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Column {
                                Text(
                                    text = "Personalizar accesos de la barra",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                )
                                Text(
                                    text = "Escoge y ordena tus accesos inferiores. Radar y Más permanecen siempre disponibles.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        IconButton(
                            onClick = onResetCustomNavScreens,
                            modifier = Modifier.testTag("btn_reset_custom_nav")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.RestartAlt,
                                contentDescription = "Restablecer accesos",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    // Active Pinned Slots with Up/Down Reorder Controls
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        state.customNavScreens.forEachIndexed { idx, scr ->
                            val isLocked = scr in CustomNavPreferencesStore.LOCKED_SCREENS
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("custom_nav_slot_${scr.name.lowercase()}")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${idx + 1}. ${CustomNavPreferencesStore.shortNavLabel(scr)}",
                                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = if (isLocked) "Acceso obligatorio siempre visible" else "Acceso personalizable",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        IconButton(
                                            onClick = { onMoveCustomNavScreen(idx, idx - 1) },
                                            enabled = idx > 0,
                                            modifier = Modifier.testTag("btn_nav_up_${scr.name.lowercase()}")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.ArrowUpward,
                                                contentDescription = "Subir acceso"
                                            )
                                        }
                                        IconButton(
                                            onClick = { onMoveCustomNavScreen(idx, idx + 1) },
                                            enabled = idx < state.customNavScreens.lastIndex,
                                            modifier = Modifier.testTag("btn_nav_down_${scr.name.lowercase()}")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.ArrowDownward,
                                                contentDescription = "Bajar acceso"
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Toggleable Destination Chips (all functions stay accessible in Más)
                    Text(
                        text = "Accesos disponibles para fijar (máximo ${CustomNavPreferencesStore.MAX_SLOTS}):",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        CustomNavPreferencesStore.ALLOWED_CUSTOM_SCREENS
                            .filterNot { it in CustomNavPreferencesStore.LOCKED_SCREENS }
                            .forEach { scr ->
                                val pinned = scr in state.customNavScreens
                                FilterChip(
                                    selected = pinned,
                                    onClick = { onToggleCustomNavScreen(scr) },
                                    label = {
                                        Text(
                                            CustomNavPreferencesStore.shortNavLabel(scr),
                                            style = MaterialTheme.typography.labelMedium
                                        )
                                    },
                                    modifier = Modifier.testTag("chip_custom_nav_${scr.name.lowercase()}")
                                )
                            }
                    }
                    Text(
                        text = "Personalizar accesos solo cambia la presentación: conserva todas las funciones en Más sin modificar permisos ni el motor.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // SERVICIO OPCIONAL DE IA CIENTÍFICA POR USUARIO (ENCENDER / APAGAR + CLAVE PERSONAL GEMINI)
        item {
            val sec = state.aiSecurity
            val activeAccountLabel = state.userEmail.ifBlank { sec.ownerEmail }
            Surface(
                modifier = Modifier.fillMaxWidth().testTag("ajustes_ai_account_card"),
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f))
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "Servicio de IA científica (opcional)",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                "Cuenta activa: $activeAccountLabel · Respuestas científicas y probabilísticas.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        SemanticPill(
                            text = when {
                                !sec.aiServiceEnabled -> "APAGADA"
                                sec.hasPersonalGeminiKey -> "ENLAZADA"
                                else -> "ACTIVA"
                            },
                            containerColor = when {
                                !sec.aiServiceEnabled -> AmberContainer.copy(alpha = 0.65f)
                                sec.hasPersonalGeminiKey -> EmeraldContainer.copy(alpha = 0.7f)
                                else -> CyanContainer.copy(alpha = 0.65f)
                            },
                            contentColor = when {
                                !sec.aiServiceEnabled -> AmberOnContainer
                                sec.hasPersonalGeminiKey -> EmeraldOnContainer
                                else -> CyanOnContainer
                            }
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Activar consultor IA en los avisos", style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = if (sec.aiServiceEnabled) {
                                    "ENCENDIDA: puedes consultar la IA científica dentro de cada aviso con tu cuenta."
                                } else {
                                    "APAGADA: los avisos muestran solo análisis técnico y proyección +30 min."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = sec.aiServiceEnabled,
                            onCheckedChange = onToggleAiServiceEnabled,
                            modifier = Modifier.testTag("switch_ai_service_enabled")
                        )
                    }

                    state.aiSecurityFeedback?.let { fb ->
                        Surface(
                            color = CyanContainer.copy(alpha = 0.55f),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = fb,
                                style = MaterialTheme.typography.labelSmall,
                                color = CyanOnContainer,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }

                    AnimatedVisibility(visible = sec.aiServiceEnabled) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                text = if (sec.hasPersonalGeminiKey) {
                                    "Tu clave personal de Gemini está vinculada localmente (${sec.maskedPersonalKey}). Se conserva aunque actualices la app."
                                } else {
                                    "Cada usuario puede vincular aquí su propia clave personal de Google AI Studio (gratis) una sola vez para usar la IA con su cuenta."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )

                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Button(
                                    onClick = { showAiKeyForm = !showAiKeyForm },
                                    modifier = Modifier.testTag("btn_toggle_gemini_key_form")
                                ) {
                                    Text(if (sec.hasPersonalGeminiKey) "Cambiar clave Gemini" else "Enlazar mi clave Gemini")
                                }
                                OutlinedButton(
                                    onClick = {
                                        runCatching {
                                            context.startActivity(
                                                android.content.Intent(
                                                    android.content.Intent.ACTION_VIEW,
                                                    android.net.Uri.parse(com.example.data.AiAccountSecurityStore.AI_STUDIO_KEY_URL)
                                                )
                                            )
                                        }
                                    }
                                ) {
                                    Text("Obtener clave AI Studio")
                                }
                                if (sec.hasPersonalGeminiKey) {
                                    OutlinedButton(onClick = onClearPersonalGeminiKey) {
                                        Text("Desvincular")
                                    }
                                }
                            }

                            AnimatedVisibility(visible = showAiKeyForm) {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    androidx.compose.material3.OutlinedTextField(
                                        value = geminiKeyDraft,
                                        onValueChange = { geminiKeyDraft = it },
                                        label = { Text("Pega tu clave API personal de Gemini") },
                                        visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth().testTag("input_ajustes_gemini_key")
                                    )
                                    Button(
                                        onClick = {
                                            onSavePersonalGeminiKey(geminiKeyDraft)
                                            geminiKeyDraft = ""
                                            showAiKeyForm = false
                                        },
                                        enabled = geminiKeyDraft.trim().length >= 20,
                                        modifier = Modifier.fillMaxWidth().testTag("btn_save_ajustes_gemini_key")
                                    ) {
                                        Text("Guardar clave en este celular")
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Pedir contraseña a terceros para usar IA", style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        text = if (sec.passwordProtectionEnabled) {
                                            "ACTIVADA: solicita contraseña al abrir la IA."
                                        } else {
                                            "APAGADA (uso personal directo con tu cuenta $activeAccountLabel)."
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Switch(
                                    checked = sec.passwordProtectionEnabled,
                                    onCheckedChange = { wantOn ->
                                        if (wantOn && !sec.hasPasswordConfigured) {
                                            showAiPwdForm = true
                                        } else {
                                            onToggleAiPasswordLock(wantOn)
                                        }
                                    },
                                    modifier = Modifier.testTag("switch_ai_password_lock")
                                )
                            }

                            OutlinedButton(
                                onClick = { showAiPwdForm = !showAiPwdForm },
                                modifier = Modifier.testTag("btn_toggle_ai_pwd_form")
                            ) {
                                Text(if (sec.hasPasswordConfigured) "Modificar contraseña (vía $activeAccountLabel)" else "Crear contraseña de acceso IA")
                            }

                            AnimatedVisibility(visible = showAiPwdForm) {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    androidx.compose.material3.OutlinedTextField(
                                        value = emailConfirmDraft,
                                        onValueChange = { emailConfirmDraft = it },
                                        label = { Text("Confirma tu correo Google titular") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth().testTag("input_ai_owner_email")
                                    )
                                    androidx.compose.material3.OutlinedTextField(
                                        value = newPasswordDraft,
                                        onValueChange = { newPasswordDraft = it },
                                        label = { Text("Nueva contraseña (mínimo 6 caracteres)") },
                                        visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth().testTag("input_ai_new_password")
                                    )
                                    Button(
                                        onClick = {
                                            onUpdateAiPassword(emailConfirmDraft, newPasswordDraft)
                                            newPasswordDraft = ""
                                            showAiPwdForm = false
                                        },
                                        enabled = newPasswordDraft.trim().length >= 6,
                                        modifier = Modifier.fillMaxWidth().testTag("btn_save_ai_password")
                                    ) {
                                        Text("Guardar contraseña cifrada")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // PASO 1: Permiso de notificaciones en Android
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("1. Avisos en tu celular", style = MaterialTheme.typography.titleSmall)
                        SemanticPill(
                            text = if (state.notificationPermissionGranted) "ACTIVO" else "FALTA ACTIVAR",
                            containerColor = if (state.notificationPermissionGranted) EmeraldContainer.copy(alpha = 0.65f) else AmberContainer.copy(alpha = 0.65f),
                            contentColor = if (state.notificationPermissionGranted) EmeraldOnContainer else AmberOnContainer
                        )
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (!state.notificationPermissionGranted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            Button(onClick = { permLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) }) {
                                Icon(Icons.Filled.NotificationsActive, contentDescription = null)
                                Text("Permitir alertas")
                            }
                        }
                        OutlinedButton(onClick = onSendTestNotification) {
                            Text("Enviar alerta de prueba")
                        }
                    }
                    state.lastNotificationReceipt?.let {
                        Text("Último acuse: $it", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }

        // PASO 2 & 3: Modo de avisos + Monitor con pantalla apagada + Frecuencia
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("2. Monitor con pantalla apagada", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "ENCIÉNDELO para recibir alertas con la app cerrada. En POCO: Batería → Sin restricciones.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = state.backgroundServiceEnabled,
                            onCheckedChange = onToggleBackgroundService,
                            modifier = Modifier.testTag("switch_ajustes_bg_service")
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("3. Solo avisos VIABLES", style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = if (state.viableOnlyNotifications) {
                                    "ENCENDIDO (recomendado): solo avisa setups VIABLES (Aviso, Recoger e Inval.) y silencia descartes."
                                } else {
                                    "APAGADO: también incluye seguimientos Spot en observación."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = state.viableOnlyNotifications,
                            onCheckedChange = onToggleViableOnly,
                            modifier = Modifier.testTag("switch_viable_only")
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Pausar notificaciones", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "Déjalo APAGADO para recibir alertas.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = state.alertsPaused,
                            onCheckedChange = onToggleAlertsPaused,
                            modifier = Modifier.testTag("switch_pause_alerts")
                        )
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Frecuencia de escaneo", style = MaterialTheme.typography.titleSmall)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf(15 to "15 s", 30 to "30 s", 60 to "60 s", 300 to "5 min").forEach { (sec, label) ->
                                androidx.compose.material3.FilterChip(
                                    selected = state.scanIntervalSeconds == sec,
                                    onClick = { onSetScanInterval(sec) },
                                    label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                                    modifier = Modifier.testTag("chip_interval_${sec}s")
                                )
                            }
                        }
                    }
                }
            }
        }

        // SESIÓN Y NOTIFICACIONES: Listado completo por tipo/estrategia + Silencio programado libre
        item {
            NotificationControlsCard()
        }

        // PASO 4: Actualización directa dentro de la app
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("4. Actualización automática (APK)", style = MaterialTheme.typography.titleSmall)
                        SemanticPill(
                            text = "v${com.example.BuildConfig.VERSION_NAME}",
                            containerColor = CyanContainer.copy(alpha = 0.6f),
                            contentColor = CyanOnContainer
                        )
                    }
                    Text(
                        text = state.updateActionMessage
                            ?: state.updateStatus?.statusMessage
                            ?: "Verifica nuevas versiones desde GitHub Releases y actualiza con 1 toque aquí adentro.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    state.updateProgressPct?.let { pct ->
                        androidx.compose.material3.LinearProgressIndicator(
                            progress = { pct / 100f },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        OutlinedButton(
                            onClick = onCheckUpdate,
                            enabled = !state.isCheckingUpdate && state.updateProgressPct == null,
                            modifier = Modifier.testTag("btn_check_update")
                        ) {
                            Text(if (state.isCheckingUpdate) "Buscando..." else "Buscar actualización")
                        }
                        if (state.updateStatus?.apkDownloadUrl != null && state.updateStatus.isUpdateAvailable) {
                            Button(
                                onClick = onInstallUpdate,
                                enabled = state.updateProgressPct == null,
                                modifier = Modifier.testTag("btn_install_update_ajustes")
                            ) {
                                Text(
                                    if (state.updateProgressPct != null) "Descargando ${state.updateProgressPct}%..."
                                    else "Actualizar ahora"
                                )
                            }
                        } else {
                            OutlinedButton(onClick = {
                                val target = state.updateStatus?.releasePageUrl
                                    ?: com.example.data.network.AppUpdateStatus.DEFAULT_RELEASES_URL
                                runCatching {
                                    context.startActivity(
                                        android.content.Intent(
                                            android.content.Intent.ACTION_VIEW,
                                            android.net.Uri.parse(target)
                                        )
                                    )
                                }
                            }) {
                                Text("Abrir Releases")
                            }
                        }
                        OutlinedButton(
                            onClick = {
                                val ok = com.example.ui.ManualPdfExporter.generateAndShare(context)
                                if (!ok) {
                                    android.widget.Toast.makeText(
                                        context,
                                        "No se pudo generar el Manual PDF en este dispositivo.",
                                        android.widget.Toast.LENGTH_SHORT
                                    ).show()
                                }
                            },
                            modifier = Modifier.testTag("btn_manual_pdf_ajustes")
                        ) {
                            Text("Manual PDF")
                        }
                        OutlinedButton(onClick = onExportAuditJson) {
                            Icon(Icons.Filled.Share, contentDescription = null)
                            Text("Respaldo JSON")
                        }
                    }
                }
            }
        }

        // Sección comercial colapsable: Acerca de, Créditos, Pruebas e Historiales
        item {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showCreditsAndLogs = !showCreditsAndLogs }
                    .testTag("ajustes_credits_and_logs_header"),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Row(
                    modifier = Modifier.padding(14.dp).fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Column {
                            Text(
                                "Acerca de, Créditos, Pruebas e Historiales",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                            )
                            Text(
                                "Versión v${com.example.BuildConfig.VERSION_NAME}, pruebas técnicas, historiales completos y documento de auditoría.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Icon(
                        imageVector = if (showCreditsAndLogs) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                        contentDescription = if (showCreditsAndLogs) "Ocultar pruebas e historiales" else "Ver pruebas e historiales"
                    )
                }
            }
        }
        item {
            AnimatedVisibility(visible = showCreditsAndLogs) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Scalping Mochila · v${com.example.BuildConfig.VERSION_NAME}",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                            )
                            Text(
                                text = "Herramienta educativa de análisis de mercado, seguimiento de planes y control financiero personal. No solicita credenciales de bróker ni ejecuta órdenes reales.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                OutlinedButton(
                                    onClick = onOpenTechnicalLogs,
                                    modifier = Modifier.heightIn(min = 48.dp).testTag("btn_open_technical_bitacora")
                                ) {
                                    Text("Bitácora y Diagnóstico")
                                }
                                OutlinedButton(
                                    onClick = onOpenParityTests,
                                    modifier = Modifier.heightIn(min = 48.dp).testTag("btn_open_parity_tests")
                                ) {
                                    Text("Pruebas y Laboratorio")
                                }
                                OutlinedButton(
                                    onClick = onOpenActivityHistory,
                                    modifier = Modifier.heightIn(min = 48.dp).testTag("btn_open_activity_history")
                                ) {
                                    Text("Historiales completos")
                                }
                                OutlinedButton(
                                    onClick = {
                                        val ok = com.example.ui.ManualPdfExporter.shareBundledTechnicalAuditPdf(context)
                                        if (!ok) {
                                            android.widget.Toast.makeText(
                                                context,
                                                "No se pudo abrir el PDF técnico en este dispositivo.",
                                                android.widget.Toast.LENGTH_SHORT
                                            ).show()
                                        }
                                    },
                                    modifier = Modifier.heightIn(min = 48.dp).testTag("btn_export_technical_audit_pdf")
                                ) {
                                    Text("Auditoría Técnica PDF")
                                }
                            }
                        }
                    }

                    // Sub-sección colapsable: Reglas fijas bloqueadas
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showRules = !showRules },
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp).fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Reglas de gobierno del motor (${AppGovernanceRegistry.fixedRules.size})", style = MaterialTheme.typography.labelLarge)
                                Text("Solo lectura (arquitectura interna).", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Icon(
                                imageVector = if (showRules) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                                contentDescription = if (showRules) "Ocultar reglas" else "Ver reglas"
                            )
                        }
                    }
                    AnimatedVisibility(visible = showRules) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            AppGovernanceRegistry.fixedRules.forEach { rule ->
                                Surface(
                                    modifier = Modifier.fillMaxWidth(),
                                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                                ) {
                                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                        Text("${rule.id} · ${rule.title}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
                                        Text(rule.ruleText, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                    }

                    // Sub-sección colapsable: Inventario técnico por ID
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showInventory = !showInventory },
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp).fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Inventario técnico por ID (${AppGovernanceRegistry.taskInventory.size})", style = MaterialTheme.typography.labelLarge)
                                Text("Registro de auditoría técnica.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Icon(
                                imageVector = if (showInventory) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                                contentDescription = if (showInventory) "Ocultar inventario" else "Ver inventario"
                            )
                        }
                    }
                    AnimatedVisibility(visible = showInventory) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(AppGovernanceRegistry.PRIMARY_CLOSURE_LABEL, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                            Text(AppGovernanceRegistry.MASTER_COUNTER_LABEL, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(AppGovernanceRegistry.IMPROVEMENTS_COUNTER_LABEL, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            AppGovernanceRegistry.taskInventory.forEach { item ->
                                val (bg, fg) = when (item.status) {
                                    TaskInventoryStatus.CERRADA_VERIFICADA -> EmeraldContainer.copy(alpha = 0.6f) to EmeraldOnContainer
                                    TaskInventoryStatus.IMPLEMENTADA_LOCAL -> CyanContainer.copy(alpha = 0.55f) to CyanOnContainer
                                    TaskInventoryStatus.AMARILLA_ACTIVA -> AmberContainer.copy(alpha = 0.55f) to AmberOnContainer
                                    TaskInventoryStatus.ROJA_ACTIVA -> CrimsonContainer.copy(alpha = 0.6f) to CrimsonOnContainer
                                    TaskInventoryStatus.NO_VERIFICADO -> MaterialTheme.colorScheme.surfaceContainerHigh to MaterialTheme.colorScheme.onSurfaceVariant
                                }
                                Surface(
                                    modifier = Modifier.fillMaxWidth(),
                                    color = MaterialTheme.colorScheme.surfaceContainer,
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                                ) {
                                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text("${item.id} · ${item.pillar}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                            SemanticPill(item.status.label, bg, fg)
                                        }
                                        Text(item.title, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
                                        Text(item.verificationNote, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
