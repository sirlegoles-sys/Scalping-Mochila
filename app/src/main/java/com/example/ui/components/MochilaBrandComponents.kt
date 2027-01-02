package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.LocalMochilaTokens

/**
 * Reproducible MOCHILA brand lockup (backpack emblem + rounded vector wordmark + SWING & SCALPING).
 * Never shows concept numbers ("21") or candles inside the letter A.
 */
@Composable
fun MochilaBrandLockup(
    wordmarkTint: Color,
    descriptorColor: Color,
    modifier: Modifier = Modifier,
    emblemSize: Dp = 36.dp,
    wordmarkHeight: Dp = 18.dp,
    showEmblem: Boolean = true
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (showEmblem) {
            Image(
                painter = painterResource(id = R.drawable.ic_mochila_emblem),
                contentDescription = "Emblema MOCHILA",
                modifier = Modifier.size(emblemSize),
                contentScale = ContentScale.Fit
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Image(
                painter = painterResource(id = R.drawable.ic_mochila_wordmark),
                contentDescription = "MOCHILA",
                colorFilter = ColorFilter.tint(wordmarkTint),
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .height(wordmarkHeight)
                    .width(wordmarkHeight * 5.2f)
            )
            Text(
                text = "SWING & SCALPING",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.1.sp,
                    fontSize = 9.sp,
                    lineHeight = 11.sp
                ),
                color = descriptorColor,
                maxLines = 1
            )
        }
    }
}

/**
 * Secondary brand seal: stylized lion integrated with smooth M curve.
 * Used only as secondary seal (never replaces the backpack launcher icon).
 */
@Composable
fun MochilaLionSecondarySeal(
    modifier: Modifier = Modifier,
    size: Dp = 32.dp
) {
    Image(
        painter = painterResource(id = R.drawable.ic_mochila_lion_m),
        contentDescription = "Sello secundario León M de MOCHILA",
        modifier = modifier.size(size),
        contentScale = ContentScale.Fit
    )
}

/**
 * Discreet F1/F2 organic MOCHILA background motif:
 * - Soft flowing M-shaped journey curve watermark + subtle bottom rising cadence bars
 * - Strictly low-alpha decorative texture (NO purple candles, NO busy F3 wallpaper, never competes with data).
 */
@Composable
fun MochilaF1F2Backdrop(
    modifier: Modifier = Modifier,
    showSubtleBars: Boolean = true,
    content: @Composable () -> Unit
) {
    val tokens = LocalMochilaTokens.current
    Box(modifier = modifier.fillMaxSize()) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            // Discreet flowing M relief curve (F1/F2 signature)
            val wavePath = Path().apply {
                moveTo(-w * 0.08f, h * 0.24f)
                cubicTo(
                    w * 0.14f, h * 0.11f,
                    w * 0.30f, h * 0.11f,
                    w * 0.46f, h * 0.22f
                )
                cubicTo(
                    w * 0.54f, h * 0.27f,
                    w * 0.62f, h * 0.27f,
                    w * 0.70f, h * 0.20f
                )
                cubicTo(
                    w * 0.84f, h * 0.09f,
                    w * 0.96f, h * 0.12f,
                    w * 1.08f, h * 0.23f
                )
            }
            drawPath(
                path = wavePath,
                color = tokens.watermarkStroke.copy(alpha = if (tokens.isDarkCanvas) 0.34f else 0.38f),
                style = Stroke(width = 16.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
            )

            // Secondary gentle arc near lower third
            val lowerArc = Path().apply {
                moveTo(-w * 0.05f, h * 0.82f)
                cubicTo(
                    w * 0.30f, h * 0.74f,
                    w * 0.68f, h * 0.92f,
                    w * 1.06f, h * 0.78f
                )
            }
            drawPath(
                path = lowerArc,
                color = tokens.watermarkFill.copy(alpha = if (tokens.isDarkCanvas) 0.28f else 0.32f),
                style = Stroke(width = 10.dp.toPx(), cap = StrokeCap.Round)
            )

            // Very subtle rising decorative rhythm bars tucked in bottom-right corner (never purple, never looks like live data)
            if (showSubtleBars) {
                val barCount = 7
                val baseRight = w * 0.95f
                val baseBottom = h * 0.97f
                val barW = 8.dp.toPx()
                val gap = 14.dp.toPx()
                val heights = listOf(0.28f, 0.38f, 0.32f, 0.50f, 0.44f, 0.64f, 0.74f)
                val maxBarH = 52.dp.toPx()
                for (i in 0 until barCount) {
                    val x = baseRight - (barCount - 1 - i) * gap - barW
                    val bh = maxBarH * heights[i]
                    val top = baseBottom - bh
                    val barColor = if (i % 3 == 1) {
                        Color(0xFFC98618).copy(alpha = if (tokens.isDarkCanvas) 0.16f else 0.14f)
                    } else {
                        EmeraldPrimary.copy(alpha = if (tokens.isDarkCanvas) 0.20f else 0.15f)
                    }
                    // Thin wick
                    drawLine(
                        color = barColor,
                        start = Offset(x + barW / 2f, top - 6.dp.toPx()),
                        end = Offset(x + barW / 2f, baseBottom),
                        strokeWidth = 2.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                    // Soft bar body
                    drawRect(
                        color = barColor,
                        topLeft = Offset(x, top),
                        size = Size(barW, bh * 0.68f)
                    )
                }
            }
        }
        content()
    }
}
