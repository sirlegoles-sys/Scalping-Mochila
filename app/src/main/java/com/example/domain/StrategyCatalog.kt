package com.example.domain

/**
 * Full reconciled historical strategy catalog (#1..#16 -> 11 current families)
 * and scientific bibliography extracted strictly from the 88-page Expediente PDF (§6 & §8).
 */
data class StrategyFamilyEntry(
    val idCode: String,
    val title: String,
    val mappingNote: String,
    val category: String, // "ACTIVA", "PROTEGIDA", "COMPONENTE", "LAB", "PAUSA"
    val horizon: String,
    val acceptanceRule: String,
    val forbiddenNote: String,
    val scientificRef: String
)

data class ScientificReference(
    val citation: String,
    val application: String,
    val doesNotProve: String
)

data class ImprovementItem(
    val id: String,
    val title: String,
    val status: String
)

object StrategyCatalog {

    /**
     * Converts any raw or legacy strategy name (including old cached Room alerts containing
     * "Motor #3", "(#12)", "INT-02", etc.) into its clean, commercial brand name.
     */
    fun cleanDisplayName(rawName: String, engineId: Int = 0): String {
        val ratifSuffix = Regex("\\s*·\\s*Ratif\\..*$").find(rawName)?.value ?: ""
        val baseRaw = rawName.removeSuffix(ratifSuffix).trim()
        val isCountryPrefix = baseRaw.startsWith("Estrategia Colombia", ignoreCase = true) ||
            baseRaw.startsWith("Radar País", ignoreCase = true)
        val coreRaw = baseRaw
            .removePrefix("Estrategia Colombia ·")
            .removePrefix("Radar País ·")
            .trim()

        val canonical = when {
            engineId == 101 || coreRaw.contains("INT-01", true) -> "Quiebre Diagonal"
            engineId == 102 || coreRaw.contains("INT-02", true) -> "Salto Institucional"
            engineId == 103 || coreRaw.contains("INT-03", true) -> "Respiro Dorado"
            engineId == 104 || coreRaw.contains("INT-04", true) -> "Golpe de Apertura"
            engineId == 105 || coreRaw.contains("INT-05", true) -> "Fuerza Explosiva"
            engineId == 106 || coreRaw.contains("INT-06", true) -> "Vuelta en U"
            engineId == 107 || coreRaw.contains("INT-07", true) -> "Despertar Volátil"
            engineId == 108 || coreRaw.contains("INT-08", true) -> "Zona Clave"
            engineId == 109 || coreRaw.contains("INT-09", true) -> "Camino Libre"
            engineId == 1 -> "Muro y Rebote"
            engineId == 2 -> "Rompe Techos"
            engineId == 11 -> "Caza Stops"
            engineId == 3 && coreRaw.contains("Giro", true) ->
                if (coreRaw.contains("alza", true)) "Giro al Alza" else "Giro a la Baja"
            engineId == 3 -> "Ola Turbo"
            engineId == 4 && coreRaw.contains("Piso", true) -> "Ruta Swing · Piso Firme"
            engineId == 4 && coreRaw.contains("Techo", true) -> "Ruta Swing · Techo Firme"
            engineId == 4 -> "Ruta Swing"
            engineId == 5 -> "Rebote Zigzag"
            engineId == 6 -> "Espejo de Mercado"
            engineId == 8 -> "Arranque de Sesión"
            engineId == 12 -> "Cruce Maestro"
            engineId == 13 -> "Triple Impulso"
            engineId == 14 -> "Ciclo de 9 Días"
            engineId == 15 -> if (coreRaw.contains("Burbuja", true)) "Pulso Burbuja" else "Pulso Pánico"
            engineId == 16 -> "Radar País"
            engineId == 17 -> "Velocidad de Apertura"
            engineId == 18 -> "Giro Relámpago"
            engineId == 19 -> "Tendencia Firme"
            engineId == 20 -> "Efecto Arrastre"
            else -> coreRaw
                .replace(Regex("Motores?\\s*#\\d+(?:/#\\d+)*\\s*[·:\\-]?\\s*", RegexOption.IGNORE_CASE), "")
                .replace(Regex("Internet\\s*INT-\\d+\\s*[·:\\-]?\\s*", RegexOption.IGNORE_CASE), "")
                .replace(Regex("\\s*\\([^)]*#\\d+[^)]*\\)"), "")
                .replace(Regex("\\s*#\\d+\\b"), "")
                .trim()
                .ifBlank { "Señal Activa" }
        }

        val prefix = if (isCountryPrefix && !canonical.startsWith("Radar País")) "Radar País · " else ""
        return "$prefix$canonical$ratifSuffix"
    }

    val allFamilies: List<StrategyFamilyEntry> = listOf(
        StrategyFamilyEntry(
            idCode = "#1",
            title = "Muro y Rebote",
            mappingNote = "Niveles clave de soporte y resistencia congelados antes del toque.",
            category = "ACTIVA",
            horizon = "Rápida · Scalping",
            acceptanceRule = "Congela el piso o techo antes del toque en M5. El toque aislado no basta: exige reacción con vela cerrada.",
            forbiddenNote = "No se valida con una mecha sola ni se mueve el nivel después del toque.",
            scientificRef = "Osler (2000) · Chung y Bellotti (2021)"
        ),
        StrategyFamilyEntry(
            idCode = "#2",
            title = "Rompe Techos",
            mappingNote = "Ruptura limpia de máximos y mínimos previos con contexto M15.",
            category = "ACTIVA",
            horizon = "Rápida · Scalping",
            acceptanceRule = "Cierre M5 limpio fuera del nivel previo con contexto M15; en cripto exige 2 cierres M5 consecutivos.",
            forbiddenNote = "Si el precio reingresa dentro del rango se invalida al instante.",
            scientificRef = "Curcio y Goodhart · Osler (2000)"
        ),
        StrategyFamilyEntry(
            idCode = "#11 / #7v",
            title = "Caza Stops",
            mappingNote = "Barrido de liquidez en extremos seguido de giro con fuerza.",
            category = "ACTIVA",
            horizon = "Rápida · Scalping",
            acceptanceRule = "Salida breve fuera del extremo congelado seguida de recuperación cerrada dentro y vela M5 confirmando giro.",
            forbiddenNote = "Una mecha aislada describe precio, no basta sin vela cerrada de recuperación.",
            scientificRef = "Osler (NY Fed SR125) · Cont et al. (2014)"
        ),
        StrategyFamilyEntry(
            idCode = "#3",
            title = "Ola Turbo",
            mappingNote = "Impulso veloz y giros tempranos con respaldo real de volumen.",
            category = "ACTIVA",
            horizon = "Rápida · Scalping",
            acceptanceRule = "Primera M5 completa + 3 primeras M1 cerradas en la siguiente M5 con volumen comparable superior a la media.",
            forbiddenNote = "No usa velas abiertas ni cruces genéricos sin fuerza.",
            scientificRef = "Gao et al. (2018) · Cont et al. (2014)"
        ),
        StrategyFamilyEntry(
            idCode = "#4",
            title = "Ruta Swing",
            mappingNote = "Tendencia sostenida de toda la jornada y pisos ascendentes ordenados.",
            category = "ACTIVA",
            horizon = "Día completo · Swing",
            acceptanceRule = "Avance porcentual sostenido desde apertura + M5/M15/H1 alineados elevando suelo real sin mechas trampa.",
            forbiddenNote = "No se evalúa como rápida de 30 min; acompaña la jornada completa.",
            scientificRef = "Gao et al. (2018) · NYSE NY Fed SR246"
        ),
        StrategyFamilyEntry(
            idCode = "#5",
            title = "Rebote Zigzag",
            mappingNote = "Oscilación pura entre piso y techo congelados dentro de un rango amplio.",
            category = "ACTIVA · PROTEGIDA",
            horizon = "Rápida · Scalping",
            acceptanceRule = "Zigzag limpio entre el mismo piso y techo congelados: mínimo 2 toques alternados y 2 cierres M5 avanzando dentro del canal.",
            forbiddenNote = "Regla protegida: nunca se reemplaza por RSI, estocástico o squeeze.",
            scientificRef = "Chung y Bellotti (2021) · Lo et al. (2000)"
        ),
        StrategyFamilyEntry(
            idCode = "#6",
            title = "Espejo de Mercado",
            mappingNote = "Define la tendencia del activo líder que jalonea al grupo (2 a 4 activos) y mide la brecha M15 base 100.",
            category = "ACTIVA · PROTEGIDA",
            horizon = "Día completo · Swing",
            acceptanceRule = "Compara en base 100 M15 al líder que va adelante contra los 1 a 3 activos rezagados, mostrando exactamente cuántos activos forman el grupo, quién jalonea y quiénes vienen detrás.",
            forbiddenNote = "Regla protegida: sin RSI ni rezagos artificiales. Si hay hueco en velas no se evalúa.",
            scientificRef = "Gatev et al. · Lo, Mamaysky y Wang (2000)"
        ),
        StrategyFamilyEntry(
            idCode = "#20",
            title = "Efecto Arrastre",
            mappingNote = "Emite un aviso individual por cada activo rezagado justo cuando gira para seguir al líder que lo jalonea.",
            category = "ACTIVA · PROTEGIDA",
            horizon = "Rápida / Intradía · Divergencia",
            acceptanceRule = "Cuando 1 líder (ej. BTC o EUR/USD) ya marca tendencia clara y 1, 2 o 3 activos vienen rezagados, dispara un aviso individual por cada rezagado en el instante en que gira en la misma dirección del líder (ej. 2 rezagados girando = 2 avisos).",
            forbiddenNote = "Nunca entra contra el líder ni sin vela cerrada de giro; siempre informa cuántos activos forman la divergencia y quién jalonea.",
            scientificRef = "Lead-Lag Cross-Asset Momentum · Gatev et al."
        ),
        StrategyFamilyEntry(
            idCode = "#8",
            title = "Arranque de Sesión",
            mappingNote = "Ruptura del rango inicial al abrir Londres, Nueva York o Tokio.",
            category = "ACTIVA",
            horizon = "Rápida · Apertura",
            acceptanceRule = "Congela el rango inicial de apertura, exige cierre M5 fuera y al menos 3 velas M1 cerradas sin huecos.",
            forbiddenNote = "Nunca emite con vela abierta ni mezcla volumen de otro proveedor.",
            scientificRef = "Holmberg, Lönnbark y Lundström · Crabel (1990)"
        ),
        StrategyFamilyEntry(
            idCode = "#12",
            title = "Cruce Maestro",
            mappingNote = "Cruce rápido sin retraso ALMA contra EMA con filtro anti-mecha.",
            category = "ACTIVA",
            horizon = "Rápida · Scalping",
            acceptanceRule = "Cruce confirmado de media gaussiana ALMA(9) contra EMA(13) en cierre M5 real con cuerpo limpio.",
            forbiddenNote = "Bloqueada si aparece mecha larga de rechazo o contradice M15/H1.",
            scientificRef = "Sullivan, Timmermann y White (1999)"
        ),
        StrategyFamilyEntry(
            idCode = "#13",
            title = "Triple Impulso",
            mappingNote = "Abanico ordenado de tres medias rápidas con aceleración limpia.",
            category = "ACTIVA",
            horizon = "Rápida · Scalping",
            acceptanceRule = "Alineación ordenada EMA(5)/EMA(10)/EMA(21) tras cruce reciente con cuerpo firme y espacio libre.",
            forbiddenNote = "Evita entradas tardías si el movimiento ya se estiró demasiado.",
            scientificRef = "Sullivan, Timmermann y White (1999)"
        ),
        StrategyFamilyEntry(
            idCode = "#14",
            title = "Ciclo de 9 Días",
            mappingNote = "Protocolo de estudio 3+3+3 para seguimiento de activos a largo plazo.",
            category = "ACTIVA",
            horizon = "Seguimiento · Largo plazo",
            acceptanceRule = "3 días de ubicación, 3 días de seguimiento y 3 días de simulación para validar si conviene operar a largo plazo.",
            forbiddenNote = "Exclusiva de análisis de inversión; no se mezcla con scalping rápido.",
            scientificRef = "Observación histórica local"
        ),
        StrategyFamilyEntry(
            idCode = "#15",
            title = "Pulso Extremo",
            mappingNote = "Detecta burbujas, pánico y agotamiento estadístico con noticias FED y BCE.",
            category = "ACTIVA",
            horizon = "Seguimiento · Catalizadores",
            acceptanceRule = "Choque estadístico M5 (|Z-Score| ≥ 2.6 + volumen ≥ 1.8× + vela de giro cerrada) contextualizado con comunicados FED y BCE.",
            forbiddenNote = "No inventa noticias ni entra contra la explosión sin vela de giro cerrada.",
            scientificRef = "FRED / ALFRED / BIS / FED & ECB RSS"
        ),
        StrategyFamilyEntry(
            idCode = "#16",
            title = "Radar País",
            mappingNote = "Seguimiento dedicado a tu moneda local (USD/COP y pares Latam).",
            category = "ACTIVA",
            horizon = "Día completo · Sesión local",
            acceptanceRule = "Proyecta todos los detectores en vivo sobre la divisa local junto con seguimiento macro y acciones regionales.",
            forbiddenNote = "Cotización FX indicativa: verifica siempre spread y horario en tu bróker.",
            scientificRef = "Banco de la República / BCE"
        ),
        StrategyFamilyEntry(
            idCode = "#17",
            title = "Velocidad de Apertura",
            mappingNote = "Mide la escalera porcentual desde la apertura a 15, 30, 45 y 60 minutos.",
            category = "ACTIVA",
            horizon = "Día completo · Swing",
            acceptanceRule = "Marca tendencia mediana a los 45 min cuando 3 tramos de 15 min avanzan parejos sobre su ritmo histórico y confirma a los 60 min.",
            forbiddenNote = "No dispara con una mecha aislada ni en días quietos sin avance constante.",
            scientificRef = "Análisis porcentual de apertura y velocidad histórica de velas"
        )
    )

    val bibliography: List<ScientificReference> = listOf(
        ScientificReference(
            citation = "Lo, Mamaysky y Wang (2000) · Foundations of Technical Analysis",
            application = "Reconocimiento geométrico reproducible de patrones y comparación de distribuciones.",
            doesNotProve = "Estudia acciones diarias de EE. UU.; no valida scalping ni rentabilidad neta CFD."
        ),
        ScientificReference(
            citation = "Carol Osler (2000) · Support for Resistance",
            application = "Niveles prepublicados en FX y observación objetiva de rupturas/rebotes.",
            doesNotProve = "No valida umbrales propios, toque en tiempo real ni spreads del bróker."
        ),
        ScientificReference(
            citation = "Osler · Currency Orders and Exchange Rate Dynamics (NY Fed SR125)",
            application = "Agrupamiento institucional de órdenes y asimetría cerca de niveles clave FX.",
            doesNotProve = "Una mecha no demuestra ejecución de stops ni libro institucional en un CFD minorista."
        ),
        ScientificReference(
            citation = "Chung y Bellotti (2021) · Soporte y resistencia",
            application = "Formaliza zonas, rebotes y edad del nivel para cotejar continuaciones.",
            doesNotProve = "No acredita que rangos estrechos cubran spread ni costos operativos."
        ),
        ScientificReference(
            citation = "Gao, Han, Li y Zhou (2018) · Market Intraday Momentum",
            application = "La primera media hora medida desde cierre previo ayuda a estudiar la última en SPY.",
            doesNotProve = "Los resultados en ETF SPY no se trasladan automáticamente a cripto o CFD."
        ),
        ScientificReference(
            citation = "Holmberg, Lönnbark y Lundström · Opening Range Breakout",
            application = "Congelar rango inicial y evaluar rupturas ex ante sin sesgo futuro.",
            doesNotProve = "La evidencia en futuros de crudo no fija horas ni volumen óptimo para Forex/cripto."
        ),
        ScientificReference(
            citation = "Cont, Kukanov y Stoikov (2014) · Order Flow Imbalance",
            application = "Microestructura confiable si existe libro L2 y reloj exacto sincronizado.",
            doesNotProve = "Velas OHLC/volumen por sí solas no identifican desequilibrio real del libro."
        ),
        ScientificReference(
            citation = "Gatev, Goetzmann y Rouwenhorst · Pairs Trading",
            application = "Normalización base 100 y comparación reproducible entre instrumentos sincronizados.",
            doesNotProve = "Es reversión estadística distinta al cotejo de forma/sentido M15; no impone rezago."
        ),
        ScientificReference(
            citation = "Sullivan, Timmermann y White (1999) · Data-Snooping",
            application = "Penalizar búsqueda repetida de reglas y exigir prueba separada fuera de muestra.",
            doesNotProve = "Un win rate en datos históricos usados para ajustar no garantiza eficacia futura."
        )
    )

    val improvementsSummary: List<ImprovementItem> = listOf(
        ImprovementItem("#1", "Catálogo de instrumentos (10+10)", "Pendiente (ING-11)"),
        ImprovementItem("#2", "Horarios y calendario COT/NYSE", "Activo en app"),
        ImprovementItem("#3", "Captura sin huecos (Coinbase M5/M1)", "Parcial (activo)"),
        ImprovementItem("#4", "Diagnóstico cuando falta un aviso", "Activo en Bitácora"),
        ImprovementItem("#5", "Entrega en canal nativo / Brave", "Cierre verificado (ref.)"),
        ImprovementItem("#6", "Evaluación de rápidas (+30 / +8 min)", "Motor activo · falta 24/7"),
        ImprovementItem("#7", "Largo plazo intradía (sesión)", "Motor #4 activo"),
        ImprovementItem("#8", "Respuesta al seguimiento", "Cierre verificado (ref.)"),
        ImprovementItem("#9", "Peso de las mechas", "Cierre verificado (ref.)"),
        ImprovementItem("#10", "Rangos útiles y mercado plano", "Guardia Motor #5 activa"),
        ImprovementItem("#11", "Techos, pisos, rupturas y barridos", "Motores #1/#2/#11 activos"),
        ImprovementItem("#12", "Divergencia por mercado (M15)", "Comparador libre activo"),
        ImprovementItem("#13", "Curvas superpuestas base 100", "Cierre verificado (M15)"),
        ImprovementItem("#14", "Ficha única trazable", "Activo en Radar/Verif."),
        ImprovementItem("#15", "Rótulos y colores semánticos", "Activo (sin falsa precisión)"),
        ImprovementItem("#16", "Contexto por instrumento", "Cierre verificado (ref.)"),
        ImprovementItem("#17", "Mi Radar nativo Android", "Activo (APK exportable)"),
        ImprovementItem("#18", "Avisos abiertos y cerrados", "Cierre verificado (ref.)"),
        ImprovementItem("#19", "Panorama periódico multi-mercado", "FX diario + Cripto M5"),
        ImprovementItem("#23", "Seguimiento manual volatilidad", "Cierre verificado (ref.)"),
        ImprovementItem("#25", "Progreso del seguimiento", "Cierre verificado (ref.)"),
        ImprovementItem("#27", "Controles por activo o clase", "Persistidos en Room"),
        ImprovementItem("#28", "Barrido y cierres por lote", "Rutina consolidada"),
        ImprovementItem("#29", "Versiones y pruebas reproducibles", "Suite unitaria activa"),
        ImprovementItem("#35", "Informes y respaldo JSON local", "Exportable en Bitácora")
    )
}
