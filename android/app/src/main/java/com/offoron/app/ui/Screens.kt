package com.offoron.app.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.offoron.app.data.model.PowerState
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

private val localeUk = Locale.forLanguageTag("uk")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun GlassCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    tint: Color? = null,
    corner: androidx.compose.ui.unit.Dp = 20.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = androidx.compose.foundation.shape.RoundedCornerShape(corner)
    val fill = tint?.let {
        androidx.compose.ui.graphics.lerp(cardColor(), it, 0.12f)
    } ?: cardColor()
    val base = modifier
        .clip(shape)
        .background(fill)
    if (onClick == null) {
        Column(base, content = content)
    } else {
        androidx.compose.material3.Surface(
            onClick = onClick,
            modifier = base,
            shape = shape,
            color = Color.Transparent,
        ) {
            Column(content = content)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OffOrOnAppRoot(viewModel: MainViewModel) {
    val state by viewModel.state.collectAsState()
    var tab by remember { mutableIntStateOf(0) }
    val snackbar = remember { SnackbarHostState() }

    if (state.showOnboarding) {
        OnboardingScreen(viewModel)
        return
    }

    val tabIcons = listOf(
        Icons.Outlined.Bolt to "Головна",
        Icons.Outlined.CalendarMonth to "Графік",
        Icons.Outlined.Map to "Мапа",
        Icons.Outlined.Insights to "Статистика",
        Icons.Outlined.LocationOn to "Локації",
    )
    val wide = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp >= 600

    val content: @Composable (Modifier) -> Unit = { modifier ->
        AnimatedContent(
            modifier = modifier,
            targetState = tab,
            transitionSpec = {
                val forward = targetState > initialState
                val dir = if (forward) 1 else -1
                val spec = androidx.compose.animation.core.spring<androidx.compose.ui.unit.IntOffset>(
                    dampingRatio = 0.74f, stiffness = 400f,
                )
                (slideInHorizontally(spec) { width -> width / 8 * dir } + fadeIn(tween(450)))
                    .togetherWith(slideOutHorizontally(spec) { width -> -width / 8 * dir } + fadeOut(tween(200)))
            },
            label = "tabs",
        ) { current ->
            Box(Modifier.fillMaxSize().padding(8.dp), contentAlignment = Alignment.TopCenter) {
                Column(
                    Modifier.fillMaxSize()
                        .widthIn(max = 720.dp),
                ) {
                    when (current) {
                        0 -> HomeScreen(state, viewModel, snackbar)
                        1 -> ScheduleScreen(state)
                        2 -> GroupMapScreen(state, viewModel)
                        3 -> StatsScreen(viewModel)
                        else -> LocationsScreen(state, viewModel)
                    }
                }
            }
        }
    }

    if (wide) {
        Scaffold(
            snackbarHost = { SnackbarHost(snackbar) },
            content = { padding ->
                Row(Modifier.fillMaxSize().padding(padding)) {
                    NavigationRail(modifier = Modifier.fillMaxHeight()) {
                        tabIcons.forEachIndexed { index, (icon, label) ->
                            NavigationRailItem(
                                selected = tab == index,
                                onClick = { tab = index },
                                icon = { Icon(icon, contentDescription = null) },
                                label = { Text(label) },
                            )
                        }
                    }
                    content(Modifier.weight(1f))
                }
            },
        )
    } else {
        Scaffold(
            snackbarHost = { SnackbarHost(snackbar) },
            bottomBar = {
                NavigationBar {
                    tabIcons.forEachIndexed { index, (icon, label) ->
                        NavigationBarItem(
                            selected = tab == index, onClick = { tab = index },
                            icon = { Icon(icon, contentDescription = null) },
                            label = { Text(if (label == "Статистика") "Стат." else label) },
                        )
                    }
                }
            },
            content = { padding -> content(Modifier.padding(padding)) },
        )
    }
}

@Composable
private fun StatsScreen(viewModel: MainViewModel) {
    var range by remember { mutableIntStateOf(14) }
    val stats = viewModel.statsForSelected(range)
    val (totalMin, totalSlots) = viewModel.summaryForSelected(range)
    val hasGroup = viewModel.state.collectAsState().value.selected?.group != null

    Column(Modifier.fillMaxSize().statusBarsPadding().padding(16.dp)) {
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            listOf(7, 14, 30).forEachIndexed { i, r ->
                SegmentedButton(
                    selected = range == r,
                    onClick = { range = r },
                    shape = SegmentedButtonDefaults.itemShape(i, 3),
                ) { Text("$r дн") }
            }
        }
        Spacer(Modifier.height(16.dp))
        if (!hasGroup) {
            Text("Вибери локацію з номером групи, щоб побачити статистику.")
            return@Column
        }
        if (stats.isEmpty()) {
            Text("Історії ще немає — вона накопичується автоматично після оновлень графіка.")
            return@Column
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            GlassCard(Modifier.weight(1f)) {
                Column(Modifier.padding(14.dp)) {
                    Text("${totalMin / 60}г ${totalMin % 60}хв", style = MaterialTheme.typography.titleLarge, color = offRed())
                    Text("загалом вимкнено", style = MaterialTheme.typography.bodySmall)
                }
            }
            GlassCard(Modifier.weight(1f)) {
                Column(Modifier.padding(14.dp)) {
                    Text("$totalSlots", style = MaterialTheme.typography.titleLarge, color = warnAmber())
                    Text("відключень", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        Spacer(Modifier.height(20.dp))
        Text("Хвилин вимкнено на день", style = MaterialTheme.typography.titleSmall)
        Spacer(Modifier.height(8.dp))
        val maxMin = stats.maxOf { it.totalMinutes }.coerceAtLeast(60)
        val barRed = offRed()
        val barGreenFaint = onGreen().copy(alpha = 0.35f)
        Canvas(Modifier.fillMaxWidth().height(180.dp)) {
            val barW = (size.width / stats.size).coerceAtMost(64.dp.toPx())
            val startX = (size.width - barW * stats.size) / 2
            stats.forEachIndexed { i, day ->
                val h = (day.totalMinutes.toFloat() / maxMin) * size.height
                drawRoundRect(
                    color = if (day.totalMinutes > 0) barRed else barGreenFaint,
                    topLeft = androidx.compose.ui.geometry.Offset(startX + i * barW + barW * 0.15f, size.height - h),
                    size = androidx.compose.ui.geometry.Size(barW * 0.7f, h),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(4f, 4f),
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(stats.first().dateIso.takeLast(5), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(stats.last().dateIso.takeLast(5), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.height(16.dp))
        LazyColumn(Modifier.weight(1f)) {
            items(stats.reversed()) { day ->
                Row(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                    Text(day.dateIso, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                    Text("${day.slotCount} сл.", Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                    Text("${day.totalMinutes} хв", style = MaterialTheme.typography.bodyMedium,
                        color = if (day.totalMinutes > 0) offRed() else onGreen())
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HomeScreen(
    state: HomeUiState,
    viewModel: MainViewModel,
    snackbar: SnackbarHostState,
) {
    val selected = state.selected
    LazyColumn(
        modifier = Modifier.fillMaxSize().statusBarsPadding().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    selected?.name ?: "Додайте локацію",
                    style = MaterialTheme.typography.headlineSmall,
                    modifier = Modifier.weight(1f),
                )
                androidx.compose.material3.FilledIconButton(onClick = { viewModel.refresh(force = true) }) {
                    if (state.loading) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                    else Icon(Icons.Default.Refresh, contentDescription = "Оновити")
                }
            }
        }
        item {
            val power = state.status?.state ?: PowerState.UNKNOWN
            val stateColor = when (power) {
                PowerState.OFF -> offRed()
                PowerState.ON -> onGreen()
                PowerState.UNKNOWN -> MaterialTheme.colorScheme.onSurfaceVariant
            }
            GlassCard(
                Modifier.fillMaxWidth().animateContentSize(),
                tint = stateColor,
                corner = 28.dp,
            ) {
                AnimatedContent(
                    targetState = power,
                    transitionSpec = {
                        val spec = androidx.compose.animation.core.spring<androidx.compose.ui.unit.IntOffset>(
                            dampingRatio = 0.7f, stiffness = 300f,
                        )
                        (slideInVertically(spec) { it / 6 } + fadeIn(tween(400)))
                            .togetherWith(slideOutVertically(spec) { -it / 6 } + fadeOut(tween(150)))
                    },
                    label = "status",
                ) { target ->
                    val (label, color) = when (target) {
                        PowerState.OFF -> "ВИМКНЕНО" to offRed()
                        PowerState.ON -> "УВІМКНЕНО" to onGreen()
                        PowerState.UNKNOWN -> "НЕМАЄ ДАНИХ" to MaterialTheme.colorScheme.onSurfaceVariant
                    }
                    Column(
                        Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 36.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Icon(
                            Icons.Filled.Lightbulb,
                            contentDescription = null,
                            tint = color,
                            modifier = Modifier.size(56.dp),
                        )
                        Spacer(Modifier.height(14.dp))
                        Text(
                            label,
                            style = MaterialTheme.typography.displaySmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = color,
                        )
                        state.status?.description?.let {
                            Spacer(Modifier.height(8.dp))
                            Text(it, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
        }
        viewModel.nextOutageHint()?.let { hint ->
            item {
                GlassCard(
                    Modifier.fillMaxWidth(),
                    tint = warnAmber(),
                ) {
                    Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.Bolt, contentDescription = null, tint = warnAmber())
                        Spacer(Modifier.size(10.dp))
                        Text(hint, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }
        item { Text("Сьогодні", style = MaterialTheme.typography.titleMedium) }
        val today = viewModel.todaySlots().flatMap { it.slots }
        if (selected?.group == null && selected != null) {
            item {
                Text("Для цієї локації не вказано номер групи — тож точний статус «зараз» недоступний. " +
                    "Відкрий «Локації» → додай локацію з номером черги з платіжки або сайту обленерго (буває у форматі 1.2).",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (selected == null) {
            item { Text("Немає збережених локацій — натисни «+» на вкладці «Локації» і вкажи назву, область та номер групи.") }
        } else if (today.isEmpty()) {
            item { Text("Сьогодні відключень за графіком немає.") }
        } else {
            items(today) { slot ->
                GlassCard(Modifier.fillMaxWidth(), corner = 16.dp) {
                    Row(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                        Box(
                            Modifier.size(10.dp).align(Alignment.CenterVertically)
                                .background(warnAmber(), CircleShape)
                        )
                        Spacer(Modifier.size(12.dp))
                        Text("${slot.startIso.takeLast(5)} – ${slot.endIso.takeLast(5)}",
                            style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
        }
        state.error?.let { err ->
            item { Text(err, color = offRed()) }
        }
    }
}


@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun GroupMapScreen(state: HomeUiState, viewModel: MainViewModel) {
    val groups = state.groupMap.keys.sortedWith(com.offoron.app.data.QueueKey.comparator)
    val myGroup = state.selected?.group
    var region by remember { mutableStateOf(state.selected?.region ?: "kyiv-city") }
    LaunchedEffect(state.selected?.region) {
        state.selected?.region?.let {
            region = it
            if (com.offoron.app.data.Regions.isCovered(it)) viewModel.loadMap(it)
        }
    }
    val covered = com.offoron.app.data.Regions.isCovered(region)
    val offCount = state.groupMap.values.count { it == PowerState.OFF }
    LazyColumn(Modifier.fillMaxSize().statusBarsPadding().padding(16.dp)) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Мапа блімаутів", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                if (covered) IconButton(onClick = { viewModel.loadMap(region) }) {
                    Icon(Icons.Default.Refresh, contentDescription = "Оновити")
                }
            }
        }
        item {
            RegionDropdown(selected = region, onSelect = {
                region = it
                if (com.offoron.app.data.Regions.isCovered(it)) viewModel.loadMap(it)
            })
            Spacer(Modifier.height(10.dp))
        }
        if (!covered) {
            item {
                GlassCard(Modifier.fillMaxWidth(), tint = warnAmber()) {
                    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Lightbulb, contentDescription = null, tint = warnAmber())
                        Spacer(Modifier.size(12.dp))
                        Column {
                            Text("Графіків для «${com.offoron.app.data.Regions.name(region)}» поки немає",
                                fontWeight = FontWeight.SemiBold)
                            Spacer(Modifier.height(4.dp))
                            Text("Відкриті джерела ще не публікують плани відключень для цієї області. " +
                                "Ми стежимо за цим — щойно дані зʼявляться, область оновиться автоматично. " +
                                "Поки що обери сусідню область зі списку вище.",
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
            return@LazyColumn
        }
        item {
            LocationMapCard(state.locations, state.groupMap, Modifier.fillMaxWidth())
            Spacer(Modifier.height(10.dp))
        }
        item {
            Text(
                if (state.groupMap.isEmpty()) "Дані ще не завантажено."
                else "Зараз вимкнено груп: $offCount з ${state.groupMap.size}",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(8.dp))
        }
        item {
            if (groups.isEmpty()) {
                GlassCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp)) {
                        Text("Свіжий графік ще не завантажено", fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(4.dp))
                        Text("Натисни ⏺ оновлення вгорі — тут зʼявляться всі черги області з їхнім статусом просто зараз.",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            } else {
                BoxWithConstraints(Modifier.fillMaxWidth()) {
                    val cellPx = with(LocalDensity.current) { 70.dp.toPx() }
                    val cols = (constraints.maxWidth / cellPx).toInt().coerceAtLeast(1)
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 64.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        userScrollEnabled = false,
                        modifier = Modifier.fillMaxWidth().height(
                            (((groups.size + cols - 1) / cols) * 62).dp
                        ),
                    ) {
                        gridItems(groups) { group ->
                            val power = state.groupMap[group]
                            val color = when (power) {
                                PowerState.OFF -> offRed()
                                PowerState.ON -> onGreen()
                                else -> unknownGray()
                            }
                            Box(
                                Modifier.size(56.dp)
                                    .background(color, CircleShape)
                                    .then(
                                        if (group == myGroup) Modifier.border(3.dp, warnAmber(), CircleShape)
                                        else Modifier
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(group, color = Color.White, fontWeight = FontWeight.Bold,
                                    style = if (group.length > 2) MaterialTheme.typography.bodyMedium
                                            else MaterialTheme.typography.titleMedium)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text("☝️ Обведена жовтим — твоя черга.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        item {
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(12.dp).background(onGreen(), CircleShape))
                    Spacer(Modifier.size(6.dp))
                    Text("Увімкнено", style = MaterialTheme.typography.bodySmall)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(12.dp).background(offRed(), CircleShape))
                    Spacer(Modifier.size(6.dp))
                    Text("Вимкнено", style = MaterialTheme.typography.bodySmall)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(12.dp).background(unknownGray(), CircleShape))
                    Spacer(Modifier.size(6.dp))
                    Text("Можливе / немає даних", style = MaterialTheme.typography.bodySmall)
                }
            }
            Spacer(Modifier.height(8.dp))
            Text("Кожне коло — це група відключень. Колір показує статус прямо зараз. " +
                "Джерело: outage-data-ua, резерв — YASNO.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun ScheduleScreen(state: HomeUiState) {
    val days = state.snapshot?.days?.sortedBy { it.dateIso } ?: emptyList()
    val groups = days.map { it.group }.distinct().sortedWith(com.offoron.app.data.QueueKey.comparator)
    var group by remember { mutableStateOf<String?>(null) }

    Column(Modifier.fillMaxSize().statusBarsPadding().padding(16.dp)) {
        Text("Графік відключень", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(4.dp))
        val snap = state.snapshot
        Text(
            if (snap != null)
                "Область: ${com.offoron.app.data.Regions.name(snap.region)} · оновлено ${
                    java.time.Instant.ofEpochMilli(snap.fetchedAtEpochMs)
                        .atZone(java.time.ZoneId.of("Europe/Kyiv"))
                        .toLocalTime().format(java.time.format.DateTimeFormatter.ofPattern("HH:mm"))
                } · «${snap.sourceName ?: "outage-data-ua"}»"
            else "Обери локацію — графік підтягнеться автоматично.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(12.dp))
        if (groups.isNotEmpty()) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            ) {
                FilterChip(selected = group == null, onClick = { group = null }, label = { Text("Всі", maxLines = 1) })
                groups.forEach { g ->
                    FilterChip(selected = group == g, onClick = { group = g }, label = { Text("Черга $g", maxLines = 1) })
                }
            }
            Spacer(Modifier.height(12.dp))
        }
        val shown = days.filter { group == null || it.group == group }
        if (shown.isEmpty()) {
            Text("Графік ще не завантажено. Відкрий вкладку «Головна» і натисни ⏺ оновлення — або перевір, чи для твоєї області є дані на вкладці «Мапа».")
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(shown) { day ->
                    GlassCard(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(12.dp)) {
                            val date = runCatching { LocalDate.parse(day.dateIso) }.getOrNull()
                            val label = date?.let {
                                "${it.dayOfMonth} ${it.month.getDisplayName(TextStyle.SHORT, localeUk)}" +
                                    " · ${it.dayOfWeek.getDisplayName(TextStyle.SHORT, localeUk)}"
                            } ?: day.dateIso
                            Text("$label · Черга ${day.group}", fontWeight = FontWeight.SemiBold)
                            if (day.slots.isEmpty()) {
                                Text("—", color = MaterialTheme.colorScheme.onSurfaceVariant)
                            } else {
                                day.slots.forEach { slot ->
                                    Text("${slot.startIso.takeLast(5)} – ${slot.endIso.takeLast(5)}")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun LocationsScreen(state: HomeUiState, viewModel: MainViewModel) {
    var showDialog by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }
    var groupText by remember { mutableStateOf("") }
    var newRegion by remember { mutableStateOf("kyiv-city") }
    var lead by remember { mutableStateOf(10) }

    LazyColumn(Modifier.fillMaxSize().statusBarsPadding().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Локації", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                IconButton(onClick = { showDialog = true }) { Icon(Icons.Default.Add, contentDescription = "Додати") }
            }
        }
        items(state.locations) { loc ->
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                onClick = { viewModel.selectLocation(loc.id) },
            ) {
                ListItem(
                    headlineContent = { Text(loc.name) },
                    supportingContent = {
                        Text("Група ${loc.group ?: "?"} · ${com.offoron.app.data.Regions.name(loc.region)}")
                    },
                    trailingContent = {
                        Row {
                            if (state.selected?.id == loc.id) Text("✓", color = onGreen())
                            IconButton(onClick = { viewModel.removeLocation(loc.id) }) {
                                Icon(Icons.Default.Delete, contentDescription = "Видалити")
                            }
                        }
                    },
                )
            }
        }
        item {
            GlassCard(Modifier.fillMaxWidth()) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.NotificationsActive, contentDescription = null, tint = warnAmber())
                    Spacer(Modifier.size(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Сповіщення «вимкнули / повернули»", fontWeight = FontWeight.SemiBold)
                        Text("Миттєво, коли світло зникає або повертається",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(checked = state.alertsEnabled, onCheckedChange = { viewModel.setAlerts(it) })
                }
            }
        }
        item {
            GlassCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Text("Нагадування заздалегідь", fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(12.dp))
                    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                        listOf(5, 10, 15, 30).forEachIndexed { i, minutes ->
                            SegmentedButton(
                                selected = lead == minutes,
                                onClick = {
                                    lead = minutes
                                    viewModel.setLeadMinutes(minutes)
                                },
                                shape = SegmentedButtonDefaults.itemShape(i, 4),
                            ) { Text("${minutes} хв") }
                        }
                    }
                }
            }
        }
    }

    if (showDialog) {
        LaunchedEffect(newRegion) { viewModel.loadQueues(newRegion) }
        AlertDialog(
            onDismissRequest = {
                showDialog = false
                name = ""; groupText = ""
            },
            title = { Text("Нова локація") },
            text = {
                Column(
                    Modifier.imePadding().safeDrawingPadding().verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Назва (дім, офіс)") })
                    RegionDropdown(selected = newRegion, onSelect = { newRegion = it })
                    if (state.regionQueues.isNotEmpty()) {
                        Text("Обери чергу з графіка:", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            state.regionQueues.forEach { q ->
                                FilterChip(
                                    selected = com.offoron.app.data.QueueKey.normalize(groupText) == q,
                                    onClick = { groupText = q },
                                    label = { Text(q) },
                                )
                            }
                        }
                    }
                    OutlinedTextField(value = groupText,
                        onValueChange = { raw ->
                            groupText = raw.filter { it.isDigit() || it == '.' || it == ',' }.take(5)
                        },
                        label = { Text("Номер групи/черги, напр. 1.2") },
                        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                            keyboardType = androidx.compose.ui.text.input.KeyboardType.Decimal,
                        ),
                        singleLine = true,
                        supportingText = { Text("Пиши як у графіку обленерго: 27 або 1.2 — можна пропустити") })
                }
            },
            confirmButton = {
                TextButton(
                    enabled = name.isNotBlank(),
                    onClick = {
                        viewModel.addLocation(name.trim(), com.offoron.app.data.QueueKey.normalize(groupText), newRegion)
                        name = ""; groupText = ""
                        showDialog = false
                    },
                ) { Text("Додати") }
            },
            dismissButton = { TextButton(onClick = { showDialog = false }) { Text("Скасувати") } },
        )
    }
}
