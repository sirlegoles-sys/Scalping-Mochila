package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Newspaper
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.ShowChart
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.FormationAcademyEngine
import com.example.domain.FormationCatalog
import com.example.domain.FormationDiagramType
import com.example.domain.FormationGlossaryTerm
import com.example.domain.FormationIndicatorLesson
import com.example.domain.FormationStrategyLesson
import com.example.domain.GlossaryCategory
import com.example.domain.MacroRiskSnapshot
import com.example.domain.MasterclassLesson
import com.example.domain.NewsLearningArticle
import com.example.ui.components.SemanticPill
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberOnContainer
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CrimsonBlocked
import com.example.ui.theme.CrimsonContainer
import com.example.ui.theme.CrimsonOnContainer
import com.example.ui.theme.CyanContainer
import com.example.ui.theme.CyanLab
import com.example.ui.theme.CyanOnContainer
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldOnContainer
import com.example.ui.theme.EmeraldPrimary

private val DiagramVwapViolet = Color(0xFF9333EA)
private val DiagramEma50Pink = Color(0xFFEC4899)
private val DiagramPivotGold = Color(0xFFD97706)
private val DiagramAlmaIndigo = Color(0xFF6366F1)
private val DiagramBollingerBlue = Color(0xFF0284C7)

/**
 * Dedicated "Formación" Academy Screen:
 * - Tab 0 (Cátedra): Live-news educational micro-articles ("Aprende con las noticias de hoy") +
 *   6 Masterclass modules (Finance, Markets & Indices, Curve Reading, Statistics & Formulas,
 *   Physics & Quantum Probability, Practical Brokerage/Scalping).
 * - Tab 1 (Estrategias): All 25 active strategies (#1..#17 + INT-01..INT-09) explained from scratch.
 * - Tab 2 (Indicadores): All 13 technical indicators with Canvas diagrams & numeric examples.
 * - Tab 3 (Glosario): Searchable 40-term Financial, Scalping, Swing, Candlestick & Risk Dictionary.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FormacionScreen(
    onBack: () -> Unit,
    macroSnapshot: MacroRiskSnapshot? = null,
    onOpenAsset: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    var activeTab by remember { mutableIntStateOf(0) } // 0=Cátedra, 1=Estrategias, 2=Indicadores, 3=Glosario
    var searchQuery by remember { mutableStateOf("") }
    var catedraSubFilter by remember { mutableStateOf("TODO") } // TODO, NOTICIAS, CLASES
    var strategyGroupFilter by remember { mutableStateOf("TODAS") } // TODAS, BASE, INTERNET
    var indicatorCatFilter by remember { mutableStateOf("TODOS") }
    var glossaryCatFilter by remember { mutableStateOf<GlossaryCategory?>(null) }

    val normQuery = remember(searchQuery) { FormationCatalog.normalizeForSearch(searchQuery) }

    val allNewsArticles = remember(macroSnapshot) {
        FormationAcademyEngine.buildNewsEducationalArticles(macroSnapshot)
    }
    val filteredNewsArticles = remember(allNewsArticles, normQuery) {
        allNewsArticles.filter { art ->
            normQuery.isEmpty() || listOf(
                art.title, art.conceptExplained, art.marketReactionGuide, art.traderTakeaway,
                art.sourceHeadline.orEmpty(), art.relatedInstruments.joinToString(" ")
            ).any { FormationCatalog.normalizeForSearch(it).contains(normQuery) }
        }
    }
    val filteredMasterclasses = remember(normQuery) {
        FormationAcademyEngine.masterclassModules.filter { m ->
            normQuery.isEmpty() || listOf(
                m.numberLabel, m.perspectiveTag, m.title, m.subtitle, m.coreExplanation,
                m.formulasAndRules.joinToString(" "), m.realWorldExample, m.keyTakeaway
            ).any { FormationCatalog.normalizeForSearch(it).contains(normQuery) }
        }
    }

    val filteredStrategies = remember(normQuery, strategyGroupFilter) {
        FormationCatalog.strategies.filter { s ->
            val groupOk = strategyGroupFilter == "TODAS" || s.group == strategyGroupFilter
            val queryOk = normQuery.isEmpty() || listOf(
                s.code, s.title, s.styleTag, s.plainExplanation, s.howToEnterLong, s.howToEnterShort,
                s.concreteExample, s.indicatorsUsed.joinToString(" ")
            ).any { FormationCatalog.normalizeForSearch(it).contains(normQuery) }
            groupOk && queryOk
        }
    }

    val indicatorCategories = remember {
        listOf("TODOS") + FormationCatalog.indicators.map { it.category }.distinct()
    }
    val filteredIndicators = remember(normQuery, indicatorCatFilter) {
        FormationCatalog.indicators.filter { ind ->
            val catOk = indicatorCatFilter == "TODOS" || ind.category == indicatorCatFilter
            val queryOk = normQuery.isEmpty() || listOf(
                ind.code, ind.name, ind.category, ind.plainMeaning, ind.howToReadOnChart,
                ind.bullishSignal, ind.bearishSignal, ind.numericExample
            ).any { FormationCatalog.normalizeForSearch(it).contains(normQuery) }
            catOk && queryOk
        }
    }

    val filteredGlossary = remember(normQuery, glossaryCatFilter) {
        FormationCatalog.glossary.filter { g ->
            val catOk = glossaryCatFilter == null || g.category == glossaryCatFilter
            val queryOk = normQuery.isEmpty() || listOf(
                g.term, g.category.label, g.shortMeaning, g.plainExample
            ).any { FormationCatalog.normalizeForSearch(it).contains(normQuery) }
            catOk && queryOk
        }
    }

    Column(modifier = modifier.fillMaxSize().testTag("formacion_screen")) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("btn_back_formacion")) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver")
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Formación y Cátedra",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Clases, noticias explicadas, estadística, física, estrategias y glosario",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Icon(
                imageVector = Icons.Rounded.School,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(26.dp)
            )
        }

        // Universal Search Field across Cátedra, News lessons, Strategies, Indicators & Glossary
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp)
                .testTag("formacion_search_input"),
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = "Buscar") },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { searchQuery = "" }) {
                        Icon(Icons.Rounded.Close, contentDescription = "Limpiar búsqueda")
                    }
                }
            },
            placeholder = {
                Text(
                    "Busca: índice, inflación, cuántico, pivotes, EMA, R², stop loss...",
                    style = MaterialTheme.typography.bodySmall
                )
            }
        )

        // 4 Tabs (ScrollableTabRow so labels never wrap or clip on phones)
        ScrollableTabRow(selectedTabIndex = activeTab, edgePadding = 12.dp) {
            Tab(
                selected = activeTab == 0,
                onClick = { activeTab = 0 },
                modifier = Modifier.testTag("tab_formacion_catedra"),
                text = { Text("Cátedra y Noticias (${filteredMasterclasses.size + filteredNewsArticles.size})", maxLines = 1) }
            )
            Tab(
                selected = activeTab == 1,
                onClick = { activeTab = 1 },
                modifier = Modifier.testTag("tab_formacion_estrategias"),
                text = { Text("Estrategias (${filteredStrategies.size})", maxLines = 1) }
            )
            Tab(
                selected = activeTab == 2,
                onClick = { activeTab = 2 },
                modifier = Modifier.testTag("tab_formacion_indicadores"),
                text = { Text("Indicadores (${filteredIndicators.size})", maxLines = 1) }
            )
            Tab(
                selected = activeTab == 3,
                onClick = { activeTab = 3 },
                modifier = Modifier.testTag("tab_formacion_glosario"),
                text = { Text("Glosario (${filteredGlossary.size})", maxLines = 1) }
            )
        }

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            when (activeTab) {
                0 -> {
                    item {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.50f),
                            shape = RoundedCornerShape(18.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Psychology,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Text(
                                        text = "Escuela de Mercados, Estadística y Física del Scalping",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                Text(
                                    text = "Aprende como si estuvieras en una clase privada con un profesor de finanzas, bróker, trader, matemático y físico cuántico — pero en palabras sencillas. Incluye artículos educativos armados directamente con las noticias del mercado de hoy.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    listOf(
                                        "TODO" to "Todo",
                                        "NOTICIAS" to "Aprende con Noticias (${filteredNewsArticles.size})",
                                        "CLASES" to "Clases Maestras (${filteredMasterclasses.size})"
                                    ).forEach { (key, label) ->
                                        FilterChip(
                                            selected = catedraSubFilter == key,
                                            onClick = { catedraSubFilter = key },
                                            label = { Text(label, style = MaterialTheme.typography.labelSmall) }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (catedraSubFilter == "TODO" || catedraSubFilter == "NOTICIAS") {
                        item {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(Icons.Rounded.Newspaper, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                                Text(
                                    text = "Aprende con las noticias del mercado",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                        if (filteredNewsArticles.isEmpty()) {
                            item { EmptyFormationSearchNote(searchQuery) }
                        } else {
                            items(filteredNewsArticles, key = { it.id }) { article ->
                                NewsLearningArticleCard(
                                    article = article,
                                    onOpenAsset = onOpenAsset
                                )
                            }
                        }
                    }

                    if (catedraSubFilter == "TODO" || catedraSubFilter == "CLASES") {
                        item {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(Icons.Rounded.School, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                                Text(
                                    text = "Clases Maestras (De Cero a Scalping Cuantitativo)",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                        if (filteredMasterclasses.isEmpty()) {
                            item { EmptyFormationSearchNote(searchQuery) }
                        } else {
                            items(filteredMasterclasses, key = { it.id }) { lesson ->
                                MasterclassLessonCard(lesson = lesson)
                            }
                        }
                    }
                }

                1 -> {
                    item {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f))
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                                    Text(
                                        text = "Todas las estrategias explicadas sin tecnicismos",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                Text(
                                    text = "Toca cualquier estrategia para ver su gráfica ilustrativa, cuándo entra AL ALZA ↑ o A LA BAJA ↓, cuándo evitarla y un ejemplo real paso a paso.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    listOf("TODAS" to "Todas (${FormationCatalog.strategies.size})", "BASE" to "Estrategias Base", "INTERNET" to "Estrategias Internet").forEach { (key, label) ->
                                        FilterChip(
                                            selected = strategyGroupFilter == key,
                                            onClick = { strategyGroupFilter = key },
                                            label = { Text(label, style = MaterialTheme.typography.labelSmall) }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (filteredStrategies.isEmpty()) {
                        item { EmptyFormationSearchNote(searchQuery) }
                    } else {
                        items(filteredStrategies, key = { it.code }) { lesson ->
                            StrategyLessonCard(lesson = lesson)
                        }
                    }
                }

                2 -> {
                    item {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            color = CyanContainer.copy(alpha = 0.45f),
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, CyanOnContainer.copy(alpha = 0.25f))
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(Icons.Rounded.ShowChart, contentDescription = null, tint = CyanOnContainer, modifier = Modifier.size(18.dp))
                                    Text(
                                        text = "Guía visual de todos los indicadores de la app",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = CyanOnContainer
                                    )
                                }
                                Text(
                                    text = "Incluye EMAs (9/20/50), ALMA 9, VWAP, Pivotes PP/R1/S1, Bollinger, RSI 14, Estocástico %K/%D, MACD, ADX, ATR y Regresión R², con ejemplos gráficos.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    indicatorCategories.forEach { cat ->
                                        FilterChip(
                                            selected = indicatorCatFilter == cat,
                                            onClick = { indicatorCatFilter = cat },
                                            label = { Text(if (cat == "TODOS") "Todos" else cat, style = MaterialTheme.typography.labelSmall) }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (filteredIndicators.isEmpty()) {
                        item { EmptyFormationSearchNote(searchQuery) }
                    } else {
                        items(filteredIndicators, key = { it.code }) { ind ->
                            IndicatorLessonCard(lesson = ind)
                        }
                    }
                }

                else -> {
                    item {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            color = EmeraldContainer.copy(alpha = 0.4f),
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, EmeraldOnContainer.copy(alpha = 0.25f))
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(Icons.Rounded.MenuBook, contentDescription = null, tint = EmeraldOnContainer, modifier = Modifier.size(18.dp))
                                    Text(
                                        text = "Diccionario de Scalping, Swing y Finanzas",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = EmeraldOnContainer
                                    )
                                }
                                Text(
                                    text = "Consulta cualquier palabra que veas en los avisos, noticias o gráficas con definición sencilla y ejemplo cotidiano.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    FilterChip(
                                        selected = glossaryCatFilter == null,
                                        onClick = { glossaryCatFilter = null },
                                        label = { Text("Todos (${FormationCatalog.glossary.size})", style = MaterialTheme.typography.labelSmall) }
                                    )
                                    GlossaryCategory.entries.forEach { cat ->
                                        FilterChip(
                                            selected = glossaryCatFilter == cat,
                                            onClick = { glossaryCatFilter = cat },
                                            label = { Text(cat.label, style = MaterialTheme.typography.labelSmall) }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (filteredGlossary.isEmpty()) {
                        item { EmptyFormationSearchNote(searchQuery) }
                    } else {
                        items(filteredGlossary, key = { it.term }) { term ->
                            GlossaryTermCard(item = term)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StrategyLessonCard(lesson: FormationStrategyLesson) {
    var expanded by remember(lesson.code) { mutableStateOf(lesson.code == "INT-09" || lesson.code == "#1") }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("formacion_strategy_${lesson.code}"),
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expanded = !expanded },
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    SemanticPill(
                        text = if (lesson.group == "INTERNET") "Internet" else "Base",
                        containerColor = if (lesson.group == "INTERNET") MaterialTheme.colorScheme.primary else EmeraldContainer,
                        contentColor = if (lesson.group == "INTERNET") MaterialTheme.colorScheme.onPrimary else EmeraldOnContainer
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = lesson.title,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${lesson.styleTag} · Nivel: ${lesson.difficulty}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Icon(
                    imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = if (expanded) "Contraer" else "Expandir",
                    tint = MaterialTheme.colorScheme.primary
                )
            }

            Text(
                text = lesson.plainExplanation,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface
            )

            AnimatedVisibility(visible = expanded) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    FormationVisualDiagramCanvas(
                        diagramType = lesson.diagramType,
                        caption = "Ejemplo gráfico: ${lesson.code} · ${lesson.title}"
                    )

                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        color = EmeraldContainer.copy(alpha = 0.4f),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(
                            text = "ALZA ↑ (Compra): ${lesson.howToEnterLong}",
                            style = MaterialTheme.typography.bodySmall,
                            color = EmeraldOnContainer,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        color = CrimsonContainer.copy(alpha = 0.35f),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(
                            text = "BAJA ↓ (Venta): ${lesson.howToEnterShort}",
                            style = MaterialTheme.typography.bodySmall,
                            color = CrimsonOnContainer,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        color = AmberContainer.copy(alpha = 0.45f),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(
                            text = "Cuándo NO entrar: ${lesson.whenToAvoid}",
                            style = MaterialTheme.typography.bodySmall,
                            color = AmberOnContainer,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Text(
                            text = "Ejemplo práctico: ${lesson.concreteExample}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        lesson.indicatorsUsed.forEach { ind ->
                            SemanticPill(
                                text = ind,
                                containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                                contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun IndicatorLessonCard(lesson: FormationIndicatorLesson) {
    var expanded by remember(lesson.code) { mutableStateOf(lesson.code == "PP/R1/S1" || lesson.code == "EMA 9") }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("formacion_indicator_${lesson.code}"),
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expanded = !expanded },
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    SemanticPill(
                        text = lesson.code,
                        containerColor = CyanContainer,
                        contentColor = CyanOnContainer
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = lesson.name,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = lesson.category,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Icon(
                    imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = if (expanded) "Contraer" else "Expandir",
                    tint = MaterialTheme.colorScheme.primary
                )
            }

            Text(
                text = lesson.plainMeaning,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface
            )

            AnimatedVisibility(visible = expanded) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    FormationVisualDiagramCanvas(
                        diagramType = lesson.diagramType,
                        caption = "Cómo se dibuja ${lesson.code} sobre tu gráfica"
                    )

                    Text(
                        text = "Cómo leerlo en la gráfica: ${lesson.howToReadOnChart}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        color = EmeraldContainer.copy(alpha = 0.4f),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(
                            text = "Lectura ALZA ↑: ${lesson.bullishSignal}",
                            style = MaterialTheme.typography.bodySmall,
                            color = EmeraldOnContainer,
                            modifier = Modifier.padding(9.dp)
                        )
                    }
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        color = CrimsonContainer.copy(alpha = 0.35f),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(
                            text = "Lectura BAJA ↓: ${lesson.bearishSignal}",
                            style = MaterialTheme.typography.bodySmall,
                            color = CrimsonOnContainer,
                            modifier = Modifier.padding(9.dp)
                        )
                    }
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Text(
                            text = "Ejemplo numérico: ${lesson.numericExample}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(9.dp)
                        )
                    }
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        color = AmberContainer.copy(alpha = 0.45f),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(
                            text = "Cuidado / Error típico: ${lesson.watchOut}",
                            style = MaterialTheme.typography.labelSmall,
                            color = AmberOnContainer,
                            modifier = Modifier.padding(9.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GlossaryTermCard(item: FormationGlossaryTerm) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = item.term,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                SemanticPill(
                    text = item.category.label,
                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
            Text(
                text = item.shortMeaning,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = RoundedCornerShape(10.dp)
            ) {
                Text(
                    text = "Ejemplo: ${item.plainExample}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(9.dp)
                )
            }
        }
    }
}

@Composable
private fun EmptyFormationSearchNote(query: String) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(16.dp)
    ) {
        Text(
            text = "No se encontraron resultados para \"$query\" en esta pestaña. Prueba cambiar a otra pestaña (Estrategias, Indicadores o Glosario) o borrar el filtro.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(16.dp)
        )
    }
}

/**
 * Custom Canvas Visual Educational Diagram illustrating how each strategy or indicator
 * looks on a real candlestick/curve chart (including crossover ✕ markers, Pivot walls,
 * Bollinger squeeze, VWAP pullback, ALMA cross, and RSI/Stoch/MACD oscillators).
 */
@Composable
private fun FormationVisualDiagramCanvas(
    diagramType: FormationDiagramType,
    caption: String
) {
    val bg = MaterialTheme.colorScheme.surfaceContainerLow
    val border = MaterialTheme.colorScheme.outlineVariant
    val legendLabel = when (diagramType) {
        FormationDiagramType.EMA_CROSSOVER -> "Curva turquesa EMA 9 cruza arriba de ámbar EMA 20 (✕) sobre fucsia EMA 50"
        FormationDiagramType.PIVOT_BOUNCE_EMA -> "Dorado PP · Rojo R1 (meta) · Verde S1 (piso) + rebote apoyado en EMA 20/50"
        FormationDiagramType.VWAP_PULLBACK -> "Línea violeta punteada VWAP defiende el retroceso y dispara continuación"
        FormationDiagramType.BOLLINGER_SQUEEZE -> "Bandas azules se estrechan (compresión) y explotan con ruptura limpia"
        FormationDiagramType.ALMA_CROSS -> "Índigo ALMA 9 reacciona temprano y cruza a EMA 13 ámbar en ✕"
        FormationDiagramType.SUPPORT_RESISTANCE_BREAK -> "Ruptura de techo con vela fuerte, retesteo exacto y continuación al alza"
        FormationDiagramType.ZIGZAG_RANGE -> "Rebote limpio entre Piso y Techo dentro de caja lateral (sin RSI)"
        FormationDiagramType.DIVERGENCE_PAIR -> "Dos activos hermanos base 100: el verde despega y el azul cierra la brecha"
        FormationDiagramType.OPENING_LADDER -> "Escalones % desde Apertura: 15m -> 30m -> 45m (Mediana) -> 60m (Confirmada)"
        FormationDiagramType.RSI_STOCH_OSCILLATOR -> "Panel 0–100: línea 70 (sobrecompra), 30 (sobreventa) y giro alcista %K × %D"
        FormationDiagramType.MACD_HISTOGRAM -> "Barras de histograma cambian de rojo a verde creciente sobre línea 0"
        FormationDiagramType.ADX_TREND_STRENGTH -> "ADX cruza arriba de 25: pasa de zona plana gris a tendencia con fuerza real"
        FormationDiagramType.ATR_VOLATILITY -> "Canal ATR mide la respiración normal del precio para ubicar Quiebra (Stop)"
        FormationDiagramType.REGRESSION_R2 -> "Línea recta de regresión R² alto midiendo tendencia ordenada sin ruido"
    }

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(116.dp)
                .background(bg, RoundedCornerShape(12.dp))
                .border(1.dp, border, RoundedCornerShape(12.dp))
                .padding(10.dp)
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                val dash = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f)

                // Subtle grid
                for (i in 1..2) {
                    drawLine(border.copy(alpha = 0.5f), Offset(0f, h * i / 3f), Offset(w, h * i / 3f), 1f)
                }

                fun drawPolyline(pts: List<Pair<Float, Float>>, color: Color, width: Float, dashed: Boolean = false) {
                    val p = Path()
                    pts.forEachIndexed { idx, (fx, fy) ->
                        val x = fx * w
                        val y = fy * h
                        if (idx == 0) p.moveTo(x, y) else p.lineTo(x, y)
                    }
                    drawPath(
                        p,
                        color,
                        style = Stroke(width = width, cap = StrokeCap.Round, pathEffect = if (dashed) dash else null)
                    )
                }

                fun drawCrossMarker(fx: Float, fy: Float, color: Color = EmeraldPrimary) {
                    val c = Offset(fx * w, fy * h)
                    drawCircle(color.copy(alpha = 0.25f), 13f, c)
                    drawCircle(Color.White, 7.5f, c)
                    drawCircle(color, 7.5f, c, style = Stroke(2.2f))
                    drawLine(color, Offset(c.x - 4f, c.y - 4f), Offset(c.x + 4f, c.y + 4f), 2.2f, cap = StrokeCap.Round)
                    drawLine(color, Offset(c.x - 4f, c.y + 4f), Offset(c.x + 4f, c.y - 4f), 2.2f, cap = StrokeCap.Round)
                }

                when (diagramType) {
                    FormationDiagramType.EMA_CROSSOVER -> {
                        drawPolyline(listOf(0f to 0.85f, 0.35f to 0.78f, 0.7f to 0.65f, 1f to 0.52f), DiagramEma50Pink, 2.6f)
                        drawPolyline(listOf(0f to 0.68f, 0.35f to 0.64f, 0.65f to 0.48f, 1f to 0.30f), AmberWarning, 3.0f)
                        drawPolyline(listOf(0f to 0.76f, 0.30f to 0.68f, 0.46f to 0.56f, 0.72f to 0.32f, 1f to 0.14f), CyanLab, 3.4f)
                        drawCrossMarker(0.41f, 0.60f, EmeraldPrimary)
                    }
                    FormationDiagramType.PIVOT_BOUNCE_EMA -> {
                        drawLine(CrimsonBlocked.copy(alpha = 0.8f), Offset(0f, h * 0.18f), Offset(w, h * 0.18f), 2f, pathEffect = dash)
                        drawLine(DiagramPivotGold, Offset(0f, h * 0.54f), Offset(w, h * 0.54f), 2.6f, pathEffect = dash)
                        drawLine(EmeraldPrimary.copy(alpha = 0.8f), Offset(0f, h * 0.86f), Offset(w, h * 0.86f), 2f, pathEffect = dash)
                        drawPolyline(listOf(0f to 0.76f, 0.4f to 0.66f, 0.75f to 0.54f, 1f to 0.42f), DiagramEma50Pink, 2.2f)
                        drawPolyline(listOf(0f to 0.68f, 0.35f to 0.58f, 0.7f to 0.42f, 1f to 0.28f), AmberWarning, 2.6f)
                        drawPolyline(listOf(0.05f to 0.64f, 0.25f to 0.44f, 0.44f to 0.54f, 0.68f to 0.34f, 0.94f to 0.19f), EmeraldPrimary, 3.6f)
                        drawCrossMarker(0.44f, 0.54f, EmeraldPrimary)
                    }
                    FormationDiagramType.VWAP_PULLBACK -> {
                        drawPolyline(listOf(0f to 0.75f, 0.35f to 0.64f, 0.70f to 0.50f, 1f to 0.36f), DiagramVwapViolet, 3.0f, dashed = true)
                        drawPolyline(listOf(0.04f to 0.70f, 0.24f to 0.45f, 0.46f to 0.59f, 0.72f to 0.30f, 0.96f to 0.15f), EmeraldPrimary, 3.6f)
                        drawCrossMarker(0.46f, 0.59f, EmeraldPrimary)
                    }
                    FormationDiagramType.BOLLINGER_SQUEEZE -> {
                        drawPolyline(listOf(0f to 0.25f, 0.35f to 0.42f, 0.58f to 0.42f, 0.80f to 0.16f, 1f to 0.10f), DiagramBollingerBlue, 2.2f, dashed = true)
                        drawPolyline(listOf(0f to 0.75f, 0.35f to 0.58f, 0.58f to 0.58f, 0.80f to 0.74f, 1f to 0.82f), DiagramBollingerBlue, 2.2f, dashed = true)
                        drawPolyline(listOf(0.05f to 0.50f, 0.25f to 0.48f, 0.48f to 0.50f, 0.64f to 0.36f, 0.94f to 0.14f), EmeraldPrimary, 3.6f)
                        drawCrossMarker(0.64f, 0.36f, EmeraldPrimary)
                    }
                    FormationDiagramType.ALMA_CROSS -> {
                        drawPolyline(listOf(0f to 0.70f, 0.35f to 0.65f, 0.65f to 0.52f, 1f to 0.34f), AmberWarning, 2.6f, dashed = true)
                        drawPolyline(listOf(0f to 0.78f, 0.28f to 0.70f, 0.42f to 0.58f, 0.68f to 0.34f, 1f to 0.16f), DiagramAlmaIndigo, 3.6f)
                        drawCrossMarker(0.39f, 0.62f, EmeraldPrimary)
                    }
                    FormationDiagramType.SUPPORT_RESISTANCE_BREAK -> {
                        drawLine(AmberWarning, Offset(0f, h * 0.50f), Offset(w, h * 0.50f), 2.4f, pathEffect = dash)
                        drawPolyline(listOf(0.05f to 0.82f, 0.22f to 0.52f, 0.36f to 0.72f, 0.52f to 0.34f, 0.66f to 0.50f, 0.94f to 0.16f), EmeraldPrimary, 3.6f)
                        drawCrossMarker(0.66f, 0.50f, EmeraldPrimary)
                    }
                    FormationDiagramType.ZIGZAG_RANGE -> {
                        drawLine(CrimsonBlocked, Offset(0f, h * 0.20f), Offset(w, h * 0.20f), 2.2f, pathEffect = dash)
                        drawLine(EmeraldPrimary, Offset(0f, h * 0.80f), Offset(w, h * 0.80f), 2.2f, pathEffect = dash)
                        drawPolyline(listOf(0.06f to 0.78f, 0.26f to 0.22f, 0.48f to 0.78f, 0.72f to 0.22f, 0.94f to 0.76f), CyanLab, 3.4f)
                        drawCrossMarker(0.48f, 0.78f, EmeraldPrimary)
                        drawCrossMarker(0.72f, 0.22f, CrimsonBlocked)
                    }
                    FormationDiagramType.DIVERGENCE_PAIR -> {
                        drawPolyline(listOf(0.04f to 0.74f, 0.30f to 0.55f, 0.60f to 0.28f, 0.96f to 0.16f), EmeraldPrimary, 3.4f)
                        drawPolyline(listOf(0.04f to 0.74f, 0.35f to 0.72f, 0.62f to 0.66f, 0.96f to 0.30f), CyanLab, 3.4f)
                        drawCrossMarker(0.62f, 0.66f, EmeraldPrimary)
                    }
                    FormationDiagramType.OPENING_LADDER -> {
                        drawLine(Color(0xFF64748B), Offset(0f, h * 0.82f), Offset(w, h * 0.82f), 2f, pathEffect = dash)
                        val steps = listOf(0.15f to 0.70f, 0.40f to 0.54f, 0.65f to 0.36f, 0.90f to 0.18f)
                        drawPolyline(listOf(0.04f to 0.82f) + steps, EmeraldPrimary, 3.6f)
                        steps.forEach { (fx, fy) ->
                            drawCircle(EmeraldPrimary, 6f, Offset(fx * w, fy * h))
                            drawCircle(Color.White, 3f, Offset(fx * w, fy * h))
                        }
                    }
                    FormationDiagramType.RSI_STOCH_OSCILLATOR -> {
                        drawLine(CrimsonBlocked.copy(alpha = 0.65f), Offset(0f, h * 0.25f), Offset(w, h * 0.25f), 1.8f, pathEffect = dash)
                        drawLine(EmeraldPrimary.copy(alpha = 0.65f), Offset(0f, h * 0.75f), Offset(w, h * 0.75f), 1.8f, pathEffect = dash)
                        drawPolyline(listOf(0.04f to 0.55f, 0.25f to 0.84f, 0.46f to 0.72f, 0.74f to 0.32f, 0.96f to 0.22f), DiagramVwapViolet, 3.2f)
                        drawPolyline(listOf(0.04f to 0.60f, 0.28f to 0.82f, 0.50f to 0.76f, 0.76f to 0.40f, 0.96f to 0.28f), AmberWarning, 2.2f, dashed = true)
                        drawCrossMarker(0.42f, 0.74f, EmeraldPrimary)
                    }
                    FormationDiagramType.MACD_HISTOGRAM -> {
                        val mid = h * 0.54f
                        drawLine(border, Offset(0f, mid), Offset(w, mid), 1.6f)
                        val vals = listOf(-0.32f, -0.26f, -0.14f, -0.05f, 0.08f, 0.18f, 0.28f, 0.36f, 0.40f)
                        val bw = w / (vals.size * 1.5f)
                        vals.forEachIndexed { idx, v ->
                            val x = (idx + 0.5f) * (w / vals.size)
                            val bh = kotlin.math.abs(v) * h
                            val top = if (v >= 0f) mid - bh else mid
                            drawRect(
                                color = if (v >= 0f) EmeraldPrimary.copy(alpha = 0.78f) else CrimsonBlocked.copy(alpha = 0.72f),
                                topLeft = Offset(x - bw / 2f, top),
                                size = Size(bw, bh)
                            )
                        }
                    }
                    FormationDiagramType.ADX_TREND_STRENGTH -> {
                        drawLine(AmberWarning, Offset(0f, h * 0.55f), Offset(w, h * 0.55f), 2f, pathEffect = dash)
                        drawPolyline(listOf(0.04f to 0.78f, 0.32f to 0.72f, 0.52f to 0.55f, 0.78f to 0.28f, 0.96f to 0.16f), CyanLab, 3.4f)
                        drawCrossMarker(0.52f, 0.55f, EmeraldPrimary)
                    }
                    FormationDiagramType.ATR_VOLATILITY -> {
                        drawPolyline(listOf(0f to 0.48f, 0.5f to 0.34f, 1f to 0.20f), Color(0xFF64748B), 2.0f, dashed = true)
                        drawPolyline(listOf(0f to 0.88f, 0.5f to 0.74f, 1f to 0.60f), CrimsonBlocked, 2.0f, dashed = true)
                        drawPolyline(listOf(0.04f to 0.68f, 0.28f to 0.58f, 0.54f to 0.54f, 0.78f to 0.42f, 0.96f to 0.36f), EmeraldPrimary, 3.4f)
                    }
                    FormationDiagramType.REGRESSION_R2 -> {
                        drawLine(CyanLab, Offset(w * 0.05f, h * 0.84f), Offset(w * 0.95f, h * 0.18f), 2.8f, pathEffect = dash)
                        drawPolyline(listOf(0.05f to 0.82f, 0.22f to 0.74f, 0.40f to 0.58f, 0.58f to 0.48f, 0.76f to 0.30f, 0.95f to 0.18f), EmeraldPrimary, 3.2f)
                    }
                }
            }
        }
        Text(
            text = "$caption — $legendLabel",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NewsLearningArticleCard(
    article: NewsLearningArticle,
    onOpenAsset: (String) -> Unit
) {
    var expanded by remember(article.id) { mutableStateOf(article.isFromLiveNews) }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("formacion_news_${article.id}"),
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(
            width = if (article.isFromLiveNews) 1.3.dp else 1.dp,
            color = if (article.isFromLiveNews) MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
            else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expanded = !expanded },
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    SemanticPill(
                        text = article.badge,
                        containerColor = if (article.isFromLiveNews) EmeraldContainer else CyanContainer.copy(alpha = 0.7f),
                        contentColor = if (article.isFromLiveNews) EmeraldOnContainer else CyanOnContainer
                    )
                    Text(
                        text = article.title,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Icon(
                    imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = if (expanded) "Contraer" else "Expandir",
                    tint = MaterialTheme.colorScheme.primary
                )
            }

            if (article.sourceHeadline != null) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = AmberContainer.copy(alpha = 0.38f),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "Titular real captado:",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = AmberOnContainer
                        )
                        Text(
                            text = "\"${article.sourceHeadline}\"",
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        article.sourceMeta?.let {
                            Text(
                                text = it,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            Text(
                text = article.conceptExplained,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface
            )

            AnimatedVisibility(visible = expanded) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text(
                                text = "Cómo reaccionan los mercados (ALZA ↑ vs BAJA ↓):",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = article.marketReactionGuide,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }

                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        color = EmeraldContainer.copy(alpha = 0.35f),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(
                            text = "Regla práctica de scalping: ${article.traderTakeaway}",
                            style = MaterialTheme.typography.bodySmall,
                            color = EmeraldOnContainer,
                            modifier = Modifier.padding(10.dp)
                        )
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        article.relatedInstruments.forEach { sym ->
                            FilterChip(
                                selected = false,
                                onClick = { onOpenAsset(sym) },
                                label = { Text("Ver $sym", style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MasterclassLessonCard(lesson: MasterclassLesson) {
    var expanded by remember(lesson.id) { mutableStateOf(lesson.id == "clase_01_mercados_indices") }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("formacion_class_${lesson.id}"),
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expanded = !expanded },
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        SemanticPill(
                            text = lesson.numberLabel,
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        )
                        SemanticPill(
                            text = lesson.perspectiveTag,
                            containerColor = CyanContainer.copy(alpha = 0.75f),
                            contentColor = CyanOnContainer
                        )
                    }
                    Text(
                        text = lesson.title,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = lesson.subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Icon(
                    imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = if (expanded) "Contraer" else "Expandir",
                    tint = MaterialTheme.colorScheme.primary
                )
            }

            AnimatedVisibility(visible = expanded) {
                Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    FormationVisualDiagramCanvas(
                        diagramType = lesson.diagramType,
                        caption = "Diagrama de apoyo · ${lesson.numberLabel}"
                    )

                    Text(
                        text = lesson.coreExplanation,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f))
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Formulación, leyes y reglas clave:",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary
                            )
                            lesson.formulasAndRules.forEach { rule ->
                                Text(
                                    text = "• $rule",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }

                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        color = CyanContainer.copy(alpha = 0.35f),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "Lista práctica para aplicar en tu gráfica:",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = CyanOnContainer
                            )
                            lesson.practicalChecklist.forEach { step ->
                                Text(
                                    text = "✓ $step",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }

                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        color = AmberContainer.copy(alpha = 0.38f),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(
                            text = "Ejemplo real: ${lesson.realWorldExample}",
                            style = MaterialTheme.typography.bodySmall,
                            color = AmberOnContainer,
                            modifier = Modifier.padding(10.dp)
                        )
                    }

                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        color = EmeraldContainer.copy(alpha = 0.4f),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(
                            text = "Idea clave para recordar: ${lesson.keyTakeaway}",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = EmeraldOnContainer,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
            }
        }
    }
}
