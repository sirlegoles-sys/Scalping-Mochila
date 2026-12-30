package com.example.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * Scalping Mochila — Sistema de Colores de Alto Impacto (Escudo León Fuerza):
 * Combina comandos en Azul Obsidiana Profundo (#0A192C) con tarjetas claras de alto contraste (#FFFFFF / #F2F6FA),
 * oro metálico (#D99216), azul cobalto moderno (#1E5FA8), verde esmeralda firme (#0F8A5F) y rojo señal (#C83232).
 * Moderno, contundente y dinámico: cero neón, cero tonos lavados.
 */

// 1. Fondos claros de lectura y superficies oscuras de comando (Contraste Claro + Oscuro)
val IceWhiteBg = Color(0xFFF2F6FA)           // Lienzo principal nítido (#F2F6FA)
val PureWhiteCard = Color(0xFFFFFFFF)        // Tarjetas blanco puro de alto contraste
val SoftIceElevated = Color(0xFFE8EFF6)      // Superficie secundaria firme
val SubtleSlateBorder = Color(0xFFCFDCE8)    // Bordes definidos de precisión

// Superficies oscuras de comando (encabezados, barras tácticas y tarjetas hero)
val CommandNavyDark = Color(0xFF0A192C)      // Obsidiana naval del escudo (#0A192C)
val CommandNavySurface = Color(0xFF132740)   // Capa elevada naval
val CommandNavyBorder = Color(0xFF233D5E)    // Borde metálico naval
val CommandGoldAccent = Color(0xFFF0B429)    // Oro metálico del león

// 2. Color primario de marca (Azul cobalto institucional con fuerza)
val CeruleanPrimary = Color(0xFF1B5E9E)      // Navegación activa, botones primarios y acentos fuertes
val CeruleanContainer = Color(0xFFDCECF9)    // Contenedor azul definido
val CeruleanOnContainer = Color(0xFF0D3559)  // Contraste máximo

// 3. Color alcista / positivo (Verde esmeralda firme)
val EmeraldPrimary = Color(0xFF0F8A5F)       // Velas verdes, ALZA, ganadoras (#0F8A5F)
val EmeraldContainer = Color(0xFFD8F3E8)     // Contenedor esmeralda claro
val EmeraldOnContainer = Color(0xFF094E35)   // Contraste profundo esmeralda

// 4. Color de alerta / destaque / ponderado (Oro metálico firme)
val AmberWarning = Color(0xFFD99216)         // Anillo, bandas de volatilidad y curva ponderada
val AmberContainer = Color(0xFFFEF0CF)       // Contenedor dorado limpio
val AmberOnContainer = Color(0xFF704804)     // Contraste profundo dorado

// 5. Color bajista / invalidez (Rojo firme de alta legibilidad)
val CrimsonBlocked = Color(0xFFC83232)       // BAJA, perdedoras y botones de acción roja
val CrimsonContainer = Color(0xFFFCE2E2)     // Contenedor rojo limpio
val CrimsonOnContainer = Color(0xFF7D1616)   // Contraste profundo rojo

// 6. Texto principal y contornos de contraste (Tinta naval profunda)
val TextPrimary = Color(0xFF0F1E2E)          // Tinta de máximo contraste (#0F1E2E)
val TextSecondary = Color(0xFF3E546B)        // Texto secundario firme
val TextMuted = Color(0xFF667C92)            // Metadatos y timestamps
val SlateNeutral = Color(0xFF22364A)

// Aliases semánticos de compatibilidad global
val ObsidianBg = IceWhiteBg
val SlateSurface = PureWhiteCard
val SlateCard = PureWhiteCard
val SlateElevated = SoftIceElevated
val SlateBorder = SubtleSlateBorder

val CyanLab = CeruleanPrimary
val CyanContainer = CeruleanContainer
val CyanOnContainer = CeruleanOnContainer

// Acentos secundarios contundentes para comparador multi-activo y categorías
val PastelLavender = Color(0xFF3B6699)
val PastelLavenderContainer = Color(0xFFE3ECF6)
val PastelTeal = Color(0xFF157A8C)
val PastelTealContainer = Color(0xFFD7EFF3)
val PastelRose = Color(0xFFC83232)
val PastelRoseContainer = Color(0xFFFCE2E2)
val PastelSage = Color(0xFF0F8A5F)
val PastelSageContainer = Color(0xFFD8F3E8)

// Tokens de modo claro institucional
val LightBg = IceWhiteBg
val LightSurface = PureWhiteCard
val LightCard = SoftIceElevated
val LightBorder = SubtleSlateBorder
val LightPrimary = CeruleanPrimary
val LightTextPrimary = TextPrimary
val LightTextSecondary = TextSecondary

// Modo noche contundente (Obsidiana naval + oro y esmeralda)
val TwilightBg = Color(0xFF0A1624)
val TwilightSurface = Color(0xFF122338)
val TwilightCard = Color(0xFF1A314C)
val TwilightBorder = Color(0xFF2C496B)
val TwilightTextPrimary = Color(0xFFF5F8FC)
val TwilightTextSecondary = Color(0xFFB4C6D9)
