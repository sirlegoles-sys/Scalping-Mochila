package com.example.domain

import com.example.data.GovernanceState
import com.example.data.SessionEvaluation
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

/**
 * Deterministic calendar layer:
 * - Internal calculations in UTC (ISO-8601).
 * - Session rules projected to America/Bogota (COT, UTC-5, no DST).
 * - NYSE opening/closing dynamically evaluated in America/New_York (EST/EDT aware).
 * - API 24+ safe (uses java.util.Calendar / TimeZone without desugaring).
 */
object SessionCalendar {
    private val utcTz: TimeZone = TimeZone.getTimeZone("UTC")
    private val cotTz: TimeZone = TimeZone.getTimeZone("America/Bogota").let { tz ->
        if (tz.rawOffset == -5 * 3600 * 1000) tz else TimeZone.getTimeZone("GMT-05:00")
    }
    private val nyTz: TimeZone = TimeZone.getTimeZone("America/New_York")

    fun parseUtcMillis(isoUtc: String): Long {
        val sdf = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US)
        sdf.timeZone = utcTz
        return requireNotNull(sdf.parse(isoUtc)) { "Fecha UTC inválida: $isoUtc" }.time
    }

    fun formatUtcIso(millis: Long): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US)
        sdf.timeZone = utcTz
        return sdf.format(millis)
    }

    /** Always formats in pure Colombia 12-hour time (UTC-5, no DST), e.g. "26/12 02:35 PM COT". */
    fun formatCotDisplay(millis: Long): String {
        val sdf = SimpleDateFormat("dd/MM hh:mm a 'COT'", Locale.US)
        sdf.timeZone = cotTz
        return sdf.format(millis)
    }

    fun formatCotTimeOnly12h(millis: Long): String {
        val sdf = SimpleDateFormat("hh:mm a 'COT'", Locale.US)
        sdf.timeZone = cotTz
        return sdf.format(millis)
    }

    fun formatCotClock12h(millis: Long): String {
        val sdf = SimpleDateFormat("hh:mm a 'COT (Colombia)'", Locale.US)
        sdf.timeZone = cotTz
        return sdf.format(millis)
    }

    fun formatCotFromUtcIso(isoUtc: String): String = try {
        formatCotDisplay(parseUtcMillis(isoUtc))
    } catch (_: Exception) {
        isoUtc
    }

    fun formatCotTimeOnlyFromUtcIso(isoUtc: String): String = try {
        formatCotTimeOnly12h(parseUtcMillis(isoUtc))
    } catch (_: Exception) {
        ""
    }

    fun formatNyseDisplay(millis: Long): String {
        val sdf = SimpleDateFormat("HH:mm z", Locale.US)
        sdf.timeZone = nyTz
        return sdf.format(millis)
    }

    fun cotMillis(year: Int, month1Based: Int, day: Int, hour: Int, minute: Int): Long {
        val cal = Calendar.getInstance(cotTz)
        cal.set(Calendar.YEAR, year)
        cal.set(Calendar.MONTH, month1Based - 1)
        cal.set(Calendar.DAY_OF_MONTH, day)
        cal.set(Calendar.HOUR_OF_DAY, hour)
        cal.set(Calendar.MINUTE, minute)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }

    /**
     * Evaluates operational intraday windows strictly according to Juan's v354/v355 rules:
     * - Morning COT: 05:00 to 11:45 (11:45 excluded).
     * - Afternoon: last 30 official minutes of full NYSE session (15:30–16:00 ET, end excluded).
     * - Tokio nocturnal: PAUSED / standby (not deleted).
     * - Dec 24: NYSE early close 13:00 ET / 13:00 COT (std), XTB non-crypto general cutoff 14:00 COT.
     * - Dec 31: annual liquidity cutoff; Block B restricted outside verified window.
     * - Dec 25 & Jan 1: holiday closure for London/NYSE windows.
     */
    fun evaluateAt(epochMillis: Long): SessionEvaluation {
        val cotCal = Calendar.getInstance(cotTz).apply { timeInMillis = epochMillis }
        val nyCal = Calendar.getInstance(nyTz).apply { timeInMillis = epochMillis }

        val cotMonth = cotCal.get(Calendar.MONTH) + 1
        val cotDay = cotCal.get(Calendar.DAY_OF_MONTH)
        val cotDayOfWeek = cotCal.get(Calendar.DAY_OF_WEEK)
        val cotMinuteOfDay = cotCal.get(Calendar.HOUR_OF_DAY) * 60 + cotCal.get(Calendar.MINUTE)

        val nyMinuteOfDay = nyCal.get(Calendar.HOUR_OF_DAY) * 60 + nyCal.get(Calendar.MINUTE)

        val isWeekend = cotDayOfWeek == Calendar.SATURDAY || cotDayOfWeek == Calendar.SUNDAY
        val isHoliday = (cotMonth == 12 && cotDay == 25) || (cotMonth == 1 && cotDay == 1)
        val isDec24 = cotMonth == 12 && cotDay == 24
        val isDec31 = cotMonth == 12 && cotDay == 31

        val morningOpen = !isWeekend && !isHoliday && cotMinuteOfDay in (5 * 60) until (11 * 60 + 45)

        // NYSE official regular close is 16:00 ET (960 min); last 30 min = [930, 960).
        // On Dec 24 early close (13:00 ET / 780 min), there is NO full-session afternoon window.
        val nyseFullAfternoonOpen = !isWeekend && !isHoliday && !isDec24 &&
            nyMinuteOfDay in (15 * 60 + 30) until (16 * 60)

        val isTokioNightBand = cotMinuteOfDay >= 19 * 60 || cotMinuteOfDay < 2 * 60

        val exceptionNote: String? = when {
            isHoliday -> "Festivo internacional (25 dic / 1 ene): Londres/NYSE cerrados."
            isDec24 && cotMinuteOfDay >= 13 * 60 ->
                "Excepción 24 dic: cierre anticipado NYSE (13:00 COT) y corte general no-cripto XTB (14:00 COT)."
            isDec24 -> "Excepción 24 dic: media rueda NYSE; franja vespertina deshabilitada."
            isDec31 && cotMinuteOfDay >= 16 * 60 ->
                "Excepción 31 dic: corte anual de liquidez Bloque B (cierre general XTB 17:00 COT)."
            isDec31 -> "Excepción 31 dic: vigilancia estricta de liquidez antes de cierre anual."
            isTokioNightBand -> "Tokio nocturno en pausa (standby): captura/lab permitidos, sin avisos."
            else -> null
        }

        val tradState: GovernanceState
        val cryptoState: GovernanceState
        val reason: String
        val sessionName: String

        when {
            isHoliday -> {
                tradState = GovernanceState.BLOQUEA
                cryptoState = GovernanceState.SOLO_LABORATORIO
                reason = "HOLIDAY_CLOSED"
                sessionName = "Festivo · Solo laboratorio cripto"
            }
            isDec24 && cotMinuteOfDay >= 13 * 60 -> {
                tradState = GovernanceState.BLOQUEA
                cryptoState = GovernanceState.SOLO_LABORATORIO
                reason = "DEC24_EARLY_CLOSE"
                sessionName = "Excepción 24 dic · Cierre anticipado"
            }
            isDec31 && cotMinuteOfDay >= 16 * 60 -> {
                tradState = GovernanceState.BLOQUEA
                cryptoState = GovernanceState.SOLO_LABORATORIO
                reason = "DEC31_ANNUAL_CUTOFF"
                sessionName = "Excepción 31 dic · Corte anual"
            }
            isWeekend -> {
                tradState = GovernanceState.BLOQUEA
                cryptoState = GovernanceState.SOLO_LABORATORIO
                reason = "WEEKEND_OUTSIDE_SESSION"
                sessionName = "Fin de semana · Bloque B cerrado"
            }
            morningOpen -> {
                tradState = GovernanceState.SOLO_LABORATORIO // Staging read-only never emits live push
                cryptoState = GovernanceState.SOLO_LABORATORIO
                reason = "OK_MORNING_COT"
                sessionName = "Franja matinal COT (05:00–11:45)"
            }
            nyseFullAfternoonOpen -> {
                tradState = GovernanceState.SOLO_LABORATORIO
                cryptoState = GovernanceState.SOLO_LABORATORIO
                reason = "OK_NYSE_CLOSE_WINDOW"
                sessionName = "Franja vespertina NYSE (últimos 30 min)"
            }
            isTokioNightBand -> {
                tradState = GovernanceState.BLOQUEA
                cryptoState = GovernanceState.BLOQUEA
                reason = "OUTSIDE_WINDOW_TOKIO_PAUSED"
                sessionName = "Fuera de franja · Tokio en pausa"
            }
            else -> {
                tradState = GovernanceState.BLOQUEA
                cryptoState = GovernanceState.BLOQUEA
                reason = "OUTSIDE_SESSION_WINDOW"
                sessionName = "Fuera de franja operativa COT"
            }
        }

        return SessionEvaluation(
            cotDisplay = formatCotDisplay(epochMillis),
            nyseDisplay = formatNyseDisplay(epochMillis),
            sessionLabel = sessionName,
            morningWindowOpen = morningOpen,
            afternoonNyseWindowOpen = nyseFullAfternoonOpen,
            isHolidayOrReduced = isHoliday || isDec24 || isDec31,
            exceptionNote = exceptionNote,
            tradBlockState = tradState,
            cryptoBlockState = cryptoState,
            reasonCode = reason
        )
    }
}
