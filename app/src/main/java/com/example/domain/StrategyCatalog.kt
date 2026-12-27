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

    val allFamilies: List<StrategyFamilyEntry> = listOf(
        StrategyFamilyEntry(
            idCode = "#1",
            title = "Techos, suelos y rupturas",
            mappingNote = "Absorbe #2 (Ruptura) y #11 (Barrido). Familia raíz de nivel y reacción.",
            category = "ACTIVA",
            horizon = "Rápida (+30 min)",
            acceptanceRule = "Congelar piso/techo antes del toque M5. El toque aislado no es viabilidad; exige reacción cerrada.",
            forbiddenNote = "Prohibido validar con una mecha sola o reescribir el nivel tras el toque.",
            scientificRef = "Osler (2000) · Chung y Bellotti (2021)"
        ),
        StrategyFamilyEntry(
            idCode = "#2",
            title = "Ruptura de máximos/mínimos",
            mappingNote = "ACTIVA en paralelo junto a #1. Retiene prueba y enlace propio.",
            category = "ACTIVA",
            horizon = "Rápida (+30 min)",
            acceptanceRule = "Cierre M5 fuera de nivel previo con contexto M15; en cripto exige 2 cierres M5 consecutivos.",
            forbiddenNote = "Reingreso dentro del rango invalida inmediatamente.",
            scientificRef = "Curcio y Goodhart · Osler (2000)"
        ),
        StrategyFamilyEntry(
            idCode = "#11 / #7v",
            title = "Barrido de liquidez y giro",
            mappingNote = "ACTIVA en paralelo (#11 histórico / #7 de vista).",
            category = "ACTIVA",
            horizon = "Rápida (+30 min)",
            acceptanceRule = "Excursión fuera del extremo congelado seguida de recuperación cerrada dentro y vela M5 confirmando salida.",
            forbiddenNote = "Una mecha aislada describe precio, no prueba stops ejecutados.",
            scientificRef = "Osler (NY Fed SR125) · Cont et al. (2014)"
        ),
        StrategyFamilyEntry(
            idCode = "#3",
            title = "Impulso y continuidad",
            mappingNote = "ACTIVA en paralelo: absorbe #7 original (Giro tras rebote), #9 (EMA50/ADX) y #10 (Envolvente/EMA200).",
            category = "ACTIVA",
            horizon = "Rápida (+30 min) · +8 min",
            acceptanceRule = "Primera M5 completa + 3 primeras M1 cerradas en la siguiente M5 (+8 min) con volumen comparable superior a la media.",
            forbiddenNote = "No usar cuarta M1 ni vela M1 parcial. No sustituir por cruces genéricos de EMA.",
            scientificRef = "Gao et al. (2018) · Cont et al. (2014)"
        ),
        StrategyFamilyEntry(
            idCode = "#4",
            title = "Tendencia a largo plazo intradía",
            mappingNote = "ACTIVA en paralelo: sigue la tendencia de toda la jornada (30m–12h) + pisos ascendentes lentos tras rebote.",
            category = "ACTIVA",
            horizon = "Sesión completa (30m–12h)",
            acceptanceRule = "Escalera de % desde apertura + M5/M15/H1 cerrados o 3–4 tramos M15 elevando suelo real sin mechas trampa.",
            forbiddenNote = "No cerrar como fallida a +30 min ni confundir una mecha con tendencia.",
            scientificRef = "Gao et al. (2018) · NYSE NY Fed SR246"
        ),
        StrategyFamilyEntry(
            idCode = "#5",
            title = "Volatilidad zigzag",
            mappingNote = "ACTIVA en paralelo y protegida: blindada contra sustitución por RSI o squeeze (ERR-03 / ING-07).",
            category = "ACTIVA · PROTEGIDA",
            horizon = "Rápida (+30 min)",
            acceptanceRule = "Zigzag entre el MISMO piso y techo congelados: >=2 toques alternados y 2 cierres M5 avanzando dentro del valle.",
            forbiddenNote = "PROHIBIDO sustituir por RSI, estocástico, ATR o squeeze Bollinger/Keltner.",
            scientificRef = "Chung y Bellotti (2021) · Lo et al. (2000)"
        ),
        StrategyFamilyEntry(
            idCode = "#6",
            title = "Divergencia",
            mappingNote = "ACTIVA en paralelo y protegida: compara curvas M15 base 100 multi-ancla (BTC, ETH, EUR/USD, USD/JPY, USD/COP).",
            category = "ACTIVA · PROTEGIDA",
            horizon = "Divergencia M15 (+30m / sesión)",
            acceptanceRule = "Comparación geométrica base 100 de forma y sentido entre curvas M15 sincronizadas sin huecos (indica qué activo jalonea a cuál).",
            forbiddenNote = "PROHIBIDO exigir rezago, RSI o sustituir por squeeze. Hueco = no evaluable.",
            scientificRef = "Gatev et al. · Lo, Mamaysky y Wang (2000)"
        ),
        StrategyFamilyEntry(
            idCode = "#8",
            title = "Ruptura de apertura (ORB) + Confirmador",
            mappingNote = "ACTIVA en paralelo: ruptura de rango de apertura + compuerta +8 min.",
            category = "ACTIVA",
            horizon = "Apertura sesión / +8 min",
            acceptanceRule = "Congela rango inicial de apertura, exige cierre M5 fuera y >=3 M1 cerradas sin huecos (mismo instrumento).",
            forbiddenNote = "No aplicar VWAP/volumen de otro proveedor ni emitir con vela abierta.",
            scientificRef = "Holmberg, Lönnbark y Lundström · Crabel (1990)"
        ),
        StrategyFamilyEntry(
            idCode = "#12",
            title = "Cruce del canal ALMA-EMA",
            mappingNote = "ACTIVA en paralelo sobre M5 cerrado con filtro anti-mecha y confrontación M15/H1.",
            category = "ACTIVA",
            horizon = "Rápida (+30 min)",
            acceptanceRule = "Cruce confirmado de media gaussiana ALMA(9) contra EMA(13) en cierre M5 real con cuerpo limpio.",
            forbiddenNote = "Bloqueada si hay mecha larga de rechazo o contradice tendencia H1+M15.",
            scientificRef = "Sullivan, Timmermann y White (1999)"
        ),
        StrategyFamilyEntry(
            idCode = "#13",
            title = "Ruptura local con triple EMA",
            mappingNote = "ACTIVA en paralelo sobre M5 cerrado con filtro anti-mecha y tope de presupuesto.",
            category = "ACTIVA",
            horizon = "Rápida (+30 min)",
            acceptanceRule = "Alineación ordenada EMA(5)/EMA(10)/EMA(21) tras cruce reciente con cuerpo limpio y espacio libre.",
            forbiddenNote = "Sin entradas tardías si el movimiento ya se estiró desde apertura.",
            scientificRef = "Sullivan, Timmermann y White (1999)"
        ),
        StrategyFamilyEntry(
            idCode = "#14",
            title = "Seguimiento multidía (9 Días · 3+3+3)",
            mappingNote = "ACTIVA en segundo plano para divisas extendidas (USD/BRL, USD/COP, USD/MXN) y estudio de planes.",
            category = "ACTIVA",
            horizon = "Multidía / Largo plazo",
            acceptanceRule = "Captura continua de datos en divisas extendidas (ej. Real Brasileño) + protocolo 3+3+3 en pestaña Estudio 9 Días.",
            forbiddenNote = "Separa horizonte multidía del scalping intradía rápido.",
            scientificRef = "Observación histórica local"
        ),
        StrategyFamilyEntry(
            idCode = "#15",
            title = "Burbuja y Pánico (FED/BCE + M5)",
            mappingNote = "ACTIVA en paralelo: lee RSS oficiales de Reserva Federal y BCE + detector M5 de agotamiento (|Z|≥2.6 y vol ≥1.8×).",
            category = "ACTIVA",
            horizon = "Intradía / Catalizadores",
            acceptanceRule = "Señal técnica por choque estadístico M5 (|Z-Score(20)|≥2.6 + vol≥1.8× + vela de giro cerrada) contextualizada con RSS FED/BCE cada 15 min.",
            forbiddenNote = "Sin atribución causal automática ni invención de noticias; no garantiza techo/suelo definitivo.",
            scientificRef = "FRED / ALFRED / BIS / FED & ECB RSS"
        ),
        StrategyFamilyEntry(
            idCode = "#16",
            title = "Estrategia Colombia · USD/COP",
            mappingNote = "ACTIVA en paralelo dedicada exclusivamente al Dólar / Peso Colombiano (USDCOP) proyectando todos los motores.",
            category = "ACTIVA",
            horizon = "Intradía y sesión Colombia (COT)",
            acceptanceRule = "Aplica #1–#15 en vivo sobre USDCOP + seguimiento macro (BanRep, TRM, reservas, acciones Colombia en pestaña Inversión).",
            forbiddenNote = "Cotización FX indicativa (verifica spread y horario en XTB).",
            scientificRef = "Banco de la República / BCE"
        ),
        StrategyFamilyEntry(
            idCode = "#17",
            title = "Tendencia % desde Apertura (Ritmo Histórico)",
            mappingNote = "ACTIVA en paralelo: evalúa exclusivamente la evolución porcentual desde la apertura en tramos de 15, 30, 45 y 60 minutos comparada contra el ritmo histórico propio de cada instrumento.",
            category = "ACTIVA",
            horizon = "Mediana (45 min) · Confirmada (60 min)",
            acceptanceRule = "Marca Tendencia Mediana a los 45 min cuando 3 tramos de 15 min avanzan parejos sobre el promedio histórico del activo (y confirma a los 60 min o con salto ≥15% respecto a apertura).",
            forbiddenNote = "No dispara con una mecha aislada ni en mercados quietos sin avance constante.",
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
