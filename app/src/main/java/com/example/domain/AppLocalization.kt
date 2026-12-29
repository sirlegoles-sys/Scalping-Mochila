package com.example.domain

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

enum class AppLanguage(
    val code: String,
    val nativeLabel: String,
    val localeTag: String
) {
    ES("es", "Español", "es-CO"),
    EN("en", "English", "en-US"),
    PT("pt", "Português", "pt-BR"),
    FR("fr", "Français", "fr-FR");

    companion object {
        fun fromCode(code: String?): AppLanguage =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: ES
    }
}

data class CountryRegionPreset(
    val code: String,
    val name: String,
    val flag: String,
    val defaultLanguage: AppLanguage,
    val timezoneId: String,
    val timezoneShortLabel: String
)

object AppLocalization {

    val countries: List<CountryRegionPreset> = listOf(
        CountryRegionPreset("CO", "Colombia", "🇨🇴", AppLanguage.ES, "America/Bogota", "COT"),
        CountryRegionPreset("MX", "México", "🇲🇽", AppLanguage.ES, "America/Mexico_City", "CST"),
        CountryRegionPreset("US", "Estados Unidos", "🇺🇸", AppLanguage.EN, "America/New_York", "EST"),
        CountryRegionPreset("ES", "España", "🇪🇸", AppLanguage.ES, "Europe/Madrid", "CET"),
        CountryRegionPreset("AR", "Argentina", "🇦🇷", AppLanguage.ES, "America/Argentina/Buenos_Aires", "ART"),
        CountryRegionPreset("CL", "Chile", "🇨🇱", AppLanguage.ES, "America/Santiago", "CLT"),
        CountryRegionPreset("PE", "Perú", "🇵🇪", AppLanguage.ES, "America/Lima", "PET"),
        CountryRegionPreset("BR", "Brasil", "🇧🇷", AppLanguage.PT, "America/Sao_Paulo", "BRT"),
        CountryRegionPreset("EC", "Ecuador", "🇪🇨", AppLanguage.ES, "America/Guayaquil", "ECT"),
        CountryRegionPreset("PA", "Panamá", "🇵🇦", AppLanguage.ES, "America/Panama", "EST")
    )

    val allowedCountryCodes: Set<String> = countries.map { it.code }.toSet()
    val allowedLanguageCodes: Set<String> = AppLanguage.entries.map { it.code }.toSet()

    fun countryFor(code: String?): CountryRegionPreset =
        countries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: countries.first()

    fun formatLocalClock12h(epochMillis: Long, timezoneId: String, tzShortLabel: String): String {
        val tz = TimeZone.getTimeZone(timezoneId.ifBlank { "America/Bogota" })
        val sdf = SimpleDateFormat("hh:mm a", Locale.US).apply { timeZone = tz }
        return "${sdf.format(Date(epochMillis))} $tzShortLabel"
    }

    /** Multi-language UI dictionary so every user sees core navigation, alerts, and region controls in their language. */
    data class UiStrings(
        val tabRadar: String,
        val tabAlerts: String,
        val tabVolatility: String,
        val tabInvestment: String,
        val tabMore: String,
        val alertsTitle: String,
        val alertsSubtitle: String,
        val subTabTop8: String,
        val subTabAnalyzing: String,
        val subTabResults: String,
        val subTabHistory: String,
        val effectivenessBtn: String,
        val settingsTitle: String,
        val regionCardTitle: String,
        val regionCardSubtitle: String,
        val languageLabel: String,
        val countryLabel: String,
        val rapidBadge: String,
        val longTermBadge: String,
        val openToEnter: String,
        val entryExpiredAnalyzing: String,
        val verifiedWinner: String,
        val verifiedLoser: String
    )

    fun strings(langCode: String?): UiStrings = when (AppLanguage.fromCode(langCode)) {
        AppLanguage.ES -> UiStrings(
            tabRadar = "Radar",
            tabAlerts = "Avisos",
            tabVolatility = "Volatilidad",
            tabInvestment = "Inversión",
            tabMore = "Más",
            alertsTitle = "Avisos y Efectividad",
            alertsSubtitle = "Top 8 solo muestra entradas vigentes · Vencidas y cerradas pasan a análisis y resultados",
            subTabTop8 = "Top 8 Entrar",
            subTabAnalyzing = "Análisis 30m",
            subTabResults = "Resultados",
            subTabHistory = "Historial",
            effectivenessBtn = "Efectividad",
            settingsTitle = "Ajustes rápidos",
            regionCardTitle = "País, Idioma y Zona Horaria",
            regionCardSubtitle = "Personaliza tu idioma y reloj local (sincronizado con tu cuenta).",
            languageLabel = "Idioma de la app",
            countryLabel = "País y zona horaria",
            rapidBadge = "⚡ RÁPIDA",
            longTermBadge = "🏔️ LARGO PLAZO",
            openToEnter = "APTA PARA ENTRAR",
            entryExpiredAnalyzing = "ENTRADA VENCIDA · EN ANÁLISIS",
            verifiedWinner = "EFECTIVA (GANADORA)",
            verifiedLoser = "NO EFECTIVA (PERDEDORA)"
        )
        AppLanguage.EN -> UiStrings(
            tabRadar = "Radar",
            tabAlerts = "Alerts",
            tabVolatility = "Volatility",
            tabInvestment = "Invest",
            tabMore = "More",
            alertsTitle = "Alerts & Hit Rate",
            alertsSubtitle = "Top 8 shows active entries only · Expired & closed signals move to analysis & results",
            subTabTop8 = "Top 8 Enter",
            subTabAnalyzing = "30m Audit",
            subTabResults = "Results",
            subTabHistory = "History",
            effectivenessBtn = "Hit Rate",
            settingsTitle = "Quick Settings",
            regionCardTitle = "Country, Language & Timezone",
            regionCardSubtitle = "Customize your app language and local clock (synced to your cloud account).",
            languageLabel = "App language",
            countryLabel = "Country & timezone",
            rapidBadge = "⚡ RAPID",
            longTermBadge = "🏔️ LONG TERM",
            openToEnter = "OPEN TO ENTER",
            entryExpiredAnalyzing = "ENTRY EXPIRED · AUDITING",
            verifiedWinner = "EFFECTIVE (WINNER)",
            verifiedLoser = "NOT EFFECTIVE (LOSER)"
        )
        AppLanguage.PT -> UiStrings(
            tabRadar = "Radar",
            tabAlerts = "Alertas",
            tabVolatility = "Volatilidade",
            tabInvestment = "Investir",
            tabMore = "Mais",
            alertsTitle = "Alertas e Efetividade",
            alertsSubtitle = "Top 8 mostra apenas entradas vigentes · Expirados e encerrados vão para análise e resultados",
            subTabTop8 = "Top 8 Entrar",
            subTabAnalyzing = "Análise 30m",
            subTabResults = "Resultados",
            subTabHistory = "Histórico",
            effectivenessBtn = "Efetividade",
            settingsTitle = "Ajustes rápidos",
            regionCardTitle = "País, Idioma e Fuso Horário",
            regionCardSubtitle = "Personalize seu idioma e relógio local (salvo na sua nuvem privada).",
            languageLabel = "Idioma do app",
            countryLabel = "País e fuso horário",
            rapidBadge = "⚡ RÁPIDA",
            longTermBadge = "🏔️ LONGO PRAZO",
            openToEnter = "APTA PARA ENTRAR",
            entryExpiredAnalyzing = "ENTRADA EXPIRADA · EM ANÁLISE",
            verifiedWinner = "EFETIVA (VENCEDORA)",
            verifiedLoser = "NÃO EFETIVA (PERDEDORA)"
        )
        AppLanguage.FR -> UiStrings(
            tabRadar = "Radar",
            tabAlerts = "Alertes",
            tabVolatility = "Volatilité",
            tabInvestment = "Investir",
            tabMore = "Plus",
            alertsTitle = "Alertes et Efficacité",
            alertsSubtitle = "Top 8 affiche uniquement les entrées actives · Les alertes expirées passent en analyse et résultats",
            subTabTop8 = "Top 8 Entrer",
            subTabAnalyzing = "Analyse 30m",
            subTabResults = "Résultats",
            subTabHistory = "Historique",
            effectivenessBtn = "Efficacité",
            settingsTitle = "Paramètres rapides",
            regionCardTitle = "Pays, Langue et Fuseau Horaire",
            regionCardSubtitle = "Personnalisez votre langue et horloge locale (synchronisées dans votre cloud).",
            languageLabel = "Langue de l'application",
            countryLabel = "Pays et fuseau horaire",
            rapidBadge = "⚡ RAPIDE",
            longTermBadge = "🏔️ LONG TERME",
            openToEnter = "OUVERTE À L'ENTRÉE",
            entryExpiredAnalyzing = "ENTRÉE EXPIRÉE · EN ANALYSE",
            verifiedWinner = "EFFICACE (GAGNANTE)",
            verifiedLoser = "NON EFFICACE (PERDANTE)"
        )
    }
}
