package com.example.ui

import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import com.example.BuildConfig
import com.example.R
import com.example.domain.SessionCalendar
import java.io.File
import java.io.FileOutputStream
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

/**
 * Generates and shares an illustrated, friendly 4-page Spanish PDF User Guide
 * ("Manual_Visual_Scalping_Mochila.pdf") with app branding, vector screen mockups,
 * arrows, numbered callouts, candlestick diagrams, and everyday explanations.
 * Also provides one-tap sharing of the bundled Technical Audit PDF for engineering review.
 */
object ManualPdfExporter {

    private val NAVY = Color.parseColor("#0B1626")
    private val NAVY_SOFT = Color.parseColor("#162842")
    private val GOLD = Color.parseColor("#D99216")
    private val GOLD_BG = Color.parseColor("#FDF4DF")
    private val EMERALD = Color.parseColor("#1E8E64")
    private val EMERALD_BG = Color.parseColor("#E3F5ED")
    private val CRIMSON = Color.parseColor("#C93B3B")
    private val CRIMSON_BG = Color.parseColor("#FDECEC")
    private val CERULEAN = Color.parseColor("#2574A9")
    private val CERULEAN_BG = Color.parseColor("#E6F2FA")
    private val INK = Color.parseColor("#1A2636")
    private val MUTED = Color.parseColor("#54667A")
    private val BORDER = Color.parseColor("#D3DFEA")
    private val CARD_BG = Color.parseColor("#F8FAFC")

    fun generateAndShare(context: Context): Boolean {
        return try {
            val doc = PdfDocument()
            val logoBmp = runCatching {
                BitmapFactory.decodeResource(context.resources, R.drawable.img_fierce_lion_shield_v2_1798657537687)
            }.getOrNull()

            drawPage1WelcomeAndMap(doc, logoBmp)
            drawPage2SignalsVolatilityAndBasket(doc)
            drawPage3InvestmentAndFinanceHub(doc)
            drawPage4NewsPlansAndGoldenTips(doc)

            logoBmp?.recycle()

            val dir = File(context.cacheDir, "updates").apply { mkdirs() }
            val pdfFile = File(dir, "Manual_Visual_Scalping_Mochila.pdf")
            FileOutputStream(pdfFile).use { doc.writeTo(it) }
            doc.close()

            sharePdfFile(
                context = context,
                pdfFile = pdfFile,
                subject = "Manual Visual - Scalping Mochila v${BuildConfig.VERSION_NAME}",
                chooserTitle = "Abrir o guardar Manual Visual PDF"
            )
            true
        } catch (_: Exception) {
            false
        }
    }

    /**
     * Shares the bundled Technical Audit PDF stored in app/src/main/assets/
     * so the user can send it directly to ChatGPT or download it from their phone.
     */
    fun shareBundledTechnicalAuditPdf(context: Context): Boolean {
        return try {
            val dir = File(context.cacheDir, "updates").apply { mkdirs() }
            val outFile = File(dir, "AUDITORIA_TECNICA_SCALPING_MOCHILA_v${BuildConfig.VERSION_NAME}.pdf")
            context.assets.open("auditoria_tecnica_scalping_mochila.pdf").use { input ->
                FileOutputStream(outFile).use { output ->
                    input.copyTo(output)
                }
            }
            sharePdfFile(
                context = context,
                pdfFile = outFile,
                subject = "Auditoría Técnica Integral - Scalping Mochila v${BuildConfig.VERSION_NAME}",
                chooserTitle = "Compartir o abrir Auditoría Técnica PDF"
            )
            true
        } catch (_: Exception) {
            false
        }
    }

    private fun sharePdfFile(
        context: Context,
        pdfFile: File,
        subject: String,
        chooserTitle: String
    ) {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            pdfFile
        )
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, subject)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(shareIntent, chooserTitle).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }

    // =========================================================================
    // PAGE 1: COVER + VISUAL SCREEN MAP WITH ARROWS & NUMBERED CALLOUTS
    // =========================================================================
    private fun drawPage1WelcomeAndMap(doc: PdfDocument, logoBmp: android.graphics.Bitmap?) {
        val page = doc.startPage(PdfDocument.PageInfo.Builder(595, 842, 1).create())
        val c = page.canvas

        // Deep Navy Shield Cover Banner
        val bannerRect = RectF(0f, 0f, 595f, 132f)
        c.drawRect(bannerRect, fillPaint(NAVY))
        c.drawRect(RectF(0f, 128f, 595f, 133f), fillPaint(GOLD))

        // Logo Emblem on top-left
        if (logoBmp != null) {
            val logoBox = RectF(28f, 22f, 114f, 108f)
            c.drawRoundRect(logoBox, 16f, 16f, fillPaint(NAVY_SOFT))
            c.drawBitmap(logoBmp, null, Rect(32, 26, 110, 104), Paint(Paint.FILTER_BITMAP_FLAG))
            c.drawRoundRect(logoBox, 16f, 16f, strokePaint(GOLD, 2f))
        }

        val heroTitle = textPaint(22f, Color.WHITE, bold = true)
        val heroSub = textPaint(11.5f, GOLD, bold = true)
        val heroMeta = textPaint(9.2f, Color.parseColor("#CBD5E1"))
        c.drawText("GUÍA VISUAL · SCALPING MOCHILA", 130f, 52f, heroTitle)
        c.drawText("Manual paso a paso explicado fácil, con gráficas y flechas", 130f, 73f, heroSub)
        drawWrapped(
            c,
            "Versión v${BuildConfig.VERSION_NAME} · Hora Colombia (COT): ${SessionCalendar.formatCotClock12h(System.currentTimeMillis())} · App educativa y de control personal (no ejecuta órdenes).",
            130f, 94f, 435f, 13f, heroMeta
        )

        // Friendly "Qué es / Qué NO es" intro card
        drawCard(c, 28f, 148f, 567f, 222f, CERULEAN_BG, CERULEAN)
        c.drawText("¡Hola! ¿Para qué sirve Scalping Mochila?", 42f, 169f, textPaint(12.5f, NAVY, bold = true))
        drawWrapped(
            c,
            "Piensa en esta app como tu tablero de copiloto en el celular: vigila precios en vivo, te avisa con sonido solo cuando un escenario cumple reglas claras, te ayuda a separar impulsos cortos (Volatilidad) de la dirección del día (Tendencia) y te lleva tus Planes, Entradas e Informes PDF sin tocar nunca tu dinero ni pedir claves de tu bróker.",
            42f, 186f, 512f, 13.5f, textPaint(9.6f, INK)
        )

        // Section Header
        c.drawText("MAPA VISUAL DEL ESCRITORIO (PANTALLA DE INICIO)", 28f, 248f, textPaint(12f, CERULEAN, bold = true))

        // Left side: Illustrated Phone Mockup (x = 34..274, y = 260..735)
        drawCard(c, 34f, 260f, 274f, 735f, Color.WHITE, NAVY, strokeWidth = 2.4f, radius = 22f)
        // Phone Top Header
        c.drawRoundRect(RectF(36f, 262f, 272f, 306f), 20f, 20f, fillPaint(NAVY))
        c.drawText("Scalping Mochila", 52f, 283f, textPaint(10f, Color.WHITE, bold = true))
        c.drawText("COT 09:30 AM", 196f, 283f, textPaint(8f, GOLD, bold = true))
        c.drawRoundRect(RectF(192f, 289f, 262f, 301f), 6f, 6f, fillPaint(EMERALD))
        c.drawText("MOTOR ON", 204f, 298f, textPaint(7f, Color.WHITE, bold = true))

        // Update single unified bar inside phone
        drawCard(c, 46f, 314f, 262f, 346f, EMERALD_BG, EMERALD, radius = 10f)
        c.drawText("Nueva actualización disponible", 54f, 328f, textPaint(8.2f, EMERALD, bold = true))
        c.drawText("Toca aquí -> se vuelve barra %", 54f, 340f, textPaint(7.2f, INK))

        // Candlestick Mini-Chart inside phone
        drawCard(c, 46f, 356f, 262f, 486f, CARD_BG, BORDER, radius = 12f)
        c.drawText("BTC/USD · Velas M5 en vivo", 56f, 372f, textPaint(8.5f, NAVY, bold = true))
        c.drawText("+1.42%", 222f, 372f, textPaint(8.5f, EMERALD, bold = true))
        // Dashed ceiling & floor
        val dashCeil = strokePaint(CRIMSON, 1f).apply { pathEffect = DashPathEffect(floatArrayOf(5f, 4f), 0f) }
        val dashFloor = strokePaint(EMERALD, 1f).apply { pathEffect = DashPathEffect(floatArrayOf(5f, 4f), 0f) }
        c.drawLine(56f, 392f, 252f, 392f, dashCeil)
        c.drawText("Techo", 224f, 389f, textPaint(6.8f, CRIMSON, bold = true))
        c.drawLine(56f, 466f, 252f, 466f, dashFloor)
        c.drawText("Piso", 230f, 463f, textPaint(6.8f, EMERALD, bold = true))
        // Draw 9 crisp candlesticks
        val candleData = listOf(
            Triple(454f, 442f, true),
            Triple(444f, 452f, false),
            Triple(450f, 434f, true),
            Triple(434f, 420f, true),
            Triple(422f, 428f, false),
            Triple(428f, 412f, true),
            Triple(412f, 404f, true),
            Triple(406f, 416f, false),
            Triple(414f, 396f, true)
        )
        candleData.forEachIndexed { idx, (openY, closeY, bull) ->
            val cx = 68f + idx * 20f
            val col = if (bull) EMERALD else CRIMSON
            val top = minOf(openY, closeY)
            val bot = maxOf(openY, closeY)
            c.drawLine(cx, top - 7f, cx, bot + 7f, strokePaint(col, 1.3f))
            c.drawRect(RectF(cx - 5f, top, cx + 5f, bot), fillPaint(col))
        }

        // 4 Quick Bubbles inside phone
        val bubbleLabels = listOf("Finanzas", "Volatil.", "Estrat.", "Mercad.")
        bubbleLabels.forEachIndexed { i, lbl ->
            val bx = 52f + i * 52f
            c.drawRoundRect(RectF(bx, 498f, bx + 44f, 534f), 10f, 10f, fillPaint(CERULEAN_BG))
            c.drawRoundRect(RectF(bx, 498f, bx + 44f, 534f), 10f, 10f, strokePaint(CERULEAN, 0.8f))
            c.drawText(lbl, bx + 5f, 520f, textPaint(7f, NAVY, bold = true))
        }

        // News & Trends unified card inside phone
        drawCard(c, 46f, 546f, 262f, 646f, NAVY_SOFT, GOLD, radius = 12f)
        c.drawText("Noticias y Tendencias (Unificado)", 56f, 565f, textPaint(8.5f, GOLD, bold = true))
        drawWrapped(
            c,
            "• Resumen global cada 30 min (sin enlaces rotos)\n• Activos con tendencia clara del día\n• Toca cualquier activo para ver su curva",
            56f, 582f, 196f, 13f, textPaint(7.6f, Color.WHITE)
        )

        // Bottom Navigation Bar inside phone
        drawCard(c, 44f, 682f, 264f, 724f, CARD_BG, BORDER, radius = 14f)
        val navLabels = listOf("Radar", "Avisos", "Volat.", "Invers.", "Más")
        navLabels.forEachIndexed { i, lbl ->
            val nx = 52f + i * 42f
            val col = if (i == 0) CERULEAN else MUTED
            c.drawCircle(nx + 14f, 696f, 5f, fillPaint(col))
            c.drawText(lbl, nx + 2f, 714f, textPaint(7.2f, col, bold = i == 0))
        }

        // Right side: 4 Numbered Callout Cards WITH REAL ARROWS pointing to the phone!
        drawCalloutWithArrow(
            c, badgeNum = "1",
            title = "Encabezado y Motor Activo",
            body = "El reloj siempre está en hora Colombia (COT). Si el botón verde dice MOTOR ON, el escaneo corre solo cada pocos minutos.",
            cardLeft = 316f, cardTop = 264f, cardRight = 567f, cardBottom = 342f,
            arrowFromX = 316f, arrowFromY = 290f, arrowToX = 268f, arrowToY = 290f,
            accentColor = NAVY
        )
        drawCalloutWithArrow(
            c, badgeNum = "2",
            title = "Una sola barra de actualización",
            body = "Cuando sale nueva versión, aparece aquí arriba. Tocas esa misma tarjeta y se convierte en la barra de descarga con % hasta abrir el instalador.",
            cardLeft = 316f, cardTop = 356f, cardRight = 567f, cardBottom = 444f,
            arrowFromX = 316f, arrowFromY = 385f, arrowToX = 264f, arrowToY = 332f,
            accentColor = EMERALD
        )
        drawCalloutWithArrow(
            c, badgeNum = "3",
            title = "Gráfica viva + accesos rápidos",
            body = "Cambia de par con un toque para ver velas cerradas, piso y techo. Abajo tienes atajos directos a Inversión y Finanzas, Volatilidad, Estrategias y Mercados.",
            cardLeft = 316f, cardTop = 458f, cardRight = 567f, cardBottom = 562f,
            arrowFromX = 316f, arrowFromY = 510f, arrowToX = 264f, arrowToY = 512f,
            accentColor = CERULEAN
        )
        drawCalloutWithArrow(
            c, badgeNum = "4",
            title = "5 pestañas abajo (todo a 1 toque)",
            body = "Radar (Inicio) · Avisos (tus alertas) · Volatilidad (impulsos del momento) · Inversión (Planes, Entradas e Informes) · Más (Noticias, Formación, Ajustes).",
            cardLeft = 316f, cardTop = 576f, cardRight = 567f, cardBottom = 696f,
            arrowFromX = 316f, arrowFromY = 670f, arrowToX = 266f, arrowToY = 702f,
            accentColor = GOLD
        )

        drawFooter(c, 1, 4)
        doc.finishPage(page)
    }

    // =========================================================================
    // PAGE 2: SIGNALS TRAFFIC LIGHT + VOLATILITY VS TREND + BASKET TOP 10
    // =========================================================================
    private fun drawPage2SignalsVolatilityAndBasket(doc: PdfDocument) {
        val page = doc.startPage(PdfDocument.PageInfo.Builder(595, 842, 2).create())
        val c = page.canvas

        drawPageHeader(c, "2. AVISOS, VOLATILIDAD VS TENDENCIA Y CANASTA TOP 10", "Aprende en 2 minutos a leer qué suena en tu celular y por qué")

        // Block A: Traffic light of Signals
        c.drawText("A) El semáforo de los Avisos (cero spam en tu celular)", 28f, 92f, textPaint(12f, NAVY, bold = true))

        val lights = listOf(
            Triple(EMERALD, EMERALD_BG, "VERDE · VIABLE\nCumple todas las reglas y riesgo.\nES EL ÚNICO que hace sonar tu celular."),
            Triple(GOLD, GOLD_BG, "AMARILLO · SEGUIMIENTO\nEl activo se está acercando al punto.\nSe queda interno para que observes."),
            Triple(CRIMSON, CRIMSON_BG, "ROJO · DESCARTADO\nNo cumplió confirmación o rompió mal.\nNunca molesta con notificaciones.")
        )
        lights.forEachIndexed { i, (col, bg, txt) ->
            val left = 28f + i * 183f
            drawCard(c, left, 104f, left + 172f, 200f, bg, col, radius = 14f)
            c.drawCircle(left + 20f, 124f, 8f, fillPaint(col))
            val parts = txt.split("\n")
            c.drawText(parts[0], left + 34f, 128f, textPaint(8.8f, col, bold = true))
            drawWrapped(c, parts[1] + " " + parts[2], left + 12f, 146f, 148f, 12.5f, textPaint(8.4f, INK))
        }

        // Arrow connecting Signals to Quick 30m vs Swing 16h
        drawArrow(c, 114f, 202f, 114f, 224f, EMERALD, 2f)
        drawCard(c, 28f, 226f, 567f, 274f, CARD_BG, CERULEAN, radius = 12f)
        drawWrapped(
            c,
            "TIP RÁPIDO: Cuando tocas una notificación se abre la Ficha Completa con velas reales, piso/techo congelados y dos ventanas de verificación: Rápidas (30 min) para scalping y Largo Plazo (16 h) para swing. ¡Tú siempre decides!",
            42f, 246f, 512f, 13.5f, textPaint(9.2f, INK)
        )

        // Block B: Visual Diagram VOLATILIDAD != TENDENCIA
        c.drawText("B) ¡MUY IMPORTANTE! Volatilidad NO es lo mismo que Tendencia", 28f, 304f, textPaint(12f, CRIMSON, bold = true))

        // Left visual box: VOLATILIDAD
        drawCard(c, 28f, 316f, 288f, 530f, GOLD_BG, GOLD, radius = 16f)
        c.drawText("VOLATILIDAD = Impulso del momento", 42f, 338f, textPaint(10.5f, Color.parseColor("#7A4D00"), bold = true))
        // Mini chart box inside
        drawCard(c, 42f, 348f, 274f, 444f, Color.WHITE, BORDER, radius = 10f)
        val volPts = listOf(52f to 424f, 82f to 372f, 114f to 432f, 148f to 364f, 184f to 422f, 218f to 376f, 258f to 412f)
        val volPath = Path().apply {
            moveTo(volPts.first().first, volPts.first().second)
            volPts.drop(1).forEach { lineTo(it.first, it.second) }
        }
        c.drawPath(volPath, strokePaint(GOLD, 2.5f))
        // Arrows showing quick up/down moves
        drawArrow(c, 82f, 396f, 82f, 376f, EMERALD, 1.8f)
        drawArrow(c, 114f, 404f, 114f, 426f, CRIMSON, 1.8f)
        drawArrow(c, 148f, 392f, 148f, 368f, EMERALD, 1.8f)
        c.drawText("Sacudidas rápidas (sube y baja)", 56f, 439f, textPaint(7.8f, MUTED, bold = true))
        drawWrapped(
            c,
            "Son momentos de movimiento fuerte donde puedes aprovechar un impulso corto o rebote rápido. No garantiza que todo el día vaya en esa misma dirección.",
            42f, 462f, 232f, 13f, textPaint(8.8f, INK)
        )

        // Right visual box: TENDENCIA
        drawCard(c, 307f, 316f, 567f, 530f, EMERALD_BG, EMERALD, radius = 16f)
        c.drawText("TENDENCIA = Dirección general del día", 321f, 338f, textPaint(10.5f, EMERALD, bold = true))
        drawCard(c, 321f, 348f, 553f, 444f, Color.WHITE, BORDER, radius = 10f)
        val trPts = listOf(334f to 362f, 366f to 386f, 390f to 374f, 424f to 404f, 450f to 392f, 488f to 422f, 536f to 432f)
        val trPath = Path().apply {
            moveTo(trPts.first().first, trPts.first().second)
            trPts.drop(1).forEach { lineTo(it.first, it.second) }
        }
        c.drawPath(trPath, strokePaint(CRIMSON, 2.5f))
        // Big overall trend arrow
        drawArrow(c, 348f, 356f, 534f, 418f, NAVY, 2.5f)
        c.drawText("Aunque tenga rebotes, el día va a la BAJA", 332f, 439f, textPaint(7.6f, NAVY, bold = true))
        drawWrapped(
            c,
            "Es el rumbo general de toda la jornada. Aunque haya rebotes pequeños en el camino, el fondo sigue claramente alcista o bajista. ¡Mírala en Noticias y Tendencias!",
            321f, 462f, 232f, 13f, textPaint(8.8f, INK)
        )

        // Block C: Canasta de los 10 + Adicionar instrumento independiente
        c.drawText("C) Mercados y Canasta de los 10 más volátiles", 28f, 562f, textPaint(12f, CERULEAN, bold = true))
        drawCard(c, 28f, 574f, 567f, 766f, CARD_BG, BORDER, radius = 16f)

        val markets = listOf("Cripto", "Divisas", "Acciones", "Índices", "Materias Primas", "LatAm")
        markets.forEachIndexed { idx, m ->
            val mx = 42f + (idx % 3) * 172f
            val my = 590f + (idx / 3) * 34f
            drawCard(c, mx, my, mx + 158f, my + 26f, CERULEAN_BG, CERULEAN, radius = 12f)
            c.drawText("• $m", mx + 14f, my + 17f, textPaint(9.2f, NAVY, bold = true))
        }

        drawArrow(c, 297f, 656f, 297f, 676f, CERULEAN, 2.2f)

        drawCard(c, 42f, 680f, 314f, 750f, Color.WHITE, EMERALD, radius = 12f)
        c.drawText("1. Top 10 automático por mercado", 54f, 698f, textPaint(9.2f, EMERALD, bold = true))
        drawWrapped(
            c,
            "Al entrar a cada mercado, el motor activa y actualiza automáticamente los 10 instrumentos más volátiles del momento.",
            54f, 714f, 248f, 12.5f, textPaint(8.5f, INK)
        )

        drawArrow(c, 316f, 715f, 342f, 715f, GOLD, 2.2f)

        drawCard(c, 346f, 680f, 553f, 750f, GOLD_BG, GOLD, radius = 12f)
        c.drawText("2. + Adicionar independiente", 358f, 698f, textPaint(9.2f, Color.parseColor("#7A4D00"), bold = true))
        drawWrapped(
            c,
            "¿Sigues un activo fijo aunque hoy esté quieto? Toca «Adicionar instrumento» y quedará activo sin depender de la volatilidad.",
            358f, 714f, 184f, 12.5f, textPaint(8.5f, INK)
        )

        drawFooter(c, 2, 4)
        doc.finishPage(page)
    }

    // =========================================================================
    // PAGE 3: UNIFIED "INVERSIÓN Y FINANZAS" (3 TABS VISUAL FLOW WITH ARROWS)
    // =========================================================================
    private fun drawPage3InvestmentAndFinanceHub(doc: PdfDocument) {
        val page = doc.startPage(PdfDocument.PageInfo.Builder(595, 842, 3).create())
        val c = page.canvas

        drawPageHeader(c, "3. INVERSIÓN Y FINANZAS (TODO UNIFICADO EN 3 PESTAÑAS)", "Tus planes, tus entradas manuales o con foto IA y tus informes PDF")

        // Top Visual 3-Tab Flow Banner with Arrows
        val tabs = listOf(
            Triple("1. PLANES", CERULEAN, "Multi-Sector, Plan País\ny Plan Real Existente"),
            Triple("2. ENTRADAS", EMERALD, "Saldo, Acciones, Cripto\ny Simulador + Foto IA"),
            Triple("3. INFORMES", GOLD, "Real vs Simulación,\nExtractos IA y PDF")
        )
        tabs.forEachIndexed { idx, (title, col, sub) ->
            val left = 28f + idx * 185f
            drawCard(c, left, 86f, left + 165f, 146f, Color.WHITE, col, strokeWidth = 2f, radius = 14f)
            c.drawRoundRect(RectF(left, 86f, left + 165f, 108f), 14f, 14f, fillPaint(col))
            c.drawText(title, left + 14f, 101f, textPaint(9.5f, Color.WHITE, bold = true))
            val lines = sub.split("\n")
            c.drawText(lines[0], left + 12f, 124f, textPaint(8.3f, INK, bold = true))
            c.drawText(lines[1], left + 12f, 137f, textPaint(8.2f, MUTED))
            if (idx < 2) {
                drawArrow(c, left + 167f, 116f, left + 183f, 116f, NAVY, 2f)
            }
        }

        // Pillar 1 Card
        drawCard(c, 28f, 166f, 567f, 340f, CERULEAN_BG, CERULEAN, radius = 16f)
        drawNumberCircle(c, 50f, 190f, "1", CERULEAN)
        c.drawText("Pestaña PLANES · Crea o importa tus planes de inversión", 70f, 195f, textPaint(11.2f, NAVY, bold = true))
        drawWrapped(
            c,
            "• Multi-Sector y Plan País: elige sectores o tu país, define capital y años, y mira la proyección en gráfica.\n" +
                "• Planes creados: aquí ves todos tus planes separados en REALES y SIMULACIÓN desde su Punto Cero (día de creación).\n" +
                "• ¿Ya tienes un plan real en tu bróker? Usa «Adicionar plan real existente»: escríbelo manual o adjunta una foto/PDF y la IA rellena los datos por ti.",
            42f, 218f, 512f, 14.5f, textPaint(9.2f, INK)
        )
        // Mini visual flow inside Pillar 1
        drawCard(c, 42f, 298f, 196f, 328f, Color.WHITE, CERULEAN, radius = 10f)
        c.drawText("Foto o PDF del bróker", 58f, 317f, textPaint(8.4f, NAVY, bold = true))
        drawArrow(c, 198f, 313f, 224f, 313f, CERULEAN, 2f)
        drawCard(c, 228f, 298f, 376f, 328f, Color.WHITE, GOLD, radius = 10f)
        c.drawText("IA extrae activos y %", 248f, 317f, textPaint(8.4f, Color.parseColor("#7A4D00"), bold = true))
        drawArrow(c, 378f, 313f, 404f, 313f, EMERALD, 2f)
        drawCard(c, 408f, 298f, 553f, 328f, EMERALD_BG, EMERALD, radius = 10f)
        c.drawText("Queda en Planes creados", 422f, 317f, textPaint(8.4f, EMERALD, bold = true))

        // Pillar 2 Card
        drawCard(c, 28f, 356f, 567f, 566f, EMERALD_BG, EMERALD, radius = 16f)
        drawNumberCircle(c, 50f, 380f, "2", EMERALD)
        c.drawText("Pestaña ENTRADAS · Simulador tipo bróker + Cartera + % de ajuste", 70f, 385f, textPaint(11.2f, NAVY, bold = true))
        drawWrapped(
            c,
            "• Tu Cuenta al día: registra tu efectivo disponible, vincula tus Planes Reales, y añade tus Acciones y Cripto (lote y precio).\n" +
                "• % Ajuste por bróker: como cada bróker tiene ligeras diferencias de precio o comisión, puedes poner un % de ajuste para que tu control coincida casi exacto con tu plataforma.\n" +
                "• Simulador de Entradas (Manual o Foto IA): calcula margen, spread, comisión/swap y relación Riesgo/Beneficio (R:R). Puedes llenarlo a mano o subir un pantallazo y la IA rellena el formulario.\n" +
                "• Entradas creadas: separadas en REALES y SIMULACIÓN (Virtual). Cuando cierres una operación, registra el precio final manual o con el precio vivo virtual.",
            42f, 408f, 512f, 14.2f, textPaint(9.1f, INK)
        )
        // Visual simulator pills
        val simPills = listOf("Spread", "Volumen / Lote", "Margen y Apalanc.", "Stop Loss / TP", "% Ajuste Bróker")
        simPills.forEachIndexed { idx, lbl ->
            val px = 42f + idx * 102f
            drawCard(c, px, 526f, px + 96f, 552f, Color.WHITE, EMERALD, radius = 10f)
            c.drawText(lbl, px + 8f, 543f, textPaint(7.6f, NAVY, bold = true))
        }

        // Pillar 3 Card
        drawCard(c, 28f, 582f, 567f, 770f, GOLD_BG, GOLD, radius = 16f)
        drawNumberCircle(c, 50f, 606f, "3", GOLD)
        c.drawText("Pestaña INFORMES · Resultados claros y descarga en PDF", 70f, 611f, textPaint(11.2f, NAVY, bold = true))
        drawWrapped(
            c,
            "• Siempre separado: cambia con 1 toque entre Cuenta Real, Simulación (Virtual) o Combinado para nunca mezclar tu dinero real con pruebas.\n" +
                "• Gráficas fáciles: curva acumulada de utilidad + ranking de tus instrumentos más rentables, menos rentables y con mayor % de acierto.\n" +
                "• Adjuntar extracto del bróker (PDF / CSV / Foto): la IA analiza tu reporte y te deja importar operaciones reales en segundos.\n" +
                "• Descargar Informe Gerencial PDF: genera un PDF limpio listo para guardar en tu celular o compartir.",
            42f, 634f, 512f, 14.2f, textPaint(9.1f, INK)
        )
        // Mini Equity Curve + PDF download badge inside Pillar 3
        drawCard(c, 42f, 718f, 340f, 758f, Color.WHITE, BORDER, radius = 10f)
        val eqPath = Path().apply {
            moveTo(56f, 748f); lineTo(100f, 742f); lineTo(148f, 746f); lineTo(205f, 732f); lineTo(265f, 736f); lineTo(324f, 724f)
        }
        c.drawPath(eqPath, strokePaint(EMERALD, 2.2f))
        c.drawText("Curva acumulada USD", 56f, 731f, textPaint(7.6f, EMERALD, bold = true))
        drawArrow(c, 344f, 738f, 376f, 738f, GOLD, 2.2f)
        drawCard(c, 380f, 718f, 553f, 758f, NAVY, GOLD, radius = 10f)
        c.drawText("Descargar Informe PDF", 404f, 742f, textPaint(9.5f, Color.WHITE, bold = true))

        drawFooter(c, 3, 4)
        doc.finishPage(page)
    }

    // =========================================================================
    // PAGE 4: CLEAN NEWS RULES, FREE VS PRO, SECURITY & GOLDEN CHECKLIST
    // =========================================================================
    private fun drawPage4NewsPlansAndGoldenTips(doc: PdfDocument) {
        val page = doc.startPage(PdfDocument.PageInfo.Builder(595, 842, 4).create())
        val c = page.canvas

        drawPageHeader(c, "4. NOTICIAS, PLAN GRATIS VS PRO Y CONSEJOS DE ORO", "Transparencia legal, seguridad de tu cuenta y configuración en 1 minuto")

        // Block A: News & Legal Transparency
        drawCard(c, 28f, 86f, 567f, 214f, CARD_BG, CERULEAN, radius = 16f)
        c.drawText("A) Noticias y Tendencias — cómo funcionan los enlaces", 42f, 108f, textPaint(11f, CERULEAN, bold = true))

        drawCard(c, 42f, 120f, 290f, 200f, CERULEAN_BG, CERULEAN, radius = 12f)
        c.drawText("Resumen del día (Interno)", 54f, 138f, textPaint(9.2f, NAVY, bold = true))
        drawWrapped(
            c,
            "Cuando la app hace un resumen global cada 30 min, NO pone enlace externo (así nunca te manda a páginas inexistentes).",
            54f, 154f, 224f, 13f, textPaint(8.5f, INK)
        )

        drawCard(c, 306f, 120f, 553f, 200f, EMERALD_BG, EMERALD, radius = 12f)
        c.drawText("Noticia puntual de un medio", 318f, 138f, textPaint(9.2f, EMERALD, bold = true))
        drawWrapped(
            c,
            "Cuando es un titular de un artículo real (ej. Reuters, Bloomberg, BanRep), sí aparece el botón directo para leerlo en el medio original.",
            318f, 154f, 224f, 13f, textPaint(8.5f, INK)
        )

        // Block B: Plan Gratis vs Plan Pro
        c.drawText("B) Plan Gratis ($0) vs Plan Pro", 28f, 244f, textPaint(11.5f, NAVY, bold = true))
        drawCard(c, 28f, 256f, 288f, 412f, CERULEAN_BG, CERULEAN, radius = 16f)
        c.drawText("PLAN GRATIS ($0 / mes)", 42f, 278f, textPaint(10.5f, CERULEAN, bold = true))
        drawWrapped(
            c,
            "• Radar en vivo y Canasta Top 10\n" +
                "• Ventana de Volatilidad + Noticias Globales\n" +
                "• Armador de Planes y registro manual de Entradas\n" +
                "• Verificación de correo y bloqueo por huella\n" +
                "• Ideal para conocer y probar la app sin costo.",
            42f, 298f, 234f, 15f, textPaint(8.9f, INK)
        )

        drawCard(c, 307f, 256f, 567f, 412f, GOLD_BG, GOLD, radius = 16f)
        c.drawText("PLAN PRO (Suscripción)", 321f, 278f, textPaint(10.5f, Color.parseColor("#7A4D00"), bold = true))
        drawWrapped(
            c,
            "• Todo lo del Plan Gratis incluido\n" +
                "• Comparador multi-activo en vivo + alertas de precio\n" +
                "• Resultados y Efectividad verificada (30m y 16h)\n" +
                "• Lectura IA de capturas/PDF de bróker\n" +
                "• Descarga de Informe Gerencial en PDF.",
            321f, 298f, 234f, 15f, textPaint(8.9f, INK)
        )

        // Block C: 4 Quick Setup Steps in Ajustes
        c.drawText("C) Checklist rápido en «Perfil, Huella y Ajustes»", 28f, 444f, textPaint(11.5f, EMERALD, bold = true))
        drawCard(c, 28f, 456f, 567f, 640f, CARD_BG, EMERALD, radius = 16f)

        val steps = listOf(
            "1" to "Activa los avisos en tu celular y pulsa «Enviar alerta de prueba» para confirmar sonido.",
            "2" to "Enciende el Monitor en segundo plano y en Android pon Batería -> Sin restricciones (clave en Xiaomi/POCO).",
            "3" to "Elige tu bróker, país, idioma, tema visual y activa el bloqueo con huella digital para mayor privacidad.",
            "4" to "¿Buscas pruebas técnicas o historiales pesados? Están ordenados al final de Ajustes en «Acerca de, Créditos, Pruebas e Historiales»."
        )
        steps.forEachIndexed { i, (num, txt) ->
            val sy = 478f + i * 39f
            drawNumberCircle(c, 50f, sy + 4f, num, EMERALD)
            drawWrapped(c, txt, 70f, sy + 8f, 482f, 13.5f, textPaint(9.2f, INK))
        }

        // Honest Legal & Risk Reminder Box
        drawCard(c, 28f, 658f, 567f, 774f, CRIMSON_BG, CRIMSON, radius = 14f)
        c.drawText("AVISO LEGAL Y CUIDADO DE TU CAPITAL", 42f, 680f, textPaint(10.5f, CRIMSON, bold = true))
        drawWrapped(
            c,
            "• Scalping Mochila es 100% informativa, educativa y de registro personal. Nunca ejecuta órdenes ni solicita contraseñas de tu bróker.\n" +
                "• Los precios de referencia (Coinbase, Kraken, Yahoo, BCE) son indicativos y pueden diferir del spread o comisión de tu bróker; por eso incluimos el campo «% Ajuste por bróker».\n" +
                "• Ningún puntaje o gráfica garantiza ganancias. Usa siempre gestión de riesgo y Stop Loss en tus cuentas reales.",
            42f, 698f, 512f, 13.5f, textPaint(8.6f, INK)
        )

        drawFooter(c, 4, 4)
        doc.finishPage(page)
    }

    // =========================================================================
    // VECTOR DRAWING PRIMITIVES (CARDS, ARROWS, CALLOUTS, WRAPPED TEXT)
    // =========================================================================
    private fun drawPageHeader(c: Canvas, title: String, subtitle: String) {
        c.drawRect(RectF(0f, 0f, 595f, 64f), fillPaint(NAVY))
        c.drawRect(RectF(0f, 61f, 595f, 65f), fillPaint(GOLD))
        c.drawText(title, 28f, 30f, textPaint(13f, Color.WHITE, bold = true))
        c.drawText(subtitle, 28f, 49f, textPaint(9.2f, GOLD, bold = true))
    }

    private fun drawFooter(c: Canvas, pageNum: Int, totalPages: Int) {
        c.drawLine(28f, 796f, 567f, 796f, strokePaint(BORDER, 1f))
        c.drawText(
            "Scalping Mochila v${BuildConfig.VERSION_NAME} · Guía Visual del Usuario",
            28f, 814f, textPaint(8.5f, MUTED)
        )
        c.drawText(
            "Página $pageNum de $totalPages",
            504f, 814f, textPaint(8.5f, NAVY, bold = true)
        )
    }

    private fun drawCard(
        c: Canvas,
        left: Float,
        top: Float,
        right: Float,
        bottom: Float,
        bgColor: Int,
        borderColor: Int,
        strokeWidth: Float = 1.2f,
        radius: Float = 14f
    ) {
        val rect = RectF(left, top, right, bottom)
        c.drawRoundRect(rect, radius, radius, fillPaint(bgColor))
        c.drawRoundRect(rect, radius, radius, strokePaint(borderColor, strokeWidth))
    }

    private fun drawNumberCircle(c: Canvas, cx: Float, cy: Float, number: String, bgColor: Int) {
        c.drawCircle(cx, cy, 11f, fillPaint(bgColor))
        val p = textPaint(10.5f, Color.WHITE, bold = true).apply { textAlign = Paint.Align.CENTER }
        c.drawText(number, cx, cy + 4f, p)
    }

    private fun drawCalloutWithArrow(
        c: Canvas,
        badgeNum: String,
        title: String,
        body: String,
        cardLeft: Float,
        cardTop: Float,
        cardRight: Float,
        cardBottom: Float,
        arrowFromX: Float,
        arrowFromY: Float,
        arrowToX: Float,
        arrowToY: Float,
        accentColor: Int
    ) {
        drawCard(c, cardLeft, cardTop, cardRight, cardBottom, CARD_BG, accentColor, strokeWidth = 1.4f, radius = 12f)
        drawNumberCircle(c, cardLeft + 18f, cardTop + 19f, badgeNum, accentColor)
        c.drawText(title, cardLeft + 34f, cardTop + 23f, textPaint(9.8f, NAVY, bold = true))
        drawWrapped(c, body, cardLeft + 12f, cardTop + 40f, (cardRight - cardLeft) - 24f, 12.6f, textPaint(8.5f, INK))
        drawArrow(c, arrowFromX, arrowFromY, arrowToX, arrowToY, accentColor, 2.2f)
    }

    private fun drawArrow(
        c: Canvas,
        startX: Float,
        startY: Float,
        endX: Float,
        endY: Float,
        color: Int,
        strokeW: Float
    ) {
        val linePaint = strokePaint(color, strokeW)
        c.drawLine(startX, startY, endX, endY, linePaint)
        val angle = atan2((endY - startY).toDouble(), (endX - startX).toDouble())
        val headLen = 8.5
        val headAngle = Math.toRadians(28.0)
        val x1 = (endX - headLen * cos(angle - headAngle)).toFloat()
        val y1 = (endY - headLen * sin(angle - headAngle)).toFloat()
        val x2 = (endX - headLen * cos(angle + headAngle)).toFloat()
        val y2 = (endY - headLen * sin(angle + headAngle)).toFloat()
        val path = Path().apply {
            moveTo(endX, endY)
            lineTo(x1, y1)
            lineTo(x2, y2)
            close()
        }
        c.drawPath(path, fillPaint(color))
    }

    private fun fillPaint(color: Int) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color
        style = Paint.Style.FILL
    }

    private fun strokePaint(color: Int, width: Float) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color
        style = Paint.Style.STROKE
        strokeWidth = width
    }

    private fun textPaint(size: Float, color: Int, bold: Boolean = false) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color
        textSize = size
        typeface = Typeface.create(Typeface.DEFAULT, if (bold) Typeface.BOLD else Typeface.NORMAL)
    }

    private fun drawWrapped(
        canvas: Canvas,
        text: String,
        x: Float,
        startY: Float,
        maxWidth: Float,
        lineHeight: Float,
        paint: Paint
    ): Float {
        var y = startY
        text.split("\n").forEach { paragraph ->
            val words = paragraph.split(" ")
            val line = StringBuilder()
            for (word in words) {
                val candidate = if (line.isEmpty()) word else "$line $word"
                if (paint.measureText(candidate) <= maxWidth) {
                    line.clear()
                    line.append(candidate)
                } else {
                    if (line.isNotEmpty()) {
                        canvas.drawText(line.toString(), x, y, paint)
                        y += lineHeight
                    }
                    line.clear()
                    line.append(word)
                }
            }
            if (line.isNotEmpty()) {
                canvas.drawText(line.toString(), x, y, paint)
                y += lineHeight
            }
        }
        return y
    }
}
