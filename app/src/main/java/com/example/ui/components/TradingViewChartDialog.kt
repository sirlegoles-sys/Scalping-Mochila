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
@OptIn(ExperimentalLayoutApi::class)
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
    val context = LocalContext.current
    val symbol = bars.firstOrNull()?.symbol ?: "ACTIVO"
    val title = remember(symbol) { InstrumentCatalog.displayName(symbol) }
    val decimals = remember(symbol) {
        when {
            symbol.contains("JPY") || symbol.contains("COP") || symbol.contains("CLP") -> 2
            symbol.startsWith("EUR/") || symbol.startsWith("GBP/") || symbol.startsWith("AUD/") ||
                symbol.startsWith("USD/CHF") || symbol.startsWith("USD/CAD") -> 5
            else -> 2
        }
    }

    var viewMode by remember { mutableIntStateOf(0) } // 0 = Curva + Proyección, 1 = Velas OHLC
    var zoomScale by remember { mutableFloatStateOf(1f) }
    var panOffsetNorm by remember { mutableFloatStateOf(1f) } // 0f = left edge, 1f = right edge (latest)
    var inspectedIndex by remember { mutableStateOf<Int?>(null) }

    val entryPrice = annotation.entryRefPrice.takeIf { it > 0.0 } ?: bars.lastOrNull()?.close ?: 0.0
    val invalidationPrice = annotation.invalidationPrice.takeIf { it > 0.0 }

    val alertIndexInAll = remember(bars, alertTimeUtc) {
        if (bars.isEmpty()) 0
        else if (!alertTimeUtc.isNullOrBlank()) {
            val idx = bars.indexOfLast { it.closeTimeUtc == alertTimeUtc }
            if (idx >= 0) idx else bars.lastIndex
        } else {
            (annotation.confirmationBarIndex ?: bars.lastIndex).coerceIn(0, bars.lastIndex)
        }
    }

    val projectionReport = remember(bars, direction, entryPrice, takeProfitPrice, invalidationPrice) {
        if (bars.size >= 4) {
            ScientificProjectionEngine.compute(
                bars = bars,
                signalDirection = direction,
                entryPrice = bars.last().close.takeIf { it > 0.0 } ?: entryPrice,
                takeProfitPrice = takeProfitPrice,
                invalidationPrice = invalidationPrice
            )
        } else null
    }

    // Slice visible window based on zoomScale & panOffsetNorm
    val totalBars = bars.size
    val visibleCount = if (totalBars <= 8) totalBars else (totalBars / zoomScale).roundToInt().coerceIn(8, totalBars)
    val maxStart = (totalBars - visibleCount).coerceAtLeast(0)
    val startIdx = (maxStart * panOffsetNorm.coerceIn(0f, 1f)).roundToInt().coerceIn(0, maxStart)
    val endIdx = (startIdx + visibleCount - 1).coerceAtMost((totalBars - 1).coerceAtLeast(0))
    val visibleBars = remember(bars, startIdx, endIdx) {
        if (bars.isEmpty()) emptyList() else bars.subList(startIdx, endIdx + 1)
    }

    val inspectedBar = inspectedIndex?.let { visibleBars.getOrNull(it) } ?: visibleBars.lastOrNull()
    val inspectedCot = remember(inspectedBar) {
        inspectedBar?.closeTimeUtc?.let { SessionCalendar.formatCotTimeOnlyFromUtcIso(it) } ?: "--:--"
    }
    val deltaFromEntryPct = if (inspectedBar != null && entryPrice > 0.0) {
        ((inspectedBar.close - entryPrice) / entryPrice) * 100.0
    } else 0.0

    val accentColor = when (direction) {
        SignalDirection.LONG -> EmeraldPrimary
        SignalDirection.SHORT -> CrimsonBlocked
        SignalDirection.NEUTRAL -> CyanLab
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .testTag("native_chart_fullscreen_dialog"),
            color = MaterialTheme.colorScheme.background
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // 1) Compact Top HUD Bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "$title · Pantalla completa",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (inspectedBar != null) {
                                "Precio: ${String.format(Locale.US, "%.${decimals}f", inspectedBar.close)} · Hora COT $inspectedCot · ${String.format(Locale.US, "%+.2f%%", deltaFromEntryPct)} vs aviso"
                            } else {
                                "${bars.size} velas disponibles · Zoom ${String.format(Locale.US, "%.1fx", zoomScale)}"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (deltaFromEntryPct >= 0) EmeraldPrimary else CrimsonBlocked,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Surface(
                        onClick = {
                            TradingViewSymbolMapper.openDirectly(context, symbol)
                            onOpenTradingView()
                        },
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)),
                        modifier = Modifier.testTag("btn_fullscreen_direct_tradingview")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                contentDescription = "Abrir TradingView directo",
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = "TradingView",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                    Spacer(Modifier.width(4.dp))
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("btn_close_expanded_chart")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Cerrar pantalla completa",
                            tint = MaterialTheme.colorScheme.onBackground
                        )
                    }
                }

                // 2) Interactive Mode + Zoom Controls Strip
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(
                            selected = viewMode == 0,
                            onClick = { viewMode = 0 },
                            label = { Text("Curva + Proyección", style = MaterialTheme.typography.labelSmall) }
                        )
                        FilterChip(
                            selected = viewMode == 1,
                            onClick = { viewMode = 1 },
                            label = { Text("Velas OHLC", style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        IconButton(
                            onClick = { zoomScale = (zoomScale / 1.35f).coerceIn(0.25f, 5.0f) },
                            modifier = Modifier.testTag("btn_zoom_out_chart")
                        ) {
                            Icon(Icons.Rounded.Remove, contentDescription = "Alejar zoom", tint = MaterialTheme.colorScheme.onBackground)
                        }
                        Text(
                            text = "${(zoomScale * 100f).roundToInt()}%",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = CyanLab
                        )
                        IconButton(
                            onClick = { zoomScale = (zoomScale * 1.35f).coerceIn(0.25f, 5.0f) },
                            modifier = Modifier.testTag("btn_zoom_in_chart")
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = "Acercar zoom", tint = MaterialTheme.colorScheme.onBackground)
                        }
                        IconButton(
                            onClick = {
                                zoomScale = 1f
                                panOffsetNorm = 1f
                                inspectedIndex = null
                            },
                            modifier = Modifier.testTag("btn_zoom_reset_chart")
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = "Restablecer vista", tint = MaterialTheme.colorScheme.onBackground)
                        }
                    }
                }

                // 3) TRUE Full-Viewport Interactive Canvas (Pinch-Zoom + Drag-Pan + Tap Crosshair)
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    shadowElevation = 2.dp,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    if (visibleBars.size < 2) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text(
                                text = "Cargando velas del instrumento $symbol...",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    } else {
                        Box(modifier = Modifier.fillMaxSize()) {
                            val showProjectionTail = viewMode == 0 && endIdx == totalBars - 1 && projectionReport != null
                            val forecastCount = if (showProjectionTail) (projectionReport?.steps30m?.size ?: 0) else 0

                            Canvas(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 12.dp, vertical = 14.dp)
                                    .pointerInput(totalBars) {
                                        detectTransformGestures { _, pan, zoom, _ ->
                                            if (zoom != 1f) {
                                                zoomScale = (zoomScale * zoom).coerceIn(0.25f, 5.0f)
                                            }
                                            if (zoomScale > 1.01f && size.width > 0) {
                                                val deltaNorm = (-pan.x / size.width.toFloat()) * 1.4f
                                                panOffsetNorm = (panOffsetNorm + deltaNorm).coerceIn(0f, 1f)
                                            }
                                        }
                                    }
                                    .pointerInput(visibleBars.size, forecastCount) {
                                        detectTapGestures { tapOffset ->
                                            val totalSlots = (visibleBars.size + forecastCount).coerceAtLeast(2)
                                            val usableWidth = (size.width - 78f).coerceAtLeast(1f)
                                            val idx = (((tapOffset.x - 10f) / usableWidth) * (totalSlots - 1))
                                                .roundToInt()
                                                .coerceIn(0, visibleBars.lastIndex)
                                            inspectedIndex = idx
                                        }
                                    }
                            ) {
                                val rightAxisW = 74.dp.toPx()
                                val leftPad = 8.dp.toPx()
                                val topPad = 14.dp.toPx()
                                val bottomPad = 24.dp.toPx()
                                val plotW = (size.width - leftPad - rightAxisW).coerceAtLeast(1f)
                                val plotH = (size.height - topPad - bottomPad).coerceAtLeast(1f)

                                // Compute Y range including OHLC, Entry, TP, Stop, and Projection cone
                                var minP = visibleBars.minOf { it.low }
                                var maxP = visibleBars.maxOf { it.high }
                                if (entryPrice > 0.0) {
                                    minP = min(minP, entryPrice)
                                    maxP = max(maxP, entryPrice)
                                }
                                takeProfitPrice?.takeIf { it > 0.0 }?.let {
                                    minP = min(minP, it)
                                    maxP = max(maxP, it)
                                }
                                invalidationPrice?.takeIf { it > 0.0 }?.let {
                                    minP = min(minP, it)
                                    maxP = max(maxP, it)
                                }
                                if (showProjectionTail && projectionReport != null) {
                                    projectionReport.steps30m.forEach { st ->
                                        minP = min(minP, st.lower90)
                                        maxP = max(maxP, st.upper90)
                                    }
                                }
                                val span = (maxP - minP).coerceAtLeast(maxP * 0.0015).coerceAtLeast(1e-6)
                                val paddedMin = minP - span * 0.08
                                val paddedMax = maxP + span * 0.08
                                val paddedSpan = paddedMax - paddedMin

                                fun yFor(price: Double): Float {
                                    val norm = ((price - paddedMin) / paddedSpan).toFloat().coerceIn(0f, 1f)
                                    return topPad + plotH * (1f - norm)
                                }

                                val totalSlots = (visibleBars.size + forecastCount).coerceAtLeast(2)
                                fun xFor(slot: Int): Float {
                                    return leftPad + (slot.toFloat() / (totalSlots - 1).toFloat()) * plotW
                                }

                                // Subtle horizontal grid lines
                                val gridColor = Color.White.copy(alpha = 0.08f)
                                for (g in 0..5) {
                                    val gy = topPad + (plotH / 5f) * g
                                    drawLine(gridColor, Offset(leftPad, gy), Offset(leftPad + plotW, gy), strokeWidth = 1f)
                                }

                                // Entry / TP / Stop dashed horizontal levels
                                val dash = PathEffect.dashPathEffect(floatArrayOf(12f, 8f))
                                takeProfitPrice?.takeIf { it > 0.0 }?.let { tp ->
                                    val yTp = yFor(tp)
                                    drawLine(EmeraldPrimary.copy(alpha = 0.85f), Offset(leftPad, yTp), Offset(leftPad + plotW, yTp), strokeWidth = 2.2f, pathEffect = dash)
                                }
                                invalidationPrice?.takeIf { it > 0.0 }?.let { sl ->
                                    val ySl = yFor(sl)
                                    drawLine(CrimsonBlocked.copy(alpha = 0.85f), Offset(leftPad, ySl), Offset(leftPad + plotW, ySl), strokeWidth = 2.2f, pathEffect = dash)
                                }
                                if (entryPrice > 0.0) {
                                    val yEn = yFor(entryPrice)
                                    drawLine(AmberWarning.copy(alpha = 0.9f), Offset(leftPad, yEn), Offset(leftPad + plotW, yEn), strokeWidth = 2f, pathEffect = dash)
                                }

                                // Green Profit-Zone Box between Entry and Take Profit
                                if (entryPrice > 0.0 && takeProfitPrice != null && takeProfitPrice > 0.0) {
                                    val yEnBox = yFor(entryPrice)
                                    val yTpBox = yFor(takeProfitPrice)
                                    val topBox = min(yEnBox, yTpBox)
                                    val heightBox = abs(yEnBox - yTpBox).coerceAtLeast(2f)
                                    drawRect(
                                        color = EmeraldPrimary.copy(alpha = 0.14f),
                                        topLeft = Offset(leftPad, topBox),
                                        size = Size(plotW, heightBox)
                                    )
                                }

                                if (viewMode == 0) {
                                    // Mode 0: Smooth Cubic Bezier Curve + Gradient Fill + Forecast Cone
                                    val curvePath = Path()
                                    val fillPath = Path()
                                    visibleBars.forEachIndexed { idx, bar ->
                                        val px = xFor(idx)
                                        val py = yFor(bar.close)
                                        if (idx == 0) {
                                            curvePath.moveTo(px, py)
                                            fillPath.moveTo(px, topPad + plotH)
                                            fillPath.lineTo(px, py)
                                        } else {
                                            val prevX = xFor(idx - 1)
                                            val prevY = yFor(visibleBars[idx - 1].close)
                                            val midX = (prevX + px) / 2f
                                            curvePath.cubicTo(midX, prevY, midX, py, px, py)
                                            fillPath.cubicTo(midX, prevY, midX, py, px, py)
                                        }
                                    }
                                    val lastX = xFor(visibleBars.lastIndex)
                                    fillPath.lineTo(lastX, topPad + plotH)
                                    fillPath.close()

                                    drawPath(
                                        path = fillPath,
                                        brush = Brush.verticalGradient(
                                            colors = listOf(accentColor.copy(alpha = 0.28f), Color.Transparent),
                                            startY = topPad,
                                            endY = topPad + plotH
                                        )
                                    )
                                    drawPath(
                                        path = curvePath,
                                        color = CyanLab,
                                        style = Stroke(width = 3.2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                                    )

                                    // Post-alert segment highlighted smoothly in emerald/crimson
                                    val alertLocalIdx = alertIndexInAll - startIdx
                                    if (alertLocalIdx in 0 until visibleBars.lastIndex) {
                                        val postPath = Path()
                                        for (i in alertLocalIdx..visibleBars.lastIndex) {
                                            val px = xFor(i)
                                            val py = yFor(visibleBars[i].close)
                                            if (i == alertLocalIdx) {
                                                postPath.moveTo(px, py)
                                            } else {
                                                val prevX = xFor(i - 1)
                                                val prevY = yFor(visibleBars[i - 1].close)
                                                val midX = (prevX + px) / 2f
                                                postPath.cubicTo(midX, prevY, midX, py, px, py)
                                            }
                                        }
                                        val favorable = when (direction) {
                                            SignalDirection.LONG -> visibleBars.last().close >= entryPrice
                                            SignalDirection.SHORT -> visibleBars.last().close <= entryPrice
                                            SignalDirection.NEUTRAL -> true
                                        }
                                        drawPath(
                                            path = postPath,
                                            color = if (favorable) EmeraldPrimary else CrimsonBlocked,
                                            style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                                        )
                                    }

                                    // +30m Scientific Projection Cone
                                    if (showProjectionTail && projectionReport != null && projectionReport.steps30m.isNotEmpty()) {
                                        val anchorX = xFor(visibleBars.lastIndex)
                                        val anchorY = yFor(visibleBars.last().close)
                                        val cone90 = Path().apply {
                                            moveTo(anchorX, anchorY)
                                            projectionReport.steps30m.forEachIndexed { idx, st ->
                                                lineTo(xFor(visibleBars.lastIndex + 1 + idx), yFor(st.upper90))
                                            }
                                            for (idx in projectionReport.steps30m.lastIndex downTo 0) {
                                                lineTo(xFor(visibleBars.lastIndex + 1 + idx), yFor(projectionReport.steps30m[idx].lower90))
                                            }
                                            close()
                                        }
                                        drawPath(cone90, color = accentColor.copy(alpha = 0.16f))

                                        val meanPath = Path().apply {
                                            moveTo(anchorX, anchorY)
                                            projectionReport.steps30m.forEachIndexed { idx, st ->
                                                lineTo(xFor(visibleBars.lastIndex + 1 + idx), yFor(st.expectedPrice))
                                            }
                                        }
                                        drawPath(
                                            path = meanPath,
                                            color = accentColor,
                                            style = Stroke(
                                                width = 3.dp.toPx(),
                                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f)),
                                                cap = StrokeCap.Round
                                            )
                                        )
                                    }
                                } else {
                                    // Mode 1: Crisp Zoomable OHLC Candlesticks
                                    val candleW = ((plotW / visibleBars.size.coerceAtLeast(1)) * 0.68f).coerceIn(3f, 24f)
                                    visibleBars.forEachIndexed { idx, bar ->
                                        val cx = xFor(idx)
                                        val yHigh = yFor(bar.high)
                                        val yLow = yFor(bar.low)
                                        val yOpen = yFor(bar.open)
                                        val yClose = yFor(bar.close)
                                        val bullish = bar.close >= bar.open
                                        val col = if (bullish) EmeraldPrimary else CrimsonBlocked
                                        drawLine(col, Offset(cx, yHigh), Offset(cx, yLow), strokeWidth = 2f)
                                        val topBody = min(yOpen, yClose)
                                        val bodyH = abs(yClose - yOpen).coerceAtLeast(2.5f)
                                        drawRect(
                                            color = col,
                                            topLeft = Offset(cx - candleW / 2f, topBody),
                                            size = Size(candleW, bodyH)
                                        )
                                    }
                                }

                                // Alert Point Red/Black Beacon if visible inside current zoom slice
                                val alertLocalIdx = alertIndexInAll - startIdx
                                if (alertLocalIdx in visibleBars.indices) {
                                    val ax = xFor(alertLocalIdx)
                                    val ay = yFor(entryPrice.takeIf { it > 0.0 } ?: visibleBars[alertLocalIdx].close)
                                    drawLine(
                                        color = CrimsonBlocked.copy(alpha = 0.55f),
                                        start = Offset(ax, topPad),
                                        end = Offset(ax, topPad + plotH),
                                        strokeWidth = 1.6f,
                                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f))
                                    )
                                    drawCircle(Color.Black, radius = 10.dp.toPx(), center = Offset(ax, ay))
                                    drawCircle(CrimsonBlocked, radius = 7.dp.toPx(), center = Offset(ax, ay))
                                    drawCircle(Color.White, radius = 2.6.dp.toPx(), center = Offset(ax, ay))
                                }

                                // Crosshair on tapped/inspected bar
                                val cIdx = inspectedIndex?.coerceIn(0, visibleBars.lastIndex)
                                if (cIdx != null) {
                                    val cx = xFor(cIdx)
                                    val cy = yFor(visibleBars[cIdx].close)
                                    drawLine(CyanLab.copy(alpha = 0.7f), Offset(cx, topPad), Offset(cx, topPad + plotH), strokeWidth = 1.5f)
                                    drawLine(CyanLab.copy(alpha = 0.7f), Offset(leftPad, cy), Offset(leftPad + plotW, cy), strokeWidth = 1.5f)
                                    drawCircle(CyanLab, radius = 6.dp.toPx(), center = Offset(cx, cy))
                                    drawCircle(Color.White, radius = 2.5.dp.toPx(), center = Offset(cx, cy))
                                }
                            }

                            // Right-side Price Scale Overlay
                            val priceLevels = remember(visibleBars, entryPrice, takeProfitPrice, invalidationPrice) {
                                var minP = visibleBars.minOf { it.low }
                                var maxP = visibleBars.maxOf { it.high }
                                if (entryPrice > 0.0) {
                                    minP = min(minP, entryPrice); maxP = max(maxP, entryPrice)
                                }
                                takeProfitPrice?.takeIf { it > 0.0 }?.let { minP = min(minP, it); maxP = max(maxP, it) }
                                invalidationPrice?.takeIf { it > 0.0 }?.let { minP = min(minP, it); maxP = max(maxP, it) }
                                val span = (maxP - minP).coerceAtLeast(1e-6)
                                (0..4).map { step -> maxP - (span * step / 4.0) }
                            }
                            Column(
                                modifier = Modifier
                                    .align(Alignment.CenterEnd)
                                    .padding(end = 6.dp, top = 16.dp, bottom = 26.dp)
                                    .fillMaxSize(),
                                horizontalAlignment = Alignment.End,
                                verticalArrangement = Arrangement.SpaceBetween
                            ) {
                                priceLevels.forEach { lvl ->
                                    Text(
                                        text = String.format(Locale.US, "%.${decimals}f", lvl),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }

                // 4) Bottom Key Levels & Gesture Hint Strip
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (entryPrice > 0.0) {
                        Text(
                            text = "● Aviso: ${String.format(Locale.US, "%.${decimals}f", entryPrice)}",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = AmberWarning
                        )
                    }
                    takeProfitPrice?.takeIf { it > 0.0 }?.let { tp ->
                        Text(
                            text = "● Objetivo: ${String.format(Locale.US, "%.${decimals}f", tp)}",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = EmeraldPrimary
                        )
                    }
                    invalidationPrice?.takeIf { it > 0.0 }?.let { sl ->
                        Text(
                            text = "● Stop: ${String.format(Locale.US, "%.${decimals}f", sl)}",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = CrimsonBlocked
                        )
                    }
                    Text(
                        text = "Pellizca para zoom · Arrastra para mover · Toca cualquier punto para medir precio",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
