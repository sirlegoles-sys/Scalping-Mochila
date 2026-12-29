package com.example.domain

import com.example.data.network.InvestmentPackageModel

data class CountrySectorPillar(
    val title: String,
    val detail: String
)

data class CountryProjectProfile(
    val countryCode: String,
    val countryName: String,
    val flag: String,
    val currencyCode: String,
    val fxPairSymbol: String,
    val yahooFxTicker: String,
    val etfTicker: String,
    val etfName: String,
    val approxUsdToLocalRate: Double,
    val localCurrencyLabel: String,
    val trackedTickers: List<String>,
    val sectorsSummary: String,
    val newsKeywords: List<String>,
    val pillars: List<CountrySectorPillar>,
    val modelPackages: List<InvestmentPackageModel>
) {
    val code: String get() = countryCode
    val nameEs: String get() = countryName
    val fxPair: String get() = fxPairSymbol
    val primaryEtf: String get() = etfTicker
    val trackedSymbols: List<String> get() = trackedTickers
    val macroPillars: List<CountrySectorPillar> get() = pillars
}

/**
 * Dynamic "Proyecto País / Estrategia País" Engine:
 * Adapts FX currency pair, local stock/ETF basket, macro sectors, news prioritization,
 * and investment plans to whatever country the user chooses (Colombia, México, Chile,
 * Argentina, Brasil, Perú, EE.UU., España, Ecuador, Panamá).
 */
object CountryProjectEngine {

    private val profiles: Map<String, CountryProjectProfile> = listOf(
        CountryProjectProfile(
            countryCode = "CO",
            countryName = "Colombia",
            flag = "🇨🇴",
            currencyCode = "COP",
            fxPairSymbol = "USD/COP",
            yahooFxTicker = "USDCOP=X",
            etfTicker = "GXG",
            etfName = "Global X MSCI Colombia ETF",
            approxUsdToLocalRate = 4150.0,
            localCurrencyLabel = "Pesos (COP)",
            trackedTickers = listOf("USD/COP", "GXG", "CIB", "EC", "AVAL", "NU"),
            sectorsSummary = "Banca (Bancolombia, Aval, Nu), Petróleo (Ecopetrol), Café/Agricultura, Turismo y TRM.",
            newsKeywords = listOf("COLOMBIA", "TRM", "BANREP", "PESO COLOMBIANO", "ECOPETROL", "BANCOLOMBIA", "BOGOTÁ"),
            pillars = listOf(
                CountrySectorPillar("1. Banca, Reservas y BanRep", "Seguimiento a USD/COP en vivo, decisiones de tasas del Banco de la República y banca listada (CIB, AVAL, NU)."),
                CountrySectorPillar("2. Petróleo, Energía y Minería", "Monitoreo de Ecopetrol (EC), crudo Brent y exportaciones energéticas que sostienen la balanza cambiaria."),
                CountrySectorPillar("3. Consumo, Turismo y Agro", "Pulso del ETF país (GXG), consumo digital (NU/MELI), café y divisas por turismo e inversión extranjera."),
                CountrySectorPillar("4. Riesgo Macro, Clima y Regulación", "Vigila inflación, reformas fiscales, fenómenos climáticos y seguridad antes de incrementar exposición.")
            ),
            modelPackages = listOf(
                InvestmentPackageModel("pkg_co_cons", "Plan Colombia · Divisa + Banca", "Moderado-Bajo", "2 a 5+ años", "Cobertura cambiaria USD/COP (40%) combinada con índice país GXG y banca líder (CIB, AVAL).", listOf("USD/COP" to 40, "GXG" to 25, "CIB" to 20, "AVAL" to 15)),
                InvestmentPackageModel("pkg_co_bal", "Plan Colombia · Balanceado ETF + Energía", "Equilibrado", "3 a 7+ años", "Núcleo en MSCI Colombia (GXG), Bancolombia (CIB), energía (Ecopetrol EC) y colchón USD/COP.", listOf("GXG" to 35, "CIB" to 25, "EC" to 20, "USD/COP" to 20)),
                InvestmentPackageModel("pkg_co_grow", "Plan Colombia · Crecimiento Fintech + País", "Alto", "5 a 10+ años", "Expansión bancaria digital (NU, CIB), ETF país (GXG), energía (EC) e infraestructura (AVAL).", listOf("NU" to 30, "GXG" to 25, "CIB" to 20, "EC" to 15, "AVAL" to 10))
            )
        ),
        CountryProjectProfile(
            countryCode = "MX",
            countryName = "México",
            flag = "🇲🇽",
            currencyCode = "MXN",
            fxPairSymbol = "USD/MXN",
            yahooFxTicker = "USDMXN=X",
            etfTicker = "EWW",
            etfName = "iShares MSCI Mexico ETF",
            approxUsdToLocalRate = 20.2,
            localCurrencyLabel = "Pesos (MXN)",
            trackedTickers = listOf("USD/MXN", "EWW", "AMX", "FMX", "CX", "NU"),
            sectorsSummary = "Nearshoring industrial, Cemento/Construcción (CEMEX), Consumo (FEMSA), Telecom (AMX), Banxico y MXN.",
            newsKeywords = listOf("MÉXICO", "MEXICO", "BANXICO", "PESO MEXICANO", "USDMXN", "NEARSHORING", "PEMEX"),
            pillars = listOf(
                CountrySectorPillar("1. Banxico, Remesas y USD/MXN", "El peso mexicano reacciona al diferencial de tasas Banxico–Fed y al flujo récord de remesas."),
                CountrySectorPillar("2. Industria, Construcción y Nearshoring", "Seguimiento a CEMEX (CX), parques industriales y exportaciones manufactureras hacia EE.UU."),
                CountrySectorPillar("3. Consumo, Telecom y Banca Digital", "Liderazgo de FEMSA (FMX), América Móvil (AMX) y crecimiento de Nu México (NU)."),
                CountrySectorPillar("4. Energía y Aranceles Comerciales", "Vigila acuerdos T-MEC, aranceles y producción petrolera antes de abrir posiciones largas.")
            ),
            modelPackages = listOf(
                InvestmentPackageModel("pkg_mx_bal", "Plan México · Nearshoring + ETF EWW", "Equilibrado", "3 a 7+ años", "Índice México (EWW), cobertura USD/MXN, construcción industrial (CX) y consumo líder (FMX).", listOf("EWW" to 35, "USD/MXN" to 25, "CX" to 20, "FMX" to 20)),
                InvestmentPackageModel("pkg_mx_grow", "Plan México · Telecom + Fintech", "Alto", "5+ años", "Combinación de telecomunicaciones (AMX), banca digital (NU) y ETF país (EWW).", listOf("EWW" to 35, "AMX" to 25, "NU" to 25, "USD/MXN" to 15)),
                InvestmentPackageModel("pkg_mx_def", "Plan México · Cobertura Dólar + Consumo", "Moderado-Bajo", "2 a 5 años", "Mitad cobertura cambiaria USD/MXN y mitad consumo defensivo + ETF país.", listOf("USD/MXN" to 50, "FMX" to 25, "EWW" to 25))
            )
        ),
        CountryProjectProfile(
            countryCode = "CL",
            countryName = "Chile",
            flag = "🇨🇱",
            currencyCode = "CLP",
            fxPairSymbol = "USD/CLP",
            yahooFxTicker = "USDCLP=X",
            etfTicker = "ECH",
            etfName = "iShares MSCI Chile ETF",
            approxUsdToLocalRate = 980.0,
            localCurrencyLabel = "Pesos (CLP)",
            trackedTickers = listOf("USD/CLP", "ECH", "SQM", "BSAC", "BCH", "GLD"),
            sectorsSummary = "Minería de Cobre y Litio (SQM), Banca chilena (BCH, BSAC), Energía renovable y USD/CLP.",
            newsKeywords = listOf("CHILE", "PESO CHILENO", "COBRE", "LITIO", "SQM", "BANCO CENTRAL DE CHILE", "SANTIAGO"),
            pillars = listOf(
                CountrySectorPillar("1. Cobre, Litio y Metales", "Chile lidera exportaciones mundiales de cobre y litio (SQM); su ciclo mueve directamente al peso chileno."),
                CountrySectorPillar("2. Banca y Sistema Financiero", "Solidez bancaria con Banco de Chile (BCH) y Banco Santander Chile (BSAC) + ETF ECH."),
                CountrySectorPillar("3. Energía, Construcción y Retail", "Transición a energías limpias e infraestructura minera e inmobiliaria."),
                CountrySectorPillar("4. Divisa USD/CLP y China", "La demanda industrial de China y el dólar global dictan los giros del tipo de cambio chileno.")
            ),
            modelPackages = listOf(
                InvestmentPackageModel("pkg_cl_min", "Plan Chile · Litio, Cobre y ETF ECH", "Alto", "3 a 7+ años", "Exposición directa a litio/minería (SQM), índice MSCI Chile (ECH), banca (BCH) y cobertura USD/CLP.", listOf("ECH" to 35, "SQM" to 30, "BCH" to 20, "USD/CLP" to 15)),
                InvestmentPackageModel("pkg_cl_def", "Plan Chile · Banca + Divisa CLP", "Moderado", "2 a 5 años", "Balance defensivo entre cobertura cambiaria USD/CLP, banca chilena y oro.", listOf("USD/CLP" to 40, "BSAC" to 25, "ECH" to 20, "GLD" to 15)),
                InvestmentPackageModel("pkg_cl_bal", "Plan Chile · Mix País 50/50", "Equilibrado", "3 a 5 años", "50% índice país Chile (ECH) y 50% cobertura cambiaria + minería.", listOf("ECH" to 50, "USD/CLP" to 30, "SQM" to 20))
            )
        ),
        CountryProjectProfile(
            countryCode = "AR",
            countryName = "Argentina",
            flag = "🇦🇷",
            currencyCode = "ARS",
            fxPairSymbol = "USD/ARS",
            yahooFxTicker = "USDARS=X",
            etfTicker = "ARGT",
            etfName = "Global X MSCI Argentina ETF",
            approxUsdToLocalRate = 1050.0,
            localCurrencyLabel = "Pesos (ARS)",
            trackedTickers = listOf("USD/ARS", "ARGT", "YPF", "GGAL", "MELI", "PAM"),
            sectorsSummary = "Petróleo/Gas Vaca Muerta (YPF, PAM), Agroexportación, Banca (GGAL), Tech/E-commerce (MELI) y ARS.",
            newsKeywords = listOf("ARGENTINA", "BCRA", "VACA MUERTA", "YPF", "PESO ARGENTINO", "BUENOS AIRES", "MERCADOLIBRE"),
            pillars = listOf(
                CountrySectorPillar("1. Energía y Petróleo (Vaca Muerta)", "YPF y Pampa Energía (PAM) impulsan exportaciones energéticas y crecimiento estructural."),
                CountrySectorPillar("2. Agricultura, Campo y Divisas", "Las cosechas de soja, maíz y trigo definen el ingreso de dólares al BCRA."),
                CountrySectorPillar("3. Banca y Mercado de Capitales", "Grupo Financiero Galicia (GGAL) y ETF ARGT capturan la normalización financiera y crediticia."),
                CountrySectorPillar("4. Tecnología Regional y Cobertura USD", "MercadoLibre (MELI) + cobertura dura en USD/oro protegen frente a volatilidad cambiaria.")
            ),
            modelPackages = listOf(
                InvestmentPackageModel("pkg_ar_ener", "Plan Argentina · Vaca Muerta + ETF ARGT", "Alto", "3 a 7+ años", "Núcleo en MSCI Argentina (ARGT), petróleo/gas (YPF, PAM) y gigante tecnológico (MELI).", listOf("ARGT" to 35, "YPF" to 25, "MELI" to 25, "PAM" to 15)),
                InvestmentPackageModel("pkg_ar_fin", "Plan Argentina · Banca + Energía + Tech", "Muy Alto", "5+ años", "Diversificación entre banca argentina (GGAL), energía (YPF) y tecnología exportadora (MELI).", listOf("MELI" to 35, "GGAL" to 25, "YPF" to 25, "ARGT" to 15)),
                InvestmentPackageModel("pkg_ar_def", "Plan Argentina · Cobertura USD + ARGT", "Moderado", "2 a 5 años", "Combina protección cambiaria en dólar/oro con exposición controlada a acciones argentinas.", listOf("VOO" to 40, "ARGT" to 30, "MELI" to 20, "GLD" to 10))
            )
        ),
        CountryProjectProfile(
            countryCode = "BR",
            countryName = "Brasil",
            flag = "🇧🇷",
            currencyCode = "BRL",
            fxPairSymbol = "USD/BRL",
            yahooFxTicker = "USDBRL=X",
            etfTicker = "EWZ",
            etfName = "iShares MSCI Brazil ETF",
            approxUsdToLocalRate = 5.95,
            localCurrencyLabel = "Reales (BRL)",
            trackedTickers = listOf("USD/BRL", "EWZ", "PBR", "VALE", "ITUB", "NU"),
            sectorsSummary = "Petróleo (Petrobras PBR), Minería (Vale), Banca (Itaú, Nu), Agricultura y Real Brasileño.",
            newsKeywords = listOf("BRASIL", "BRAZIL", "REAL BRASILEÑO", "PETROBRAS", "VALE", "BANCO CENTRAL DO BRASIL", "BOVESPA"),
            pillars = listOf(
                CountrySectorPillar("1. Petróleo, Minería y Agro", "Petrobras (PBR), Vale (VALE) y agroindustria convierten a Brasil en potencia global de materias primas."),
                CountrySectorPillar("2. Banca Tradicional y Fintech", "Itaú Unibanco (ITUB) y Nu Holdings (NU) dominan el crédito y banca digital latinoamericana."),
                CountrySectorPillar("3. Banco Central y Tasa Selic", "El ciclo de tasa Selic y disciplina fiscal dictan el rumbo del Real (USD/BRL) y del ETF EWZ."),
                CountrySectorPillar("4. Industria y Dividendos", "Empresas brasileñas destacan por altos dividendos con volatilidad cambiaria que exige diversificación.")
            ),
            modelPackages = listOf(
                InvestmentPackageModel("pkg_br_comm", "Plan Brasil · Commodities + Dividendos", "Alto", "3 a 7+ años", "ETF Brasil (EWZ), petróleo (PBR), minería (VALE) y banca sólida (ITUB).", listOf("EWZ" to 30, "PBR" to 25, "VALE" to 25, "ITUB" to 20)),
                InvestmentPackageModel("pkg_br_fin", "Plan Brasil · Fintech NU + Cobertura BRL", "Equilibrado", "3 a 5 años", "Crecimiento digital (NU), ETF país (EWZ) y cobertura cambiaria USD/BRL.", listOf("NU" to 35, "EWZ" to 35, "USD/BRL" to 30))
            )
        ),
        CountryProjectProfile(
            countryCode = "PE",
            countryName = "Perú",
            flag = "🇵🇪",
            currencyCode = "PEN",
            fxPairSymbol = "USD/PEN",
            yahooFxTicker = "USDPEN=X",
            etfTicker = "EPU",
            etfName = "iShares MSCI Peru ETF",
            approxUsdToLocalRate = 3.75,
            localCurrencyLabel = "Soles (PEN)",
            trackedTickers = listOf("USD/PEN", "EPU", "SCCO", "BAP", "BVN", "GLD"),
            sectorsSummary = "Minería Cobre/Oro (Southern Copper, Buenaventura), Banca (Credicorp BAP), Agro y Sol Peruano.",
            newsKeywords = listOf("PERÚ", "PERU", "BCRP", "SOL PERUANO", "COBRE", "ORO", "CREDICORP", "LIMA"),
            pillars = listOf(
                CountrySectorPillar("1. Minería de Cobre, Oro y Plata", "Southern Copper (SCCO) y Buenaventura (BVN) lideran las exportaciones peruanas."),
                CountrySectorPillar("2. Solidez Monetaria BCRP y Banca", "El Sol peruano (USD/PEN) y Credicorp (BAP) destacan por estabilidad regional."),
                CountrySectorPillar("3. Infraestructura y Agroexportación", "Puerto de Chancay y agroindustria impulsan logística y comercio con Asia."),
                CountrySectorPillar("4. ETF País y Refugio Metales", "Combinar EPU con oro físico (GLD) suaviza ciclos políticos locales.")
            ),
            modelPackages = listOf(
                InvestmentPackageModel("pkg_pe_min", "Plan Perú · Minería + Banca", "Equilibrado", "3 a 7+ años", "Índice Perú (EPU), cobre (SCCO), banca Credicorp (BAP) y oro (BVN).", listOf("EPU" to 35, "SCCO" to 25, "BAP" to 25, "BVN" to 15)),
                InvestmentPackageModel("pkg_pe_def", "Plan Perú · Divisa PEN + Oro + ETF", "Moderado", "2 a 5 años", "Estabilidad en Sol peruano, ETF país EPU y cobertura oro.", listOf("EPU" to 40, "USD/PEN" to 30, "GLD" to 30))
            )
        ),
        CountryProjectProfile(
            countryCode = "US",
            countryName = "Estados Unidos",
            flag = "🇺🇸",
            currencyCode = "USD",
            fxPairSymbol = "EUR/USD",
            yahooFxTicker = "EURUSD=X",
            etfTicker = "VOO",
            etfName = "Vanguard S&P 500 ETF",
            approxUsdToLocalRate = 1.0,
            localCurrencyLabel = "Dólares (USD)",
            trackedTickers = listOf("VOO", "QQQ", "NVDA", "MSFT", "JPM", "XOM"),
            sectorsSummary = "Tecnología/IA (NVDA, MSFT, QQQ), S&P 500 (VOO), Banca Wall Street (JPM) y Energía (XOM).",
            newsKeywords = listOf("FED", "RESERVA FEDERAL", "WALL STREET", "NASDAQ", "S&P 500", "EE.UU", "ESTADOS UNIDOS", "NVIDIA"),
            pillars = listOf(
                CountrySectorPillar("1. Tecnología e Inteligencia Artificial", "Liderazgo global en chips, nube y software (NVDA, MSFT, AAPL, QQQ)."),
                CountrySectorPillar("2. Reserva Federal y Bonos del Tesoro", "Tasas de la Fed, inflación IPC y empleo NFP guían la liquidez mundial."),
                CountrySectorPillar("3. Banca y Energía Tradicional", "JPMorgan (JPM) y ExxonMobil (XOM) aportan dividendos y balance cíclico."),
                CountrySectorPillar("4. Índice S&P 500 como Base", "VOO concentra las 500 corporaciones más sólidas en moneda dura USD.")
            ),
            modelPackages = listOf(
                InvestmentPackageModel("pkg_us_core", "Plan EE.UU. · Núcleo S&P 500 + Tech", "Equilibrado", "5 a 10+ años", "Base S&P 500 (VOO), Nasdaq 100 (QQQ), Microsoft y liderazgo en IA (NVDA).", listOf("VOO" to 40, "QQQ" to 25, "MSFT" to 20, "NVDA" to 15)),
                InvestmentPackageModel("pkg_us_div", "Plan EE.UU. · Banca, Energía y Dividendos", "Moderado", "3 a 7+ años", "Dividendos de calidad (SCHD), banca (JPM), energía (XOM) y bonos (TLT).", listOf("SCHD" to 35, "JPM" to 25, "XOM" to 20, "TLT" to 20))
            )
        ),
        CountryProjectProfile(
            countryCode = "ES",
            countryName = "España",
            flag = "🇪🇸",
            currencyCode = "EUR",
            fxPairSymbol = "EUR/USD",
            yahooFxTicker = "EURUSD=X",
            etfTicker = "EWP",
            etfName = "iShares MSCI Spain ETF",
            approxUsdToLocalRate = 0.94,
            localCurrencyLabel = "Euros (EUR)",
            trackedTickers = listOf("EUR/USD", "EWP", "SAN", "BBVA", "TEF", "GLD"),
            sectorsSummary = "Banca IBEX (Santander SAN, BBVA), Telecomunicaciones (TEF), Turismo, Energía y Euro (EUR/USD).",
            newsKeywords = listOf("ESPAÑA", "EUROPA", "BCE", "EURO", "IBEX", "SANTANDER", "BBVA", "MADRID"),
            pillars = listOf(
                CountrySectorPillar("1. Banca Global Ibérica", "Santander (SAN) y BBVA combinan solidez europea con crecimiento latinoamericano."),
                CountrySectorPillar("2. BCE y Tipo de Cambio EUR/USD", "Las tasas del Banco Central Europeo definen crédito, hipotecas y fortaleza del Euro."),
                CountrySectorPillar("3. Energía Limpia, Telecom y Turismo", "Telefónica (TEF) y renovables lideran dividendos dentro del índice EWP."),
                CountrySectorPillar("4. Diversificación Europa + Global", "Combinar EWP con activos USD/Oro protege poder adquisitivo en euros.")
            ),
            modelPackages = listOf(
                InvestmentPackageModel("pkg_es_ibex", "Plan España · Banca + ETF EWP", "Equilibrado", "3 a 7+ años", "Índice España (EWP), Banco Santander (SAN), BBVA y cobertura Euro/Dólar.", listOf("EWP" to 35, "SAN" to 25, "BBVA" to 25, "EUR/USD" to 15)),
                InvestmentPackageModel("pkg_es_def", "Plan España · Dividendos + Refugio", "Moderado", "3 a 5 años", "ETF España (EWP), Telefónica (TEF), oro (GLD) y S&P 500.", listOf("EWP" to 35, "TEF" to 20, "GLD" to 20, "VOO" to 25))
            )
        ),
        CountryProjectProfile(
            countryCode = "EC",
            countryName = "Ecuador",
            flag = "🇪🇨",
            currencyCode = "USD",
            fxPairSymbol = "EUR/USD",
            yahooFxTicker = "EURUSD=X",
            etfTicker = "VOO",
            etfName = "S&P 500 + Cobertura Andina",
            approxUsdToLocalRate = 1.0,
            localCurrencyLabel = "Dólares (USD)",
            trackedTickers = listOf("VOO", "GLD", "XOM", "GXG", "MELI", "TLT"),
            sectorsSummary = "Economía dolarizada, Petróleo/Energía, Agroexportación (banano/camarón/cacao) y activos USD globales.",
            newsKeywords = listOf("ECUADOR", "QUITO", "GUAYAQUIL", "PETRÓLEO", "CACAO", "DOLARIZACIÓN"),
            pillars = listOf(
                CountrySectorPillar("1. Ventaja Dolarizada", "Al operar directamente en USD, puedes construir portafolios globales sin fricción cambiaria local."),
                CountrySectorPillar("2. Petróleo y Materias Primas", "El crudo y el oro (XOM, GLD) reflejan el ciclo exportador ecuatoriano."),
                CountrySectorPillar("3. Crecimiento Regional LatAm", "Exposición a consumo y comercio regional (MELI, GXG) complementa el núcleo EE.UU."),
                CountrySectorPillar("4. Reserva Defensiva en Bonos y Oro", "TLT + GLD brindan amortiguador ante volatilidad internacional.")
            ),
            modelPackages = listOf(
                InvestmentPackageModel("pkg_ec_bal", "Plan Ecuador Dolarizado · Global + Energía", "Equilibrado", "3 a 7+ años", "Base S&P 500 (VOO), energía (XOM), oro (GLD) y crecimiento LatAm (MELI).", listOf("VOO" to 40, "XOM" to 20, "GLD" to 20, "MELI" to 20))
            )
        ),
        CountryProjectProfile(
            countryCode = "PA",
            countryName = "Panamá",
            flag = "🇵🇦",
            currencyCode = "USD",
            fxPairSymbol = "EUR/USD",
            yahooFxTicker = "EURUSD=X",
            etfTicker = "VOO",
            etfName = "Hub Financiero Dolarizado + S&P 500",
            approxUsdToLocalRate = 1.0,
            localCurrencyLabel = "Dólares (USD)",
            trackedTickers = listOf("VOO", "JPM", "CIB", "GLD", "SCHD", "QQQ"),
            sectorsSummary = "Hub Bancario Internacional, Logística/Canal de Panamá, Turismo y portafolios USD.",
            newsKeywords = listOf("PANAMÁ", "PANAMA", "CANAL DE PANAMÁ", "LOGÍSTICA", "BANCA", "COMERCIO MARÍTIMO"),
            pillars = listOf(
                CountrySectorPillar("1. Hub Bancario y Finanzas", "Exposición a banca internacional y regional (JPM, CIB) en economía dolarizada."),
                CountrySectorPillar("2. Comercio Mundial y Logística", "El tránsito del Canal de Panamá se beneficia del crecimiento del comercio global (VOO, QQQ)."),
                CountrySectorPillar("3. Dividendos en USD", "ETFs de dividendos (SCHD) complementan flujos estables en dólares."),
                CountrySectorPillar("4. Refugio en Oro", "GLD protege frente a inflación global y disrupciones logísticas.")
            ),
            modelPackages = listOf(
                InvestmentPackageModel("pkg_pa_hub", "Plan Panamá · Hub Bancario + Global", "Equilibrado", "3 a 7+ años", "Núcleo S&P 500 (VOO), dividendos (SCHD), banca (JPM, CIB) y oro (GLD).", listOf("VOO" to 35, "SCHD" to 25, "JPM" to 20, "CIB" to 10, "GLD" to 10))
            )
        )
    ).associateBy { it.countryCode }

    fun profileFor(countryCode: String?): CountryProjectProfile =
        profiles[countryCode?.uppercase()] ?: profiles.getValue("CO")

    val allCountries: List<CountryProjectProfile>
        get() = allProfiles()

    fun allProfiles(): List<CountryProjectProfile> =
        AppLocalization.countries.map { profileFor(it.code) }

    fun strategyLabelFor(countryCode: String?): String {
        val p = profileFor(countryCode)
        return "Estrategia País (${p.flag} ${p.countryName})"
    }

    fun isSymbolPriorityForCountry(symbol: String, countryCode: String?): Boolean {
        val p = profileFor(countryCode)
        val clean = symbol.uppercase()
        return clean == p.fxPairSymbol.uppercase() || p.trackedTickers.any { it.equals(clean, ignoreCase = true) }
    }
}
