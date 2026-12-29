package com.example.domain

import java.text.Normalizer

enum class FormationDiagramType {
    EMA_CROSSOVER,
    PIVOT_BOUNCE_EMA,
    VWAP_PULLBACK,
    BOLLINGER_SQUEEZE,
    ALMA_CROSS,
    SUPPORT_RESISTANCE_BREAK,
    ZIGZAG_RANGE,
    DIVERGENCE_PAIR,
    OPENING_LADDER,
    RSI_STOCH_OSCILLATOR,
    MACD_HISTOGRAM,
    ADX_TREND_STRENGTH,
    ATR_VOLATILITY,
    REGRESSION_R2
}

enum class GlossaryCategory(val label: String) {
    SCALPING_SWING("Scalping y Swing"),
    INDICADORES("Indicadores"),
    VELAS_GRAFICA("Velas y Gráfica"),
    RIESGO_GESTION("Gestión y Riesgo"),
    FINANZAS_CFD("Finanzas y CFD")
}

data class FormationStrategyLesson(
    val code: String,
    val title: String,
    val group: String, // "BASE" or "INTERNET"
    val styleTag: String, // "Scalping rápido", "Intradía", "Swing / Posición"
    val difficulty: String, // "Principiante", "Intermedio", "Avanzado"
    val diagramType: FormationDiagramType,
    val plainExplanation: String,
    val howToEnterLong: String,
    val howToEnterShort: String,
    val whenToAvoid: String,
    val concreteExample: String,
    val indicatorsUsed: List<String>
)

data class FormationIndicatorLesson(
    val code: String,
    val name: String,
    val category: String,
    val diagramType: FormationDiagramType,
    val plainMeaning: String,
    val howToReadOnChart: String,
    val bullishSignal: String,
    val bearishSignal: String,
    val numericExample: String,
    val watchOut: String
)

data class FormationGlossaryTerm(
    val term: String,
    val category: GlossaryCategory,
    val shortMeaning: String,
    val plainExample: String
)

/**
 * Complete Beginner-Friendly Trading Academy ("Formación"):
 * - Explains EVERY active strategy (#1..#17 + INT-01..INT-09) without jargon for beginners in scalping & swing trading.
 * - Explains EVERY indicator drawn in the app with visual chart diagrams, reading rules & numeric examples.
 * - Provides a searchable 40-term Spanish dictionary covering scalping, swing, indicators, candles, risk, and XTB CFDs.
 */
object FormationCatalog {

    fun normalizeForSearch(text: String): String {
        val decomposed = Normalizer.normalize(text.lowercase(), Normalizer.Form.NFD)
        return decomposed.replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "").trim()
    }

    val strategies: List<FormationStrategyLesson> = listOf(
        FormationStrategyLesson(
            code = "#1",
            title = "Ruptura de Techo o Piso con Retesteo",
            group = "BASE",
            styleTag = "Scalping rápido",
            difficulty = "Principiante",
            diagramType = FormationDiagramType.SUPPORT_RESISTANCE_BREAK,
            plainExplanation = "Imagina una pelota rebotando contra un techo de vidrio. Cuando por fin lo rompe con fuerza, suele volver a tocar ese vidrio desde arriba (ahora convertido en piso) antes de seguir subiendo. Esta estrategia espera exactamente ese toque de confirmación para no caer en rupturas falsas.",
            howToEnterLong = "Una vela M5 cierra limpiamente por encima del techo, el precio retrocede a tocar el nivel roto sin volver a caer dentro y rebota al alza con cuerpo firme.",
            howToEnterShort = "Una vela M5 cierra por debajo del piso, el precio sube brevemente a tocarlo desde abajo y vuelve a caer con fuerza.",
            whenToAvoid = "Evítala si la vela rompe con una mecha enorme y cuerpo diminuto (señal de trampa) o justo 2 minutos antes de una noticia fuerte de EE. UU.",
            concreteExample = "Si EUR/USD rebota 3 veces en 1.0850 (techo) y cierra una vela en 1.0858, luego baja a 1.0851 y rebota, se activa ENTRADA AL ALZA ↑ con quiebra en 1.0844.",
            indicatorsUsed = listOf("Techo / Piso estructural", "Vela M5 cerrada", "Volumen", "ATR 14")
        ),
        FormationStrategyLesson(
            code = "#2",
            title = "Cruce de EMA 9 × EMA 20 con Tendencia",
            group = "BASE",
            styleTag = "Scalping rápido",
            difficulty = "Principiante",
            diagramType = FormationDiagramType.EMA_CROSSOVER,
            plainExplanation = "Usa dos líneas promedio: la rápida (EMA 9) sigue el precio de cerca y la media (EMA 20) marca el ritmo de la última hora y media. Cuando la línea rápida cruza hacia arriba a la lenta (punto ✕ verde), el impulso cambió a subida; si cruza hacia abajo (✕ rojo), cambió a bajada.",
            howToEnterLong = "EMA 9 cruza por encima de EMA 20, el precio cierra sobre ambas curvas y la línea EMA 50 acompaña debajo confirmando dirección alcista.",
            howToEnterShort = "EMA 9 cruza por debajo de EMA 20 y el precio cierra debajo de ambas con inclinación descendente clara.",
            whenToAvoid = "En mercados completamente planos (ADX menor a 20), donde las dos líneas se entrelazan como trenza y dan señales falsas.",
            concreteExample = "En Oro (XAU/USD), EMA 9 sube de 2640 a 2644 y cruza arriba de EMA 20 en 2642 (marca ✕ verde en gráfica): ENTRADA AL ALZA ↑.",
            indicatorsUsed = listOf("EMA 9", "EMA 20", "EMA 50", "Cruces ✕", "ADX 14")
        ),
        FormationStrategyLesson(
            code = "#3",
            title = "Rebote Institucional en VWAP",
            group = "BASE",
            styleTag = "Scalping / Intradía",
            difficulty = "Principiante",
            diagramType = FormationDiagramType.VWAP_PULLBACK,
            plainExplanation = "El VWAP (línea violeta punteada) es el precio promedio real al que están comprando y vendiendo los bancos hoy según el volumen. Cuando un activo va subiendo y se acerca a tocar el VWAP, las instituciones suelen defender ese precio y empujarlo otra vez hacia arriba.",
            howToEnterLong = "El precio opera arriba del VWAP, retrocede hasta tocar la línea violeta y cierra una vela verde rechazando bajar más.",
            howToEnterShort = "El precio opera debajo del VWAP, sube hasta tocarlo desde abajo y cierra una vela roja retomando la caída.",
            whenToAvoid = "Si el precio atraviesa el VWAP de arriba a abajo varias veces en pocos minutos (indica indecisión sin fuerza institucional).",
            concreteExample = "Bitcoin sube en sesión NY, retrocede exactamente al VWAP en $94,200 y cierra vela verde sobre $94,350: ENTRADA AL ALZA ↑.",
            indicatorsUsed = listOf("VWAP", "EMA 9", "Volumen relativo")
        ),
        FormationStrategyLesson(
            code = "#4",
            title = "Impulso con Cadencia 2:1 de Velas",
            group = "BASE",
            styleTag = "Scalping rápido",
            difficulty = "Principiante",
            diagramType = FormationDiagramType.EMA_CROSSOVER,
            plainExplanation = "En una tendencia saludable, el precio avanza dos pasos fuertes a favor y descansa solo un paso pequeño en contra (cadencia 2 a 1). Esta estrategia mide que las velas a favor sean claramente dominantes antes de emitir un aviso.",
            howToEnterLong = "Al menos 2 velas alcistas de cuerpo sólido por cada vela pequeña de descanso, manteniéndose arriba de EMA 9 y VWAP.",
            howToEnterShort = "Al menos 2 velas bajistas firmes por cada vela pequeña de rebote, cotizando debajo de EMA 9 y VWAP.",
            whenToAvoid = "Cuando las velas verdes y rojas se alternan del mismo tamaño sin avanzar en ninguna dirección.",
            concreteExample = "En NVIDIA (NVDA), aparecen 4 velas verdes sólidas y solo 1 vela roja pequeña de respiro sobre EMA 9: confirmación de tendencia al ALZA ↑.",
            indicatorsUsed = listOf("Cadencia 2:1", "Cuerpo vs Mecha", "EMA 9", "VWAP")
        ),
        FormationStrategyLesson(
            code = "#5",
            title = "Volatilidad Zigzag en Rango (Motor #5)",
            group = "BASE",
            styleTag = "Scalping en rango",
            difficulty = "Intermedio",
            diagramType = FormationDiagramType.ZIGZAG_RANGE,
            plainExplanation = "Cuando un activo no está en tendencia sino rebotando limpio dentro de una caja entre un techo y un piso claros (como una pelota de ping-pong), esta estrategia busca comprar cerca del piso y vender cerca del techo. Por regla de diseño NO usa RSI ni osciladores lentos, solo estructura pura de velas.",
            howToEnterLong = "El precio toca el piso de la caja con rechazo limpio (sin romper hacia abajo) y gira hacia el centro del rango.",
            howToEnterShort = "El precio toca el techo de la caja, muestra rechazo en la parte superior y gira hacia el centro del rango.",
            whenToAvoid = "Si el rango es demasiado estrecho (no cubre el spread de XTB) o si ya rompió la caja con tendencia fuerte.",
            concreteExample = "USD/JPY rebota todo el turno entre 154.20 (piso) y 154.75 (techo). Al tocar 154.22 y cerrar vela verde de giro, señala ALZA ↑ buscando 154.65.",
            indicatorsUsed = listOf("Caja Techo/Piso", "Zigzag de precio", "Anti-mecha", "ATR 14")
        ),
        FormationStrategyLesson(
            code = "#6",
            title = "Divergencia Multi-Ancla entre Activos (Motor #6)",
            group = "BASE",
            styleTag = "Intradía / Comparativo",
            difficulty = "Intermedio",
            diagramType = FormationDiagramType.DIVERGENCE_PAIR,
            plainExplanation = "Algunos activos suelen moverse como hermanos (por ejemplo BTC y ETH, o EUR/USD y GBP/USD). Si dos o tres activos hermanos suben fuerte y uno se quedó rezagado sin razón fundamental, se abre una brecha medible en base 100. Esta estrategia detecta esa separación pura sin usar RSI.",
            howToEnterLong = "El bloque líder (ej. BTC y SOL) sube con claridad y el activo rezagado (ej. ETH) gira al alza para cerrar la brecha porcentual.",
            howToEnterShort = "El bloque líder cae con fuerza y el activo rezagado empieza a ceder para acompañar la caída del grupo.",
            whenToAvoid = "Si el activo rezagado tiene una noticia propia negativa que justifica por qué no sube con el resto.",
            concreteExample = "En el Comparador base 100, BTC sube +1.2% y SOL +1.4%, mientras ETH apenas +0.2% y empieza a acelerar: señal de alcance AL ALZA ↑ en ETH.",
            indicatorsUsed = listOf("Curvas base 100 (M15)", "Correlación de grupo", "Brecha porcentual")
        ),
        FormationStrategyLesson(
            code = "#7",
            title = "Continuación de Tendencia H1 en Retroceso M5",
            group = "BASE",
            styleTag = "Intradía / Swing corto",
            difficulty = "Principiante",
            diagramType = FormationDiagramType.EMA_CROSSOVER,
            plainExplanation = "Regla de oro del trading: si el río grande (gráfica de 1 hora) va hacia arriba, no nades en contra. Esperas un pequeño descanso en la gráfica de 5 minutos para subirte barato a favor de la corriente principal.",
            howToEnterLong = "Tendencia H1 alcista (precio > EMA 20 > EMA 50) + pequeño retroceso en M5 que frena en EMA 20 y retoma subida.",
            howToEnterShort = "Tendencia H1 bajista + pequeño rebote en M5 que choca contra EMA 20 y vuelve a caer.",
            whenToAvoid = "Si H1 y M5 se contradicen o el precio ya se alejó demasiado de la media (riesgo de entrar tarde en la cima).",
            concreteExample = "GBP/USD en 1H sube firme; en M5 descansa 15 minutos hasta EMA 20 y cierra vela verde: ENTRADA AL ALZA ↑ con viento a favor.",
            indicatorsUsed = listOf("Multi-temporalidad M5 + H1", "EMA 20", "EMA 50", "Tendencia exacta")
        ),
        FormationStrategyLesson(
            code = "#8",
            title = "Apertura de Sesión (Londres / NY / Tokio)",
            group = "BASE",
            styleTag = "Scalping de apertura",
            difficulty = "Intermedio",
            diagramType = FormationDiagramType.SUPPORT_RESISTANCE_BREAK,
            plainExplanation = "En los primeros 15 a 30 minutos cuando abren Londres (2:00 AM COT), Nueva York (8:30 AM COT) o Tokio (7:00 PM COT), entra el mayor dinero del día. Esta estrategia marca la caja de apertura y avisa cuando el precio rompe con volumen real.",
            howToEnterLong = "Ruptura limpia por encima del máximo de apertura de sesión con vela cerrada y volumen superior al promedio.",
            howToEnterShort = "Ruptura limpia por debajo del mínimo de apertura de sesión con cuerpo sólido.",
            whenToAvoid = "En los primeros 2 minutos exactos de campana (cuando los spreads se abren y hay barridas rápidas de ambos lados).",
            concreteExample = "A las 8:30 AM COT abre NY, el Oro arma rango 2650–2654 y a las 8:45 AM cierra vela fuerte en 2656: ENTRADA AL ALZA ↑.",
            indicatorsUsed = listOf("Reloj de sesiones COT", "Rango de apertura", "Volumen", "VWAP")
        ),
        FormationStrategyLesson(
            code = "#9",
            title = "Tendencia Largo Plazo Intradía (8–12 horas)",
            group = "BASE",
            styleTag = "Swing / Intradía extendido",
            difficulty = "Principiante",
            diagramType = FormationDiagramType.REGRESSION_R2,
            plainExplanation = "En vez de buscar movimientos de 10 minutos, identifica activos que llevan todo el día caminando en una sola dirección ordenada (como un tren en rieles rectos) medido por regresión lineal R² y ADX fuerte.",
            howToEnterLong = "Regresión lineal apuntando arriba con R² alto (trayectoria muy ordenada), ADX ≥ 25 y precio sostenido sobre EMA 50.",
            howToEnterShort = "Regresión lineal apuntando abajo con R² alto, ADX ≥ 25 y precio sostenido debajo de EMA 50.",
            whenToAvoid = "Cuando R² es bajo (< 0.45), señal de movimiento errático en serrucho sin tendencia limpia.",
            concreteExample = "USD/COP sube de forma constante desde la mañana con R² = 0.84 y ADX = 32: tendencia sostenida AL ALZA ↑ para seguimiento intradía.",
            indicatorsUsed = listOf("Regresión Lineal R²", "ADX 14", "EMA 50")
        ),
        FormationStrategyLesson(
            code = "#10",
            title = "Filtro Anti-Mecha y Cuerpo Limpio",
            group = "BASE",
            styleTag = "Filtro de calidad",
            difficulty = "Principiante",
            diagramType = FormationDiagramType.SUPPORT_RESISTANCE_BREAK,
            plainExplanation = "Cuando una vela tiene una mecha larguísima y un cuerpo flaco, significa que hubo pelea y rechazo. Esta estrategia solo valida señales donde el cuerpo de la vela representa convicción real de compradores o vendedores.",
            howToEnterLong = "Vela verde cerrada cuyo cuerpo domina más del 60% del tamaño total y cierra cerca del máximo.",
            howToEnterShort = "Vela roja cerrada cuyo cuerpo domina más del 60% y cierra pegada al mínimo.",
            whenToAvoid = "Velas tipo 'martillo invertido' o 'estrella fugaz' contra tu dirección: indican que la fuerza se agotó.",
            concreteExample = "En Apple (AAPL), vela M5 abre en 228.00, baja solo a 227.95 y cierra en 228.80: cuerpo limpio sin rechazo superior -> ALZA ↑.",
            indicatorsUsed = listOf("Ratio Cuerpo/Mecha", "Vela cerrada M5", "Volumen")
        ),
        FormationStrategyLesson(
            code = "#12",
            title = "Cruce Rápido ALMA 9 × EMA 13 (Sin Retraso)",
            group = "BASE",
            styleTag = "Scalping de precisión",
            difficulty = "Intermedio",
            diagramType = FormationDiagramType.ALMA_CROSS,
            plainExplanation = "Las medias normales a veces avisan un poco tarde. La curva ALMA 9 (línea índigo) usa una campana matemática suave para reaccionar más rápido sin saltar con cada ruido pequeño. Cuando cruza a EMA 13 (marca ✕), detecta giros muy temprano.",
            howToEnterLong = "ALMA 9 cruza hacia arriba a EMA 13 con pendiente ascendente y precio encima de ambas.",
            howToEnterShort = "ALMA 9 cruza hacia abajo a EMA 13 con pendiente descendente y precio debajo de ambas.",
            whenToAvoid = "Cuando la volatilidad está muerta (velas minúsculas en horario nocturno de divisas).",
            concreteExample = "En Solana (SOL/USD), ALMA 9 gira primero y cruza sobre EMA 13 (✕ verde en la gráfica) dos velas antes que el cruce clásico -> ALZA ↑.",
            indicatorsUsed = listOf("ALMA 9", "EMA 13", "Cruces ✕", "ATR 14")
        ),
        FormationStrategyLesson(
            code = "#13",
            title = "Abanico Triple EMA (5 / 10 / 20)",
            group = "BASE",
            styleTag = "Scalping de impulso",
            difficulty = "Principiante",
            diagramType = FormationDiagramType.EMA_CROSSOVER,
            plainExplanation = "Imagina 3 carriles de autopista ordenados: rápido (EMA 5), medio (EMA 10) y base (EMA 20). Cuando los tres se abren en abanico perfectamente alineados en la misma dirección, la tendencia tiene aceleración real.",
            howToEnterLong = "EMA 5 > EMA 10 > EMA 20 separándose hacia arriba, con velas cerrando sobre EMA 5/10.",
            howToEnterShort = "EMA 5 < EMA 10 < EMA 20 abriéndose hacia abajo, con velas cerrando debajo.",
            whenToAvoid = "Cuando las 3 EMAs están pegadas y horizontales (mercado sin dirección).",
            concreteExample = "En Tesla (TSLA), EMA 5, 10 y 20 se alinean en escalera ascendente tras apertura NY -> impulso AL ALZA ↑.",
            indicatorsUsed = listOf("EMA 5", "EMA 10", "EMA 20", "ADX 14")
        ),
        FormationStrategyLesson(
            code = "#14",
            title = "Seguimiento Colombia y Latam (USD/COP, BRL, MXN)",
            group = "BASE",
            styleTag = "Intradía / Swing",
            difficulty = "Principiante",
            diagramType = FormationDiagramType.REGRESSION_R2,
            plainExplanation = "Especializada en el Peso Colombiano (USD/COP), Real Brasileño y Peso Mexicano. Combina tendencia intradía con el comportamiento del petróleo y el dólar global (DXY) que mueven directamente las monedas latinoamericanas.",
            howToEnterLong = "Dólar global fuerte + ruptura de techo local en USD/COP sobre EMA 20/50.",
            howToEnterShort = "Dólar global cediendo + petróleo firme + quiebre de soporte en USD/COP debajo de EMA 20.",
            whenToAvoid = "Fuera del horario bancario de Colombia/NY (después de las 4:00 PM COT el USD/COP tiene menos liquidez).",
            concreteExample = "USD/COP abre en 4,180, supera 4,195 con DXY al alza y mantiene EMA 20 debajo -> proyección AL ALZA ↑.",
            indicatorsUsed = listOf("EMA 20", "EMA 50", "Regresión R²", "Noticias Macro")
        ),
        FormationStrategyLesson(
            code = "#15",
            title = "Catalizador de Noticias Frescas + Estructura",
            group = "BASE",
            styleTag = "Intradía / Swing",
            difficulty = "Intermedio",
            diagramType = FormationDiagramType.SUPPORT_RESISTANCE_BREAK,
            plainExplanation = "Las noticias de última semana (inflación, tasas de la Fed, resultados de empresas, empleo) son la gasolina del mercado. Esta estrategia cruza noticias reales frescas con el gráfico: nunca entra a ciegas por una noticia si el precio no confirma dirección.",
            howToEnterLong = "Noticia positiva o sesgo alcista proyectado + ruptura técnica al alza confirmada en vela cerrada.",
            howToEnterShort = "Noticia negativa o sesgo bajista proyectado + quiebre de soporte confirmado en vela cerrada.",
            whenToAvoid = "Si la noticia dice 'positivo' pero la gráfica cae fuerte ('compra el rumor, vende la noticia'): manda siempre el precio.",
            concreteExample = "Dato de inflación más bajo de lo esperado debilita al dólar; Oro rompe techo en M5 -> confirmación técnica AL ALZA ↑.",
            indicatorsUsed = listOf("Noticias última semana", "Proyección semanal", "VWAP", "Estructura M5")
        ),
        FormationStrategyLesson(
            code = "#16",
            title = "Filtro de Confluencia ≥ 80% (Semáforo 3/3)",
            group = "BASE",
            styleTag = "Control Maestro",
            difficulty = "Principiante",
            diagramType = FormationDiagramType.ADX_TREND_STRENGTH,
            plainExplanation = "No basta con que una sola regla diga 'entra'. El radar suma puntos por tendencia, velas limpias, volumen, cruce de medias y riesgo/beneficio. Solo cuando la puntuación llega a 80% o más y cumple la triple verificación 3/3 te hace vibrar el celular.",
            howToEnterLong = "Puntuación ≥ 80% + dirección ALZA ↑ + triple check 3/3 VERDE DEFINITIVO.",
            howToEnterShort = "Puntuación ≥ 80% + dirección BAJA ↓ + triple check 3/3 VERDE DEFINITIVO.",
            whenToAvoid = "Cualquier señal por debajo de 80% queda solo como observación interna, nunca para operar apresurado.",
            concreteExample = "Un aviso con tendencia + cruce ✕ + volumen + R:R ≥ 1.8 suma 86% y recibe sello VERDE DEFINITIVO.",
            indicatorsUsed = listOf("Puntaje de Confluencia %", "Triple Verificación 3/3", "R:R mínimo")
        ),
        FormationStrategyLesson(
            code = "#17",
            title = "Escalera % desde Apertura (15m / 30m / 45m / 60m)",
            group = "BASE",
            styleTag = "Intradía puro",
            difficulty = "Principiante",
            diagramType = FormationDiagramType.OPENING_LADDER,
            plainExplanation = "Mide qué tanto subió o bajó el precio respecto a su precio de apertura en escalones de 15, 30, 45 y 60 minutos, comparado contra su propio ritmo histórico. A los 45 min marca 'Tendencia Mediana' y a los 60 min (o salto fuerte) la confirma.",
            howToEnterLong = "Escalera porcentual creciendo paso a paso (+0.2% -> +0.4% -> +0.7% -> +1.0%) por encima de la línea de Apertura.",
            howToEnterShort = "Escalera cayendo en cada escalón (-0.2% -> -0.5% -> -0.8% -> -1.1%) debajo de la línea de Apertura.",
            whenToAvoid = "Cuando a los 15m sube, a los 30m baja y a los 45m vuelve a cero (día errático sin dirección).",
            concreteExample = "Meta (META) arranca en $590, a los 45m va +0.9% y a los 60m llega a +1.3% superando su ritmo normal -> CONFIRMADA 60m AL ALZA ↑.",
            indicatorsUsed = listOf("Línea de Apertura %", "Ritmo histórico 15m", "Escalera 15/30/45/60m")
        ),
        FormationStrategyLesson(
            code = "#18",
            title = "Pánico / Euforia Clímax (Reventón Vertical)",
            group = "BASE",
            styleTag = "Rápida · Entrar máx. 2 min",
            difficulty = "Intermedio",
            diagramType = FormationDiagramType.BOLLINGER_SQUEEZE,
            plainExplanation = "Detecta cuando un activo se dispara demasiado rápido por euforia o pánico (más de 2.4 veces su velocidad normal y fuera de la banda de Bollinger) y aparece la primera vela de freno indicando que el globo acaba de reventar.",
            howToEnterLong = "Caída vertical de pánico por debajo de la banda inferior + primera vela verde limpia de absorción (rebote rápido).",
            howToEnterShort = "Subida parabólica exagerada por encima de la banda superior + primera vela roja cerrada perdiendo el máximo anterior (reventón a la baja).",
            whenToAvoid = "Nunca entres contra una subida vertical mientras las velas sigan cerrando verdes en máximos; espera SIEMPRE la primera vela cerrada de giro.",
            concreteExample = "NVDA o SOL/USD sube +3.2% vertical en 15 minutos saliéndose de Bollinger y cierra una vela roja firme bajo el pico -> REVENTÓN A LA BAJA ↓ (entrar en máx. 2 min).",
            indicatorsUsed = listOf("Bandas de Bollinger", "EMA 20", "Velocidad ATR ×2.4")
        ),
        FormationStrategyLesson(
            code = "#19",
            title = "Tendencia Persistente Multi-Sesión (Largo Plazo / 9 Días)",
            group = "BASE",
            styleTag = "Largo Plazo · Aguantar retroceso",
            difficulty = "Principiante",
            diagramType = FormationDiagramType.VWAP_PULLBACK,
            plainExplanation = "Identifica instrumentos que llevan varias sesiones o días cayendo o subiendo de forma sostenida (como una acción tecnológica en corrección prolongada) y espera un respiro ordenado hacia EMA 20 para entrar a favor de la corriente principal sin perseguir el piso.",
            howToEnterLong = "4 bloques consecutivos con promedios ascendentes + EMA 20 > EMA 50 + retroceso limpio hacia EMA 20 con vela verde de continuación.",
            howToEnterShort = "4 bloques consecutivos con promedios descendentes + EMA 20 < EMA 50 + rebote ordenado hacia EMA 20 con vela roja retomando la baja.",
            whenToAvoid = "Si el activo ya está pegado al extremo del día lejos de EMA 20, espera el retroceso para no quedar atrapado en el rebote.",
            concreteExample = "NVIDIA (NVDA) acumula sesiones bajando de forma ordenada, rebota a tocar EMA 20 y cierra vela roja limpia -> LARGO PLAZO A LA BAJA ↓ (aguantar retrocesos).",
            indicatorsUsed = listOf("EMA 20", "EMA 50", "Estructura 4 bloques / 9 Días")
        ),
        FormationStrategyLesson(
            code = "INT-01",
            title = "RSI + Doble EMA (Sobreventa/Sobrecompra con Tendencia)",
            group = "INTERNET",
            styleTag = "Scalping / Intradía",
            difficulty = "Principiante",
            diagramType = FormationDiagramType.RSI_STOCH_OSCILLATOR,
            plainExplanation = "Combina dirección (EMA 9 y EMA 20) con un termómetro de cansancio (RSI 14). Si la tendencia general es alcista, espera a que el precio descanse un poco (RSI bajando hacia zona fresca 35–45) y vuelva a girar arriba para entrar barato.",
            howToEnterLong = "Tendencia alcista (EMA 9 > EMA 20) + RSI saliendo de sobreventa o girando arriba desde 40–50.",
            howToEnterShort = "Tendencia bajista (EMA 9 < EMA 20) + RSI girando abajo desde 55–70.",
            whenToAvoid = "Nunca compres solo porque RSI está debajo de 30 si el precio se está desplomando en picada contra EMA 50.",
            concreteExample = "ETH/USD en tendencia alcista descansa con RSI bajando a 38 y gira a 46 sobre EMA 20 -> ENTRADA AL ALZA ↑.",
            indicatorsUsed = listOf("RSI 14", "EMA 9", "EMA 20", "EMA 50")
        ),
        FormationStrategyLesson(
            code = "INT-02",
            title = "VWAP + EMA 9 + Volumen (Pullback Rápido)",
            group = "INTERNET",
            styleTag = "Scalping rápido",
            difficulty = "Principiante",
            diagramType = FormationDiagramType.VWAP_PULLBACK,
            plainExplanation = "Estrategia clásica de scalpers profesionales: usa el VWAP como campo de juego (arriba solo compras, abajo solo ventas) y la EMA 9 como gatillo de entrada cuando vuelve el volumen.",
            howToEnterLong = "Precio arriba de VWAP + EMA 9 cruza o rebota arriba del VWAP + pico de volumen verde.",
            howToEnterShort = "Precio debajo de VWAP + EMA 9 debajo de VWAP + pico de volumen rojo.",
            whenToAvoid = "En horas de almuerzo de Nueva York (12:00–1:30 PM COT) cuando el volumen baja mucho.",
            concreteExample = "NASDAQ (US100) se apoya en VWAP y EMA 9 juntos con barra de volumen 1.6x mayor -> ENTRADA AL ALZA ↑.",
            indicatorsUsed = listOf("VWAP", "EMA 9", "Volumen")
        ),
        FormationStrategyLesson(
            code = "INT-03",
            title = "Compresión y Explosión de Bollinger (Squeeze)",
            group = "INTERNET",
            styleTag = "Scalping de ruptura",
            difficulty = "Intermedio",
            diagramType = FormationDiagramType.BOLLINGER_SQUEEZE,
            plainExplanation = "Las Bandas de Bollinger se encogen como un resorte comprimido cuando el mercado se queda muy quieto. Cuanto más apretadas estén las bandas, más explosivo suele ser el movimiento cuando por fin rompe una de ellas.",
            howToEnterLong = "Bandas muy estrechas (compresión) seguidas de una vela cerrada rompiendo hacia arriba la banda superior con volumen.",
            howToEnterShort = "Bandas muy estrechas seguidas de una vela cerrada rompiendo hacia abajo la banda inferior.",
            whenToAvoid = "Si las bandas ya están súper abiertas (la explosión ya ocurrió y entrarías tarde).",
            concreteExample = "En GBP/JPY las Bandas de Bollinger se comprimen durante 1 hora y luego una vela verde grande rompe la banda superior -> ALZA ↑.",
            indicatorsUsed = listOf("Bandas de Bollinger (20,2)", "Volumen", "ATR 14")
        ),
        FormationStrategyLesson(
            code = "INT-04",
            title = "Cruce Estocástico (%K × %D) en Tendencia",
            group = "INTERNET",
            styleTag = "Scalping rápido",
            difficulty = "Principiante",
            diagramType = FormationDiagramType.RSI_STOCH_OSCILLATOR,
            plainExplanation = "El Estocástico mide si el cierre está cerca del techo o del piso reciente (de 0 a 100). Cuando la línea rápida %K cruza hacia arriba a la lenta %D debajo de 25 (en tendencia alcista), marca el instante exacto en que termina un retroceso.",
            howToEnterLong = "Precio sobre EMA 50 + Estocástico debajo de 30 donde %K cruza hacia arriba a %D.",
            howToEnterShort = "Precio debajo de EMA 50 + Estocástico arriba de 70 donde %K cruza hacia abajo a %D.",
            whenToAvoid = "Usar el Estocástico en contra de una tendencia fuerte (puede quedarse pegado arriba de 80 durante horas mientras sigue subiendo).",
            concreteExample = "AUD/USD sobre EMA 50 hace retroceso corto; Estocástico marca %K=22 cruzando sobre %D=19 -> rebote AL ALZA ↑.",
            indicatorsUsed = listOf("Estocástico %K/%D", "EMA 50", "EMA 20")
        ),
        FormationStrategyLesson(
            code = "INT-05",
            title = "Order Block y Liquidez Institucional (Smart Money)",
            group = "INTERNET",
            styleTag = "Intradía / Swing",
            difficulty = "Avanzado",
            diagramType = FormationDiagramType.SUPPORT_RESISTANCE_BREAK,
            plainExplanation = "Los grandes fondos dejan huellas llamadas 'Order Blocks': la última vela contraria antes de un despegue violento. Cuando el precio regresa a visitar esa zona de huella institucional, suele reaccionar con fuerza.",
            howToEnterLong = "El precio vuelve a la zona de la última vela roja previa a un impulso fuerte y muestra rechazo alcista inmediato.",
            howToEnterShort = "El precio regresa a la última vela verde previa a una caída brusca y muestra rechazo bajista.",
            whenToAvoid = "Si el precio atraviesa toda la zona de Order Block sin frenar (el bloque perdió validez).",
            concreteExample = "BTC despega desde $91,500 tras una vela roja; 2 horas después vuelve a tocar $91,600 y rebota al instante -> ALZA ↑.",
            indicatorsUsed = listOf("Order Block", "Desbalance (FVG)", "Estructura de velas")
        ),
        FormationStrategyLesson(
            code = "INT-06",
            title = "MACD + EMA 50 (Impulso Confirmado)",
            group = "INTERNET",
            styleTag = "Intradía / Swing",
            difficulty = "Principiante",
            diagramType = FormationDiagramType.MACD_HISTOGRAM,
            plainExplanation = "El MACD dibuja barras (histograma) que muestran si la fuerza del movimiento crece o se apaga. Combinado con EMA 50 como brújula, da entradas muy limpias cuando el histograma cambia de rojo a verde (o viceversa).",
            howToEnterLong = "Precio sobre EMA 50 + línea MACD cruza arriba de su Señal + histograma pasa a verde positivo.",
            howToEnterShort = "Precio debajo de EMA 50 + línea MACD cruza abajo de su Señal + histograma pasa a rojo negativo.",
            whenToAvoid = "Cuando las barras del histograma están pegadas a cero y casi no se ven (mercado dormido).",
            concreteExample = "Microsoft (MSFT) arriba de EMA 50, MACD cruza al alza y el histograma pasa a verde creciente -> ENTRADA AL ALZA ↑.",
            indicatorsUsed = listOf("MACD (12,26,9)", "Histograma", "EMA 50")
        ),
        FormationStrategyLesson(
            code = "INT-07",
            title = "Ruptura de Línea de Tendencia + Retesteo",
            group = "INTERNET",
            styleTag = "Scalping / Swing",
            difficulty = "Principiante",
            diagramType = FormationDiagramType.SUPPORT_RESISTANCE_BREAK,
            plainExplanation = "Traza una línea diagonal uniendo los pisos crecientes o techos decrecientes reales. Cuando el precio por fin rompe esa diagonal y la valida con una vela limpia, señala un cambio real de fase.",
            howToEnterLong = "Ruptura confirmada sobre la línea diagonal bajista (techo inclinado) con vela verde sólida.",
            howToEnterShort = "Ruptura confirmada debajo de la línea diagonal alcista (piso inclinado) con vela roja sólida.",
            whenToAvoid = "Cuando la línea solo tiene 1 punto de toque (necesita mínimo 2 o 3 pivotes claros para ser válida).",
            concreteExample = "EUR/GBP rompe su techo diagonal de 3 horas con cierre firme sobre EMA 20 -> giro AL ALZA ↑.",
            indicatorsUsed = listOf("Línea de tendencia exacta", "EMA 20", "Volumen")
        ),
        FormationStrategyLesson(
            code = "INT-08",
            title = "Divergencia Precio vs RSI / MACD (Giro Anticipado)",
            group = "INTERNET",
            styleTag = "Intradía / Swing",
            difficulty = "Intermedio",
            diagramType = FormationDiagramType.RSI_STOCH_OSCILLATOR,
            plainExplanation = "Si un carro sube una loma cada vez más empinada pero el motor suena con menos fuerza, pronto se detendrá. En trading pasa igual: si el precio hace un techo más alto pero el RSI hace un techo más bajo, la subida está perdiendo gasolina.",
            howToEnterLong = "Precio hace un piso más bajo, pero RSI/MACD hace un piso más alto + vela verde confirmando el giro.",
            howToEnterShort = "Precio hace un techo más alto, pero RSI/MACD hace un techo más bajo + vela roja confirmando el giro.",
            whenToAvoid = "Nunca entres antes de la vela de confirmación; una divergencia puede estirarse 2 o 3 velas más.",
            concreteExample = "Oro toca nuevo máximo en 2670 pero el RSI baja de 74 a 62, luego cierra vela roja fuerte -> giro A LA BAJA ↓.",
            indicatorsUsed = listOf("RSI 14", "MACD", "Estructura de máximos/mínimos")
        ),
        FormationStrategyLesson(
            code = "INT-09",
            title = "Pivotes Estándar (PP / R1 / S1) + EMA 20 y EMA 50",
            group = "INTERNET",
            styleTag = "Scalping de alta precisión",
            difficulty = "Principiante",
            diagramType = FormationDiagramType.PIVOT_BOUNCE_EMA,
            plainExplanation = "Incorporada desde tu video de YouTube: calcula los muros matemáticos del día — Pivote Central (PP, línea dorada), Resistencia R1 (techo rojo) y Soporte S1 (piso verde) — y usa EMA 20 + EMA 50 para saber la dirección. Busca entradas limpias justo cuando el precio rebota en PP/S1/R1 o rompe con el respaldo de las EMAs.",
            howToEnterLong = "EMA 20 arriba de EMA 50 (tendencia alcista) + el precio rebota limpiamente sobre el Pivote PP o Soporte S1 (o rompe PP al alza) apuntando a R1.",
            howToEnterShort = "EMA 20 debajo de EMA 50 (tendencia bajista) + el precio es rechazado en Pivote PP o Resistencia R1 apuntando hacia S1.",
            whenToAvoid = "Si el precio ya está pegado contra R1 al querer comprar (poco espacio para recoger ganancia antes del techo).",
            concreteExample = "En EUR/USD, EMA 20 > EMA 50, Pivote PP en 1.0840 (línea dorada); el precio baja a 1.0841, rebota con vela verde y apunta a R1 en 1.0885 -> ALZA ↑.",
            indicatorsUsed = listOf("Pivotes PP / R1 / S1", "EMA 20", "EMA 50", "Cruces ✕")
        )
    )

    val indicators: List<FormationIndicatorLesson> = listOf(
        FormationIndicatorLesson(
            code = "EMA 9",
            name = "EMA 9 (Media Móvil Exponencial Rápida)",
            category = "Tendencia y Promedios",
            diagramType = FormationDiagramType.EMA_CROSSOVER,
            plainMeaning = "Calcula el precio promedio de las últimas 9 velas dándole más peso a las más recientes. Es la curva más pegada al precio y muestra el pulso inmediato del scalping.",
            howToReadOnChart = "Se dibuja en color turquesa/verde claro. Si apunta hacia arriba y las velas cierran encima, hay impulso comprador rápido.",
            bullishSignal = "Precio cierra sobre EMA 9 y esta cruza hacia arriba a EMA 20 (marca ✕ verde).",
            bearishSignal = "Precio cierra debajo de EMA 9 y esta cruza hacia abajo a EMA 20 (marca ✕ roja).",
            numericExample = "Si las últimas 9 velas subieron de $100 a $104, la EMA 9 estará cerca de $102.80 actuando como piso dinámico.",
            watchOut = "Por sí sola en mercados planos puede dar cruces falsos; úsala siempre junto con EMA 20 o VWAP."
        ),
        FormationIndicatorLesson(
            code = "EMA 20",
            name = "EMA 20 (Media Móvil de Ritmo Intradía)",
            category = "Tendencia y Promedios",
            diagramType = FormationDiagramType.EMA_CROSSOVER,
            plainMeaning = "Promedio ponderado de las últimas 20 velas (en M5 equivale a ~1 hora y 40 minutos). Es la línea favorita de los traders para detectar descansos sanos dentro de una tendencia.",
            howToReadOnChart = "Se dibuja en color ámbar/dorado. Funciona como un 'imán de descanso' donde el precio suele apoyar antes de continuar.",
            bullishSignal = "Precio rebota sobre EMA 20 mientras EMA 20 está por encima de EMA 50.",
            bearishSignal = "Precio choca desde abajo contra EMA 20 y vuelve a caer mientras EMA 20 está debajo de EMA 50.",
            numericExample = "Oro sube a 2655, descansa hasta EMA 20 en 2649 y retoma subida hacia 2662.",
            watchOut = "Si el precio cruza la EMA 20 arriba y abajo 4 veces seguidas, el activo está lateral (mejor estrategia #5)."
        ),
        FormationIndicatorLesson(
            code = "EMA 50",
            name = "EMA 50 (Brújula de Tendencia Principal)",
            category = "Tendencia y Promedios",
            diagramType = FormationDiagramType.EMA_CROSSOVER,
            plainMeaning = "Mide la dirección dominante de las últimas 50 velas (~4 horas en M5). Separa con claridad si el turno pertenece a los compradores o a los vendedores.",
            howToReadOnChart = "Se dibuja en color fucsia/magenta. Regla simple: encima de EMA 50 prioriza ALZA ↑; debajo prioriza BAJA ↓.",
            bullishSignal = "Precio y EMA 20 sostenidos por encima de una EMA 50 inclinada hacia arriba.",
            bearishSignal = "Precio y EMA 20 debajo de una EMA 50 inclinada hacia abajo.",
            numericExample = "Cuando EMA 20 cruza arriba de EMA 50 ('Cruce Dorado intradía', ✕ verde), valida cambios grandes de sesión.",
            watchOut = "Es más lenta que EMA 9; no sirve para marcar el segundo exacto de entrada, sino para no operar contra corriente."
        ),
        FormationIndicatorLesson(
            code = "ALMA 9",
            name = "ALMA 9 (Media Arnaud Legoux sin Retraso)",
            category = "Tendencia y Promedios",
            diagramType = FormationDiagramType.ALMA_CROSS,
            plainMeaning = "Una media móvil moderna con curva de campana gaussiana que reduce tanto el ruido como el retraso. Es el corazón de nuestra Estrategia #12.",
            howToReadOnChart = "Se dibuja en color índigo. Acompañada de EMA 13, gira antes que las medias tradicionales cuando el impulso cambia.",
            bullishSignal = "ALMA 9 cruza hacia arriba a EMA 13 (marca ✕ verde) con pendiente firme.",
            bearishSignal = "ALMA 9 cruza hacia abajo a EMA 13 (marca ✕ roja).",
            numericExample = "En BTC M5, ALMA 9 detecta el giro en $94,100 mientras una media simple apenas reacciona en $94,320.",
            watchOut = "En activos con muy poco movimiento lateral conviene filtrarla con ADX ≥ 20."
        ),
        FormationIndicatorLesson(
            code = "VWAP",
            name = "VWAP (Precio Promedio Ponderado por Volumen)",
            category = "Tendencia y Promedios",
            diagramType = FormationDiagramType.VWAP_PULLBACK,
            plainMeaning = "Calcula el precio promedio real del día teniendo en cuenta dónde se movió más dinero (volumen). Es la línea que miran bancos y algoritmos institucionales.",
            howToReadOnChart = "Se dibuja como línea violeta punteada. Comprar cerca del VWAP en tendencia alcista significa comprar al precio justo institucional.",
            bullishSignal = "Precio rompe o rebota hacia arriba sobre el VWAP (marca ✕ Precio × VWAP).",
            bearishSignal = "Precio cae o es rechazado debajo del VWAP.",
            numericExample = "Si el VWAP de Apple está en $228.40 y el precio cotiza en $229.10, los compradores promedio del día están ganando y defienden $228.40.",
            watchOut = "Si el precio está demasiado lejos del VWAP, suele regresar a él como un elástico antes de seguir."
        ),
        FormationIndicatorLesson(
            code = "PP/R1/S1",
            name = "Puntos Pivote Estándar (PP, R1, S1, R2, S2)",
            category = "Niveles y Volatilidad",
            diagramType = FormationDiagramType.PIVOT_BOUNCE_EMA,
            plainMeaning = "Niveles horizontales exactos calculados con el Máximo, Mínimo y Cierre previos: PP = (Máx+Mín+Cierre)/3. Marcan pisos (S1, S2) y techos (R1, R2) donde el precio suele frenar o rebotar. Son la base de la estrategia INT-09.",
            howToReadOnChart = "PP aparece en dorado punteado en el centro, R1 en rojo arriba (objetivo/techo) y S1 en verde abajo (piso/soporte).",
            bullishSignal = "Rebote alcista limpio sobre PP o S1 con EMA 20 > EMA 50, apuntando al siguiente nivel (R1).",
            bearishSignal = "Rechazo bajista en PP o R1 con EMA 20 < EMA 50, apuntando hacia S1.",
            numericExample = "Con Máx=102, Mín=98, Cierre=100 -> PP = 100.00, R1 = 102.00, S1 = 98.00.",
            watchOut = "Nunca abras una compra pegado a R1 (techo) porque el precio puede rebotar en contra ahí mismo."
        ),
        FormationIndicatorLesson(
            code = "BB",
            name = "Bandas de Bollinger (20, 2)",
            category = "Niveles y Volatilidad",
            diagramType = FormationDiagramType.BOLLINGER_SQUEEZE,
            plainMeaning = "Un canal elástico alrededor de la media de 20 velas: se ensancha cuando hay mucha volatilidad y se encoge ('squeeze') cuando el mercado se calma antes de una explosión.",
            howToReadOnChart = "Tres líneas azul acero punteadas (banda superior, media y banda inferior).",
            bullishSignal = "Compresión estrecha seguida de vela cerrando fuera de la banda superior, o rebote desde la banda inferior en rango.",
            bearishSignal = "Compresión estrecha seguida de ruptura bajo la banda inferior, o rechazo en banda superior en rango.",
            numericExample = "Si el ancho entre banda superior e inferior cae de 1.2% a 0.25%, se acerca un movimiento explosivo.",
            watchOut = "Que el precio toque la banda superior NO significa que debas vender: en tendencias fuertes el precio 'camina' pegado a la banda."
        ),
        FormationIndicatorLesson(
            code = "RSI 14",
            name = "RSI 14 (Índice de Fuerza Relativa)",
            category = "Impulso y Osciladores",
            diagramType = FormationDiagramType.RSI_STOCH_OSCILLATOR,
            plainMeaning = "Termómetro de 0 a 100 que mide qué tan rápido subió o bajó un activo en las últimas 14 velas. Arriba de 70 indica sobrecompra (muy estirado); debajo de 30 indica sobreventa.",
            howToReadOnChart = "Aparece en el panel inferior 'Osciladores' en color violeta con líneas guía en 70, 50 y 30.",
            bullishSignal = "RSI supera 50 acompañando tendencia alcista, o rebota saliendo de zona < 35 en un retroceso.",
            bearishSignal = "RSI cae debajo de 50 en tendencia bajista, o gira desde zona > 70 con divergencia.",
            numericExample = "RSI = 64 en tendencia alcista indica fuerza saludable; RSI = 84 advierte que conviene esperar un descanso antes de comprar.",
            watchOut = "Nunca lo uses aislado en tendencias fuertes (y recuerda que nuestros Motores #5 y #6 nunca usan RSI)."
        ),
        FormationIndicatorLesson(
            code = "Estoc.",
            name = "Estocástico (%K y %D)",
            category = "Impulso y Osciladores",
            diagramType = FormationDiagramType.RSI_STOCH_OSCILLATOR,
            plainMeaning = "Compara el precio de cierre actual con el rango máximo-mínimo de las últimas 14 velas (escala 0–100). Es muy sensible para afinar el momento exacto de rebote tras un descanso.",
            howToReadOnChart = "En el sub-panel Osciladores: línea rápida %K (turquesa) y línea lenta %D (ámbar punteada).",
            bullishSignal = "%K cruza hacia arriba a %D por debajo de 30 mientras la tendencia principal es alcista.",
            bearishSignal = "%K cruza hacia abajo a %D por encima de 70 mientras la tendencia principal es bajista.",
            numericExample = "Si %K sube de 18 a 27 cruzando sobre %D en 22, indica que los compradores retomaron el control de la vela.",
            watchOut = "Genera señales falsas si se opera contra la EMA 50."
        ),
        FormationIndicatorLesson(
            code = "MACD",
            name = "MACD (12, 26, 9) e Histograma",
            category = "Impulso y Osciladores",
            diagramType = FormationDiagramType.MACD_HISTOGRAM,
            plainMeaning = "Mide la distancia entre dos medias (12 y 26) y dibuja barras (histograma) para ver si la fuerza de la tendencia está acelerando o frenando.",
            howToReadOnChart = "En el sub-panel Osciladores se muestran las barras verdes (impulso alcista) y rojas (impulso bajista) alrededor de la línea central.",
            bullishSignal = "Barras cambian de rojo a verde creciente (cruce de línea MACD arriba de su señal).",
            bearishSignal = "Barras cambian de verde a rojo creciente (cruce de línea MACD debajo de su señal).",
            numericExample = "Histograma pasando de -0.0012 -> -0.0003 -> +0.0008 confirma transición limpia al alza.",
            watchOut = "Es un indicador de confirmación (llega ligeramente después del primer giro de vela), ideal para evitar entradas prematuras."
        ),
        FormationIndicatorLesson(
            code = "ADX 14",
            name = "ADX 14 (Fuerza Real de la Tendencia)",
            category = "Impulso y Osciladores",
            diagramType = FormationDiagramType.ADX_TREND_STRENGTH,
            plainMeaning = "No te dice si el precio sube o baja, sino QUÉ TAN FUERTE es la tendencia actual (de 0 a 100). Es el filtro definitivo para distinguir tendencia real vs mercado llano.",
            howToReadOnChart = "Se muestra en la barra de datos de cada gráfica (ej. ADX 28). Arriba de 25 hay tendencia fuerte; debajo de 20 es mercado plano.",
            bullishSignal = "ADX ≥ 25 combinado con +DI > -DI y precio sobre EMA 20.",
            bearishSignal = "ADX ≥ 25 combinado con -DI > +DI y precio debajo de EMA 20.",
            numericExample = "ADX = 14 -> mercado dormido (usa estrategia #5 de rango). ADX = 33 -> tendencia potente (usa estrategias de impulso).",
            watchOut = "Un ADX alto bajando desde 50 a 40 significa que la tendencia sigue viva pero está perdiendo aceleración."
        ),
        FormationIndicatorLesson(
            code = "ATR 14",
            name = "ATR 14 (Rango Verdadero Promedio / Volatilidad)",
            category = "Niveles y Volatilidad",
            diagramType = FormationDiagramType.ATR_VOLATILITY,
            plainMeaning = "Mide cuánto se mueve en promedio cada vela (en precio real). Sirve como regla métrica para calcular dónde poner la Quiebra (Stop Loss) sin que el ruido normal te saque.",
            howToReadOnChart = "Se activa como 'Bandas ATR' en la ficha del activo y alimenta el cálculo automático de Quiebra y Recoger.",
            bullishSignal = "ATR creciendo durante una ruptura al alza confirma expansión real de volatilidad.",
            bearishSignal = "ATR creciendo durante una ruptura a la baja confirma presión vendedora real.",
            numericExample = "Si el ATR de M5 en Oro es $2.50, poner un Stop Loss a solo $0.80 es demasiado apretado; un margen técnico sano usa ~1.2×–1.5× ATR ($3.00–$3.75).",
            watchOut = "ATR no indica dirección (sube tanto en desplomes fuertes como en rallies fuertes)."
        ),
        FormationIndicatorLesson(
            code = "R² / Aper%",
            name = "Regresión Lineal (R²) y Evolución % Apertura",
            category = "Estadística",
            diagramType = FormationDiagramType.REGRESSION_R2,
            plainMeaning = "R² (de 0.00 a 1.00) mide científicamente qué tan recta y ordenada es la tendencia. Evolución % Apertura mide cuánto ha ganado o perdido el activo desde su primer precio del turno (base de Estrategia #17).",
            howToReadOnChart = "La línea de tendencia proyectada se dibuja sobre las velas y la línea gris 'Apertura %' marca el nivel 0.00% del día.",
            bullishSignal = "Pendiente positiva + R² ≥ 0.65 + precio avanzando en escalera positiva desde Apertura.",
            bearishSignal = "Pendiente negativa + R² ≥ 0.65 + precio cayendo en escalera negativa desde Apertura.",
            numericExample = "R² = 0.85 significa que el 85% del movimiento sigue una línea recta ordenada (muy alta calidad estadística).",
            watchOut = "Si R² < 0.30, el movimiento es ruido aleatorio sin dirección estadística clara."
        )
    )

    val glossary: List<FormationGlossaryTerm> = listOf(
        FormationGlossaryTerm("Scalping", GlossaryCategory.SCALPING_SWING, "Estilo de operación rápido que busca capturar movimientos cortos en minutos (velas M1 a M5) con reglas estrictas de salida.", "Entrar al alza en EUR/USD a las 8:40 AM COT y recoger ganancia a las 9:05 AM COT."),
        FormationGlossaryTerm("Swing Trading", GlossaryCategory.SCALPING_SWING, "Estilo más pausado que busca capturar olas grandes que duran desde varias horas hasta varios días (velas H1, H4 y D1).", "Seguir una tendencia alcista de NVIDIA o USD/COP durante 3 a 5 días."),
        FormationGlossaryTerm("Intradía (Day Trading)", GlossaryCategory.SCALPING_SWING, "Operaciones que se abren y se cierran el mismo día, evitando dejar posiciones abiertas toda la noche.", "Aprovechar la sesión de Nueva York de 8:30 AM a 3:00 PM COT y cerrar antes del cierre."),
        FormationGlossaryTerm("Tendencia al Alza (Long / Compra)", GlossaryCategory.SCALPING_SWING, "El precio hace pisos y techos cada vez más altos. En CFDs ganas dinero si el precio sube.", "Bitcoin sube de $92,000 a $93,200 haciendo descansos cortos hacia arriba."),
        FormationGlossaryTerm("Tendencia a la Baja (Short / Venta)", GlossaryCategory.SCALPING_SWING, "El precio hace techos y pisos cada vez más bajos. En CFDs puedes operar a la baja y ganar si el precio cae.", "Tesla rompe su piso en $250 y cae hacia $242: entrada A LA BAJA ↓."),
        FormationGlossaryTerm("Mercado Lateral / Llano", GlossaryCategory.SCALPING_SWING, "El precio no sube ni baja con decisión, sino que rebota horizontalmente entre un techo y un piso.", "USD/JPY moviéndose todo el turno entre 154.10 y 154.45 con ADX debajo de 20."),
        FormationGlossaryTerm("Soporte (Piso)", GlossaryCategory.VELAS_GRAFICA, "Zona de precio donde históricamente aparecen compradores y frenan la caída del activo.", "El Oro rebota 3 veces exactamente en $2,640: ese nivel es un piso fuerte."),
        FormationGlossaryTerm("Resistencia (Techo)", GlossaryCategory.VELAS_GRAFICA, "Zona de precio donde aparecen vendedores y frenan la subida del activo.", "EUR/USD choca varias veces contra 1.0900 sin lograr cerrar arriba."),
        FormationGlossaryTerm("Ruptura (Breakout)", GlossaryCategory.VELAS_GRAFICA, "Momento en que una vela cierra con fuerza por encima de un techo o por debajo de un piso.", "Vela M5 con cuerpo sólido cierra en 1.0912 rompiendo el techo de 1.0900."),
        FormationGlossaryTerm("Retesteo (Pullback)", GlossaryCategory.VELAS_GRAFICA, "Descanso temporal del precio hacia un nivel o media móvil recién rota antes de continuar su tendencia.", "El precio rompe 1.0900, baja suavemente a tocar 1.0902 y vuelve a despegar."),
        FormationGlossaryTerm("Falsa Ruptura (Fakeout)", GlossaryCategory.VELAS_GRAFICA, "El precio asoma un segundo fuera del techo o piso (dejando una mecha larga) pero cierra de vuelta adentro.", "Una vela sube a 1.0915 en segundos y termina cerrando en 1.0895: trampa para impacientes."),
        FormationGlossaryTerm("Confluencia (%)", GlossaryCategory.INDICADORES, "Cuando varios criterios independientes (tendencia, cruce ✕, volumen, pivote, R:R) apuntan al mismo lado al mismo tiempo.", "Si EMA 9×20, VWAP, volumen y tendencia H1 coinciden, la confluencia supera el 80%."),
        FormationGlossaryTerm("Cruce de Curvas (✕)", GlossaryCategory.INDICADORES, "Punto exacto donde una curva rápida atraviesa a una lenta (ej. EMA 9 cruza EMA 20 o ALMA 9 cruza EMA 13).", "El símbolo ✕ verde en nuestras gráficas señala el cruce exacto alcista con su hora COT."),
        FormationGlossaryTerm("Vela Japonesa (OHLC)", GlossaryCategory.VELAS_GRAFICA, "Barra que resume 4 precios de un periodo: Apertura (O), Máximo (H), Mínimo (L) y Cierre (C).", "Si Cierre > Apertura la vela es verde (alza); si Cierre < Apertura es roja (baja)."),
        FormationGlossaryTerm("Cuerpo y Mecha", GlossaryCategory.VELAS_GRAFICA, "El cuerpo es el rectángulo grueso entre apertura y cierre; las mechas son las líneas delgadas que muestran los extremos rechazados.", "Una mecha superior muy larga indica que los compradores intentaron subir pero fueron rechazados."),
        FormationGlossaryTerm("Vela Cerrada", GlossaryCategory.VELAS_GRAFICA, "Vela cuyo tiempo ya terminó y cuyo precio de cierre es definitivo. Nuestro radar solo confirma sobre velas cerradas para evitar espejismos.", "Una vela M5 que inicia a las 9:00 AM solo queda cerrada a las 9:05 AM."),
        FormationGlossaryTerm("Temporalidad (Timeframe)", GlossaryCategory.VELAS_GRAFICA, "Duración que representa cada vela: M1 (1 min), M5 (5 min), M15 (15 min), H1 (1 hora), D1 (1 día).", "Mirar H1 para la dirección general y M5 para afinar el punto de entrada."),
        FormationGlossaryTerm("Volatilidad", GlossaryCategory.FINANZAS_CFD, "Velocidad y amplitud con la que se mueve un precio en un periodo. Alta volatilidad ofrece más oportunidad pero exige mayor control de riesgo.", "Criptos y Oro suelen tener mayor volatilidad diaria que EUR/GBP."),
        FormationGlossaryTerm("Volumen", GlossaryCategory.INDICADORES, "Cantidad de contratos o dinero negociado en cada vela. Valida si una ruptura tiene respaldo real.", "Una ruptura con volumen 1.5x superior al promedio tiene mucha mayor probabilidad de continuar."),
        FormationGlossaryTerm("Liquidez", GlossaryCategory.FINANZAS_CFD, "Facilidad para comprar o vender un activo rápido sin que el precio salte bruscamente.", "EUR/USD en solapamiento Londres-NY es el mercado más líquido del mundo."),
        FormationGlossaryTerm("Spread", GlossaryCategory.FINANZAS_CFD, "Pequeña diferencia entre el precio de compra (Ask) y el de venta (Bid) que cobra el bróker (como XTB) al abrir una operación.", "Si EUR/USD compra en 1.0851 y vende en 1.0850, el spread es 1 pip (0.0001)."),
        FormationGlossaryTerm("CFD (Contrato por Diferencia)", GlossaryCategory.FINANZAS_CFD, "Instrumento financiero que te permite operar la subida o bajada de divisas, criptos o acciones en XTB sin poseer el activo físico.", "Operar un CFD de NVIDIA al alza o a la baja usando un capital base pequeño."),
        FormationGlossaryTerm("Apalancamiento", GlossaryCategory.FINANZAS_CFD, "Herramienta del bróker que multiplica tu exposición con un depósito pequeño (margen). Amplifica tanto ganancias como pérdidas.", "Un apalancamiento 1:10 permite controlar $500 con $50 de margen; úsalo siempre con Stop Loss."),
        FormationGlossaryTerm("Margen", GlossaryCategory.FINANZAS_CFD, "Dinero mínimo que el bróker reserva temporalmente de tu cuenta para mantener abierta una posición.", "Si tu presupuesto operativo es $5–$50 USD, el radar verifica si el margen encaja en tu bolsillo."),
        FormationGlossaryTerm("Pip / Punto", GlossaryCategory.FINANZAS_CFD, "Unidad mínima estándar para medir cuánto se movió una divisa o índice.", "Cuando EUR/USD sube de 1.0850 a 1.0865, avanzó 15 pips."),
        FormationGlossaryTerm("Stop Loss (Quiebra / Invalidación)", GlossaryCategory.RIESGO_GESTION, "Nivel exacto donde aceptas que la idea técnica dejó de ser válida y sales con pérdida pequeña controlada.", "Entrar en 100 con Quiebra en 99.20 protege tu cuenta si el mercado gira en contra."),
        FormationGlossaryTerm("Take Profit (Recoger Ganancia)", GlossaryCategory.RIESGO_GESTION, "Nivel objetivo calculado donde aseguras la ganancia antes de que el precio se devuelva.", "Entrar en 100 y recoger en 101.60 asegurando la relación beneficio/riesgo."),
        FormationGlossaryTerm("Relación Riesgo / Beneficio (R:R)", GlossaryCategory.RIESGO_GESTION, "Proporción entre lo que arriesgas perder (Stop Loss) y lo que aspiras ganar (Take Profit).", "Un R:R de 1:2 significa arriesgar $1 para buscar $2: incluso acertando solo la mitad, ganas dinero."),
        FormationGlossaryTerm("Sobrecompra", GlossaryCategory.INDICADORES, "Zona en la que un activo subió demasiado rápido en poco tiempo (ej. RSI > 70) y aumenta la probabilidad de descanso.", "Evitar comprar en la punta más alta cuando RSI marca 82 y el precio está muy lejos de EMA 20."),
        FormationGlossaryTerm("Sobreventa", GlossaryCategory.INDICADORES, "Zona en la que un activo cayó muy rápido (ej. RSI < 30) y puede producirse un rebote técnico.", "Un RSI en 24 sobre un soporte fuerte alerta que la caída puede frenar."),
        FormationGlossaryTerm("Divergencia", GlossaryCategory.INDICADORES, "Desacuerdo entre el precio y un indicador (o entre dos activos hermanos), señalando desgaste o desfase.", "Precio hace nuevo máximo pero RSI hace un máximo más bajo -> alerta de pérdida de fuerza."),
        FormationGlossaryTerm("Sesión de Mercado", GlossaryCategory.SCALPING_SWING, "Horario en que operan los grandes centros financieros: Tokio (7:00 PM COT), Londres (2:00 AM COT) y Nueva York (8:30 AM COT).", "Operar pares con USD en sesión NY da movimientos más claros y menos spreads."),
        FormationGlossaryTerm("Solapamiento (Overlap)", GlossaryCategory.SCALPING_SWING, "Franja en que dos grandes mercados están abiertos al mismo tiempo (ej. Londres + Nueva York de 8:00 AM a 11:00 AM COT).", "Es el horario pico de liquidez y tendencias limpias del día."),
        FormationGlossaryTerm("Catalizador Macro / Noticia", GlossaryCategory.FINANZAS_CFD, "Evento económico real (IPC/inflación, tasas de interés, empleo NFP, resultados de empresas) capaz de cambiar la tendencia.", "Una sorpresa en inflación de EE. UU. mueve al instante USD, Oro, BTC y acciones tech."),
        FormationGlossaryTerm("Drawdown", GlossaryCategory.RIESGO_GESTION, "Caída máxima acumulada que sufre una cuenta desde su punto más alto antes de recuperarse.", "Si tu cuenta sube a $120 y baja a $108, tuviste un drawdown del 10%."),
        FormationGlossaryTerm("Backtesting", GlossaryCategory.RIESGO_GESTION, "Probar una estrategia sobre datos históricos cerrados para medir su tasa de acierto antes de arriesgar dinero real.", "Nuestro Verificador de Efectividad mide cuántas alertas alcanzaron la meta ≥ $0.50 USD."),
        FormationGlossaryTerm("Expectativa Matemática", GlossaryCategory.RIESGO_GESTION, "Fórmula científica = (% Acierto × Ganancia Media) − (% Fallo × Pérdida Media). Si es positiva, la estrategia es rentable a largo plazo.", "Con 55% de acierto y R:R 1.8, la expectativa matemática es claramente positiva."),
        FormationGlossaryTerm("Order Block (Bloque de Órdenes)", GlossaryCategory.VELAS_GRAFICA, "Zona donde entraron órdenes institucionales grandes (última vela opuesta antes de un impulso fuerte).", "Cuando el precio regresa a esa zona horas después, suele rebotar con rapidez."),
        FormationGlossaryTerm("FVG (Fair Value Gap / Vacío)", GlossaryCategory.VELAS_GRAFICA, "Hueco de desequilibrio dejado por una vela muy rápida entre las mechas de la vela anterior y la siguiente.", "El precio suele regresar a 'rellenar' ese vacío antes de continuar su tendencia."),
        FormationGlossaryTerm("Pivote Diario (PP / R1 / S1)", GlossaryCategory.INDICADORES, "Eje matemático de equilibrio del día (PP) con sus techos (R1, R2) y pisos (S1, S2) usados por algoritmos y traders institucionales.", "En la estrategia INT-09, el rebote en PP a favor de EMA 20/50 dispara señales muy precisas.")
    )
}
