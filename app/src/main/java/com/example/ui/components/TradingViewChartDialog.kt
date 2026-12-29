package com.example.ui.components

import android.annotation.SuppressLint
import android.content.Intent
import android.net.Uri
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.ShowChart
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.ChartAnnotation
import com.example.data.MarketBar
import com.example.data.SignalDirection
import com.example.domain.InstrumentCatalog

/**
 * Maps internal Radar Pro symbols to official TradingView ticker identifiers and web URLs.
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

    fun toTradingViewSymbol(symbol: String): String {
        val clean = symbol.trim().uppercase()
        explicitMap[clean]?.let { return it }
        if (clean.contains("/")) {
            val base = clean.substringBefore("/")
            val quote = clean.substringAfter("/")
            return if (base in setOf("BTC", "ETH", "SOL", "XRP", "BNB", "ADA", "DOGE", "AVAX", "LINK", "DOT", "LTC", "NEAR", "UNI", "ZEC")) {
                "BINANCE:${base}USDT"
            } else {
                "FX:$base$quote"
            }
        }
        return "NASDAQ:$clean"
    }

    fun externalChartUrl(symbol: String): String {
        val tvSym = toTradingViewSymbol(symbol)
        return "https://es.tradingview.com/chart/?symbol=${Uri.encode(tvSym)}"
    }
}

/**
 * Full-screen interactive TradingView Advanced Real-Time Chart Dialog using TradingView's official
 * embed-widget-advanced-chart.js plus an instant external TradingView App/Browser launcher button.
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
    val externalUrl = remember(symbol) { TradingViewSymbolMapper.externalChartUrl(symbol) }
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
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .testTag("tradingview_fullscreen_dialog"),
            color = MaterialTheme.colorScheme.background
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Header bar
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
                                text = "$tvSymbol · Interactiva en vivo · Zoom y dibujo",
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

                // Timeframe selector pills + direct external TradingView app/web fallback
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
                        onClick = {
                            runCatching {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(externalUrl)))
                            }
                        },
                        modifier = Modifier.testTag("btn_open_tradingview_external")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text("Abrir en App / Web", style = MaterialTheme.typography.labelSmall)
                    }
                }

                // Embedded Interactive TradingView WebView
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
 * Reusable Full-Screen Modal Dialog for enlarging ANY graph/chart/calendar in the entire app
 * (Resultados, Volatilidad, Calendario 30 días, Planes de Inversión, Proyección, Curva en vivo).
 */
@Composable
fun ExpandableVisualDialog(
    title: String,
    subtitle: String,
    onDismiss: () -> Unit,
    onOpenTradingView: (() -> Unit)? = null,
    content: @Composable () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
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
                    .verticalScroll(rememberScrollState())
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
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
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Column {
                            Text(
                                text = title,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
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
                if (onOpenTradingView != null) {
                    Button(
                        onClick = onOpenTradingView,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.ShowChart, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Abrir también en TradingView en vivo")
                    }
                }
                content()
            }
        }
    }
}

/**
 * Full-screen Expandable Native Chart Dialog with zoom presets (Última hora / 4 horas / Todo el día),
 * prominent red/black Alert Point overlay + drawdown/profit zones + direct 1-tap switch to TradingView.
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
    val symbol = bars.firstOrNull()?.symbol ?: "ACTIVO"
    val title = remember(symbol) { InstrumentCatalog.displayName(symbol) }
    var rangeMode by remember { mutableStateOf(0) } // 0 = Todo el día, 1 = Últimas 4h, 2 = Última 1h
    val visibleBars = remember(bars, rangeMode) {
        when (rangeMode) {
            2 -> bars.takeLast(minOf(bars.size, 18))
            1 -> bars.takeLast(minOf(bars.size, 56))
            else -> bars
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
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
                    .verticalScroll(rememberScrollState())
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
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Column {
                            Text(
                                text = "Gráfica ampliada · $title",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onBackground,
                                maxLines = 1
                            )
                            Text(
                                text = "${visibleBars.size} velas visibles · Círculo rojo/negro = punto exacto del aviso",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("btn_close_expanded_chart")
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = "Cerrar gráfica ampliada")
                    }
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    listOf(
                        0 to "Todo el día (${bars.size} velas)",
                        1 to "Últimas 4h",
                        2 to "Última 1h (zoom)"
                    ).forEach { (idx, label) ->
                        FilterChip(
                            selected = rangeMode == idx,
                            onClick = { rangeMode = idx },
                            label = { Text(label, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                    Surface(
                        onClick = onOpenTradingView,
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ShowChart,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = "Abrir TradingView",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }

                // Enlarged Projection & Alert-Point/Drawdown/Profit Curve right at top when alert exists
                if (visibleBars.size >= 4 && annotation.entryRefPrice > 0.0) {
                    ScientificProjectionCanvasCard(
                        bars = visibleBars,
                        direction = direction,
                        entryPrice = annotation.entryRefPrice,
                        takeProfitPrice = takeProfitPrice,
                        invalidationPrice = annotation.invalidationPrice.takeIf { it > 0.0 },
                        alertTimeUtc = alertTimeUtc,
                        chartHeightDp = 300
                    )
                }

                CandlestickChart(
                    bars = visibleBars,
                    annotation = annotation,
                    takeProfitPrice = takeProfitPrice,
                    engineId = engineId,
                    expandedMode = true
                )
            }
        }
    }
}
