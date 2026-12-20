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
            mappingNote = "Componente de #1. Retiene prueba y enlace propio.",
            category = "COMPONENTE",
            horizon = "Rápida (+30 min)",
            acceptanceRule = "Cierre M5 fuera de nivel previo con contexto M15; en cripto exige 2 cierres M5 consecutivos.",
            forbiddenNote = "Reingreso dentro del rango invalida inmediatamente.",
            scientificRef = "Curcio y Goodhart · Osler (2000)"
        ),
        StrategyFamilyEntry(
            idCode = "#11 / #7v",
            title = "Barrido de liquidez y giro",
            mappingNote = "Equivalente a #11 histórico (#7 de vista). Componente de #1.",
            category = "COMPONENTE",
            horizon = "Rápida (+30 min)",
            acceptanceRule = "Excursión fuera del extremo congelado seguida de recuperación cerrada dentro y vela M5 confirmando salida.",
            forbiddenNote = "Una mecha aislada describe precio, no prueba stops ejecutados.",
            scientificRef = "Osler (NY Fed SR125) · Cont et al. (2014)"
        ),
        StrategyFamilyEntry(
            idCode = "#3",
            title = "Impulso y continuidad",
            mappingNote = "Absorbe #7 original (Giro tras rebote), #9 (EMA50/RSI/ADX) y #10 (Envolvente/EMA200).",
            category = "ACTIVA",
            horizon = "Rápida (+30 min) · +8 min",
            acceptanceRule = "Primera M5 completa + 3 primeras M1 cerradas en la siguiente M5 (+8 min) con volumen comparable superior a la media.",
            forbiddenNote = "No usar cuarta M1 ni vela M1 parcial. No sustituir por cruces genéricos de EMA.",
            scientificRef = "Gao et al. (2018) · Cont et al. (2014)"
        ),
        StrategyFamilyEntry(
            idCode = "#4",
            title = "Tendencia de jornada (Largo plazo intradía)",
            mappingNote = "Largo plazo estrictamente intradía, NO de meses ni años.",
            category = "ACTIVA",
            horizon = "Cierre ejercicio (17:10 COT)",
            acceptanceRule = "Contraste alineado M5 / M15 / M30 cerrados desde ancla de sesión. Evaluación primaria a +30/+60 min.",
            forbiddenNote = "No cerrar como fallida a +30 min ni confundir un salto de apertura con tendencia.",
            scientificRef = "Gao et al. (2018) · NYSE NY Fed SR246"
        ),
        StrategyFamilyEntry(
            idCode = "#5",
            title = "Volatilidad de rango (Valle)",
            mappingNote = "ACTIVA y protegida (NO apagada): blindada contra sustitución por RSI/squeeze (ERR-03 / ING-07).",
            category = "PROTEGIDA",
            horizon = "Rápida (+30 min)",
            acceptanceRule = "Zigzag entre el MISMO piso y techo congelados: >=2 toques alternados y 2 cierres M5 avanzando dentro del valle.",
            forbiddenNote = "PROHIBIDO sustituir por RSI, estocástico, ATR o squeeze Bollinger/Keltner.",
            scientificRef = "Chung y Bellotti (2021) · Lo et al. (2000)"
        ),
        StrategyFamilyEntry(
            idCode = "#6",
            title = "Divergencia M15 (Dos curvas)",
            mappingNote = "ACTIVA y protegida (NO apagada): blindada contra rezago, RSI o squeeze (ERR-03 / ING-07).",
            category = "PROTEGIDA",
            horizon = "Contexto / Candidato",
            acceptanceRule = "Comparación geométrica base 100 de forma y sentido entre DOS curvas M15 sincronizadas sin huecos (incluye matriz de canasta).",
            forbiddenNote = "PROHIBIDO exigir rezago, RSI o sustituir por squeeze. Hueco = no evaluable.",
            scientificRef = "Gatev et al. · Lo, Mamaysky y Wang (2000)"
        ),
        StrategyFamilyEntry(
            idCode = "#8",
            title = "Ruptura de apertura (ORB) + Confirmador",
            mappingNote = "Prototipo independiente ORB + compuerta +8 min previa a notification_outbox.",
            category = "ACTIVA",
            horizon = "Apertura sesión / +8 min",
            acceptanceRule = "Congela rango inicial de apertura, exige cierre M5 fuera y >=3 M1 cerradas sin huecos (mismo instrumento).",
            forbiddenNote = "No aplicar VWAP/volumen de otro proveedor ni emitir con vela abierta.",
            scientificRef = "Holmberg, Lönnbark y Lundström · Crabel (1990)"
        ),
        StrategyFamilyEntry(
            idCode = "#12",
            title = "Cruce del canal ALMA-EMA",
            mappingNote = "Laboratorio histórico (Kraken M1). No liberado a operativo.",
            category = "LAB",
            horizon = "Estudio separado",
            acceptanceRule = "Ensayo histórico arrojó -0,062% BTC / -0,058% ETH netos con costo supuesto 0,05%.",
            forbiddenNote = "No activar en alertas hasta superar muestra nueva fuera de muestra y costos reales.",
            scientificRef = "Sullivan, Timmermann y White (1999)"
        ),
        StrategyFamilyEntry(
            idCode = "#13",
            title = "Ruptura local con triple EMA",
            mappingNote = "Hipótesis separada en laboratorio.",
            category = "LAB",
            horizon = "Estudio separado",
            acceptanceRule = "Valida cruces y pivotes comparando contra tendencia simple sin sesgo futuro.",
            forbiddenNote = "Sin tercera confirmación aprobada.",
            scientificRef = "Sullivan, Timmermann y White (1999)"
        ),
        StrategyFamilyEntry(
            idCode = "#14",
            title = "Nueve días (3+3+3)",
            mappingNote = "Estudio de largo plazo en pausa.",
            category = "PAUSA",
            horizon = "Multidía (fuera de intradía)",
            acceptanceRule = "Protocolo histórico 3 días investigación + 3 verificación + 3 consolidación.",
            forbiddenNote = "No mezclar en alertas intradía.",
            scientificRef = "Observación histórica local"
        ),
        StrategyFamilyEntry(
            idCode = "#15",
            title = "Burbuja y Pánico (FED/BCE + M5)",
            mappingNote = "ACTIVA en vivo: lee RSS oficiales de Reserva Federal y BCE + detector M5 de agotamiento (|Z|≥2.6 y vol ≥1.8×).",
            category = "ACTIVA",
            horizon = "Intradía / Catalizadores",
            acceptanceRule = "Señal técnica por choque estadístico M5 (|Z-Score(20)|≥2.6 + vol≥1.8× + vela de giro cerrada) contextualizada con RSS FED/BCE cada 15 min.",
            forbiddenNote = "Sin atribución causal automática ni invención de noticias; no garantiza techo/suelo definitivo.",
            scientificRef = "FRED / ALFRED / BIS / FED & ECB RSS"
        ),
        StrategyFamilyEntry(
            idCode = "#16",
            title = "Divisas y catálogo",
            mappingNote = "Reclasificado como complemento y catálogo (NO es una estrategia propia).",
            category = "PAUSA",
            horizon = "Catálogo / USD-COP",
            acceptanceRule = "Administra directorios, fuentes y observación local separada (USD/COP).",
            forbiddenNote = "No contar como motor ni generar viabilidad propia.",
            scientificRef = "Banco de la República / BCE"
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
