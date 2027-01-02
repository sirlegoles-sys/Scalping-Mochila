package com.example.domain

import com.example.data.BasketBlock
import java.text.Normalizer
import java.util.Locale

enum class GlobalInstrumentClass(val label: String) {
    EQUITY("Acciones"),
    ETF("ETF / Fondos"),
    INDEX("Índices"),
    FOREX("Divisas / FX"),
    CRYPTO("Criptomonedas"),
    COMMODITY("Materias primas"),
    FUTURE("Futuros"),
    FIXED_INCOME("Renta fija")
}

enum class ProductStructure(val label: String) {
    UNDERLYING("Subyacente"),
    SPOT("Spot"),
    CFD("CFD"),
    FUTURE("Futuro"),
    ETF("ETF")
}

enum class InstrumentCoverageTier(val label: String, val isLiveOrDelayed: Boolean) {
    LIVE("En vivo", true),
    DELAYED("Diferido", true),
    HISTORICAL("Histórico", false),
    CATALOG_ONLY("Solo catálogo", false)
}

enum class ListingStatus(val label: String) {
    ACTIVE("Activo"),
    DELISTED("Deslistado"),
    SUSPENDED("Suspendido")
}

/**
 * 11 GICS hierarchical sectors (applied strictly to equities; never to non-equity instruments).
 */
enum class GicsEquitySector(val label: String) {
    ENERGY("Energía"),
    MATERIALS("Materiales"),
    INDUSTRIALS("Industriales"),
    CONSUMER_DISCRETIONARY("Consumo discrecional"),
    CONSUMER_STAPLES("Consumo básico"),
    HEALTH_CARE("Salud"),
    FINANCIALS("Servicios financieros"),
    INFORMATION_TECHNOLOGY("Tecnología de información"),
    COMMUNICATION_SERVICES("Comunicaciones"),
    UTILITIES("Servicios públicos"),
    REAL_ESTATE("Inmobiliario"),
    PENDING_CLASSIFICATION("Pendiente de clasificación")
}

/**
 * Non-equity asset groupings (used when instrumentClass != EQUITY).
 */
enum class NonEquityGroup(val label: String) {
    COMMODITY_ENERGY("Energía (Materias primas)"),
    COMMODITY_METALS("Metales"),
    COMMODITY_AGRICULTURE("Agricultura"),
    FX_MAJORS("Divisas mayores"),
    FX_LATAM("Divisas Latinoamérica"),
    FX_CROSS("Divisas cruzadas"),
    CRYPTO_L1("Cripto Capa 1"),
    CRYPTO_PAYMENTS_DEFI("Cripto Pagos / DeFi"),
    ETF_INDEX("ETF Índices"),
    ETF_SECTOR_REGIONAL("ETF Sectorial / Regional"),
    FIXED_INCOME_SOVEREIGN("Renta fija / Bonos")
}

data class GlobalInstrumentRecord(
    val id: String,
    val symbol: String,
    val exchangeMic: String,
    val provider: String,
    val name: String,
    val country: String,
    val countryCode: String,
    val region: String,
    val currency: String,
    val instrumentClass: GlobalInstrumentClass,
    val productStructure: ProductStructure,
    val gicsSector: GicsEquitySector? = null,
    val nonEquityGroup: NonEquityGroup? = null,
    val industrySubgroup: String = "",
    val isin: String? = null,
    val listingStatus: ListingStatus = ListingStatus.ACTIVE,
    val coverageTier: InstrumentCoverageTier = InstrumentCoverageTier.CATALOG_ONLY,
    val isRadarAuthorized: Boolean = false,
    val aliases: String = ""
) {
    init {
        require(instrumentClass == GlobalInstrumentClass.EQUITY || gicsSector == null) {
            "Los sectores GICS aplican solo a acciones ($id)"
        }
    }

    val sectorDisplay: String
        get() = gicsSector?.label ?: nonEquityGroup?.label ?: instrumentClass.label

    val normalizedBlob: String by lazy {
        normalizeCatalogText(
            "$id $symbol $name $country $countryCode $region $exchangeMic $provider " +
                "${instrumentClass.label} $sectorDisplay $industrySubgroup ${isin.orEmpty()} $aliases"
        )
    }
}

data class GlobalSearchFilter(
    val query: String = "",
    val instrumentClass: GlobalInstrumentClass? = null,
    val region: String? = null,
    val country: String? = null,
    val exchangeMic: String? = null,
    val gicsSector: GicsEquitySector? = null,
    val nonEquityGroup: NonEquityGroup? = null,
    val industrySubgroup: String? = null,
    val coverageTier: InstrumentCoverageTier? = null,
    val favoritesOnly: Boolean = false,
    val favoriteIds: Set<String> = emptySet()
)

data class CoverageAuditRow(
    val groupLabel: String,
    val total: Int,
    val liveCount: Int,
    val delayedCount: Int,
    val historicalCount: Int,
    val catalogOnlyCount: Int
)

private val catalogDiacriticRegex = Regex("\\p{InCombiningDiacriticalMarks}+")

fun normalizeCatalogText(raw: String): String {
    val decomposed = Normalizer.normalize(raw.trim().lowercase(Locale.ROOT), Normalizer.Form.NFD)
    return catalogDiacriticRegex.replace(decomposed, "")
        .replace('-', ' ')
        .replace('_', ' ')
        .replace('/', ' ')
        .replace(Regex("\\s+"), " ")
        .trim()
}

/**
 * Open, multi-region global market catalog for MOCHILA:
 * - Zero artificial cap to the 10+10+10 radar basket.
 * - Distinct ISO 10383 MIC identity per listing (prevents ticker collisions across exchanges).
 * - Strict separation between Consultation catalog and Radar-authorized instruments.
 * - Auditable coverage counts per region/country/class (never claims unverified 100% global quotes).
 */
object GlobalMarketCatalog {

    private fun eq(
        symbol: String,
        mic: String,
        provider: String,
        name: String,
        country: String,
        countryCode: String,
        region: String,
        currency: String,
        sector: GicsEquitySector,
        subgroup: String,
        isin: String? = null,
        structure: ProductStructure = ProductStructure.UNDERLYING,
        coverage: InstrumentCoverageTier = InstrumentCoverageTier.DELAYED,
        radarAuthorized: Boolean = false,
        aliases: String = ""
    ) = GlobalInstrumentRecord(
        id = "$mic:$symbol",
        symbol = symbol,
        exchangeMic = mic,
        provider = provider,
        name = name,
        country = country,
        countryCode = countryCode,
        region = region,
        currency = currency,
        instrumentClass = GlobalInstrumentClass.EQUITY,
        productStructure = structure,
        gicsSector = sector,
        nonEquityGroup = null,
        industrySubgroup = subgroup,
        isin = isin,
        listingStatus = ListingStatus.ACTIVE,
        coverageTier = coverage,
        isRadarAuthorized = radarAuthorized,
        aliases = aliases
    )

    private val curatedGlobalRecords: List<GlobalInstrumentRecord> = listOf(
        // === AMÉRICAS: COLOMBIA (BVC + ADRs NYSE) ===
        eq("ECOPETROL.CL", "XBOG", "BVC / Yahoo", "Ecopetrol S.A. (BVC)", "Colombia", "CO", "América Latina", "COP", GicsEquitySector.ENERGY, "Petróleo y Gas", "COC04PA00016", coverage = InstrumentCoverageTier.DELAYED, aliases = "ecopetrol bvc colombia petroleo"),
        eq("EC", "XNYS", "NYSE / Yahoo", "Ecopetrol S.A. (ADR NYSE)", "Colombia", "CO", "América Latina", "USD", GicsEquitySector.ENERGY, "Petróleo y Gas", "US2791581091", coverage = InstrumentCoverageTier.DELAYED, aliases = "ecopetrol adr colombia"),
        eq("PFBCOLOM.CL", "XBOG", "BVC / Yahoo", "Bancolombia Preferencial (BVC)", "Colombia", "CO", "América Latina", "COP", GicsEquitySector.FINANCIALS, "Bancos", "COB07PA00086", coverage = InstrumentCoverageTier.DELAYED, aliases = "bancolombia bvc banco colombia"),
        eq("CIB", "XNYS", "NYSE / Yahoo", "Bancolombia S.A. (ADR NYSE)", "Colombia", "CO", "América Latina", "USD", GicsEquitySector.FINANCIALS, "Bancos", "US05968L1026", coverage = InstrumentCoverageTier.DELAYED, aliases = "bancolombia adr banco"),
        eq("AVAL", "XNYS", "NYSE / Yahoo", "Grupo Aval Acciones y Valores (ADR)", "Colombia", "CO", "América Latina", "USD", GicsEquitySector.FINANCIALS, "Bancos", "US40053W1018", coverage = InstrumentCoverageTier.DELAYED, aliases = "grupo aval banco colombia"),
        eq("ISA.CL", "XBOG", "BVC / Yahoo", "Interconexión Eléctrica S.A. (ISA)", "Colombia", "CO", "América Latina", "COP", GicsEquitySector.UTILITIES, "Transmisión eléctrica", "COE15PA00026", coverage = InstrumentCoverageTier.CATALOG_ONLY, aliases = "isa energia colombia bvc"),
        eq("GRUPOARGOS.CL", "XBOG", "BVC / Yahoo", "Grupo Argos S.A.", "Colombia", "CO", "América Latina", "COP", GicsEquitySector.INDUSTRIALS, "Construcción e ingeniería", "COG07PA00018", coverage = InstrumentCoverageTier.CATALOG_ONLY, aliases = "argos cemento infraestructura colombia"),
        eq("NUTRESA.CL", "XBOG", "BVC / Yahoo", "Grupo Nutresa S.A.", "Colombia", "CO", "América Latina", "COP", GicsEquitySector.CONSUMER_STAPLES, "Alimentos", "CON01PA00014", coverage = InstrumentCoverageTier.CATALOG_ONLY, aliases = "nutresa alimentos colombia"),

        // === AMÉRICAS: LATINOAMÉRICA (MX, BR, CL, AR) ===
        eq("NU", "XNYS", "NYSE / Yahoo", "Nu Holdings (Nubank)", "Brasil", "BR", "América Latina", "USD", GicsEquitySector.FINANCIALS, "Bancos", "KYG6683N1034", coverage = InstrumentCoverageTier.DELAYED, aliases = "nubank nu brasil colombia banco"),
        eq("PBR", "XNYS", "NYSE / Yahoo", "Petróleo Brasileiro (Petrobras)", "Brasil", "BR", "América Latina", "USD", GicsEquitySector.ENERGY, "Petróleo y Gas", "US71654V4086", coverage = InstrumentCoverageTier.DELAYED, aliases = "petrobras brasil petroleo"),
        eq("VALE", "XNYS", "NYSE / Yahoo", "Vale S.A.", "Brasil", "BR", "América Latina", "USD", GicsEquitySector.MATERIALS, "Minería", "US91912E1055", coverage = InstrumentCoverageTier.DELAYED, aliases = "vale mineria hierro brasil"),
        eq("MELI", "XNAS", "Nasdaq / Yahoo", "MercadoLibre Inc.", "Argentina", "AR", "América Latina", "USD", GicsEquitySector.CONSUMER_DISCRETIONARY, "Comercio electrónico", "US58733R1023", coverage = InstrumentCoverageTier.DELAYED, aliases = "mercadolibre latam ecommerce"),
        eq("CX", "XNYS", "NYSE / Yahoo", "CEMEX S.A.B. de C.V.", "México", "MX", "América Latina", "USD", GicsEquitySector.MATERIALS, "Construcción e ingeniería", "US1512908898", coverage = InstrumentCoverageTier.DELAYED, aliases = "cemex cemento mexico construccion"),
        eq("AMX", "XNYS", "NYSE / Yahoo", "América Móvil", "México", "MX", "América Latina", "USD", GicsEquitySector.COMMUNICATION_SERVICES, "Telecomunicaciones", "US02364W1053", coverage = InstrumentCoverageTier.DELAYED, aliases = "america movil claro telcel mexico"),
        eq("SQM", "XNYS", "NYSE / Yahoo", "Sociedad Química y Minera de Chile", "Chile", "CL", "América Latina", "USD", GicsEquitySector.MATERIALS, "Minería", "US8336351056", coverage = InstrumentCoverageTier.DELAYED, aliases = "sqm litio mineria chile"),

        // === AMÉRICAS: ESTADOS UNIDOS (NASDAQ / NYSE) ===
        eq("KO", "XNYS", "NYSE / Yahoo", "The Coca-Cola Company", "Estados Unidos", "US", "Norteamérica", "USD", GicsEquitySector.CONSUMER_STAPLES, "Bebidas", "US1912161007", coverage = InstrumentCoverageTier.DELAYED, aliases = "coca cola refresco bebida"),
        eq("JPM", "XNYS", "NYSE / Yahoo", "JPMorgan Chase & Co.", "Estados Unidos", "US", "Norteamérica", "USD", GicsEquitySector.FINANCIALS, "Bancos", "US46625H1005", coverage = InstrumentCoverageTier.DELAYED, aliases = "jpmorgan banco usa"),
        eq("CAT", "XNYS", "NYSE / Yahoo", "Caterpillar Inc.", "Estados Unidos", "US", "Norteamérica", "USD", GicsEquitySector.INDUSTRIALS, "Construcción e ingeniería", "US1491231015", coverage = InstrumentCoverageTier.DELAYED, aliases = "caterpillar maquinaria construccion"),
        eq("LLY", "XNYS", "NYSE / Yahoo", "Eli Lilly and Company", "Estados Unidos", "US", "Norteamérica", "USD", GicsEquitySector.HEALTH_CARE, "Farmacéuticas", "US5324571083", coverage = InstrumentCoverageTier.DELAYED, aliases = "eli lilly farmaceutica salud"),
        eq("XOM", "XNYS", "NYSE / Yahoo", "Exxon Mobil Corporation", "Estados Unidos", "US", "Norteamérica", "USD", GicsEquitySector.ENERGY, "Petróleo y Gas", "US30231G1022", coverage = InstrumentCoverageTier.DELAYED, aliases = "exxon petroleo energia"),
        eq("PLD", "XNYS", "NYSE / Yahoo", "Prologis Inc.", "Estados Unidos", "US", "Norteamérica", "USD", GicsEquitySector.REAL_ESTATE, "Logística inmobiliaria", "US74340W1036", coverage = InstrumentCoverageTier.DELAYED, aliases = "prologis reit inmobiliario"),
        eq("NEE", "XNYS", "NYSE / Yahoo", "NextEra Energy Inc.", "Estados Unidos", "US", "Norteamérica", "USD", GicsEquitySector.UTILITIES, "Energía renovable", "US65339F1012", coverage = InstrumentCoverageTier.DELAYED, aliases = "nextera servicios publicos"),
        eq("AVGO", "XNAS", "Nasdaq / Yahoo", "Broadcom Inc.", "Estados Unidos", "US", "Norteamérica", "USD", GicsEquitySector.INFORMATION_TECHNOLOGY, "Semiconductores", "US11135F1012", coverage = InstrumentCoverageTier.DELAYED, aliases = "broadcom chips semiconductores"),
        eq("CRM", "XNYS", "NYSE / Yahoo", "Salesforce Inc.", "Estados Unidos", "US", "Norteamérica", "USD", GicsEquitySector.INFORMATION_TECHNOLOGY, "Software", "US79466L3024", coverage = InstrumentCoverageTier.DELAYED, aliases = "salesforce software nube"),

        // === EUROPA: ALEMANIA (XETRA / XFRA) ===
        eq("SAP.DE", "XFRA", "Xetra / Yahoo", "SAP SE", "Alemania", "DE", "Europa", "EUR", GicsEquitySector.INFORMATION_TECHNOLOGY, "Software", "DE0007164600", coverage = InstrumentCoverageTier.DELAYED, aliases = "sap alemania software erp"),
        eq("SIE.DE", "XFRA", "Xetra / Yahoo", "Siemens AG", "Alemania", "DE", "Europa", "EUR", GicsEquitySector.INDUSTRIALS, "Construcción e ingeniería", "DE0007236101", coverage = InstrumentCoverageTier.DELAYED, aliases = "siemens alemania industria ingenieria"),
        eq("BMW.DE", "XFRA", "Xetra / Yahoo", "Bayerische Motoren Werke (BMW)", "Alemania", "DE", "Europa", "EUR", GicsEquitySector.CONSUMER_DISCRETIONARY, "Automóviles", "DE0005190003", coverage = InstrumentCoverageTier.DELAYED, aliases = "bmw autos alemania carros"),
        eq("ALV.DE", "XFRA", "Xetra / Yahoo", "Allianz SE", "Alemania", "DE", "Europa", "EUR", GicsEquitySector.FINANCIALS, "Seguros", "DE0008404005", coverage = InstrumentCoverageTier.DELAYED, aliases = "allianz seguros finanzas alemania"),

        // === EUROPA: SUECIA (Nasdaq Stockholm / XSTO) ===
        eq("VOLV-B.ST", "XSTO", "Nasdaq Stockholm / Yahoo", "AB Volvo (Class B)", "Suecia", "SE", "Europa", "SEK", GicsEquitySector.INDUSTRIALS, "Automóviles", "SE0000115446", coverage = InstrumentCoverageTier.DELAYED, aliases = "volvo suecia camiones autos"),
        eq("ERIC-B.ST", "XSTO", "Nasdaq Stockholm / Yahoo", "Telefonaktiebolaget LM Ericsson", "Suecia", "SE", "Europa", "SEK", GicsEquitySector.INFORMATION_TECHNOLOGY, "Redes y telecom", "SE0000108656", coverage = InstrumentCoverageTier.DELAYED, aliases = "ericsson suecia 5g telecom"),
        eq("ATCO-A.ST", "XSTO", "Nasdaq Stockholm / Yahoo", "Atlas Copco AB", "Suecia", "SE", "Europa", "SEK", GicsEquitySector.INDUSTRIALS, "Construcción e ingeniería", "SE0017486889", coverage = InstrumentCoverageTier.DELAYED, aliases = "atlas copco suecia industria"),
        eq("SEB-A.ST", "XSTO", "Nasdaq Stockholm / Yahoo", "Skandinaviska Enskilda Banken (SEB)", "Suecia", "SE", "Europa", "SEK", GicsEquitySector.FINANCIALS, "Bancos", "SE0000148884", coverage = InstrumentCoverageTier.CATALOG_ONLY, aliases = "seb banco suecia"),

        // === EUROPA: REINO UNIDO, FRANCIA, ESPAÑA, SUIZA ===
        eq("AZN.L", "XLON", "LSE / Yahoo", "AstraZeneca plc", "Reino Unido", "GB", "Europa", "GBP", GicsEquitySector.HEALTH_CARE, "Farmacéuticas", "GB0009895292", coverage = InstrumentCoverageTier.DELAYED, aliases = "astrazeneca reino unido farmaceutica"),
        eq("SHEL.L", "XLON", "LSE / Yahoo", "Shell plc", "Reino Unido", "GB", "Europa", "GBP", GicsEquitySector.ENERGY, "Petróleo y Gas", "GB00BP6MXD84", coverage = InstrumentCoverageTier.DELAYED, aliases = "shell reino unido petroleo energia"),
        eq("HSBA.L", "XLON", "LSE / Yahoo", "HSBC Holdings plc", "Reino Unido", "GB", "Europa", "GBP", GicsEquitySector.FINANCIALS, "Bancos", "GB0005405286", coverage = InstrumentCoverageTier.DELAYED, aliases = "hsbc reino unido banco"),
        eq("MC.PA", "XPAR", "Euronext París / Yahoo", "LVMH Moët Hennessy Louis Vuitton", "Francia", "FR", "Europa", "EUR", GicsEquitySector.CONSUMER_DISCRETIONARY, "Lujo y consumo", "FR0000121014", coverage = InstrumentCoverageTier.DELAYED, aliases = "lvmh louis vuitton francia lujo"),
        eq("TTE.PA", "XPAR", "Euronext París / Yahoo", "TotalEnergies SE", "Francia", "FR", "Europa", "EUR", GicsEquitySector.ENERGY, "Petróleo y Gas", "FR0000120271", coverage = InstrumentCoverageTier.DELAYED, aliases = "totalenergies francia energia"),
        eq("SAN.MC", "XMAD", "BME Madrid / Yahoo", "Banco Santander S.A.", "España", "ES", "Europa", "EUR", GicsEquitySector.FINANCIALS, "Bancos", "ES0113900J37", coverage = InstrumentCoverageTier.DELAYED, aliases = "santander espana banco"),
        eq("BBVA.MC", "XMAD", "BME Madrid / Yahoo", "Banco Bilbao Vizcaya Argentaria", "España", "ES", "Europa", "EUR", GicsEquitySector.FINANCIALS, "Bancos", "ES0113211835", coverage = InstrumentCoverageTier.DELAYED, aliases = "bbva espana banco"),
        eq("ITX.MC", "XMAD", "BME Madrid / Yahoo", "Industria de Diseño Textil (Inditex)", "España", "ES", "Europa", "EUR", GicsEquitySector.CONSUMER_DISCRETIONARY, "Moda y retail", "ES0148396007", coverage = InstrumentCoverageTier.DELAYED, aliases = "inditex zara espana"),
        eq("NESN.SW", "XSWX", "SIX Swiss / Yahoo", "Nestlé S.A.", "Suiza", "CH", "Europa", "CHF", GicsEquitySector.CONSUMER_STAPLES, "Alimentos", "CH0038863350", coverage = InstrumentCoverageTier.DELAYED, aliases = "nestle suiza alimentos"),
        eq("ROG.SW", "XSWX", "SIX Swiss / Yahoo", "Roche Holding AG", "Suiza", "CH", "Europa", "CHF", GicsEquitySector.HEALTH_CARE, "Farmacéuticas", "CH0012032048", coverage = InstrumentCoverageTier.DELAYED, aliases = "roche suiza farmaceutica"),

        // === ASIA-PACÍFICO: JAPÓN, HONG KONG, CHINA, INDIA, COREA, AUSTRALIA ===
        eq("7203.T", "XTKS", "Tokyo SE / Yahoo", "Toyota Motor Corporation", "Japón", "JP", "Asia-Pacífico", "JPY", GicsEquitySector.CONSUMER_DISCRETIONARY, "Automóviles", "JP3633400001", coverage = InstrumentCoverageTier.DELAYED, aliases = "toyota japon autos carros"),
        eq("6758.T", "XTKS", "Tokyo SE / Yahoo", "Sony Group Corporation", "Japón", "JP", "Asia-Pacífico", "JPY", GicsEquitySector.CONSUMER_DISCRETIONARY, "Electrónica y entretenimiento", "JP3435000009", coverage = InstrumentCoverageTier.DELAYED, aliases = "sony japon playstation"),
        eq("0700.HK", "XHKG", "HKEX / Yahoo", "Tencent Holdings Limited", "Hong Kong", "HK", "Asia-Pacífico", "HKD", GicsEquitySector.COMMUNICATION_SERVICES, "Internet y videojuegos", "KYG875721634", coverage = InstrumentCoverageTier.DELAYED, aliases = "tencent hong kong china"),
        eq("9988.HK", "XHKG", "HKEX / Yahoo", "Alibaba Group Holding (HK)", "China", "CN", "Asia-Pacífico", "HKD", GicsEquitySector.CONSUMER_DISCRETIONARY, "Comercio electrónico", "KYG017191142", coverage = InstrumentCoverageTier.DELAYED, aliases = "alibaba china hong kong"),
        eq("RELIANCE.NS", "XNSE", "NSE India / Yahoo", "Reliance Industries Limited", "India", "IN", "Asia-Pacífico", "INR", GicsEquitySector.ENERGY, "Petróleo y Gas", "INE002A01018", coverage = InstrumentCoverageTier.DELAYED, aliases = "reliance india energia"),
        eq("TCS.NS", "XNSE", "NSE India / Yahoo", "Tata Consultancy Services", "India", "IN", "Asia-Pacífico", "INR", GicsEquitySector.INFORMATION_TECHNOLOGY, "Software", "INE467B01029", coverage = InstrumentCoverageTier.DELAYED, aliases = "tata tcs india software"),
        eq("005930.KS", "XKRX", "KRX Corea / Yahoo", "Samsung Electronics Co., Ltd.", "Corea del Sur", "KR", "Asia-Pacífico", "KRW", GicsEquitySector.INFORMATION_TECHNOLOGY, "Semiconductores", "KR7005930003", coverage = InstrumentCoverageTier.DELAYED, aliases = "samsung corea semiconductores chips"),
        eq("BHP.AX", "XASX", "ASX Australia / Yahoo", "BHP Group Limited", "Australia", "AU", "Oceanía", "AUD", GicsEquitySector.MATERIALS, "Minería", "AU000000BHP4", coverage = InstrumentCoverageTier.DELAYED, aliases = "bhp australia mineria"),
        eq("CBA.AX", "XASX", "ASX Australia / Yahoo", "Commonwealth Bank of Australia", "Australia", "AU", "Oceanía", "AUD", GicsEquitySector.FINANCIALS, "Bancos", "AU000000CBA7", coverage = InstrumentCoverageTier.CATALOG_ONLY, aliases = "cba banco australia"),

        // === ÁFRICA / ORIENTE MEDIO ===
        eq("NPN.JO", "XJSE", "JSE Johannesburgo / Yahoo", "Naspers Limited", "Sudáfrica", "ZA", "África y Oriente Medio", "ZAR", GicsEquitySector.CONSUMER_DISCRETIONARY, "Internet y medios", "ZAE000015889", coverage = InstrumentCoverageTier.CATALOG_ONLY, aliases = "naspers sudafrica tecnologia"),
        eq("FSR.JO", "XJSE", "JSE Johannesburgo / Yahoo", "FirstRand Limited", "Sudáfrica", "ZA", "África y Oriente Medio", "ZAR", GicsEquitySector.FINANCIALS, "Bancos", "ZAE000066304", coverage = InstrumentCoverageTier.CATALOG_ONLY, aliases = "firstrand sudafrica banco"),

        // === MATERIAS PRIMAS, FUTUROS, ÍNDICES, ETFs Y RENTA FIJA (SIN SECTORES GICS DE EMPRESAS) ===
        GlobalInstrumentRecord("CMDTY:XAU/USD", "XAU/USD", "CMDTY", "Spot / Yahoo", "Oro al Contado (Gold)", "Global", "GL", "Global", "USD", GlobalInstrumentClass.COMMODITY, ProductStructure.SPOT, null, NonEquityGroup.COMMODITY_METALS, "Metales preciosos", coverageTier = InstrumentCoverageTier.LIVE, isRadarAuthorized = true, aliases = "oro gold xau metal precioso"),
        GlobalInstrumentRecord("CMDTY:XAG/USD", "XAG/USD", "CMDTY", "Spot / Yahoo", "Plata al Contado (Silver)", "Global", "GL", "Global", "USD", GlobalInstrumentClass.COMMODITY, ProductStructure.SPOT, null, NonEquityGroup.COMMODITY_METALS, "Metales preciosos", coverageTier = InstrumentCoverageTier.DELAYED, aliases = "plata silver xag metal"),
        GlobalInstrumentRecord("XNYM:CL=F", "USOIL", "XNYM", "NYMEX / Yahoo", "Petróleo Crudo WTI (Futuro)", "Estados Unidos", "US", "Norteamérica", "USD", GlobalInstrumentClass.FUTURE, ProductStructure.FUTURE, null, NonEquityGroup.COMMODITY_ENERGY, "Crudo WTI", coverageTier = InstrumentCoverageTier.DELAYED, aliases = "petroleo wti crudo oil energia"),
        GlobalInstrumentRecord("IFEU:BZ=F", "BRENT", "IFEU", "ICE Europe / Yahoo", "Petróleo Crudo Brent (Futuro)", "Reino Unido", "GB", "Europa", "USD", GlobalInstrumentClass.FUTURE, ProductStructure.FUTURE, null, NonEquityGroup.COMMODITY_ENERGY, "Crudo Brent", coverageTier = InstrumentCoverageTier.DELAYED, aliases = "petroleo brent crudo oil"),
        GlobalInstrumentRecord("XCBT:KC=F", "KC=F", "IFUS", "ICE US / Yahoo", "Café Arábica (Futuro)", "Global", "GL", "América Latina", "USD", GlobalInstrumentClass.COMMODITY, ProductStructure.FUTURE, null, NonEquityGroup.COMMODITY_AGRICULTURE, "Café", coverageTier = InstrumentCoverageTier.HISTORICAL, aliases = "cafe coffee colombia agricultura"),
        GlobalInstrumentRecord("ARCX:SPY", "SPY", "ARCX", "NYSE Arca / Yahoo", "SPDR S&P 500 ETF Trust", "Estados Unidos", "US", "Norteamérica", "USD", GlobalInstrumentClass.ETF, ProductStructure.ETF, null, NonEquityGroup.ETF_INDEX, "Índice EE.UU.", "US78462F1030", coverageTier = InstrumentCoverageTier.DELAYED, aliases = "sp500 spy etf wall street"),
        GlobalInstrumentRecord("XNAS:QQQ", "QQQ", "XNAS", "Nasdaq / Yahoo", "Invesco QQQ Trust (Nasdaq 100)", "Estados Unidos", "US", "Norteamérica", "USD", GlobalInstrumentClass.ETF, ProductStructure.ETF, null, NonEquityGroup.ETF_INDEX, "Tecnología EE.UU.", "US46090E1038", coverageTier = InstrumentCoverageTier.DELAYED, aliases = "nasdaq 100 qqq etf"),
        GlobalInstrumentRecord("ARCX:GXG", "GXG", "ARCX", "NYSE Arca / Yahoo", "Global X MSCI Colombia ETF", "Colombia", "CO", "América Latina", "USD", GlobalInstrumentClass.ETF, ProductStructure.ETF, null, NonEquityGroup.ETF_SECTOR_REGIONAL, "Renta variable Colombia", "US37954Y3273", coverageTier = InstrumentCoverageTier.DELAYED, aliases = "colombia colcap gxg etf"),
        GlobalInstrumentRecord("ARCX:GLD", "GLD", "ARCX", "NYSE Arca / Yahoo", "SPDR Gold Shares (ETF Oro)", "Estados Unidos", "US", "Global", "USD", GlobalInstrumentClass.ETF, ProductStructure.ETF, null, NonEquityGroup.COMMODITY_METALS, "ETF Oro físico", "US78463V1070", coverageTier = InstrumentCoverageTier.DELAYED, aliases = "gld etf oro gold"),
        GlobalInstrumentRecord("INDX:^GSPC", "^GSPC", "INDX", "S&P DJI / Yahoo", "Índice S&P 500 (Subyacente)", "Estados Unidos", "US", "Norteamérica", "USD", GlobalInstrumentClass.INDEX, ProductStructure.UNDERLYING, null, NonEquityGroup.ETF_INDEX, "Índice bursátil", coverageTier = InstrumentCoverageTier.DELAYED, aliases = "sp500 indice usa"),
        GlobalInstrumentRecord("INDX:^GDAXI", "^GDAXI", "XFRA", "Deutsche Börse / Yahoo", "Índice DAX 40 Alemania", "Alemania", "DE", "Europa", "EUR", GlobalInstrumentClass.INDEX, ProductStructure.UNDERLYING, null, NonEquityGroup.ETF_INDEX, "Índice europeo", coverageTier = InstrumentCoverageTier.DELAYED, aliases = "dax alemania indice"),
        GlobalInstrumentRecord("XNAS:TLT", "TLT", "XNAS", "Nasdaq / Yahoo", "iShares 20+ Year Treasury Bond ETF", "Estados Unidos", "US", "Norteamérica", "USD", GlobalInstrumentClass.FIXED_INCOME, ProductStructure.ETF, null, NonEquityGroup.FIXED_INCOME_SOVEREIGN, "Bonos del Tesoro EE.UU.", "US4642874329", coverageTier = InstrumentCoverageTier.DELAYED, aliases = "bonos tesoro renta fija tlt")
    )

    /**
     * Unified global catalog merging Radar-monitored instruments (with exact MIC/class/GICS metadata)
     * plus all multi-region international exchanges. Zero duplicate IDs.
     */
    private val seedRecords: List<GlobalInstrumentRecord> by lazy {
        val map = LinkedHashMap<String, GlobalInstrumentRecord>()

        // 1. Existing Radar-authorized core instruments (preserving 100% existing symbols)
        InstrumentCatalog.allInstruments().forEach { meta ->
            val sym = meta.symbol
            val record = when (meta.basket) {
                BasketBlock.CRYPTO_10 -> GlobalInstrumentRecord(
                    id = "CRYPTO:$sym",
                    symbol = sym,
                    exchangeMic = "CRYPTO",
                    provider = "Binance / Coinbase / Kraken",
                    name = meta.fullName,
                    country = "Global (24/7)",
                    countryCode = "GL",
                    region = "Global",
                    currency = "USD",
                    instrumentClass = GlobalInstrumentClass.CRYPTO,
                    productStructure = ProductStructure.SPOT,
                    gicsSector = null,
                    nonEquityGroup = if (sym in setOf("BTC/USD", "ETH/USD", "SOL/USD", "ADA/USD", "AVAX/USD", "NEAR/USD", "SUI/USD")) {
                        NonEquityGroup.CRYPTO_L1
                    } else {
                        NonEquityGroup.CRYPTO_PAYMENTS_DEFI
                    },
                    industrySubgroup = "Criptoactivo 24/7",
                    coverageTier = InstrumentCoverageTier.LIVE,
                    isRadarAuthorized = true,
                    aliases = "${meta.xtbCode} ${meta.scalpingNote}"
                )
                BasketBlock.TRAD_10 -> GlobalInstrumentRecord(
                    id = "FXOTC:$sym",
                    symbol = sym,
                    exchangeMic = "FXOTC",
                    provider = "FX OTC / Yahoo",
                    name = meta.fullName,
                    country = if (sym.contains("COP")) "Colombia" else if (sym.contains("MXN")) "México" else if (sym.contains("BRL")) "Brasil" else "Global FX",
                    countryCode = if (sym.contains("COP")) "CO" else if (sym.contains("MXN")) "MX" else if (sym.contains("BRL")) "BR" else "GL",
                    region = if (sym.contains("COP") || sym.contains("MXN") || sym.contains("BRL") || sym.contains("CLP")) "América Latina" else "Global",
                    currency = sym.substringAfter("/", "USD"),
                    instrumentClass = GlobalInstrumentClass.FOREX,
                    productStructure = ProductStructure.SPOT,
                    gicsSector = null,
                    nonEquityGroup = if (sym.contains("COP") || sym.contains("MXN") || sym.contains("BRL") || sym.contains("CLP")) {
                        NonEquityGroup.FX_LATAM
                    } else {
                        NonEquityGroup.FX_MAJORS
                    },
                    industrySubgroup = "Par cambiario",
                    coverageTier = InstrumentCoverageTier.LIVE,
                    isRadarAuthorized = true,
                    aliases = "${meta.xtbCode} ${meta.scalpingNote} dolar divisa"
                )
                else -> {
                    val (sector, subgroup) = inferUsStockSector(sym)
                    GlobalInstrumentRecord(
                        id = "XNAS:$sym",
                        symbol = sym,
                        exchangeMic = "XNAS",
                        provider = "XTB CFD / Yahoo",
                        name = meta.fullName,
                        country = "Estados Unidos",
                        countryCode = "US",
                        region = "Norteamérica",
                        currency = "USD",
                        instrumentClass = GlobalInstrumentClass.EQUITY,
                        productStructure = ProductStructure.CFD,
                        gicsSector = sector,
                        nonEquityGroup = null,
                        industrySubgroup = subgroup,
                        coverageTier = InstrumentCoverageTier.LIVE,
                        isRadarAuthorized = true,
                        aliases = "${meta.xtbCode} ${meta.scalpingNote}"
                    )
                }
            }
            map[record.id] = record
        }

        // 2. Curated international & multi-class records (keep distinct IDs even if same ticker on another MIC)
        curatedGlobalRecords.forEach { rec ->
            map.putIfAbsent(rec.id, rec)
        }

        // 3. Remaining open investment portfolio assets
        InvestmentPortfolioEngine.allOpenCatalogAssets().forEach { asset ->
            val alreadyPresent = map.values.any { it.symbol.equals(asset.ticker, ignoreCase = true) }
            if (!alreadyPresent) {
                val (sector, subgroup) = inferUsStockSector(asset.ticker)
                val rec = GlobalInstrumentRecord(
                    id = "XNYS:${asset.ticker}",
                    symbol = asset.ticker,
                    exchangeMic = "XNYS",
                    provider = "Catálogo Inversión / Yahoo",
                    name = asset.name,
                    country = "Estados Unidos",
                    countryCode = "US",
                    region = "Norteamérica",
                    currency = "USD",
                    instrumentClass = GlobalInstrumentClass.EQUITY,
                    productStructure = ProductStructure.UNDERLYING,
                    gicsSector = sector,
                    nonEquityGroup = null,
                    industrySubgroup = subgroup,
                    coverageTier = InstrumentCoverageTier.DELAYED,
                    isRadarAuthorized = false,
                    aliases = asset.catalystNoteEs
                )
                map.putIfAbsent(rec.id, rec)
            }
        }

        map.values.toList()
    }

    private val dynamicRecords = java.util.concurrent.ConcurrentHashMap<String, GlobalInstrumentRecord>()

    val allRecords: List<GlobalInstrumentRecord>
        get() {
            if (dynamicRecords.isEmpty()) return seedRecords
            val merged = LinkedHashMap<String, GlobalInstrumentRecord>(seedRecords.size + dynamicRecords.size)
            seedRecords.forEach { merged[it.id] = it }
            dynamicRecords.values.forEach { rec ->
                if (!merged.containsKey(rec.id)) {
                    merged[rec.id] = rec
                }
            }
            return merged.values.toList()
        }

    /**
     * Progressively merges instruments discovered from authorized remote search endpoints
     * into the global catalog. Discovered records NEVER enable automatic radar alerts
     * (`isRadarAuthorized` is forced to `false`) and never overwrite curated seed records.
     */
    fun registerDynamicRecords(records: List<GlobalInstrumentRecord>): Int {
        var added = 0
        val seedIds = seedRecords.map { it.id }.toHashSet()
        val seedKeys = seedRecords.map { "${it.symbol.uppercase(Locale.US)}|${it.exchangeMic.uppercase(Locale.US)}" }.toHashSet()
        records.forEach { raw ->
            val safe = raw.copy(isRadarAuthorized = false)
            val key = "${safe.symbol.uppercase(Locale.US)}|${safe.exchangeMic.uppercase(Locale.US)}"
            if (safe.id !in seedIds && key !in seedKeys && !dynamicRecords.containsKey(safe.id)) {
                dynamicRecords[safe.id] = safe
                added++
            }
        }
        return added
    }

    fun dynamicRecordCount(): Int = dynamicRecords.size

    fun clearDynamicRecordsForTests() {
        dynamicRecords.clear()
    }

    val availableRegions: List<String>
        get() = allRecords.map { it.region }.distinct().sorted()
    val availableCountries: List<String>
        get() = allRecords.map { it.country }.distinct().sorted()
    val availableExchanges: List<String>
        get() = allRecords.map { it.exchangeMic }.distinct().sorted()

    fun findById(id: String): GlobalInstrumentRecord? =
        allRecords.firstOrNull { it.id.equals(id, ignoreCase = true) }

    fun findBySymbol(symbol: String): GlobalInstrumentRecord? =
        allRecords.firstOrNull { it.symbol.equals(symbol, ignoreCase = true) }

    fun filterAndSearch(filter: GlobalSearchFilter): List<GlobalInstrumentRecord> {
        val normQuery = normalizeCatalogText(filter.query)
        val tokens = if (normQuery.isBlank()) emptyList() else normQuery.split(" ").filter { it.isNotBlank() }
        val compact = normQuery.replace(" ", "")

        return allRecords
            .asSequence()
            .filter { rec ->
                (filter.instrumentClass == null || rec.instrumentClass == filter.instrumentClass) &&
                    (filter.region == null || rec.region.equals(filter.region, ignoreCase = true)) &&
                    (filter.country == null || rec.country.equals(filter.country, ignoreCase = true)) &&
                    (filter.exchangeMic == null || rec.exchangeMic.equals(filter.exchangeMic, ignoreCase = true)) &&
                    (filter.gicsSector == null || rec.gicsSector == filter.gicsSector) &&
                    (filter.nonEquityGroup == null || rec.nonEquityGroup == filter.nonEquityGroup) &&
                    (filter.industrySubgroup == null || rec.industrySubgroup.equals(filter.industrySubgroup, ignoreCase = true)) &&
                    (filter.coverageTier == null || rec.coverageTier == filter.coverageTier) &&
                    (!filter.favoritesOnly || rec.id in filter.favoriteIds || rec.symbol in filter.favoriteIds)
            }
            .mapNotNull { rec ->
                if (tokens.isEmpty()) {
                    rec to (if (rec.isRadarAuthorized) 20 else 10)
                } else {
                    val symNorm = normalizeCatalogText(rec.symbol)
                    val nameNorm = normalizeCatalogText(rec.name)
                    val blob = rec.normalizedBlob
                    val blobCompact = blob.replace(" ", "")
                    val matchesAll = tokens.all { t -> blob.contains(t) || blobCompact.contains(t) }
                    if (!matchesAll && !blobCompact.contains(compact)) return@mapNotNull null
                    val score = when {
                        symNorm == normQuery || symNorm.replace(" ", "") == compact -> 100
                        rec.isin != null && normalizeCatalogText(rec.isin) == normQuery -> 98
                        symNorm.startsWith(normQuery) -> 85
                        nameNorm.startsWith(normQuery) -> 75
                        nameNorm.contains(normQuery) -> 60
                        else -> 40
                    }
                    rec to score
                }
            }
            .sortedWith(compareByDescending<Pair<GlobalInstrumentRecord, Int>> { it.second }.thenBy { it.first.name })
            .map { it.first }
            .toList()
    }

    fun coverageSummaryByRegion(): List<CoverageAuditRow> =
        allRecords.groupBy { it.region }.entries
            .sortedByDescending { it.value.size }
            .map { (region, items) -> buildAuditRow(region, items) }

    fun coverageSummaryByClass(): List<CoverageAuditRow> =
        allRecords.groupBy { it.instrumentClass.label }.entries
            .sortedByDescending { it.value.size }
            .map { (cls, items) -> buildAuditRow(cls, items) }

    private fun buildAuditRow(label: String, items: List<GlobalInstrumentRecord>) = CoverageAuditRow(
        groupLabel = label,
        total = items.size,
        liveCount = items.count { it.coverageTier == InstrumentCoverageTier.LIVE },
        delayedCount = items.count { it.coverageTier == InstrumentCoverageTier.DELAYED },
        historicalCount = items.count { it.coverageTier == InstrumentCoverageTier.HISTORICAL },
        catalogOnlyCount = items.count { it.coverageTier == InstrumentCoverageTier.CATALOG_ONLY }
    )

    private fun inferUsStockSector(symbol: String): Pair<GicsEquitySector, String> = when (symbol.uppercase(Locale.US)) {
        "NVDA", "AMD", "INTC", "QCOM", "AVGO", "ARM", "TSM" -> GicsEquitySector.INFORMATION_TECHNOLOGY to "Semiconductores"
        "MSFT", "AAPL", "ORCL", "CRM", "ADBE", "IBM", "CSCO", "PLTR" -> GicsEquitySector.INFORMATION_TECHNOLOGY to "Software y Hardware"
        "GOOGL", "META", "NFLX", "DIS", "SPOT" -> GicsEquitySector.COMMUNICATION_SERVICES to "Plataformas digitales"
        "AMZN", "TSLA", "MCD", "SBUX", "NKE", "HD", "F", "GM", "UBER", "ABNB" -> GicsEquitySector.CONSUMER_DISCRETIONARY to "Consumo y Automóviles"
        "KO", "PEP", "WMT", "COST", "PG" -> GicsEquitySector.CONSUMER_STAPLES to "Consumo básico"
        "JPM", "BAC", "GS", "V", "MA", "PYPL", "BRK-B", "COIN" -> GicsEquitySector.FINANCIALS to "Bancos y pagos"
        "PFE", "JNJ", "LLY", "NVO" -> GicsEquitySector.HEALTH_CARE to "Farmacéuticas"
        "XOM", "CVX" -> GicsEquitySector.ENERGY to "Petróleo y Gas"
        "BA", "CAT" -> GicsEquitySector.INDUSTRIALS to "Construcción e ingeniería"
        else -> GicsEquitySector.PENDING_CLASSIFICATION to "Pendiente de clasificación"
    }
}
