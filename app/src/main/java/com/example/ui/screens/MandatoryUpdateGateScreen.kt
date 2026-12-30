package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.Image
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.network.AppUpdateStatus
import com.example.ui.theme.CeruleanPrimary
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.IceWhiteBg
import com.example.ui.theme.PureWhiteCard
import com.example.ui.theme.SoftIceElevated
import com.example.ui.theme.SubtleSlateBorder
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

/**
 * Mandatory Full-Screen Blocking Update Gate shown when the app is launched from closed
 * and a newer release is already published. Styled in official Shield Daylight palette.
 */
@Composable
fun MandatoryUpdateGateScreen(
    status: AppUpdateStatus,
    downloadProgressPct: Int?,
    actionMessage: String?,
    isRechecking: Boolean,
    onInstallNow: () -> Unit,
    onRecheck: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val isDownloading = downloadProgressPct != null

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(IceWhiteBg)
            .safeDrawingPadding()
            .testTag("mandatory_update_gate_screen"),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 480.dp)
                .padding(20.dp),
            shape = RoundedCornerShape(24.dp),
            color = PureWhiteCard,
            shadowElevation = 4.dp,
            border = BorderStroke(1.dp, SubtleSlateBorder)
        ) {
            Column(
                modifier = Modifier.padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.ic_lion_shield_logo),
                    contentDescription = "Escudo Scalping Mochila",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.size(84.dp)
                )

                Text(
                    text = "Actualización obligatoria disponible",
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold),
                    color = TextPrimary,
                    textAlign = TextAlign.Center
                )

                Text(
                    text = "Tu versión actual es v${status.currentVersionName} y ya existe la nueva versión ${status.latestTag ?: "reciente"}. Para continuar usando Scalping Mochila debes actualizar primero.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                    textAlign = TextAlign.Center
                )

                if (isDownloading) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        LinearProgressIndicator(
                            progress = { (downloadProgressPct ?: 0).coerceIn(0, 100) / 100f },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(4.dp)),
                            color = EmeraldPrimary,
                            trackColor = SoftIceElevated
                        )
                        Text(
                            text = "Descargando actualización: ${downloadProgressPct ?: 0}%",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = EmeraldPrimary,
                            modifier = Modifier.fillMaxWidth(),
                            textAlign = TextAlign.Center
                        )
                    }
                }

                if (!actionMessage.isNullOrBlank()) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        color = SoftIceElevated,
                        border = BorderStroke(1.dp, SubtleSlateBorder)
                    ) {
                        Text(
                            text = actionMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = TextPrimary,
                            modifier = Modifier.padding(12.dp),
                            textAlign = TextAlign.Center
                        )
                    }
                }

                Button(
                    onClick = onInstallNow,
                    enabled = !isDownloading && status.apkDownloadUrl != null,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("btn_mandatory_update_install"),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CeruleanPrimary,
                        contentColor = Color.White
                    )
                ) {
                    if (isDownloading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = Color.White,
                            strokeWidth = 2.5.dp
                        )
                        Spacer(Modifier.width(10.dp))
                        Text("Descargando APK...", fontWeight = FontWeight.Bold)
                    } else {
                        Icon(Icons.Rounded.SystemUpdate, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Descargar e instalar ahora", fontWeight = FontWeight.Bold)
                    }
                }

                OutlinedButton(
                    onClick = onRecheck,
                    enabled = !isDownloading && !isRechecking,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("btn_mandatory_update_recheck"),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, SubtleSlateBorder)
                ) {
                    if (isRechecking) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = CeruleanPrimary)
                        Spacer(Modifier.width(8.dp))
                    } else {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, tint = TextPrimary, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                    }
                    Text("Comprobar de nuevo", color = TextPrimary)
                }

                OutlinedButton(
                    onClick = {
                        runCatching {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(status.releasePageUrl)))
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, SubtleSlateBorder)
                ) {
                    Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Abrir página de descargas", color = TextSecondary)
                }
            }
        }
    }
}
