package com.example.domain

/**
 * Educational article derived from real live financial news (or foundational macro themes)
 * so beginners immediately understand what a headline means and how markets react to it.
 */
data class NewsLearningArticle(
    val id: String,
    val badge: String,
    val isFromLiveNews: Boolean,
    val sourceHeadline: String?,
    val sourceMeta: String?,
    val title: String,
    val conceptExplained: String,
    val marketReactionGuide: String,
    val traderTakeaway: String,
    val relatedInstruments: List<String>
)

/**
 * Structured Masterclass ("Cátedra") module blending Finance, Brokerage, Trading,
 * Statistics/Mathematics, Physics, and Quantum-Probabilistic market thinking in plain Spanish.
 */
data class MasterclassLesson(
    val id: String,
    val numberLabel: String,
    val perspectiveTag: String, // e.g. "Profesor y Bróker", "Matemático y Estadístico", "Físico y Cuántico"
    val title: String,
    val subtitle: String,
    val diagramType: FormationDiagramType,
    val coreExplanation: String,
    val formulasAndRules: List<String>,
    val practicalChecklist: List<String>,
    val realWorldExample: String,
    val keyTakeaway: String
)

object FormationAcademyEngine {

    private data class NewsTopicTemplate(
        val id: String,
        val keywords: List<String>,
        val title: String,
        val conceptExplained: String,
        val marketReactionGuide: String,
        val traderTakeaway: String,
        val relatedInstruments: List<String>
    )

    private val newsTemplates: List<NewsTopicTemplate> = listOf(
        NewsTopicTemplate(
            id = "topic_tasas_fed",
            keywords = listOf("tasa", "reserva federal", "fed", "banrep", "banco central", "powell", "interes", "interés", "tipos"),
            title = "¿Qué son las tasas de interés de un Banco Central y por qué mueven todo?",
            conceptExplained = "La tasa de interés es el 'precio del dinero'. Cuando la Reserva Federal (EE. UU.) o el Banco de la República (Colombia) sube las tasas, pedir prestado cuesta más caro y los bonos pagan mejor rendimiento; cuando las baja, el dinero barato vuelve a fluir hacia acciones y criptomonedas.",
            marketReactionGuide = "• Tasas SUBEN (tono duro / hawkish): suele fortalecer al Dólar (ALZA ↑ en USD/COP, USD/JPY; BAJA ↓ en EUR/USD, Oro y acciones tech).\n• Tasas BAJAN (tono suave / dovish): suele debilitar al Dólar y empujar AL ALZA ↑ a Oro, Bitcoin, NASDAQ y acciones.",
            traderTakeaway = "Nunca abras un scalping 2 minutos antes del anuncio oficial de tasas porque el spread se abre. Espera el cierre de la primera vela M5 limpia después del anuncio para confirmar hacia dónde fue el dinero institucional.",
            relatedInstruments = listOf("EUR/USD", "USD/COP", "XAU/USD", "BTC/USD", "NVDA")
        ),
        NewsTopicTemplate(
            id = "topic_inflacion_ipc",
            keywords = listOf("inflacion", "inflación", "ipc", "cpi", "precios", "pce"),
            title = "¿Qué es la Inflación (IPC) y cómo leer si una noticia es alcista o bajista?",
            conceptExplained = "El IPC (Índice de Precios al Consumidor) mide qué tanto subió el costo de vida en un mes o año. En la bolsa no importa solo si la inflación es 'alta', sino si salió MAYOR o MENOR de lo que esperaban los analistas.",
            marketReactionGuide = "• Inflación MAYOR a lo esperado: el mercado teme que no bajen tasas -> Dólar AL ALZA ↑, Acciones/Cripto/Euro A LA BAJA ↓.\n• Inflación MENOR a lo esperado: alivio financiero -> Acciones, Oro, Cripto y Euro AL ALZA ↑; Dólar A LA BAJA ↓.",
            traderTakeaway = "Compara siempre el titular con la reacción real en el gráfico: si tras el IPC el precio rompe el VWAP con volumen fuerte y cuerpo limpio, sigue la dirección de la vela cerrada.",
            relatedInstruments = listOf("EUR/USD", "GBP/USD", "XAU/USD", "BTC/USD", "AAPL")
        ),
        NewsTopicTemplate(
            id = "topic_petroleo_cop",
            keywords = listOf("petroleo", "petróleo", "brent", "wti", "colombia", "trm", "peso colombiano", "cop", "ecopetrol"),
            title = "¿Por qué el Petróleo y el Dólar global mueven al Peso Colombiano (USD/COP)?",
            conceptExplained = "Colombia exporta petróleo en dólares. Cuando el petróleo (Brent/WTI) sube con fuerza, entran más dólares al país y el peso colombiano se fortalece (el precio de USD/COP baja). Cuando el petróleo cae o hay nerviosismo global, los inversionistas se refugian en dólares y USD/COP sube.",
            marketReactionGuide = "• Petróleo AL ALZA ↑ + Dólar global débil -> USD/COP tiende A LA BAJA ↓ (peso más fuerte).\n• Petróleo A LA BAJA ↓ + Dólar global fuerte -> USD/COP tiende AL ALZA ↑ (dólar más caro en Colombia).",
            traderTakeaway = "Antes de operar USD/COP, revisa en el Comparador cómo se están moviendo DXY/EUR-USD y las noticias de petróleo para tener doble confirmación.",
            relatedInstruments = listOf("USD/COP", "USD/MXN", "USD/BRL")
        ),
        NewsTopicTemplate(
            id = "topic_acciones_indices",
            keywords = listOf("nasdaq", "s&p", "sp500", "wall street", "acciones", "nvidia", "apple", "tesla", "microsoft", "meta", "resultados", "ganancias", "bolsa", "indice", "índice"),
            title = "¿Qué es un Índice Bursátil (S&P 500 / NASDAQ) y cómo arrastra a las acciones?",
            conceptExplained = "Un índice bursátil es una 'canasta promedio' que agrupa a las empresas más grandes de un país o sector (el S&P 500 agrupa 500 gigantes de EE. UU.; el NASDAQ 100 agrupa las 100 tecnológicas líderes como NVIDIA, Apple y Microsoft). Funciona como la marea del mar: cuando la marea sube, la mayoría de los barcos (acciones) suben con ella.",
            marketReactionGuide = "• NASDAQ / S&P 500 AL ALZA ↑: facilita entradas largas en NVDA, AAPL, MSFT, META, AMZN y suele animar a Bitcoin.\n• Índices cayendo fuerte: aumenta la probabilidad de entradas A LA BAJA ↓ en acciones con debilidad propia.",
            traderTakeaway = "Cuando veas resultados empresariales (ganancias trimestrales) positivos, confirma que la acción abra sobre su VWAP y mantenga la escalera % de apertura (Estrategia #17).",
            relatedInstruments = listOf("NVDA", "AAPL", "TSLA", "MSFT", "META", "AMZN")
        ),
        NewsTopicTemplate(
            id = "topic_cripto_btc",
            keywords = listOf("bitcoin", "btc", "ethereum", "eth", "cripto", "crypto", "etf", "solana", "blockchain", "binance"),
            title = "¿Qué mueve realmente a Bitcoin y las Criptomonedas (Liquidez, ETFs y Dominancia)?",
            conceptExplained = "El mercado cripto funciona 24 horas al día, 7 días a la semana (nunca cierra). Bitcoin (BTC) actúa como el 'índice líder' del ecosistema: los flujos de dinero en ETFs institucionales y el apetito global por riesgo primero mueven a BTC y luego se propagan a Ethereum (ETH), Solana (SOL) y demás altcoins.",
            marketReactionGuide = "• Entrada fuerte de capital / ETFs en positivo -> BTC rompe al ALZA ↑ y suele arrastrar a ETH y SOL con mayor porcentaje.\n• Salida de liquidez o susto macro -> caídas rápidas (cascadas de liquidaciones) donde el VWAP y EMA 20 marcan la caída.",
            traderTakeaway = "Usa el Comparador base 100 (Motor #6): si BTC y SOL ya despegaron y ETH acaba de girar al alza, tienes una divergencia estadística medible.",
            relatedInstruments = listOf("BTC/USD", "ETH/USD", "SOL/USD", "BNB/USD", "XRP/USD")
        ),
        NewsTopicTemplate(
            id = "topic_oro_refugio",
            keywords = listOf("oro", "gold", "xau", "guerra", "geopolit", "arancel", "refugio", "tension", "tensión", "empleo", "nfp"),
            title = "¿Qué significa 'activo refugio' y por qué el Oro sube cuando hay incertidumbre?",
            conceptExplained = "Cuando aparecen noticias de conflictos geopolíticos, aranceles comerciales o temor de desaceleración económica, los grandes capitales sacan dinero de activos riesgosos y lo estacionan en 'refugios' históricos como el Oro (XAU/USD), el Franco Suizo (CHF) o el Yen (JPY).",
            marketReactionGuide = "• Tensión geopolítica o dato débil de empleo -> Oro AL ALZA ↑ (demanda de refugio).\n• Calma geopolítica o tasas reales subiendo fuerte -> toma de ganancias A LA BAJA ↓ en Oro.",
            traderTakeaway = "El Oro respeta muy bien los Puntos Pivote (INT-09: PP/R1/S1) y el ATR para definir Quiebra, porque sus mechas en sesión Nueva York son amplias.",
            relatedInstruments = listOf("XAU/USD", "USD/JPY", "USD/CHF")
        )
    )

    /**
     * Dynamically pairs live news headlines from [macroSnapshot] with beginner-friendly
     * educational articles so Juan learns the exact concepts behind today's headlines.
     */
    fun buildNewsEducationalArticles(macroSnapshot: MacroRiskSnapshot?): List<NewsLearningArticle> {
        val headlines = macroSnapshot?.headlines.orEmpty()
        val result = mutableListOf<NewsLearningArticle>()
        val usedTemplateIds = mutableSetOf<String>()

        // 1. Match real live headlines first so today's news automatically teaches a new lesson
        for (headline in headlines) {
            val normTitle = FormationCatalog.normalizeForSearch(headline.title)
            val match = newsTemplates.firstOrNull { tpl ->
                tpl.id !in usedTemplateIds && tpl.keywords.any { kw ->
                    normTitle.contains(FormationCatalog.normalizeForSearch(kw))
                }
            }
            if (match != null) {
                usedTemplateIds.add(match.id)
                result.add(
                    NewsLearningArticle(
                        id = "live_${match.id}",
                        badge = "Aprendizaje con noticia de hoy",
                        isFromLiveNews = true,
                        sourceHeadline = headline.title,
                        sourceMeta = "${headline.source} · ${headline.publishedRaw} · ${headline.categoryTag}",
                        title = match.title,
                        conceptExplained = match.conceptExplained,
                        marketReactionGuide = match.marketReactionGuide,
                        traderTakeaway = match.traderTakeaway,
                        relatedInstruments = match.relatedInstruments
                    )
                )
            }
            if (result.size >= 4) break
        }

        // 2. Fill remaining foundational macro-news lessons so the user can always study every key news type
        for (tpl in newsTemplates) {
            if (tpl.id !in usedTemplateIds) {
                result.add(
                    NewsLearningArticle(
                        id = "base_${tpl.id}",
                        badge = "Guía para entender noticias",
                        isFromLiveNews = false,
                        sourceHeadline = null,
                        sourceMeta = null,
                        title = tpl.title,
                        conceptExplained = tpl.conceptExplained,
                        marketReactionGuide = tpl.marketReactionGuide,
                        traderTakeaway = tpl.traderTakeaway,
                        relatedInstruments = tpl.relatedInstruments
                    )
                )
            }
        }
        return result
    }

    /**
     * Complete 6-Module Masterclass ("Cátedra") from beginner foundations to
     * Statistics, Physics, Quantum-Probabilistic thinking & Brokerage practice.
     */
    val masterclassModules: List<MasterclassLesson> = listOf(
        MasterclassLesson(
            id = "clase_01_mercados_indices",
            numberLabel = "CLASE 1",
            perspectiveTag = "Profesor de Finanzas y Bróker",
            title = "Cómo funciona la Bolsa, los Mercados y qué es un Índice",
            subtitle = "Entiende dónde se mueve el dinero del mundo antes de mirar una sola vela",
            diagramType = FormationDiagramType.OPENING_LADDER,
            coreExplanation = "Un mercado financiero es simplemente una gran plaza mundial electrónica donde compradores y vendedores acuerdan un precio cada segundo. No existe una sola 'bolsa', sino 5 grandes mercados conectados entre sí:\n\n" +
                "1. Mercado de Divisas (Forex): es el más grande del planeta. Siempre se negocia por pares (ej. EUR/USD o USD/COP): compras la primera moneda vendiendo la segunda.\n" +
                "2. Mercado de Acciones: partes de empresas reales (Apple, NVIDIA, Tesla). Suben cuando la empresa crece, vende más o supera expectativas.\n" +
                "3. Índices Bursátiles: son el 'termómetro promedio' de un grupo de empresas o monedas. Ejemplos clave: S&P 500 (500 empresas gigantes de EE. UU.), NASDAQ 100 (100 tecnológicas líderes) y DXY (Índice del Dólar frente a 6 divisas). Cuando un noticiero dice 'subió el mercado', casi siempre habla de estos índices.\n" +
                "4. Materias Primas (Commodities): Oro, Petróleo, Plata. Son sensibles a inflación, guerras y oferta/demanda física.\n" +
                "5. Criptomonedas: activos digitales (Bitcoin, Ethereum, Solana) que cotizan 24/7 sin cerrar fines de semana.\n\n" +
                "¿Qué hace un Bróker (como XTB)? Es el puente regulado que te conecta a esos mercados desde tu celular. Con un CFD (Contrato por Diferencia) no necesitas comprar una acción entera ni guardar lingotes de oro: solo operas la diferencia de precio tanto AL ALZA ↑ como A LA BAJA ↓.",
            formulasAndRules = listOf(
                "Regla del Par en Divisas: Si EUR/USD sube, el Euro se fortalece y el Dólar se debilita. Si USD/COP sube, el Dólar se encarece frente al Peso Colombiano.",
                "Costo del Bróker: Spread = Precio Compra (Ask) − Precio Venta (Bid). Toda operación nace ligeramente negativa por ese spread; por eso evitamos activos con spread enorme.",
                "Relación de Marea: Índice líder (NASDAQ / DXY / BTC) marca el viento principal; cada acción o par individual es un barco navegando ese viento."
            ),
            practicalChecklist = listOf(
                "Antes de operar, identifica a qué mercado pertenece el activo (Divisa, Cripto, Acción o Colombia).",
                "Verifica en 'Sesiones' si el mercado principal de ese activo está ABIERTO (NY, Londres o Tokio en hora Colombia).",
                "Revisa la pestaña 'Noticias' para saber si hay un catalizador moviendo el índice principal hoy."
            ),
            realWorldExample = "Si escuchas en noticias: 'El índice NASDAQ subió +1.4% tras baja en inflación', ahora sabes que el bloque de 100 empresas tech de EE. UU. recibió dinero fresco, lo que aumenta la probabilidad de ver entradas AL ALZA ↑ en NVDA, AAPL y MSFT.",
            keyTakeaway = "Los precios no suben ni bajan 'por magia': responden a flujos de liquidez entre Divisas, Índices, Acciones, Materias Primas y Criptos."
        ),
        MasterclassLesson(
            id = "clase_02_leer_curvas_regimenes",
            numberLabel = "CLASE 2",
            perspectiveTag = "Trader Profesional de Scalping y Swing",
            title = "Cómo leer una Curva y qué Indicador aplicar en Alza, Baja, Rango o Volatilidad",
            subtitle = "El error #1 del principiante es usar el mismo indicador para todos los estados del mercado",
            diagramType = FormationDiagramType.EMA_CROSSOVER,
            coreExplanation = "Toda curva de precio solo puede estar en UNO de 4 estados físicos en un momento dado. Aprender a mirar la forma de la curva te ahorra el 70% de las pérdidas:\n\n" +
                "• ESTADO 1 — TENDENCIA AL ALZA ↑: pisos cada vez más altos y techos cada vez más altos (escalera ascendente). Precio arriba de EMA 20, EMA 50 y VWAP.\n" +
                "• ESTADO 2 — TENDENCIA A LA BAJA ↓: techos cada vez más bajos y pisos cada vez más bajos (escalera descendente). Precio debajo de EMA 20, EMA 50 y VWAP.\n" +
                "• ESTADO 3 — MERCADO LLANO / LATERAL ↔: el precio rebota horizontalmente entre un techo y un piso como ping-pong. Las EMAs se aplanan y se enredan; el ADX baja de 20.\n" +
                "• ESTADO 4 — ALTA VOLATILIDAD / EXPLOSIÓN ⚡: velas muy grandes con mechas largas tras una noticia o apertura de sesión; Bandas de Bollinger y ATR se expanden bruscamente.",
            formulasAndRules = listOf(
                "En ALZA ↑ aplica: EMA 9 × EMA 20 (cruces ✕), EMA 50 debajo, VWAP como soporte dinámico, Pivotes PP->R1 (INT-09), ADX ≥ 25 y Escalera % Apertura (#17).",
                "En BAJA ↓ aplica: EMA 9 debajo de EMA 20 y EMA 50, rechazos debajo del VWAP, Pivotes PP->S1 (INT-09) y MACD histograma rojo negativo.",
                "En MERCADO LLANO ↔ aplica: Estrategia #5 (Zigzag en caja techo/piso), Pivotes S1/R1 y Bandas de Bollinger en extremos. EVITA cruces de EMAs en lateral.",
                "En VOLATILIDAD ⚡ aplica: Compresión/Explosión de Bollinger (INT-03), ATR 14 para ampliar el Stop Loss y filtro anti-mecha (#10)."
            ),
            practicalChecklist = listOf(
                "Paso 1: Mira primero la inclinación de EMA 50 (fucsia) y el número ADX en la barra superior de la gráfica.",
                "Paso 2: Si ADX ≥ 25, busca continuidad con EMA 9/20, VWAP o Pivotes a favor de la corriente.",
                "Paso 3: Si ADX < 20, NO persigas rupturas; espera rebotes limpios en los extremos de la caja o espera la compresión de Bollinger."
            ),
            realWorldExample = "Si ves EUR/USD con ADX = 31, EMA 20 arriba de EMA 50 y un cruce ✕ verde sobre el Pivote PP, estás en Estado 1 (ALZA ↑): aplican indicadores de tendencia, nunca intentes adivinar un techo para vender en contra.",
            keyTakeaway = "Primero diagnostica el estado de la curva (Alza, Baja, Llano o Volatilidad) y solo después elige los indicadores diseñados para ese estado."
        ),
        MasterclassLesson(
            id = "clase_03_matematica_estadistica",
            numberLabel = "CLASE 3",
            perspectiveTag = "Matemático y Estadístico",
            title = "Estadística y Formulación Matemática del Scalping Rentable",
            subtitle = "Por qué el trading serio es una ciencia de probabilidades y no un juego de adivinanzas",
            diagramType = FormationDiagramType.REGRESSION_R2,
            coreExplanation = "Un trader profesional no necesita acertar el 100% de las veces (eso es matemáticamente imposible). Lo único que importa a largo plazo es operar con Expectativa Matemática Positiva y evidencia estadística repetible.\n\n" +
                "Cada indicador en esta app es una ecuación matemática real aplicada sobre las velas cerradas: las medias exponenciales (EMA) son filtros recursivos ponderados; las Bandas de Bollinger miden desviaciones estándar (campana de Gauss); la Regresión Lineal calcula la recta de mínimos cuadrados y su coeficiente R² mide qué porcentaje del movimiento es señal ordenada frente a ruido.",
            formulasAndRules = listOf(
                "1. Expectativa Matemática: E = (p × G) − ((1 − p) × P). Donde p = tasa de acierto, G = ganancia promedio, P = pérdida promedio. Si E > 0, la estrategia gana dinero al repetirse.",
                "2. Ratio Riesgo / Beneficio: R:R = |Take Profit − Entrada| / |Entrada − Stop Loss|. Con R:R = 2.0 solo necesitas acertar > 34% de las veces para ser rentable.",
                "3. Media Móvil Exponencial: EMA(t) = α·Precio(t) + (1 − α)·EMA(t−1), donde α = 2 / (N + 1). Por eso EMA 9 reacciona más rápido que EMA 50.",
                "4. Bandas de Bollinger (Campana de Gauss): Banda Superior = Media(20) + 2σ, Banda Inferior = Media(20) − 2σ. Estadísticamente, ~95% de los precios normales caben dentro de ±2 desviaciones estándar (σ).",
                "5. Puntos Pivote Estándar (INT-09): PP = (Máx + Mín + Cierre) / 3 · R1 = 2·PP − Mín · S1 = 2·PP − Máx.",
                "6. Coeficiente de Determinación R² ∈ [0, 1]: Si R² = 0.85, el 85% de la variación del precio sigue una tendencia lineal limpia y solo 15% es ruido.",
                "7. Probabilidad Condicional (Teorema de Bayes): P(Éxito | Tendencia ∩ Volumen ∩ Pivote) >> P(Éxito | 1 solo indicador). Por eso exigimos Confluencia ≥ 80%."
            ),
            practicalChecklist = listOf(
                "Nunca evalúes una estrategia por 1 sola operación; la Ley de Grandes Números exige medir bloques de 20 a 50 señales (mira nuestro Verificador de Efectividad).",
                "Verifica siempre que R:R sea ≥ 1.5 antes de entrar; arriesgar $3 para ganar $1 destruye la expectativa matemática.",
                "Usa R² y ADX para descartar gráficas donde la varianza aleatoria supera la señal direccional."
            ),
            realWorldExample = "Supón una estrategia con tasa de acierto p = 55% (0.55), ganancia media G = $2.00 y pérdida controlada P = $1.00. Su expectativa es: E = (0.55 × 2.00) − (0.45 × 1.00) = 1.10 − 0.45 = +$0.65 por operación. En 40 operaciones disciplinadas, la esperanza estadística es +$26.00 USD.",
            keyTakeaway = "Ganar en trading no consiste en predecir el futuro con certeza, sino en ejecutar repetidamente configuraciones con Expectativa Matemática E > 0 y riesgo acotado."
        ),
        MasterclassLesson(
            id = "clase_04_fisica_cuantica_mercado",
            numberLabel = "CLASE 4",
            perspectiveTag = "Físico y Cuántico de Mercados",
            title = "Física de la Curva y Visión Cuántica Probabilística del Precio",
            subtitle = "Inercia, energía comprimida, efecto resorte y nubes de probabilidad aplicados al gráfico",
            diagramType = FormationDiagramType.BOLLINGER_SQUEEZE,
            coreExplanation = "Los mercados financieros se comportan como sistemas físicos complejos fuera de equilibrio. Entender estas 5 leyes físicas te permite 'ver' lo que ocurre detrás de las velas:\n\n" +
                "1. Inercia y Momento Lineal (p = m · v): en física, un objeto pesado en movimiento cuesta frenarlo. En trading, la 'masa' (m) es el Volumen y la 'velocidad' (v) es la pendiente del precio. Una ruptura con mucho volumen tiene alta inercia y tiende a continuar.\n" +
                "2. Conservación de Energía (Compresión -> Explosión): cuando las Bandas de Bollinger se aprietan durante horas, el mercado está acumulando energía potencial (como un resorte comprimido). Cuando se rompe el equilibrio, esa energía se libera de golpe como energía cinética (impulso explosivo).\n" +
                "3. Ley del Resorte / Reversión a la Media (F = −k·x): cuando el precio se estira demasiado lejos del VWAP o de EMA 20 (distancia x muy grande), aumenta la fuerza elástica que lo jala de vuelta hacia el equilibrio.\n" +
                "4. Ruido Browniano vs Señal Coherente: en escalas de segundos (M1 sin volumen), el precio vibra al azar como partículas de polen en agua (movimiento browniano). Por eso nuestro radar exige cierres M5 y filtros ADX/R² para separar señal real de ruido térmico.\n" +
                "5. Pensamiento Cuántico (Función de Onda de Probabilidades): antes de que cierre la vela, el precio futuro no es un único punto fijo, sino una distribución de probabilidades (ej. 68% prob. de tocar R1 antes que Quiebra, 32% de invalidarse). Solo cuando una vela cierra ('colapso de la medición') confirmamos el estado real.",
            formulasAndRules = listOf(
                "Momento de Mercado: Impulso = Velocidad de cambio (ΔPrecio/Δt) × Volumen relativo. Sin volumen, el movimiento carece de masa y se frena fácil.",
                "Distancia de Estiramiento (Z-Score): Z = (Precio − Media) / σ. Si |Z| > 2.5, el elástico está muy tenso: no compres en la cima, espera el retorno hacia EMA 20 / VWAP.",
                "Regla de Medición Cuántica: Una vela abierta está en 'superposición' (puede terminar verde o roja). Jamás operes una vela sin cerrar; opera solo el estado medido al cierre."
            ),
            practicalChecklist = listOf(
                "Busca 'resortes comprimidos' (Bollinger estrecho + velas pequeñas) antes de aperturas de Londres o Nueva York.",
                "Confirma la 'masa' del movimiento mirando que las barras de volumen crezcan en la vela de ruptura.",
                "Acepta la incertidumbre probabilística: pon siempre tu Quiebra (Stop Loss) antes de entrar por si ocurre el escenario de menor probabilidad."
            ),
            realWorldExample = "Durante 45 minutos, GBP/JPY queda quieto con Bandas de Bollinger muy estrechas (energía potencial alta). A las 8:30 AM COT entra volumen 2.1x y cierra una vela M5 verde rompiendo la banda superior: la energía comprimida se convierte en desplazamiento direccional limpio AL ALZA ↑.",
            keyTakeaway = "Piensa en el precio como un sistema físico probabilístico: mide su masa (volumen), su energía comprimida (Bollinger/ATR), su equilibrio (VWAP/EMA) y opera solo estados ya medidos (velas cerradas)."
        ),
        MasterclassLesson(
            id = "clase_05_manual_broker_scalping",
            numberLabel = "CLASE 5",
            perspectiveTag = "Bróker y Gestor de Riesgo",
            title = "Manual Práctico de Scalping con Capital Controlado ($5–$50 USD)",
            subtitle = "Cómo proteger tu cuenta, controlar el apalancamiento y ejecutar con disciplina en XTB",
            diagramType = FormationDiagramType.ATR_VOLATILITY,
            coreExplanation = "La mayoría de personas que pierden en scalping no fallan por los indicadores, sino por arriesgar demasiado en una sola operación o por operar en horarios muertos donde el spread se come la ganancia.\n\n" +
                "Como bróker y gestor de riesgo, la regla fundamental es sobrevivir primero y multiplicar después: si pierdes 50% de tu cuenta, necesitas ganar +100% solo para volver al punto de partida. Si limitas cada pérdida a un porcentaje pequeño y fijo, ninguna racha normal puede sacarte del juego.",
            formulasAndRules = listOf(
                "Asimetría de Recuperación: Pérdida −10% requiere +11.1% para recuperar · Pérdida −25% requiere +33.3% · Pérdida −50% requiere +100%.",
                "Regla de Oro del Stop Loss (Quiebra): Defínelo ANTES de dar clic en comprar/vender, usando estructura (debajo del último piso/pivote) y margen ATR (1.2×–1.5× ATR).",
                "Regla de Costo vs Objetivo: El objetivo de Recoger (Take Profit) debe ser al menos 4 a 6 veces mayor que el spread actual del instrumento en XTB.",
                "Regla de Horarios Oro (Hora Colombia): Londres (2:00–5:00 AM COT), Solapamiento Londres+NY (8:00–11:30 AM COT — mejor liquidez del día), Tokio (7:00–10:00 PM COT para JPY/AUD/Cripto)."
            ),
            practicalChecklist = listOf(
                "1. Verifica que el aviso tenga dirección inequívoca (ENTRADA AL ALZA ↑ o A LA BAJA ↓) y confluencia ≥ 80%.",
                "2. Abre la gráfica y comprueba que NO estás comprando pegado contra un techo R1 ni vendiendo pegado a un piso S1.",
                "3. Confirma en la Tarjeta de Confirmación Técnica que los criterios y cruces ✕ coinciden.",
                "4. Registra cada operación (real o simulación) en 'Control Financiero' para medir tu propia expectativa matemática."
            ),
            realWorldExample = "Con presupuesto de $20 USD, ves aviso VERDE DEFINITIVO 86% en EUR/USD AL ALZA ↑ con Quiebra definida y R:R = 1.9. En vez de entrar con volumen desmedido, respetas la Quiebra exacta: si falla pierdes controlado; si acierta sumas casi el doble.",
            keyTakeaway = "Un buen trader no busca 'hacerse rico hoy', sino ejecutar un proceso repetible donde las pérdidas son siempre pequeñas y las ganancias cubren con holgura los fallos."
        ),
        MasterclassLesson(
            id = "clase_06_anatomia_instrumentos_xtb",
            numberLabel = "CLASE 6",
            perspectiveTag = "Especialista en Activos y Scalping CFD",
            title = "Personalidad de cada Instrumento: Divisas, Criptos, Acciones CFD y Colombia",
            subtitle = "Cada activo se mueve diferente: aprende a respetar el carácter de cada canasta",
            diagramType = FormationDiagramType.PIVOT_BOUNCE_EMA,
            coreExplanation = "No es lo mismo hacer scalping en EUR/USD que en NVIDIA o Bitcoin. Cada familia tiene su propio horario, velocidad y nivel de ruido:\n\n" +
                "• Divisas Mayores (EUR/USD, GBP/USD, USD/JPY): spreads muy bajos, respetan de maravilla Pivotes (INT-09), EMA 20/50 y sesiones Londres/NY.\n" +
                "• Oro (XAU/USD): muy rentable pero con mechas rápidas; requiere cuerpo limpio (#10) y respeto estricto al ATR.\n" +
                "• Criptomonedas (BTC, ETH, SOL, BNB): abiertas 24/7, alta volatilidad y excelentes para divergencias en grupo (Motor #6) y VWAP.\n" +
                "• Acciones CFD XTB (NVDA, TSLA, AAPL, MSFT, META, AMZN, AMD, NFLX, GOOGL, JPM): su mejor momento son los primeros 90 minutos tras la apertura de Wall Street (8:30–10:00 AM COT), donde la Escalera % Apertura (#17) y el VWAP brillan.\n" +
                "• Latam y Colombia (USD/COP, USD/BRL, USD/MXN): ideales para seguimiento intradía y swing leyendo petróleo + dólar global (DXY).",
            formulasAndRules = listOf(
                "Divisas FX: Prioriza 8:00 AM – 11:30 AM COT (solapamiento) y 7:00 PM COT (Tokio para pares con JPY/AUD).",
                "Acciones CFD EE. UU.: Horario real 8:30 AM – 3:00 PM COT (lunes a viernes). Evita entradas nuevas en los últimos 15 min de cierre.",
                "Criptos: Mayor volumen cuando coincide con horario de Nueva York y aperturas asiáticas."
            ),
            practicalChecklist = listOf(
                "Elige 2 o 3 activos favoritos para estudiar a fondo su ritmo antes de saltar entre 30 gráficos.",
                "Compara siempre activos hermanos (ej. BTC vs ETH, o NVDA vs AMD) en el Comparador para detectar líderes y rezagados.",
                "Consulta en 'Volatilidad' cuáles son los activos que hoy sí tienen movimiento real."
            ),
            realWorldExample = "A las 8:45 AM COT, NVIDIA (NVDA) muestra +1.1% sobre apertura con volumen fuerte y EMA 9 > EMA 20 > EMA 50, mientras EUR/GBP está dormido con ADX = 12. Elegir el instrumento con energía real marca toda la diferencia.",
            keyTakeaway = "Opera el instrumento correcto en su horario correcto: la liquidez y el carácter propio de cada activo son la mitad del éxito en scalping."
        ),
        MasterclassLesson(
            id = "clase_07_horarios_bolsas_cot_volatilidad",
            numberLabel = "CLASE 7",
            perspectiveTag = "Guía Maestra de Horarios (Hora Colombia COT)",
            title = "Horarios de Bolsas, Aperturas, Cierres y Picos de Volatilidad (COT)",
            subtitle = "Por qué la misma estrategia gana a las 8:30 AM y se queda quieta a las 4:30 PM",
            diagramType = FormationDiagramType.OPENING_LADDER,
            coreExplanation = "El mercado mundial funciona como una carrera de relevos de 24 horas entre cuatro grandes centros financieros. Saber exactamente a qué hora (en hora Colombia COT) abre y cierra cada bolsa te permite operar justo cuando entra el volumen real y evitar horas muertas:\n\n" +
                "• SESIÓN SÍDNEY / ASIA (4:00 PM – 1:00 AM COT): volumen moderado al iniciar; mueve pares con AUD y NZD.\n" +
                "• APERTURA BOLSA DE TOKIO (6:00 PM – 3:00 AM COT): fuerte liquidez en Yen Japonés (USD/JPY, EUR/JPY, GBP/JPY), Oro y Criptomonedas.\n" +
                "• APERTURA BOLSA DE LONDRES (2:00 AM – 11:00 AM COT): el mayor centro de divisas del mundo. Aquí nacen los primeros rompimientos fuertes del día en EUR/USD y GBP/USD.\n" +
                "• TRASLAPE LONDRES + NUEVA YORK (7:00 AM – 11:00 AM COT — PICO MÁXIMO DEL DÍA): Europa y EE. UU. operan al mismo tiempo. Spreads más bajos, tendencias más limpias y mayor volatilidad aprovechable.\n" +
                "• APERTURA WALL STREET / ACCIONES EE. UU. (8:30 AM – 3:00 PM COT en verano / 9:30 AM – 4:00 PM en invierno): explosión de volumen en NVDA, TSLA, AAPL, MSFT, AMD, META y en el índice NASDAQ/S&P 500.\n" +
                "• CIERRE EUROPEO (11:00 AM COT) Y CIERRE WALL STREET (3:00 PM COT): frecuentes tomas de ganancia y giros rápidos.\n" +
                "• CORTE DIARIO FOREX / ROLLOVER (4:00 PM – 5:00 PM COT): los bancos liquidan el día, se cobra o paga el swap nocturno y el spread se ensancha temporalmente. Evita abrir scalping rápido en ese corte.\n" +
                "• CIERRE DE VIERNES Y CRIPTO 24/7: Divisas y Acciones cierran viernes en la tarde y reabren domingo 4:00–5:00 PM COT (riesgo de gap). Bitcoin y Cripto nunca cierran.",
            formulasAndRules = listOf(
                "Regla de los Primeros 90 Minutos: Los movimientos más direccionales en Acciones y Divisas ocurren en los primeros 60–90 min tras la apertura de Londres (2:00 AM COT) y Nueva York (8:30 AM COT).",
                "Picos de Noticias EE. UU.: Casi todos los datos críticos (IPC, NFP, PIB) salen a las 7:30 AM COT (8:30 AM EST); decisiones de tasas de la FED salen a la 1:00 PM COT (2:00 PM EST).",
                "Horas a Evitar para Scalping Rápido: 4:00 PM – 5:30 PM COT (corte bancario con spreads anchos) y tardes de viernes después de las 2:00 PM COT."
            ),
            practicalChecklist = listOf(
                "Revisa el reloj COT arriba en la app antes de operar: ¿estás en apertura, traslape o cierre?",
                "Activa alertas 🚨 de apertura y cierre de sesión para prepararte justo antes del pico de volatilidad.",
                "Si operas viernes en la tarde, evalúa cerrar posiciones cortas antes del fin de semana para evitar huecos (gaps) el domingo."
            ),
            realWorldExample = "A las 8:30 AM COT abre Wall Street mientras Londres sigue abierto: en solo 20 minutos, EUR/USD y NVDA recorren más pips que en las 6 horas nocturnas previas, dando entradas rápidas limpias con spread mínimo.",
            keyTakeaway = "El horario es un indicador invisible: operar en el traslape Londres–NY y las aperturas reales multiplica la calidad de tus señales."
        ),
        MasterclassLesson(
            id = "clase_08_leer_grafica_desde_cero",
            numberLabel = "CLASE 8",
            perspectiveTag = "Guía Visual para Principiantes 101",
            title = "Cómo Leer una Gráfica Desde Cero (Velas, Soportes, Zona Verde y Zoom)",
            subtitle = "Paso a paso sin tecnicismos: qué significa cada color, línea y caja en la pantalla",
            diagramType = FormationDiagramType.EMA_CROSSOVER,
            coreExplanation = "Si nunca antes leíste una gráfica financiera, piensa en ella como un electrocardiograma del precio a lo largo del tiempo:\n\n" +
                "1. EJE HORIZONTAL (X) = TIEMPO (hora Colombia COT de izquierda a derecha).\n" +
                "2. EJE VERTICAL (Y) = PRECIO del activo (arriba más caro, abajo más barato).\n" +
                "3. VELAS JAPONESAS: cada vela resume una porción de tiempo (ej. 5 minutos en M5). El rectángulo grueso es el CUERPO (donde abrió y cerró). Si es VERDE, el precio subió; si es ROJA, bajó. Las rayitas finas arriba y abajo son MECHAS: muestran hasta dónde intentó llegar el precio antes de devolverse.\n" +
                "4. SOPORTES (PISOS) Y RESISTENCIAS (TECHOS): zonas donde el precio rebota repetidamente como un balón entre el suelo y el techo.\n" +
                "5. MULTI-TEMPORALIDAD (M1, M5, M15, H1, D1): D1 y H1 te dicen hacia dónde va la corriente grande (el río); M5 y M1 te muestran el momento exacto para subirte al bote.\n" +
                "6. CÓMO LEER NUESTRA GRÁFICA DE AVISO: el marcador 'Punto de Aviso' señala la vela exacta de la alerta; la CAJA VERDE semitransparente muestra visualmente el recorrido ganador hasta el objetivo; la línea roja marca tu Quiebra (Stop Loss).",
            formulasAndRules = listOf(
                "Mecha larga arriba = rechazo vendedor (compradores empujaron y los vendedores los devolvieron). Mecha larga abajo = rechazo comprador (martillo / defensa de piso).",
                "Vela con cuerpo grande y poca mecha = convicción fuerte del mercado (vela de impulso).",
                "Usa el zoom en pantalla completa (0.25x hasta 5x): aleja la vista (0.25x) para ver el contexto completo de horas anteriores, y acércala (2x–5x) para inspeccionar el punto exacto de entrada."
            ),
            practicalChecklist = listOf(
                "Mira siempre primero de lejos (zoom alejado o H1): ¿la escalera sube, baja o está plana?",
                "Identifica el piso más cercano (soporte) y el techo más cercano (resistencia).",
                "Comprueba el Punto de Aviso y la distancia a tu Quiebra (Stop Loss) antes de decidir."
            ),
            realWorldExample = "Abres la gráfica de SOL/USD en pantalla completa, alejas el zoom a 0.5x y ves 3 pisos crecientes claros; al acercar a 1.5x ves una vela verde cerrando sobre EMA 20 justo en el Punto de Aviso, con la caja verde de objetivo despejada sin techos encima.",
            keyTakeaway = "Leer una gráfica es leer la psicología de compradores y vendedores: mira primero la tendencia grande, luego los pisos/techos y finalmente la vela cerrada."
        ),
        MasterclassLesson(
            id = "clase_09_noticias_tasas_macroeconomia",
            numberLabel = "CLASE 9",
            perspectiveTag = "Economista Macro y Analista de Noticias",
            title = "Noticias, Tasas de Interés, FED/BanRep e Inflación: Cómo Mueven el Mercado",
            subtitle = "Entiende por qué una sola rueda de prensa mueve Dólar, Oro, Acciones y Cripto en segundos",
            diagramType = FormationDiagramType.REGRESSION_R2,
            coreExplanation = "Las noticias macroeconómicas son el motor fundamental que despierta la volatilidad real. Cuando ves una alerta 🚨 de noticia o un pico repentino en Volatilidad, casi siempre responde a uno de estos 5 eventos:\n\n" +
                "1. TASAS DE INTERÉS (FED en EE. UU., BCE en Europa, BanRep en Colombia): es el 'precio del dinero'. Si la FED SUBE tasas (o dice que las mantendrá altas), el Dólar (USD) suele fortalecerse y las Acciones tech/Cripto/Oro suelen sentir presión bajista. Si BAJA tasas, entra dinero barato y suelen subir Acciones, Oro y Bitcoin.\n" +
                "2. INFLACIÓN (IPC / CPI / PCE): si sale MÁS ALTA de lo esperado, el mercado teme tasas altas por más tiempo (sube el Dólar, caen Acciones/Cripto). Si sale MÁS BAJA, el mercado celebra.\n" +
                "3. EMPLEO EE. UU. (Nóminas No Agrícolas — NFP, primer viernes de cada mes a las 7:30 AM COT): genera picos violentos de volatilidad en EUR/USD, Oro y Wall Street.\n" +
                "4. PIB Y REPORTES DE EMPRESAS (Earnings): cuando NVIDIA, Apple o Tesla reportan ganancias trimestrales superiores a lo esperado, pueden abrir con saltos de +5% a +12%.\n" +
                "5. GEOPOLÍTICA, ARANCELES Y PETRÓLEO: aumentan el apetito por refugio (sube el Oro y el Dólar) y afectan directamente al Peso Colombiano (USD/COP) por su vínculo con el petróleo Brent.",
            formulasAndRules = listOf(
                "Regla de la Sorpresa: Al mercado NO le importa solo si el dato es bueno o malo, sino si fue MEJOR o PEOR que lo que ya esperaba el consenso.",
                "Regla de los 15 Minutos: Durante el minuto exacto de una decisión de tasas o NFP, los spreads saltan y hay mechas en ambos sentidos. Espera 10–15 min a que cierre la vela y se defina la dirección verdadera.",
                "Usa la pestaña 'Noticias' y el banner de Volatilidad para ver qué noticia de HOY o MAÑANA está afectando exactamente a cada activo."
            ),
            practicalChecklist = listOf(
                "Al iniciar tu jornada, abre 'Noticias' y revisa si hoy hay decisión de tasas, IPC o discurso de la FED/BanRep.",
                "Si ves alerta 🚨 PÁNICO o NOTICIA ALTO IMPACTO, reduce tamaño de lote y exige confirmación de vela cerrada.",
                "Relaciona siempre la noticia con su activo hermano (ej. Dólar fuerte -> presión bajista en EUR/USD y Oro)."
            ),
            realWorldExample = "Hoy la Reserva Federal mantiene tasas altas con discurso restrictivo: en minutos, el índice del Dólar sube, EUR/USD cae, Oro retrocede y las acciones tecnológicas aumentan su volatilidad. Nuestra app conecta esa noticia directamente en la tarjeta de Volatilidad.",
            keyTakeaway = "Las gráficas muestran el 'cuándo' y el 'dónde'; las noticias y tasas de interés explican el 'por qué' de cada gran movimiento."
        ),
        MasterclassLesson(
            id = "clase_10_psicologia_riesgo_30m_16h",
            numberLabel = "CLASE 10",
            perspectiveTag = "Psicología del Trading y Gestión de Cuenta",
            title = "Psicología del Trader, Control del FOMO, Swap Nocturno y Regla 30m vs 16h",
            subtitle = "Domina tu mente y tu riesgo: por qué la paciencia vence a la impulsividad",
            diagramType = FormationDiagramType.ATR_VOLATILITY,
            coreExplanation = "Incluso con la mejor estrategia matemática del mundo, las emociones humanas sabotean al trader que no tiene reglas escritas:\n\n" +
                "• FOMO (Miedo a Quedarse Fuera): entrar tarde cuando la vela ya subió demasiado solo por ansiedad. Casi siempre terminas comprando el techo exacto.\n" +
                "• TRADING DE REVANCHA: duplicar el tamaño de lote tras una pérdida para 'recuperar rápido'. Es la causa #1 de quemar cuentas.\n" +
                "• SOBREOPERAR (Overtrading): abrir 15 operaciones en mercado plano por aburrimiento.\n" +
                "• REGLA CLAVE DE ESTA APP (30 MIN VS 16 HORAS): cuando una señal rápida no alcanza su meta en los primeros 30 minutos, se marca 'Perdida Rápida' SOLO para medir velocidad, pero NO se cuenta como pérdida definitiva ni doble; pasa a seguimiento de 16 horas porque muchas operaciones simplemente necesitan respirar más tiempo antes de dar el objetivo.\n" +
                "• COSTO DE SWAP NOCTURNO: si mantienes un CFD abierto pasando la medianoche/corte diario, el bróker aplica un interés nocturno (swap). Nuestro verificador ya descuenta ese costo estimado para darte resultados netos honestos.",
            formulasAndRules = listOf(
                "Regla del 1%–2% de Riesgo Máximo: Nunca arriesgues más del 2% de tu capital total en una sola operación.",
                "Regla de Pausa Obligatoria: Si sumas 2 o 3 pérdidas seguidas en el mismo día, cierra el bróker por hoy y revisa tu bitácora con calma mañana.",
                "Regla de Cero Doble Conteo: Un mismo aviso solo tiene UN veredicto final definitivo (al ganar o al expirar el seguimiento de 16h)."
            ),
            practicalChecklist = listOf(
                "Define tu pérdida máxima diaria en dólares antes de empezar la sesión.",
                "No muevas tu Stop Loss más lejos para 'rezar' que el precio se devuelva.",
                "Registra cada operación en Control Financiero y celebra seguir tu plan, no solo el resultado de una vela aislada."
            ),
            realWorldExample = "Una señal rápida en GBP/USD retrocede brevemente durante los primeros 30 min (Perdida Rápida), pero mantiene su estructura intacta y 3 horas después alcanza su objetivo en el seguimiento de 16h: gracias a respetar el plan y no entrar en pánico, termina como operación ganadora sin sobreoperar.",
            keyTakeaway = "El trading rentable es 20% técnica, 30% gestión de riesgo y 50% disciplina emocional constante."
        )
    )
}

