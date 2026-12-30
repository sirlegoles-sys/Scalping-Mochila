package com.example.ui

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import com.example.domain.SessionCalendar
import java.io.File
import java.io.FileOutputStream

/**
 * Generates and shares a real, offline Spanish PDF user manual ("Manual_Mi_Radar.pdf")
 * directly from the app using Android's native PdfDocument (zero external dependencies).
 */
object ManualPdfExporter {

    fun generateAndShare(context: Context): Boolean {
        return try {
            val doc = PdfDocument()
            drawPage1(doc)
            drawPage2(doc)

            val dir = File(context.cacheDir, "updates").apply { mkdirs() }
            val pdfFile = File(dir, "Manual_Mi_Radar_Scalping_Mochila.pdf")
            FileOutputStream(pdfFile).use { doc.writeTo(it) }
            doc.close()

            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                pdfFile
            )
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "Manual Mi Radar - Scalping Mochila")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(shareIntent, "Guardar o abrir Manual PDF").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            true
        } catch (_: Exception) {
            false
        }
    }

    private fun drawWrapped(
        canvas: android.graphics.Canvas,
        text: String,
        x: Float,
        startY: Float,
        maxWidth: Float,
        lineHeight: Float,
        paint: Paint
    ): Float {
        var y = startY
        val words = text.split(" ")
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
        return y
    }

    private fun drawPage1(doc: PdfDocument) {
        val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create() // A4
        val page = doc.startPage(pageInfo)
        val c = page.canvas

        val titlePaint = Paint().apply {
            color = Color.parseColor("#0F172A")
            textSize = 18.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val headingPaint = Paint().apply {
            color = Color.parseColor("#0E7490")
            textSize = 12.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val bodyPaint = Paint().apply {
            color = Color.parseColor("#1E293B")
            textSize = 10f
            isAntiAlias = true
        }
        val notePaint = Paint().apply {
            color = Color.parseColor("#64748B")
            textSize = 9f
            isAntiAlias = true
        }

        val maxBodyWidth = 507f
        var y = 46f
        y = drawWrapped(c, "MANUAL RÁPIDO · MI RADAR (SCALPING MOCHILA)", 40f, y, 515f, 22f, titlePaint)
        y = drawWrapped(
            c,
            "Generado: ${SessionCalendar.formatCotClock12h(System.currentTimeMillis())} · App 100% informativa (sin órdenes).",
            40f,
            y,
            515f,
            14f,
            notePaint
        )
        y += 14f

        fun section(title: String, lines: List<String>) {
            c.drawText(title, 40f, y, headingPaint)
            y += 16f
            lines.forEach { line ->
                y = drawWrapped(c, line, 48f, y, maxBodyWidth, 14f, bodyPaint)
                y += 1.5f
            }
            y += 12f
        }

        section(
            "1. Los 4 pasos obligatorios en «Ajustes»",
            listOf(
                "• Paso 1 — Avisos en tu celular: debe decir ACTIVO. Pulsa 'Enviar alerta de prueba' para validar sonido.",
                "• Paso 2 — Monitor con pantalla apagada: ENCIÉNDELO para recibir alertas aunque cierres la app. En POCO / HyperOS: Ajustes del sistema -> Apps -> Scalping Mochila -> Batería -> Sin restricciones.",
                "• Paso 3 — Solo avisos VIABLES: déjalo APAGADO para recibir Candidatos Spot 24/7 (cripto + FX). Si lo enciendes, la app bloquea avisos hasta tener spread CFD real de bróker (nunca inventa spreads).",
                "• Paso 4 — Actualización automática (APK): pulsa 'Buscar actualización' y 'Actualizar ahora (1 toque)'. La app descarga el .apk desde GitHub Releases y abre el instalador de Android (conserva tus datos)."
            )
        )

        section(
            "2. Sesiones y ventanas (hora Colombia COT)",
            listOf(
                "• En la pestaña «Sesiones» puedes encender o apagar qué aperturas y cierres quieres monitorear.",
                "• Nueva York y Londres son tus sesiones prioritarias (encendidas por defecto).",
                "• Tokio y Apertura Forex también vienen encendidas para pruebas de Forex desde hoy.",
                "• Cierres de sesión (últimos 30 min) y Cripto 24/7 (Coinbase Spot fines de semana) vienen encendidos.",
                "• Los fines de semana Forex cierra y la app lo informa sin inventar velas."
            )
        )

        section(
            "3. Mensajes tipo WhatsApp y gráfica",
            listOf(
                "• Cuando coincide una estrategia, llega una notificación con circulito/badge, sonido y vibración: activo, ALZA/BAJA, puntaje 0–100 y estrategia.",
                "• Al TOCAR la notificación, la app abre directamente la FICHA COMPLETA con:",
                "  1) Gráfica y evidencia: velas M5 reales con piso, techo, referencia e invalidación congelados.",
                "  2) Resultado (+30 min / sesión): semáforo VERDE/AMARILLO/ROJO/BLANCO y auditoría post-stop.",
                "  3) Envío y diagnóstico: acuse de entrega en Android.",
                "• Recuerda: los mensajes son sugerencias informativas. Tú tomas la decisión final."
            )
        )

        section(
            "4. Verificador automático (+30 min) y auditoría «sin stop»",
            listOf(
                "• Cada 60 segundos la app re-evalúa automáticamente todos los avisos en vivo contra velas M5 nuevas.",
                "• Rápidas: 6 velas M5 (+30 min). Tendencia de sesión (#4): hasta cierre de ventana.",
                "• Semáforo: VERDE = objetivo limpio · AMARILLO = alcanzó tras retroceso · ROJO = tocó invalidación primero.",
                "• Si tocó invalidación (ROJO), se guarda aparte una 'Auditoría sin stop' que indica si luego volvió a la entrada/objetivo y cuál fue la caída máxima (MAE), SIN cambiar jamás el veredicto ROJO."
            )
        )

        c.drawText("Página 1 de 2 · Scalping Mochila / Mi Radar", 40f, 810f, notePaint)
        doc.finishPage(page)
    }

    private fun drawPage2(doc: PdfDocument) {
        val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 2).create()
        val page = doc.startPage(pageInfo)
        val c = page.canvas

        val headingPaint = Paint().apply {
            color = Color.parseColor("#0E7490")
            textSize = 13.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val bodyPaint = Paint().apply {
            color = Color.parseColor("#1E293B")
            textSize = 10f
            isAntiAlias = true
        }
        val notePaint = Paint().apply {
            color = Color.parseColor("#64748B")
            textSize = 9f
            isAntiAlias = true
        }

        val maxBodyWidth = 510f
        var y = 50f
        c.drawText("5. Estrategias activas y protegidas", 40f, y, headingPaint)
        y += 20f
        val strats = listOf(
            "• #1 / #2 Techos, suelos y rupturas: exige 2 cierres M5 fuera del nivel congelado (no mecha sola).",
            "• #11 Barrido de liquidez: excursión fuera del nivel + cierre de vuelta adentro + vela de confirmación.",
            "• #3 Impulso y continuidad: 2 velas M5 firmes con volumen superior a la media.",
            "• #4 Tendencia de sesión: alineación agregada M5 -> M15 desde ancla de sesión.",
            "• #5 Volatilidad de rango (PROTEGIDA): zigzag entre el mismo piso y techo (PROHIBIDO RSI/squeeze).",
            "• #6 Divergencia M15 (PROTEGIDA): matriz de canasta base-100 contra BTC (PROHIBIDO RSI/rezago).",
            "• #8 Ruptura de apertura (ORB): quiebre del rango inicial de las 3 primeras velas M5 + volumen.",
            "• #15 Burbuja y Pánico: lectura RSS oficial FED y BCE cada 15 min + choque M5 (|Z|>=2.6, vol>=1.8x)."
        )
        strats.forEach {
            y = drawWrapped(c, it, 44f, y, maxBodyWidth, 14.5f, bodyPaint)
            y += 3f
        }

        y += 14f
        c.drawText("6. Índice de confluencia (0–100) — ¡No es garantía!", 40f, y, headingPaint)
        y += 18f
        listOf(
            "• Alineación M1 / M2 / M5 / M15 (0–25 pts).",
            "• Progresión desde apertura % y aceleración últimos 20 min (0–15 pts).",
            "• Frecuencia empírica observada en la misma muestra local (0–15 pts).",
            "• Volumen relativo RVOL (0–15 pts) + Eficiencia Kaufman (0–15 pts).",
            "• Relación R:R y cautela macro FED/BCE (0–15 pts).",
            "• 70–100: Confluencia ALTA · 45–69: MEDIA · 0–44: BAJA."
        ).forEach {
            y = drawWrapped(c, it, 44f, y, maxBodyWidth, 14.5f, bodyPaint)
            y += 2f
        }

        y += 16f
        c.drawText("7. Advertencias honestas de riesgo y fuentes", 40f, y, headingPaint)
        y += 18f
        listOf(
            "• Esta aplicación es estrictamente informativa y de auditoría. Nunca ejecuta ni gestiona órdenes en tu bróker.",
            "• Coinbase Spot, Kraken Spot y Yahoo FX son precios indicativos; no incluyen spread, comisión ni margen CFD.",
            "• Sostener pérdidas sin Stop Loss en una cuenta real expone el capital a pérdidas mayores o liquidación.",
            "• Ningún puntaje o patrón garantiza ganancias futuras. Evalúa siempre con tu propio criterio y gestión."
        ).forEach {
            y = drawWrapped(c, it, 44f, y, maxBodyWidth, 14.5f, bodyPaint)
            y += 2f
        }

        c.drawText("Página 2 de 2 · Scalping Mochila / Mi Radar", 40f, 810f, notePaint)
        doc.finishPage(page)
    }
}
