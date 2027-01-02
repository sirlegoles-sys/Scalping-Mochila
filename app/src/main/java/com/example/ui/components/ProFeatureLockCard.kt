package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalMochilaTokens

/**
 * Clean commercial Pro feature gate shown to Plan Gratis users when accessing Pro-exclusive tools.
 */
@Composable
fun ProFeatureLockCard(
    featureTitle: String,
    featureDescription: String,
    onOpenPlanSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalMochilaTokens.current
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("pro_feature_lock_card"),
        shape = RoundedCornerShape(18.dp),
        color = tokens.heroBannerBg,
        border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.7f))
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = tokens.heroBannerContent.copy(alpha = 0.10f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary),
                    modifier = Modifier.size(38.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.WorkspacePremium,
                        contentDescription = "Función exclusiva Plan Pro",
                        tint = MaterialTheme.colorScheme.tertiaryContainer,
                        modifier = Modifier.padding(7.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "EXCLUSIVO PLAN PRO",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Black),
                        color = MaterialTheme.colorScheme.tertiaryContainer
                    )
                    Text(
                        text = featureTitle,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = tokens.heroBannerContent
                    )
                }
                Icon(
                    imageVector = Icons.Rounded.Lock,
                    contentDescription = "Bloqueado en Plan Gratis",
                    tint = tokens.heroBannerContent.copy(alpha = 0.75f),
                    modifier = Modifier.size(20.dp)
                )
            }
            Text(
                text = featureDescription,
                style = MaterialTheme.typography.bodySmall,
                color = tokens.heroBannerContent.copy(alpha = 0.88f)
            )
            Button(
                onClick = onOpenPlanSettings,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("btn_upgrade_to_pro"),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                    contentColor = MaterialTheme.colorScheme.onTertiaryContainer
                )
            ) {
                Text(
                    text = "Ver Suscripción Plan Pro",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold)
                )
            }
        }
    }
}
