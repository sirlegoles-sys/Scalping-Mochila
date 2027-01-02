package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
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
 * Matches PDF p. 2–3 approved proportions: crisp emblem framing on dark & light headers,
 * bold rounded geometric wordmark with clean A (zero candles), and zero concept numbers.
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
    val tokens = LocalMochilaTokens.current
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(9.dp)
    ) {
        if (showEmblem) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = Color(0xFF153B2C),
                border = BorderStroke(
                    width = 1.dp,
                    color = if (tokens.isDarkCanvas) Color(0xFF4C8A6D) else Color(0xFF153B2C).copy(alpha = 0.25f)
                ),
                modifier = Modifier.size(emblemSize)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.ic_mochila_emblem),
                    contentDescription = "Emblema MOCHILA",
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Fit
                )
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Image(
                painter = painterResource(id = R.drawable.ic_mochila_wordmark),
                contentDescription = "MOCHILA",
                colorFilter = ColorFilter.tint(wordmarkTint),
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .height(wordmarkHeight)
                    .width(wordmarkHeight * 5.4f)
            )
            Text(
                text = "SWING & SCALPING",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.35.sp,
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
 * Secondary brand seal: recognizable M-lion profile with smooth integrated M trail.
 * Framed cleanly so it never blends into dark Bosque headers and never carries unlabeled dots.
 */
@Composable
fun MochilaLionSecondarySeal(
    modifier: Modifier = Modifier,
    size: Dp = 32.dp
) {
    val tokens = LocalMochilaTokens.current
    Surface(
        shape = RoundedCornerShape(9.dp),
        color = Color(0xFF153B2C),
        border = BorderStroke(
            width = 1.dp,
            color = if (tokens.isDarkCanvas) Color(0xFF4C8A6D) else Color(0xFF153B2C).copy(alpha = 0.22f)
        ),
        modifier = modifier.size(size)
    ) {
        Image(
            painter = painterResource(id = R.drawable.ic_mochila_lion_m),
            contentDescription = "Sello secundario León M de MOCHILA",
            modifier = Modifier
                .fillMaxSize()
                .padding(1.dp),
            contentScale = ContentScale.Fit
        )
    }
}

/**
 * Discreet F1/F2 organic MOCHILA background motif (PDF p. 4 approved reference):
 * - Smooth organic vertical theme gradient (Bosque deep pine, Marfil warm ivory, Salvia, Lavanda).
 * - Sculpted flowing M-shaped relief wave (F1) + soft lower arc + subtle sage/gold rhythm bars (F2).
 * - Strictly low-alpha decorative texture (NO purple candles, NO busy F3 wallpaper, never competes with data).
 */
@Composable
fun MochilaF1F2Backdrop(
    modifier: Modifier = Modifier,
    showSubtleBars: Boolean = true,
    content: @Composable () -> Unit
) {
    val tokens = LocalMochilaTokens.current
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        tokens.canvasGradientTop,
                        tokens.canvasGradientBottom
                    )
                )
            )
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            // Soft sculpted F1 M-relief organic hill behind upper third
            val hillFill = Path().apply {
                moveTo(-w * 0.05f, h * 0.28f)
                cubicTo(w * 0.14f, h * 0.10f, w * 0.30f, h * 0.10f, w * 0.46f, h * 0.22f)
                cubicTo(w * 0.54f, h * 0.28f, w * 0.62f, h * 0.28f, w * 0.70f, h * 0.20f)
                cubicTo(w * 0.84f, h * 0.08f, w * 0.96f, h * 0.11f, w * 1.08f, h * 0.24f)
                lineTo(w * 1.08f, h * 0.42f)
                lineTo(-w * 0.05f, h * 0.42f)
                close()
            }
            drawPath(
                path = hillFill,
                brush = Brush.verticalGradient(
                    colors = listOf(
                        tokens.watermarkFill.copy(alpha = if (tokens.isDarkCanvas) 0.42f else 0.45f),
                        Color.Transparent
                    ),
                    startY = h * 0.08f,
                    endY = h * 0.42f
                )
            )

            // Crisp flowing M relief ridge stroke (F1/F2 signature)
            val wavePath = Path().apply {
                moveTo(-w * 0.05f, h * 0.28f)
                cubicTo(w * 0.14f, h * 0.10f, w * 0.30f, h * 0.10f, w * 0.46f, h * 0.22f)
                cubicTo(w * 0.54f, h * 0.28f, w * 0.62f, h * 0.28f, w * 0.70f, h * 0.20f)
                cubicTo(w * 0.84f, h * 0.08f, w * 0.96f, h * 0.11f, w * 1.08f, h * 0.24f)
            }
            drawPath(
                path = wavePath,
                color = tokens.watermarkStroke.copy(alpha = if (tokens.isDarkCanvas) 0.46f else 0.48f),
                style = Stroke(width = 14.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
            )

            // Secondary gentle ribbon arc near lower third
            val lowerArc = Path().apply {
                moveTo(-w * 0.05f, h * 0.83f)
                cubicTo(w * 0.30f, h * 0.73f, w * 0.68f, h * 0.92f, w * 1.06f, h * 0.78f)
            }
            drawPath(
                path = lowerArc,
                color = tokens.watermarkFill.copy(alpha = if (tokens.isDarkCanvas) 0.34f else 0.38f),
                style = Stroke(width = 10.dp.toPx(), cap = StrokeCap.Round)
            )

            // Subtle F2 rising cadence candles tucked cleanly at bottom-right (sage & terracotta/gold — zero purple)
            if (showSubtleBars) {
                val barCount = 8
                val baseRight = w * 0.96f
                val baseBottom = h * 0.975f
                val barW = 7.dp.toPx()
                val gap = 13.dp.toPx()
                val heights = listOf(0.26f, 0.38f, 0.30f, 0.48f, 0.42f, 0.60f, 0.54f, 0.74f)
                val maxBarH = 54.dp.toPx()
                for (i in 0 until barCount) {
                    val x = baseRight - (barCount - 1 - i) * gap - barW
                    val bh = maxBarH * heights[i]
                    val top = baseBottom - bh
                    val barColor = if (i % 3 == 1) {
                        Color(0xFFC97A58).copy(alpha = if (tokens.isDarkCanvas) 0.22f else 0.18f)
                    } else {
                        EmeraldPrimary.copy(alpha = if (tokens.isDarkCanvas) 0.28f else 0.18f)
                    }
                    drawLine(
                        color = barColor,
                        start = Offset(x + barW / 2f, top - 7.dp.toPx()),
                        end = Offset(x + barW / 2f, baseBottom),
                        strokeWidth = 1.8.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                    drawRoundRect(
                        color = barColor,
                        topLeft = Offset(x, top),
                        size = Size(barW, bh * 0.68f),
                        cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
                    )
                }
            }
        }
        content()
    }
}
