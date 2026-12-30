package com.example.domain

/**
 * Immutable Governance Rules & Real Task Inventory by ID (aligned 100% to PDF pp.1-15).
 * Only editable with explicit authorization from Juan Kamilo.
 * Never mixes denominators: Listado Primario (9/61) != Maestro (831/886) != 35 mejoras != 16->11 familias.
 */
data class FixedRule(
    val id: String,
    val title: String,
    val ruleText: String,
    val locked: Boolean = true
)

enum class TaskInventoryStatus(val label: String) {
    CERRADA_VERIFICADA("Cerrada verificada"),
    IMPLEMENTADA_LOCAL("Implementada local"),
    AMARILLA_ACTIVA("Amarilla activa"),
    ROJA_ACTIVA("Roja activa"),
    NO_VERIFICADO("No verificado (dato/acceso)")
}

data class TaskInventoryItem(
    val id: String,
    val pillar: String,
    val title: String,
    val status: TaskInventoryStatus,
    val verificationNote: String
)

object AppGovernanceRegistry {

    const val PRIMARY_CLOSURE_LABEL = "Listado Primario: 9/61 cierres verificados (14,8% · línea base 16 dic 08:02 COT)"
    const val MASTER_COUNTER_LABEL = "Inventario maestro aparte: 831/886 (no mezclar denominadores)"
    const val IMPROVEMENTS_COUNTER_LABEL = "35 mejoras: 20 con resultado registrado / 15 requieren trabajo"
    const val XTB_API_NOTE = "Sin conexión directa a API de bróker. Spread, margen efectivo, lote/contrato y horarios vigentes dependen de tu bróker elegido."

    val exampleShortsUrls: List<String> = listOf(
        "https://youtube.com/shorts/oqgMJuQasBs?si=t4iO8n16mUWxJMxE",
        "https://youtube.com/shorts/wD_UC1L3xYs?si=TxL21zG2x1eRkzHO"
    )

    val fixedRules: List<FixedRule> = listOf(
        FixedRule("R-01", "Informativo sin bróker", "Observa, evalúa y notifica solo viabilidad informativa. Nunca ejecuta órdenes ni pide contraseñas o tokens de tu bróker."),
        FixedRule("R-02", "Solo avisos VIABLE (cero spam)", "Seguimientos, no viables, no evaluables y pruebas quedan internos. Solo una señal VIABLE con evidencia y riesgo verificable puede notificar en Android."),
        FixedRule("R-03", "Un aviso por episodio", "Idempotencia estricta por episodeId único. Un cierre vencido o una nota incompleta nunca genera una nueva notificación."),
        FixedRule("R-04", "4 estados + 5 etapas separados", "Separar VIABLE/SEGUIMIENTO/NO VIABLE/NO EVALUABLE y también observación, candidato, confirmación técnica, tercera confirmación y despacho."),
        FixedRule("R-05", "No rellenar huecos ni inventar datos", "Velas cerradas únicamente. Los huecos quedan en blanco; no se rellena Coinbase con Kraken ni se inventan spreads/márgenes de bróker."),
        FixedRule("R-06", "Skip & Standby por activo/motor", "Si un par, exchange o motor falla o carece de datos, se omite en standby sin detener el resto del escaneo."),
        FixedRule("R-07", "Canasta aprobada 10+10 (USD ≠ USDT)", "FX: GBP/JPY, USD/CHF, GBP/USD, AUD/JPY, EUR/JPY, EUR/USD, AUD/USD, NZD/USD, USD/JPY, USD/CAD. Cripto USD: NEAR, UNI, ZEC, LINK, XRP, DOGE, SOL, ETH, BNB, BTC. USD/COP solo observación."),
        FixedRule("R-08", "Ejemplos USD 8 / USD 5 NO son reglas fijas", "Corrección PDF p.2: los montos USD 8 y USD 5 son ejemplos históricos de referencia, NO reglas fijas ni requisitos del motor."),
        FixedRule("R-09", "Motores #5 y #6 protegidos + IDs originales", "Prohibido meter RSI/estocástico en #5 (zigzag) o Squeeze/RSI/rezago en #6 (doble curva M15). No reenumerar los 16 IDs históricos (Barrido=#11 original, #7 en pantalla posterior)."),
        FixedRule("R-10", "Separación de cohortes y denominadores", "No mezclar En vivo vs Ref. 18 dic, Real/Demo/Simulación/Cashflow, ni 9/61 vs 831/886 vs 35 mejoras vs 16→11 familias."),
        FixedRule("R-11", "Navegación: un toque, una pantalla", "Inicio, Avisos, Ficha, Estrategias, Actividad, Mercados, Ajustes y Bitácora como destinos separados con botón Atrás preservando filtros."),
        FixedRule("R-12", "Autorización explícita de cambios", "Ninguna regla fija ni estado de tarea se sobreescribe ni se marca como cerrado por existir código o pantalla sin prueba verificable.")
    )

    val taskInventory: List<TaskInventoryItem> = listOf(
        // Local Android Implementation (distinct from server Primario closures!)
        TaskInventoryItem("APP-01", "Canasta 10+10", "20 instrumentos exactos USD + USD/COP solo lab", TaskInventoryStatus.IMPLEMENTADA_LOCAL, "Verificado en ScalpingSeedData (no intercambia USD/USDT)."),
        TaskInventoryItem("APP-02", "Nueve Días 3+3+3", "Motor cuantitativo EMA 9/21/50/200, ATR14, BB(20,2), RSI14, Z-Score20, percentiles, log-ret", TaskInventoryStatus.IMPLEMENTADA_LOCAL, "NineDayObserverEngine + MUESTRA INSUFICIENTE si faltan velas."),
        TaskInventoryItem("APP-03", "Diario CSV Dry-Run", "Vista previa sin escribir, dedupe SHA-256, moneda/zona y fixture sintético", TaskInventoryStatus.IMPLEMENTADA_LOCAL, "JournalCsvImporter (independiente de tu bróker)."),
        TaskInventoryItem("APP-04", "6 motores lab", "ORB/VWAP/RVOL, RSI3/ADX5, EMA200, SMC, ALMA(#12), Triple EMA(#13)", TaskInventoryStatus.NO_VERIFICADO, "Código aislado en laboratorio; NO son motores liberados (#12 dictamen 18 dic: no se libera)."),

        // Real Primario Pendientes (PDF pp.6–7)
        TaskInventoryItem("PRIM-1", "Estrategia #1", "Techos y suelos: paso cercanía→rechazo/ruptura con aviso y desenlace", TaskInventoryStatus.AMARILLA_ACTIVA, "Falta comprobar mismo episodio extremo a extremo."),
        TaskInventoryItem("PRIM-2", "Estrategia #2", "Rupturas de extremos (dentro de #1): aviso terminal con mismo padre", TaskInventoryStatus.AMARILLA_ACTIVA, "Despacho terminal Brave pendiente."),
        TaskInventoryItem("PRIM-3", "Estrategia #3", "Impulso/rebote (+8 min, 1 M5 + 3 M1 cerradas)", TaskInventoryStatus.AMARILLA_ACTIVA, "Falta disparo real puntual y sin duplicados."),
        TaskInventoryItem("PRIM-4", "Estrategia #4", "A largo plazo intradía (horizonte de sesión)", TaskInventoryStatus.AMARILLA_ACTIVA, "Falta más evidencia de sostén de tendencia."),
        TaskInventoryItem("PRIM-5", "Estrategia #5", "Volatilidad de rango (zigzag alternado, sin RSI)", TaskInventoryStatus.AMARILLA_ACTIVA, "Falta acreditar aviso de zigzag bajo regla nueva."),
        TaskInventoryItem("PRIM-6", "Estrategia #6", "Divergencia por comparación M15 (sin rezago)", TaskInventoryStatus.AMARILLA_ACTIVA, "Falta segundo extremo opuesto y envío acreditado."),
        TaskInventoryItem("PRIM-7", "Barrido (#11)", "Barrido y salida del rango (componente #1, #7 en pantalla)", TaskInventoryStatus.AMARILLA_ACTIVA, "Laboratorio, sin aviso propio activo."),
        TaskInventoryItem("PRIM-8", "Apertura (#8)", "Ruptura de apertura con RVOL y VWAP", TaskInventoryStatus.NO_VERIFICADO, "Prototipo; faltan 4 sesiones homogéneas y fuente volumen."),

        // Real Amarillas activas del Maestro (PDF pp.13–14)
        TaskInventoryItem("C-011", "Maestro", "Corrida real en Jenkins con agente aislado", TaskInventoryStatus.AMARILLA_ACTIVA, "Sin acceso a Jenkins desde AI Studio."),
        TaskInventoryItem("NEW-08", "Maestro", "72 h reales de OHLCV, profundidad L2 y latencia", TaskInventoryStatus.AMARILLA_ACTIVA, "Requiere servidor externo persistente."),
        TaskInventoryItem("NEW-152", "Maestro", "Offset PTP/PHC del kernel <1 ms", TaskInventoryStatus.AMARILLA_ACTIVA, "Hardware/kernel externo."),
        TaskInventoryItem("NEW-30", "Maestro", "Log virtual original + cierre oficial UTC", TaskInventoryStatus.AMARILLA_ACTIVA, "Pendiente exportación verificada."),
        TaskInventoryItem("NEW-75", "Maestro", "Perímetro autorizado con rechazo por defecto", TaskInventoryStatus.AMARILLA_ACTIVA, "Entorno de producción."),
        TaskInventoryItem("T-244", "Maestro", "Ensayo de carga conectado al feed real", TaskInventoryStatus.AMARILLA_ACTIVA, "Infraestructura externa."),
        TaskInventoryItem("T-267", "Maestro", "Bid/ask, profundidad y deslizamiento comparables", TaskInventoryStatus.NO_VERIFICADO, "Falta dato real de ejecución CFD."),
        TaskInventoryItem("T-271", "Bróker CFD", "Serie contemporánea bid/ask de bróker verificada", TaskInventoryStatus.NO_VERIFICADO, "Sin API privada de bróker; no inventar."),
        TaskInventoryItem("T-273", "Bróker CFD", "Contrato, tick, lote, margen y costos verificables", TaskInventoryStatus.NO_VERIFICADO, "Pendiente evidencia por instrumento."),
        TaskInventoryItem("T-279", "Maestro", "Volatilidad implícita vs realizada comparable", TaskInventoryStatus.AMARILLA_ACTIVA, "Pendiente feed de volatilidad implícita."),
        TaskInventoryItem("T-282", "Entrega", "Latencia de todos los tramos por ID hasta Brave", TaskInventoryStatus.AMARILLA_ACTIVA, "Muestra parcial 17/24."),
        TaskInventoryItem("T-285", "Estabilidad", "Continuidad real de 24 horas (memoria/reinicios)", TaskInventoryStatus.AMARILLA_ACTIVA, "Ensayo local previo llegó a 10 min."),
        TaskInventoryItem("T-308", "Maestro", "Recibos de 2 etapas Jenkinsfile en agente real", TaskInventoryStatus.AMARILLA_ACTIVA, "Sin acceso a agente autorizado."),
        TaskInventoryItem("T-311", "Datos", "Histórico suficiente con spread, costos y latencia", TaskInventoryStatus.NO_VERIFICADO, "Evaluación fuera de muestra pendiente."),
        TaskInventoryItem("T-316", "Seguridad", "Portabilidad y auditoría defensiva multiplataforma", TaskInventoryStatus.AMARILLA_ACTIVA, "En revisión."),
        TaskInventoryItem("T-317", "Cobertura", "Cotejo 07:30–07:55 COT (cripto 89/108, FX/oro 36/36)", TaskInventoryStatus.AMARILLA_ACTIVA, "Falta estabilidad consecutiva."),
        TaskInventoryItem("T-319", "Auditoría", "Export original D1 con bytes exactos (864 llaves)", TaskInventoryStatus.NO_VERIFICADO, "Pendiente export D1 exacto."),

        // Real Rojas activas del Maestro (PDF pp.14–15)
        TaskInventoryItem("T-304", "Supervisor", "2 avisos por caída/recuperación en Brave con Radar cerrado", TaskInventoryStatus.ROJA_ACTIVA, "Requiere entorno real con Radar apagado."),
        TaskInventoryItem("NEW-171", "Red/HW", "Duración negociación TLS desde egreso real", TaskInventoryStatus.ROJA_ACTIVA, "Requiere red/host físico."),
        TaskInventoryItem("NEW-231", "Red/HW", "Separar conexión TCP nueva en misma ruta real", TaskInventoryStatus.ROJA_ACTIVA, "Requiere host físico."),
        TaskInventoryItem("NEW-232", "Red/HW", "Nodos NUMA físicos múltiples y afinidad de memoria", TaskInventoryStatus.ROJA_ACTIVA, "Requiere host físico multinodo."),
        TaskInventoryItem("NEW-237", "Red/HW", "Núcleos de red dedicados y aislamiento comprobado", TaskInventoryStatus.ROJA_ACTIVA, "Requiere host físico."),
        TaskInventoryItem("NEW-242", "Red/HW", "Aislamiento NUMA del módulo de riesgo", TaskInventoryStatus.ROJA_ACTIVA, "Requiere host físico multinodo."),
        TaskInventoryItem("NEW-271", "Red/HW", "Traza autorizada de saltos desde egreso real", TaskInventoryStatus.ROJA_ACTIVA, "No convertir RTT en latencia."),
        TaskInventoryItem("NEW-351", "Red/HW", "Integridad de memoria / aislamiento NUMA", TaskInventoryStatus.ROJA_ACTIVA, "Requiere host físico objetivo."),
        TaskInventoryItem("NEW-352", "Red/HW", "Interrupciones por CPU/NIC física (no loopback)", TaskInventoryStatus.ROJA_ACTIVA, "Requiere host físico."),
        TaskInventoryItem("NEW-357", "Control", "Cohorte de control físicamente independiente", TaskInventoryStatus.ROJA_ACTIVA, "Requiere infraestructura aislada.")
    )
}
