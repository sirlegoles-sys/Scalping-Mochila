package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.example.data.ConfidenceBand
import com.example.data.GovernanceState
import com.example.data.OperationalStatus
import com.example.data.OutcomeTrafficLight
import com.example.data.SignalDirection
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberOnContainer
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CrimsonBlocked
import com.example.ui.theme.CrimsonContainer
import com.example.ui.theme.CrimsonOnContainer
import com.example.ui.theme.CyanContainer
import com.example.ui.theme.CyanLab
import com.example.ui.theme.CyanOnContainer
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldOnContainer
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.SlateElevated
import com.example.ui.theme.SlateNeutral

@Composable
fun SemanticPill(
    text: String,
    containerColor: Color,
    contentColor: Color,
    borderColor: Color = contentColor.copy(alpha = 0.25f),
    icon: ImageVector? = null,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = containerColor,
        contentColor = contentColor,
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, borderColor)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(13.dp)
                )
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1
            )
        }
    }
}

@Composable
fun GovernanceBadge(state: GovernanceState, modifier: Modifier = Modifier) {
    when (state) {
        GovernanceState.BLOQUEA -> SemanticPill(
            text = "BLOQUEA",
            containerColor = CrimsonContainer.copy(alpha = 0.65f),
            contentColor = CrimsonOnContainer,
            borderColor = CrimsonBlocked.copy(alpha = 0.5f),
            icon = Icons.Filled.Block,
            modifier = modifier
        )
        GovernanceState.SOLO_LABORATORIO -> SemanticPill(
            text = "SOLO_LAB",
            containerColor = CyanContainer.copy(alpha = 0.65f),
            contentColor = CyanOnContainer,
            borderColor = CyanLab.copy(alpha = 0.5f),
            icon = Icons.Filled.Science,
            modifier = modifier
        )
        GovernanceState.PROCESA_EN_LABORATORIO -> SemanticPill(
            text = "REPLAY_LAB",
            containerColor = AmberContainer.copy(alpha = 0.65f),
            contentColor = AmberOnContainer,
            borderColor = AmberWarning.copy(alpha = 0.5f),
            icon = Icons.Filled.History,
            modifier = modifier
        )
    }
}

@Composable
fun TrafficLightBadge(light: OutcomeTrafficLight, modifier: Modifier = Modifier) {
    when (light) {
        OutcomeTrafficLight.VERDE -> SemanticPill(
            text = "VERDE",
            containerColor = EmeraldContainer.copy(alpha = 0.7f),
            contentColor = EmeraldOnContainer,
            borderColor = EmeraldPrimary.copy(alpha = 0.5f),
            icon = Icons.Filled.CheckCircle,
            modifier = modifier
        )
        OutcomeTrafficLight.AMARILLO -> SemanticPill(
            text = "AMARILLO",
            containerColor = AmberContainer.copy(alpha = 0.7f),
            contentColor = AmberOnContainer,
            borderColor = AmberWarning.copy(alpha = 0.5f),
            icon = Icons.Filled.Warning,
            modifier = modifier
        )
        OutcomeTrafficLight.ROJO -> SemanticPill(
            text = "ROJO",
            containerColor = CrimsonContainer.copy(alpha = 0.7f),
            contentColor = CrimsonOnContainer,
            borderColor = CrimsonBlocked.copy(alpha = 0.5f),
            icon = Icons.Filled.Block,
            modifier = modifier
        )
        OutcomeTrafficLight.BLANCO -> SemanticPill(
            text = "BLANCO",
            containerColor = SlateElevated,
            contentColor = SlateNeutral,
            borderColor = SlateNeutral.copy(alpha = 0.35f),
            icon = Icons.Filled.Info,
            modifier = modifier
        )
    }
}

@Composable
fun ConfidenceBadge(band: ConfidenceBand, modifier: Modifier = Modifier) {
    val (bg, fg) = when (band) {
        ConfidenceBand.LAB -> CyanContainer.copy(alpha = 0.45f) to CyanLab
        ConfidenceBand.PRIMARY -> AmberContainer.copy(alpha = 0.45f) to AmberWarning
        ConfidenceBand.VERIFIED -> EmeraldContainer.copy(alpha = 0.55f) to EmeraldPrimary
    }
    SemanticPill(
        text = band.label,
        containerColor = bg,
        contentColor = fg,
        modifier = modifier
    )
}

@Composable
fun DirectionBadge(direction: SignalDirection, modifier: Modifier = Modifier) {
    val (bg, fg) = when (direction) {
        SignalDirection.LONG -> EmeraldContainer.copy(alpha = 0.55f) to EmeraldPrimary
        SignalDirection.SHORT -> CrimsonContainer.copy(alpha = 0.55f) to CrimsonBlocked
        SignalDirection.NEUTRAL -> SlateElevated to SlateNeutral
    }
    SemanticPill(
        text = direction.label,
        containerColor = bg,
        contentColor = fg,
        modifier = modifier
    )
}

@Composable
fun OperationalStatusBadge(status: OperationalStatus, modifier: Modifier = Modifier) {
    when (status) {
        OperationalStatus.VIABLE -> SemanticPill(
            text = "VIABLE",
            containerColor = EmeraldContainer.copy(alpha = 0.8f),
            contentColor = EmeraldOnContainer,
            borderColor = EmeraldPrimary.copy(alpha = 0.7f),
            icon = Icons.Filled.CheckCircle,
            modifier = modifier
        )
        OperationalStatus.SEGUIMIENTO -> SemanticPill(
            text = "SEGUIMIENTO",
            containerColor = CyanContainer.copy(alpha = 0.6f),
            contentColor = CyanOnContainer,
            borderColor = CyanLab.copy(alpha = 0.5f),
            icon = Icons.Filled.Science,
            modifier = modifier
        )
        OperationalStatus.NO_VIABLE -> SemanticPill(
            text = "NO VIABLE",
            containerColor = CrimsonContainer.copy(alpha = 0.7f),
            contentColor = CrimsonOnContainer,
            borderColor = CrimsonBlocked.copy(alpha = 0.6f),
            icon = Icons.Filled.Block,
            modifier = modifier
        )
        OperationalStatus.NO_EVALUABLE -> SemanticPill(
            text = "NO EVALUABLE",
            containerColor = SlateElevated,
            contentColor = SlateNeutral,
            borderColor = SlateNeutral.copy(alpha = 0.35f),
            icon = Icons.Filled.Info,
            modifier = modifier
        )
    }
}
