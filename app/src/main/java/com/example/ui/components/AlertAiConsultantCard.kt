package com.example.ui.components

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.data.AiAccessSecurityState
import com.example.data.AiAccountSecurityStore
import com.example.data.SignalDirection
import com.example.data.SignalFolio
import com.example.data.network.AlertAiConsultantClient
import com.example.data.network.AlertAiMessage
import com.example.domain.InstrumentCatalog
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberOnContainer
import com.example.ui.theme.CrimsonContainer
import com.example.ui.theme.CrimsonOnContainer
import com.example.ui.theme.CyanContainer
import com.example.ui.theme.CyanOnContainer
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldOnContainer

data class AlertAiPanelState(
    val signalId: String = "",
    val messages: List<AlertAiMessage> = emptyList(),
    val isLoading: Boolean = false,
    val streamingText: String? = null,
    val errorMessage: String? = null,
    val lastFailedQuestion: String? = null,
    val needsAccountSetup: Boolean = false
)

/**
 * Interactive Scientific, Probabilistic & Financial In-App Gemini AI Consultant Card:
 * - Strictly scientific, probabilistic & financial analysis in Spanish.
 * - Supports both Firebase AI Logic (AI Studio) and personal Gemini account direct link (GitHub APKs).
 * - Optional session password lock for sharing access with third parties (direct access for owner).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AlertAiConsultantCard(
    folio: SignalFolio,
    aiState: AlertAiPanelState,
    aiSecurity: AiAccessSecurityState = AiAccessSecurityState(),
    initiallyExpanded: Boolean = true,
    onAskQuestion: (SignalFolio, String) -> Unit,
    onClearChat: (String) -> Unit,
    onSavePersonalGeminiKey: (String, SignalFolio?, String?) -> Unit = { _, _, _ -> },
    onUnlockWithPassword: (String) -> Boolean = { true },
    onOpenAiSettings: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val keyboardController = LocalSoftwareKeyboardController.current
    var expanded by remember(folio.signalId, initiallyExpanded) { mutableStateOf(initiallyExpanded) }
    var customInput by remember(folio.signalId) { mutableStateOf("") }
    var showInlineKeySetup by remember(folio.signalId, aiState.needsAccountSetup) {
        mutableStateOf(aiState.needsAccountSetup && !aiSecurity.hasPersonalGeminiKey)
    }
    var keyInput by remember { mutableStateOf("") }
    var unlockInput by remember { mutableStateOf("") }
    var unlockError by remember { mutableStateOf<String?>(null) }

    val suggested = remember(folio.signalId) {
        AlertAiConsultantClient.suggestedQuestionsFor(folio)
    }
    val followUps = remember(folio.signalId) {
        AlertAiConsultantClient.followUpQuestionsAfterReply(folio)
    }
    val assetShort = InstrumentCatalog.shortFullName(folio.symbol)
    val dirLabel = when (folio.direction) {
        SignalDirection.LONG -> "ENTRADA AL ALZA ↑"
        SignalDirection.SHORT -> "ENTRADA A LA BAJA ↓"
        SignalDirection.NEUTRAL -> "OBSERVACIÓN"
    }
    val isSameSignal = aiState.signalId == folio.signalId
    val messages = if (isSameSignal) aiState.messages else emptyList()
    val isLoading = isSameSignal && aiState.isLoading
    val streaming = if (isSameSignal) aiState.streamingText else null
    val errorMsg = if (isSameSignal) aiState.errorMessage else null
    val failedQuestion = if (isSameSignal) aiState.lastFailedQuestion else null
    val hasAiReply = messages.any { !it.isUser }

    fun submitCustomQuestion() {
        val trimmed = customInput.trim()
        if (trimmed.isNotEmpty() && !isLoading) {
            customInput = ""
            keyboardController?.hide()
            onAskQuestion(folio, trimmed)
        }
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("alert_ai_consultant_card"),
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(22.dp),
        shadowElevation = 3.dp,
        border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clickable { expanded = !expanded },
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Psychology,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(24.dp)
                    )
                    Column {
                        Text(
                            text = "IA Científica · Probabilística · Financiera",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "Cuenta ${aiSecurity.ownerEmail} · $assetShort ($dirLabel)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (messages.isNotEmpty() && !isLoading) {
                        IconButton(onClick = { onClearChat(folio.signalId) }) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = "Limpiar conversación",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Icon(
                        imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                        contentDescription = if (expanded) "Ocultar IA" else "Abrir IA",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }

            // Status pills row
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                SemanticPill(
                    text = when {
                        !aiSecurity.aiServiceEnabled -> "Servicio IA apagado"
                        aiSecurity.hasPersonalGeminiKey -> "Clave personal activa (${aiSecurity.maskedPersonalKey})"
                        else -> "Enlace Firebase IA"
                    },
                    containerColor = when {
                        !aiSecurity.aiServiceEnabled -> AmberContainer.copy(alpha = 0.65f)
                        aiSecurity.hasPersonalGeminiKey -> EmeraldContainer.copy(alpha = 0.7f)
                        else -> CyanContainer.copy(alpha = 0.65f)
                    },
                    contentColor = when {
                        !aiSecurity.aiServiceEnabled -> AmberOnContainer
                        aiSecurity.hasPersonalGeminiKey -> EmeraldOnContainer
                        else -> CyanOnContainer
                    }
                )
                if (aiSecurity.aiServiceEnabled && aiSecurity.passwordProtectionEnabled) {
                    SemanticPill(
                        text = if (aiSecurity.isUnlockedThisSession) "Acceso desbloqueado" else "Protegido con clave",
                        containerColor = AmberContainer.copy(alpha = 0.65f),
                        contentColor = AmberOnContainer
                    )
                }
            }

            AnimatedVisibility(visible = expanded) {
                if (!aiSecurity.aiServiceEnabled) {
                    Surface(
                        modifier = Modifier.fillMaxWidth().testTag("ai_disabled_guidance_card"),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "El consultor de IA está desactivado en tu cuenta.",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Para activar el análisis científico por IA, entra a Ajustes → Servicio de IA, enciende el interruptor y vincula tu propia clave API de Gemini con tu cuenta de Google.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Button(
                                onClick = onOpenAiSettings,
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("btn_enable_ai_in_settings")
                            ) {
                                Icon(Icons.Rounded.Key, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Activar servicio de IA en Ajustes")
                            }
                        }
                    }
                } else if (aiSecurity.passwordProtectionEnabled && !aiSecurity.isUnlockedThisSession) {
                    // Optional third-party password gate
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        color = AmberContainer.copy(alpha = 0.35f),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, AmberOnContainer.copy(alpha = 0.3f))
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Rounded.Lock, contentDescription = null, tint = AmberOnContainer, modifier = Modifier.size(18.dp))
                                Text(
                                    text = "Acceso IA protegido por contraseña (${aiSecurity.ownerEmail})",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = AmberOnContainer
                                )
                            }
                            OutlinedTextField(
                                value = unlockInput,
                                onValueChange = {
                                    unlockInput = it
                                    unlockError = null
                                },
                                label = { Text("Contraseña de acceso IA") },
                                visualTransformation = PasswordVisualTransformation(),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth().testTag("input_ai_unlock_password")
                            )
                            unlockError?.let {
                                Text(it, style = MaterialTheme.typography.labelSmall, color = CrimsonOnContainer)
                            }
                            Button(
                                onClick = {
                                    val ok = onUnlockWithPassword(unlockInput)
                                    if (ok) {
                                        unlockInput = ""
                                        unlockError = null
                                    } else {
                                        unlockError = "Contraseña incorrecta. Puedes cambiarla en Ajustes con tu correo ${aiSecurity.ownerEmail}."
                                    }
                                },
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                            ) {
                                Text("Desbloquear IA para esta sesión")
                            }
                        }
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        // 1-tap Primary Ratification CTA when chat is empty
                        if (messages.isEmpty() && !isLoading && streaming == null) {
                            Button(
                                onClick = { onAskQuestion(folio, suggested.first()) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("btn_ai_ratify_now")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text("Evaluar probabilidad y ratificar aviso")
                            }
                        }

                        // Suggested Ratification Prompts
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "Preguntas científicas y probabilísticas sugeridas:",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                suggested.forEachIndexed { idx, prompt ->
                                    Surface(
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .clickable(enabled = !isLoading) {
                                                onAskQuestion(folio, prompt)
                                            }
                                            .testTag("ai_suggested_q_$idx"),
                                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f),
                                        shape = RoundedCornerShape(14.dp)
                                    ) {
                                        Text(
                                            text = prompt,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                                        )
                                    }
                                }
                            }
                        }

                        // Conversation History + Streaming Output
                        if (messages.isNotEmpty() || isLoading || streaming != null || errorMsg != null) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        }

                        messages.forEach { msg ->
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                color = if (msg.isUser) {
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
                                } else {
                                    EmeraldContainer.copy(alpha = 0.35f)
                                },
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(
                                    1.dp,
                                    if (msg.isUser) MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)
                                    else EmeraldOnContainer.copy(alpha = 0.25f)
                                )
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = if (msg.isUser) "Tu consulta" else "Análisis Científico-Financiero IA · $assetShort",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = if (msg.isUser) MaterialTheme.colorScheme.primary else EmeraldOnContainer
                                    )
                                    Text(
                                        text = msg.text,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }

                        // Follow-up chips specifically asking about the AI's previous response
                        if (hasAiReply && !isLoading && streaming == null) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = "Profundizar sobre la respuesta anterior de la IA:",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = EmeraldOnContainer
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    followUps.forEachIndexed { idx, followUp ->
                                        Surface(
                                            modifier = Modifier
                                                .heightIn(min = 48.dp)
                                                .clickable(enabled = !isLoading) {
                                                    onAskQuestion(folio, followUp)
                                                }
                                                .testTag("ai_followup_q_$idx"),
                                            color = EmeraldContainer.copy(alpha = 0.45f),
                                            shape = RoundedCornerShape(14.dp),
                                            border = BorderStroke(0.8.dp, EmeraldOnContainer.copy(alpha = 0.3f))
                                        ) {
                                            Text(
                                                text = followUp,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = EmeraldOnContainer,
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (streaming != null) {
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                color = EmeraldContainer.copy(alpha = 0.3f),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = "IA evaluando probabilidades en $assetShort...",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = EmeraldOnContainer
                                    )
                                    Text(
                                        text = streaming,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        } else if (isLoading) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.padding(vertical = 4.dp)
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp
                                )
                                Text(
                                    text = "Calculando análisis científico y probabilístico en $assetShort...",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        if (errorMsg != null) {
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                color = CrimsonContainer.copy(alpha = 0.5f),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.Top,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.ErrorOutline,
                                            contentDescription = null,
                                            tint = CrimsonOnContainer,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Text(
                                            text = errorMsg,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = CrimsonOnContainer
                                        )
                                    }
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Button(
                                            onClick = { showInlineKeySetup = !showInlineKeySetup },
                                            modifier = Modifier.heightIn(min = 48.dp).testTag("btn_ai_connect_account")
                                        ) {
                                            Icon(Icons.Rounded.Key, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text("Conectar mi cuenta Gemini")
                                        }
                                        if (!failedQuestion.isNullOrBlank() && !isLoading) {
                                            OutlinedButton(
                                                onClick = { onAskQuestion(folio, failedQuestion) },
                                                modifier = Modifier
                                                    .heightIn(min = 48.dp)
                                                    .testTag("btn_ai_retry")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Refresh,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                Spacer(Modifier.width(6.dp))
                                                Text("Reintentar")
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Inline 1-time personal Gemini account linker right inside the alert card!
                        AnimatedVisibility(visible = showInlineKeySetup) {
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                color = CyanContainer.copy(alpha = 0.45f),
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, CyanOnContainer.copy(alpha = 0.35f))
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = "Enlazar tu cuenta Gemini (${aiSecurity.ownerEmail}) — 1 sola vez",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        color = CyanOnContainer
                                    )
                                    Text(
                                        text = "1) Toca «Obtener clave» (se abre con tu cuenta Google). 2) Copia tu clave API de Gemini y pégala abajo. Queda guardada solo en tu celular y se conserva al actualizar la APK.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    OutlinedButton(
                                        onClick = {
                                            runCatching {
                                                context.startActivity(
                                                    Intent(Intent.ACTION_VIEW, Uri.parse(AiAccountSecurityStore.AI_STUDIO_KEY_URL))
                                                )
                                            }
                                        },
                                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                                    ) {
                                        Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("1. Obtener clave en Google AI Studio")
                                    }
                                    OutlinedTextField(
                                        value = keyInput,
                                        onValueChange = { keyInput = it },
                                        label = { Text("2. Pega aquí tu clave Gemini") },
                                        visualTransformation = PasswordVisualTransformation(),
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth().testTag("input_inline_gemini_key")
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Button(
                                            onClick = {
                                                val qToRetry = failedQuestion ?: suggested.first()
                                                onSavePersonalGeminiKey(keyInput, folio, qToRetry)
                                                keyInput = ""
                                                showInlineKeySetup = false
                                            },
                                            enabled = keyInput.trim().length >= 20,
                                            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("btn_save_inline_gemini_key")
                                        ) {
                                            Text("Guardar y consultar")
                                        }
                                        OutlinedButton(
                                            onClick = onOpenAiSettings,
                                            modifier = Modifier.heightIn(min = 48.dp)
                                        ) {
                                            Text("Ajustes IA")
                                        }
                                    }
                                }
                            }
                        }

                        // Free-text custom question / follow-up bar
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = customInput,
                                onValueChange = { customInput = it },
                                placeholder = {
                                    Text(
                                        if (hasAiReply) "Pregunta técnica/financiera sobre la respuesta anterior..."
                                        else "Haz cualquier pregunta financiera o probabilística...",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                },
                                singleLine = true,
                                enabled = !isLoading,
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                                keyboardActions = KeyboardActions(onSend = { submitCustomQuestion() }),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("input_ai_question")
                            )
                            FilledIconButton(
                                onClick = { submitCustomQuestion() },
                                enabled = !isLoading && customInput.isNotBlank(),
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("btn_send_ai_question")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.Send,
                                    contentDescription = "Enviar pregunta a la IA"
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
