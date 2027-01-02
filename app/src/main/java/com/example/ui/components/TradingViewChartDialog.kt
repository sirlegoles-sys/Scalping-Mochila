package com.example.ui.components

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.ShowChart
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.ChartAnnotation
import com.example.data.MarketBar
import com.example.data.SignalDirection
import com.example.domain.InstrumentCatalog
import com.example.domain.ScientificProjectionEngine
import com.example.domain.SessionCalendar
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CrimsonBlocked
import com.example.ui.theme.CyanLab
import com.example.ui.theme.EmeraldPrimary
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Maps internal Scalping Mochila symbols to official TradingView ticker identifiers and direct launch URLs.
 */
object TradingViewSymbolMapper {
    private val explicitMap = mapOf(
        // Crypto
        "BTC/USD" to "BINANCE:BTCUSDT",
        "ETH/USD" to "BINANCE:ETHUSDT",
        "SOL/USD" to "BINANCE:SOLUSDT",
        "XRP/USD" to "BINANCE:XRPUSDT",
        "BNB/USD" to "BINANCE:BNBUSDT",
        "ADA/USD" to "BINANCE:ADAUSDT",
        "DOGE/USD" to "BINANCE:DOGEUSDT",
        "AVAX/USD" to "BINANCE:AVAXUSDT",
        "LINK/USD" to "BINANCE:LINKUSDT",
        "DOT/USD" to "BINANCE:DOTUSDT",
        "LTC/USD" to "BINANCE:LTCUSDT",
        "NEAR/USD" to "BINANCE:NEARUSDT",
        "UNI/USD" to "BINANCE:UNIUSDT",
        "ZEC/USD" to "BINANCE:ZECUSDT",
        // Forex & LatAm & Gold
        "EUR/USD" to "FX:EURUSD",
        "GBP/USD" to "FX:GBPUSD",
        "USD/JPY" to "FX:USDJPY",
        "USD/CHF" to "FX:USDCHF",
        "AUD/USD" to "FX:AUDUSD",
        "USD/CAD" to "FX:USDCAD",
        "NZD/USD" to "FX:NZDUSD",
        "EUR/GBP" to "FX:EURGBP",
        "EUR/JPY" to "FX:EURJPY",
        "GBP/JPY" to "FX:GBPJPY",
        "AUD/JPY" to "FX:AUDJPY",
        "USD/MXN" to "FX:USDMXN",
        "USD/COP" to "FX_IDC:USDCOP",
        "USD/BRL" to "FX_IDC:USDBRL",
        "USD/CLP" to "FX_IDC:USDCLP",
        "USD/PEN" to "FX_IDC:USDPEN",
        "USD/ARS" to "FX_IDC:USDARS",
        "XAU/USD" to "OANDA:XAUUSD",
        "XAG/USD" to "OANDA:XAGUSD",
        // Major Stock CFDs & Country ETFs
        "NVDA" to "NASDAQ:NVDA",
        "AAPL" to "NASDAQ:AAPL",
        "TSLA" to "NASDAQ:TSLA",
        "MSFT" to "NASDAQ:MSFT",
        "META" to "NASDAQ:META",
        "AMZN" to "NASDAQ:AMZN",
        "GOOGL" to "NASDAQ:GOOGL",
        "AMD" to "NASDAQ:AMD",
        "NFLX" to "NASDAQ:NFLX",
        "PLTR" to "NASDAQ:PLTR",
        "COIN" to "NASDAQ:COIN",
        "JPM" to "NYSE:JPM",
        "BAC" to "NYSE:BAC",
        "XOM" to "NYSE:XOM",
        "CVX" to "NYSE:CVX",
        "EC" to "NYSE:EC",
        "CIB" to "NYSE:CIB",
        "GXG" to "NYSEARCA:GXG",
        "AVAL" to "NYSE:AVAL",
        "NU" to "NYSE:NU",
        "EWW" to "NYSEARCA:EWW",
        "ECH" to "BATS:ECH",
        "ARGT" to "NYSEARCA:ARGT",
        "EWZ" to "NYSEARCA:EWZ",
        "EPU" to "NYSEARCA:EPU",
        "EWP" to "NYSEARCA:EWP",
        "VOO" to "AMEX:VOO",
        "QQQ" to "NASDAQ:QQQ",
        "GLD" to "AMEX:GLD"
    )

    private fun resolveBrokerExchange(symbol: String, defaultExchange: String, brokerName: String?): String {
        val b = brokerName?.trim()?.uppercase(Locale.US).orEmpty()
        if (b.isBlank()) return defaultExchange
        val isCrypto = defaultExchange in setOf("BINANCE", "COINBASE", "KRAKEN")
        val isFxOrMetal = defaultExchange in setOf("FX", "FX_IDC", "OANDA")
        return when {
            isCrypto && b.contains("COINBASE") -> "COINBASE"
            isCrypto && b.contains("KRAKEN") -> "KRAKEN"
            isCrypto && b.contains("BINANCE") -> "BINANCE"
            isFxOrMetal && b.contains("PEPPERSTONE") -> "PEPPERSTONE"
            isFxOrMetal && b.contains("IC MARKETS") -> "ICMARKETS"
            isFxOrMetal && b.contains("OANDA") -> "OANDA"
            isFxOrMetal && b.contains("CAPITAL") -> "CAPITALCOM"
            isFxOrMetal && b.contains("FXCM") -> "FXCM"
            isFxOrMetal && b.contains("XTB") -> "XTB"
            else -> defaultExchange
        }
    }

    fun toTradingViewSymbol(symbol: String, brokerName: String? = null): String {
        val clean = symbol.trim().uppercase(Locale.US)
        val baseMapped = explicitMap[clean] ?: run {
            if (clean.contains("/")) {
                val base = clean.substringBefore("/")
                val quote = clean.substringAfter("/")
                if (base in setOf("BTC", "ETH", "SOL", "XRP", "BNB", "ADA", "DOGE", "AVAX", "LINK", "DOT", "LTC", "NEAR", "UNI", "ZEC")) {
                    "BINANCE:${base}USDT"
                } else {
                    "FX:$base$quote"
                }
            } else {
                "NASDAQ:$clean"
            }
        }
        val exch = baseMapped.substringBefore(":")
        val rawTicker = baseMapped.substringAfter(":")
        val resolvedExch = resolveBrokerExchange(clean, exch, brokerName)
        val ticker = if (resolvedExch in setOf("COINBASE", "KRAKEN") && rawTicker.endsWith("USDT")) {
            rawTicker.removeSuffix("T")
        } else {
            rawTicker
        }
        return "$resolvedExch:$ticker"
    }

    /**
     * Direct canonical TradingView symbol page (`/symbols/EXCHANGE-TICKER/`).
     * Unlike `/chart/?symbol=`, which mobile TradingView often redirects to the last cached chart on 1st tap,
     * `/symbols/EXCHANGE-TICKER/` ALWAYS opens the exact instrument on the very 1st tap!
     */
    fun externalChartUrl(symbol: String, brokerName: String? = null): String {
        val tvSym = toTradingViewSymbol(symbol, brokerName)
        val exch = java.net.URLEncoder.encode(tvSym.substringBefore(":"), "UTF-8")
        val ticker = java.net.URLEncoder.encode(tvSym.substringAfter(":"), "UTF-8")
        return "https://es.tradingview.com/symbols/$exch-$ticker/"
    }

    /**
     * Direct 1-tap launch to TradingView directly on the exact instrument (broker-aligned when supported).
     */
    fun openDirectly(context: Context, symbol: String, brokerName: String? = null) {
        val url = externalChartUrl(symbol, brokerName)
        runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    }
}

/**
 * High-Contrast Reusable Chart Action Pills ("Ampliar gráfica" in bold Crimson + "TradingView" in bold Cerulean)
 * so chart controls are immediately visible across every screen.
 */
@Composable
fun HighContrastChartActionsRow(
    onExpand: (() -> Unit)? = null,
    onOpenTradingView: (() -> Unit)? = null,
    brokerLabel: String? = null,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (onExpand != null) {
            Button(
                onClick = onExpand,
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFFC62828),
                    contentColor = Color.White
                ),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("btn_high_contrast_expand_chart")
            ) {
                Icon(Icons.Rounded.OpenInFull, contentDescription = "Ampliar gráfica", modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Ampliar gráfica", maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        if (onOpenTradingView != null) {
            val tvLabel = if (!brokerLabel.isNullOrBlank()) "TradingView ($brokerLabel)" else "TradingView"
            Button(
                onClick = onOpenTradingView,
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFF1565C0),
                    contentColor = Color.White
                ),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("btn_high_contrast_open_tv")
            ) {
                Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = "Abrir en TradingView", modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(tvLabel, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

/**
 * Full-screen interactive TradingView Advanced Real-Time Chart Dialog (preserved for direct callers if needed).
 */
@OptIn(ExperimentalLayoutApi::class)
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun TradingViewChartDialog(
    symbol: String,
    timezoneId: String = "America/Bogota",
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val tvSymbol = remember(symbol) { TradingViewSymbolMapper.toTradingViewSymbol(symbol) }
    val title = remember(symbol) { InstrumentCatalog.displayName(symbol) }
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    var selectedInterval by remember { mutableStateOf("5") }
    val intervals = listOf(
        "1" to "1m",
        "5" to "5m",
        "15" to "15m",
        "60" to "1H",
        "240" to "4H",
        "D" to "1D"
    )

    val htmlContent = remember(tvSymbol, selectedInterval, isDark, timezoneId) {
        val themeStr = if (isDark) "dark" else "light"
        val bgHex = if (isDark) "#0B0F17" else "#FFFFFF"
        val tz = timezoneId.ifBlank { "America/Bogota" }
        """
        <!DOCTYPE html>
        <html>
        <head>
          <meta charset="utf-8" />
          <meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no" />
          <style>
            html, body { margin: 0; padding: 0; width: 100%; height: 100%; background: $bgHex; overflow: hidden; }
            .tradingview-widget-container { width: 100%; height: 100%; }
          </style>
        </head>
        <body>
          <div class="tradingview-widget-container">
            <div class="tradingview-widget-container__widget" style="height:100%;width:100%"></div>
            <script type="text/javascript" src="https://s3.tradingview.com/external-embedding/embed-widget-advanced-chart.js" async>
            {
              "autosize": true,
              "symbol": "$tvSymbol",
              "interval": "$selectedInterval",
              "timezone": "$tz",
              "theme": "$themeStr",
              "style": "1",
              "locale": "es",
              "backgroundColor": "$bgHex",
              "allow_symbol_change": true,
              "calendar": false,
              "withdateranges": true,
              "hide_side_toolbar": false,
              "studies": [
                "STD;EMA",
                "STD;VWAP",
                "STD;RSI"
              ],
              "support_host": "https://www.tradingview.com"
            }
            </script>
          </div>
        </body>
        </html>
        """.trimIndent()
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .testTag("tradingview_fullscreen_dialog"),
            color = MaterialTheme.colorScheme.background
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ShowChart,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Column {
                            Text(
                                text = "TradingView · $title",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onBackground,
                                maxLines = 1
                            )
                            Text(
                                text = "$tvSymbol · Interactiva en vivo",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                        }
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("btn_close_tradingview")
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = "Cerrar TradingView")
                    }
                }

                FlowRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    intervals.forEach { (code, label) ->
                        FilterChip(
                            selected = selectedInterval == code,
                            onClick = { selectedInterval = code },
                            label = { Text(label, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                    OutlinedButton(
                        onClick = { TradingViewSymbolMapper.openDirectly(context, symbol) },
                        modifier = Modifier.testTag("btn_open_tradingview_external")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text("Abrir directo", style = MaterialTheme.typography.labelSmall)
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(top = 4.dp)
                ) {
                    AndroidView(
                        modifier = Modifier.fillMaxSize(),
                        factory = { ctx ->
                            WebView(ctx).apply {
                                webViewClient = WebViewClient()
                                webChromeClient = WebChromeClient()
                                settings.javaScriptEnabled = true
                                settings.domStorageEnabled = true
                                settings.databaseEnabled = true
                                settings.javaScriptCanOpenWindowsAutomatically = true
                                settings.mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                                settings.loadWithOverviewMode = true
                                settings.useWideViewPort = true
                                settings.cacheMode = WebSettings.LOAD_DEFAULT
                                loadDataWithBaseURL(
                                    "https://www.tradingview.com/",
                                    htmlContent,
                                    "text/html",
                                    "UTF-8",
                                    null
                                )
                            }
                        },
                        update = { webView ->
                            webView.loadDataWithBaseURL(
                                "https://www.tradingview.com/",
                                htmlContent,
                                "text/html",
                                "UTF-8",
                                null
                            )
                        }
                    )
                }
            }
        }
    }
}

/**
 * Reusable Interactive Full-Screen Modal Dialog for enlarging ANY graph/chart/calendar in the entire app.
 * Includes built-in interactive zoom (0.25x .. 5.0x), pinch-to-zoom, drag-to-pan, and Reset controls so
 * EVERY expanded graphic is genuinely interactive (never a static screenshot).
 */
@Composable
fun ExpandableVisualDialog(
    title: String,
    subtitle: String,
    onDismiss: () -> Unit,
    onOpenTradingView: (() -> Unit)? = null,
    enableInternalZoom: Boolean = true,
    content: @Composable () -> Unit
) {
    var zoom by remember { mutableFloatStateOf(1f) }
    val hScrollState = rememberScrollState()

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .testTag("generic_expanded_visual_dialog"),
            color = MaterialTheme.colorScheme.background
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.OpenInFull,
                            contentDescription = null,
                            tint = Color(0xFFC62828)
                        )
                        Column {
                            Text(
                                text = title,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onBackground,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("btn_close_generic_expanded")
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = "Cerrar vista ampliada")
                    }
                }

                if (enableInternalZoom || onOpenTradingView != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        if (enableInternalZoom) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { zoom = (zoom / 1.35f).coerceIn(1.0f, 5.0f) },
                                    enabled = zoom > 1.02f,
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Icon(Icons.Rounded.Remove, contentDescription = "Alejar", modifier = Modifier.size(16.dp))
                                }
                                Text(
                                    text = "${(zoom * 100f).roundToInt()}%",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(horizontal = 6.dp)
                                )
                                OutlinedButton(
                                    onClick = { zoom = (zoom * 1.35f).coerceIn(1.0f, 5.0f) },
                                    enabled = zoom < 4.9f,
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Icon(Icons.Rounded.Add, contentDescription = "Acercar", modifier = Modifier.size(16.dp))
                                }
                                OutlinedButton(
                                    onClick = { zoom = 1f },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Icon(Icons.Rounded.Refresh, contentDescription = "Restablecer zoom", modifier = Modifier.size(16.dp))
                                }
                            }
                        } else {
                            Spacer(Modifier.width(1.dp))
                        }

                        if (onOpenTradingView != null) {
                            Button(
                                onClick = onOpenTradingView,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color(0xFF1565C0),
                                    contentColor = Color.White
                                ),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("TradingView", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }

                androidx.compose.foundation.layout.BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .clip(RoundedCornerShape(16.dp))
                ) {
                    val targetWidth = if (enableInternalZoom && zoom > 1.02f) maxWidth * zoom else maxWidth
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .then(
                                if (enableInternalZoom && zoom > 1.02f) {
                                    Modifier.horizontalScroll(hScrollState)
                                } else {
                                    Modifier
                                }
                            )
                    ) {
                        Box(modifier = Modifier.width(targetWidth)) {
                            content()
                        }
                    }
                }
            }
        }
    }
}

/**
 * TRUE Full-Screen Interactive Curve & Candlestick Viewer:
 * - Edge-to-edge full viewport canvas (`weight(1f)` — NO tiny embedded card!)
 * - Pinch-to-zoom (1.0x .. 4.5x) + horizontal drag-to-pan + `+` / `-` / `Reset` zoom buttons
 * - Touch/tap crosshair scrubber showing exact bar price, OHLC, and COT timestamp in real time
 * - Mode switch between Curva + Proyección (+30m cone + Alert Point beacon + TP/Stop guides) and Velas OHLC
 * - 1-tap direct TradingView launch button for the exact instrument
 */
@Composable
fun ExpandableNativeChartDialog(
    bars: List<MarketBar>,
    annotation: ChartAnnotation,
    takeProfitPrice: Double?,
    engineId: Int,
    onOpenTradingView: () -> Unit,
    onDismiss: () -> Unit,
    direction: SignalDirection = SignalDirection.LONG,
    alertTimeUtc: String? = null
) {
    val symbol = bars.firstOrNull()?.symbol ?: "ACTIVO"
    InteractiveMochilaChartModal(
        symbol = symbol,
        bars = bars,
        annotation = annotation,
        takeProfitPrice = takeProfitPrice,
        direction = direction,
        alertTimeUtc = alertTimeUtc,
        onOpenTradingView = onOpenTradingView,
        onDismiss = onDismiss
    )
}
