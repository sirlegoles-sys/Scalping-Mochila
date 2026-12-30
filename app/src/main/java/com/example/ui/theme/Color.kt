package com.example.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * Scalping Mochila — Sistema de Colores Oficial del Escudo del León Mochilero:
 * Diseño limpio, claro y profesional (sin colores neón, fluorescentes ni tonos café claros).
 */

// 1. Fondos y superficies (Blanco hielo suave + Tarjetas blanco puro)
val IceWhiteBg = Color(0xFFF8FAFC)           // Fondo principal de la app (#F8FAFC)
val PureWhiteCard = Color(0xFFFFFFFF)        // Tarjetas en blanco puro (#FFFFFF)
val SoftIceElevated = Color(0xFFF1F5F9)      // Superficie secundaria sutil
val SubtleSlateBorder = Color(0xFFE2E8F0)    // Bordes muy sutiles

// 2. Color primario de marca (Azul cerúleo del escudo)
val CeruleanPrimary = Color(0xFF4A90B8)      // Navegación activa, interruptores, encabezados (#4A90B8)
val CeruleanContainer = Color(0xFFE7F2F8)    // Contenedor suave azul cerúleo
val CeruleanOnContainer = Color(0xFF23526E)  // Contraste legible sobre contenedor cerúleo

// 3. Color alcista / positivo (Verde jade del escudo)
val EmeraldPrimary = Color(0xFF3FA37C)       // Velas verdes, badges ALZA, métricas de éxito (#3FA37C)
val EmeraldContainer = Color(0xFFE2F4EC)     // Contenedor jade suave
val EmeraldOnContainer = Color(0xFF1D6247)   // Contraste profundo jade

// 4. Color de alerta / destaque / seguimiento (Ámbar dorado del león)
val AmberWarning = Color(0xFFE5A93C)         // Anillo de efectividad, bandas de volatilidad, íconos clave (#E5A93C)
val AmberContainer = Color(0xFFFDF3DC)       // Contenedor ámbar claro
val AmberOnContainer = Color(0xFF8C600C)     // Contraste profundo ámbar

// 5. Color bajista / invalidez (Coral suave apagado)
val CrimsonBlocked = Color(0xFFD96B6B)       // Solo señales BAJA o velas bajistas (#D96B6B)
val CrimsonContainer = Color(0xFFFCECEC)     // Contenedor coral muy suave
val CrimsonOnContainer = Color(0xFF913333)   // Contraste legible coral

// 6. Texto principal y contornos de contraste (Azul pizarra profundo)
val TextPrimary = Color(0xFF263A4D)          // Texto principal y contornos (#263A4D)
val TextSecondary = Color(0xFF53697D)        // Texto secundario limpio
val TextMuted = Color(0xFF7D91A3)            // Etiquetas sutiles / timestamps
val SlateNeutral = Color(0xFF3B5166)

// Aliases semánticos de compatibilidad global (todos mapeados al sistema del Escudo)
val ObsidianBg = IceWhiteBg
val SlateSurface = PureWhiteCard
val SlateCard = PureWhiteCard
val SlateElevated = SoftIceElevated
val SlateBorder = SubtleSlateBorder

val CyanLab = CeruleanPrimary
val CyanContainer = CeruleanContainer
val CyanOnContainer = CeruleanOnContainer

// Acentos secundarios sobrios del escudo para comparador multi-activo y categorías
val PastelLavender = Color(0xFF5D7FA3)       // Azul acero sobrio
val PastelLavenderContainer = Color(0xFFEBF1F7)
val PastelTeal = Color(0xFF3B949E)           // Turquesa pizarra suave
val PastelTealContainer = Color(0xFFE2F3F5)
val PastelRose = Color(0xFFD96B6B)           // Coral apagado del escudo
val PastelRoseContainer = Color(0xFFFCECEC)
val PastelSage = Color(0xFF3FA37C)           // Verde jade del escudo
val PastelSageContainer = Color(0xFFE2F4EC)

// Tokens de modo claro institucional
val LightBg = IceWhiteBg
val LightSurface = PureWhiteCard
val LightCard = SoftIceElevated
val LightBorder = SubtleSlateBorder
val LightPrimary = CeruleanPrimary
val LightTextPrimary = TextPrimary
val LightTextSecondary = TextSecondary

// Modo noche opcional suave (azul pizarra profundo, cero neón)
val TwilightBg = Color(0xFF16222E)
val TwilightSurface = Color(0xFF1F2E3D)
val TwilightCard = Color(0xFF263A4D)
val TwilightBorder = Color(0xFF344B60)
val TwilightTextPrimary = Color(0xFFF4F7FA)
val TwilightTextSecondary = Color(0xFFB3C4D4)
