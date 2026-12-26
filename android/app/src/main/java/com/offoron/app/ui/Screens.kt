package com.offoron.app.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.layout.navigationBarsPadding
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
import androidx.compose.foundation.layout.width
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.offoron.app.data.model.OutageSlot
import com.offoron.app.data.model.PowerState
import kotlinx.coroutines.delay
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun QueuePicker(
    queues: List<String>,
    selected: String?,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var query by remember(queues) { mutableStateOf("") }
    var showAll by remember(queues) { mutableStateOf(false) }
    val many = queues.size > 12
    val shown = remember(queues, query, showAll) {
        val base = if (query.isBlank()) queues
            else queues.filter { it.contains(query.trim()) }
        if (many && query.isBlank() && !showAll) base.take(24) else base
    }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (many) {
            OutlinedTextField(
                value = query,
                onValueChange = { raw -> query = raw.filter { it.isDigit() || it == '.' }.take(5) },
                label = { Text("Пошук черги, напр. 34") },
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                singleLine = true,
                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                    keyboardType = androidx.compose.ui.text.input.KeyboardType.Decimal,
                ),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (shown.isEmpty() && query.isNotBlank()) {
            Text("Нічого не знайдено — впиши номер вручну нижче.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                shown.forEach { q ->
                    PillChip(
                        selected = selected == q,
                        onClick = { onSelect(q) },
                        label = { Text(q) },
                    )
                }
            }
        }
        if (many && query.isBlank() && !showAll && queues.size > shown.size) {
            TextButton(onClick = { showAll = true }) {
                Text("Показати всі ${queues.size} черг")
            }
        }
    }
}

private fun kyivNowMinutes(): Int {
    val t = java.time.ZonedDateTime.now(java.time.ZoneId.of("Europe/Kyiv"))
    return t.hour * 60 + t.minute
}

@Composable
private fun nowMinutes(): Int {
    var minutes by remember { mutableIntStateOf(kyivNowMinutes()) }
    LaunchedEffect(Unit) {
        while (true) {
            minutes = kyivNowMinutes()
            delay(30_000)
        }
    }
    return minutes
}

/** start/end minutes of day; end is pushed past midnight when the window wraps. */
private fun parseSlot(slot: OutageSlot): Pair<Int, Int>? {
    fun mins(iso: String): Int? {
        val hm = iso.takeLast(5)
        if (hm.length != 5 || hm[2] != ':') return null
        val h = hm.substring(0, 2).toIntOrNull() ?: return null
        val m = hm.substring(3).toIntOrNull() ?: return null
        return h * 60 + m
    }
    val s = mins(slot.startIso) ?: return null
    var e = mins(slot.endIso) ?: return null
    if (e <= s) e += 24 * 60
    return s to e
}

@Composable
private fun DayTimeline(
    slots: List<Pair<Int, Int>>,
    nowMin: Int?,
    modifier: Modifier = Modifier,
) {
    val track = MaterialTheme.colorScheme.surfaceContainerHigh
    val seg = warnAmber()
    val marker = MaterialTheme.colorScheme.onSurface
    val grow = remember { androidx.compose.animation.core.Animatable(0f) }
    LaunchedEffect(Unit) { grow.animateTo(1f, tween(900)) }
    Canvas(modifier.fillMaxWidth().height(30.dp)) {
        val barH = 10.dp.toPx()
        val y = (size.height - barH) / 2
        val r = barH / 2
        drawRoundRect(color = track, size = Size(size.width, barH), cornerRadius = CornerRadius(r))
        slots.forEach { (s, e) ->
            val x0 = size.width * (s.coerceIn(0, 1440) / 1440f)
            val x1 = x0 + (size.width * (e.coerceIn(0, 1440) / 1440f) - x0) * grow.value
            if (x1 - x0 > barH * 0.4f) {
                drawRoundRect(
                    color = seg,
                    topLeft = Offset(x0, y),
                    size = Size((x1 - x0).coerceAtLeast(barH), barH),
                    cornerRadius = CornerRadius(r),
                )
            }
        }
        nowMin?.let { n ->
            if (n in 0..1440) {
                val x = size.width * (n / 1440f)
                drawCircle(marker, radius = 4.5.dp.toPx(), center = Offset(x, y))
            }
        }
    }
}

@Composable
private fun HomeHero(
    power: PowerState,
    description: String?,
    hint: String?,
    hasSnapshot: Boolean,
    hasSchedule: Boolean,
    loading: Boolean,
    onRetry: () -> Unit,
) {
    val color by androidx.compose.animation.animateColorAsState(
        when (power) {
            PowerState.ON -> onGreen()
            PowerState.OFF -> offRed()
            PowerState.UNKNOWN -> warnAmber()
        },
        tween(600), label = "color",
    )
    val title = when {
        power == PowerState.ON -> "Світло є"
        power == PowerState.OFF -> "Світла немає"
        loading -> "Перевіряємо…"
        !hasSnapshot -> "Дані ще не завантажені"
        !hasSchedule -> "Графік не опубліковано"
        else -> "Статус невідомий"
    }
    val pulse = rememberInfiniteTransition(label = "pulse")
    val beat by pulse.animateFloat(
        0.6f, 1f,
        infiniteRepeatable(tween(1600), RepeatMode.Reverse),
        label = "beat",
    )
    val glow = if (power == PowerState.ON) beat else 0.45f
    val fill = cardColor()
    val bounce = remember { androidx.compose.animation.core.Animatable(0.6f) }
    LaunchedEffect(power) {
        bounce.snapTo(0.6f)
        bounce.animateTo(1f, androidx.compose.animation.core.spring(dampingRatio = 0.45f, stiffness = 250f))
    }
    Column(
        Modifier.fillMaxWidth()
            .animateContentSize()
            .clip(androidx.compose.foundation.shape.RoundedCornerShape(32.dp))
            .background(Brush.verticalGradient(listOf(lerp(fill, color, 0.22f), fill)))
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.size(168.dp), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                val r = size.minDimension / 2
                drawCircle(color.copy(alpha = 0.10f * glow), radius = r)
                drawCircle(color.copy(alpha = 0.18f * glow), radius = r * 0.76f)
                drawCircle(color.copy(alpha = 0.28f * glow), radius = r * 0.54f)
            }
            Icon(Icons.Filled.Lightbulb, contentDescription = null, tint = color,
                modifier = Modifier.size(72.dp).graphicsLayer {
                    scaleX = bounce.value
                    scaleY = bounce.value
                })
        }
        Spacer(Modifier.height(12.dp))
        Text(title, style = MaterialTheme.typography.headlineLarge,
            fontWeight = FontWeight.ExtraBold,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        (hint ?: description)?.let {
            Spacer(Modifier.height(8.dp))
            Text(it, style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        }
        if (power == PowerState.UNKNOWN) {
            Spacer(Modifier.height(16.dp))
            androidx.compose.material3.FilledTonalButton(onClick = onRetry, enabled = !loading) {
                Text("Перевірити ще раз")
            }
        }
    }
}

/** Capsule chip: the selected one is solid, like in the reference design. */
@Composable
private fun PillChip(selected: Boolean, onClick: () -> Unit, label: @Composable () -> Unit) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = label,
        shape = CircleShape,
        colors = androidx.compose.material3.FilterChipDefaults.filterChipColors(
            selectedContainerColor = MaterialTheme.colorScheme.onSurface,
            selectedLabelColor = MaterialTheme.colorScheme.surface,
        ),
        modifier = Modifier.height(40.dp),
    )
}

/** Friendly placeholder for tabs that have nothing to show yet. */
@Composable
private fun EmptyState(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, text: String) {
    val appear = remember { androidx.compose.animation.core.Animatable(0f) }
    LaunchedEffect(Unit) { appear.animateTo(1f, tween(600)) }
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 48.dp)
            .graphicsLayer {
                alpha = appear.value
                translationY = (1f - appear.value) * 40f
            },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier.size(112.dp).clip(CircleShape)
                .background(MaterialTheme.colorScheme.secondaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(52.dp),
                tint = MaterialTheme.colorScheme.primary)
        }
        Spacer(Modifier.height(20.dp))
        Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        Spacer(Modifier.height(8.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center)
    }
}

/** Floating pill bar: the active tab is a light capsule with its label. */
@Composable
private fun FloatingNavBar(
    tabs: List<Pair<androidx.compose.ui.graphics.vector.ImageVector, String>>,
    selected: Int,
    onSelect: (Int) -> Unit,
) {
    Box(
        Modifier.fillMaxWidth()
            .background(MaterialTheme.colorScheme.background)
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            Modifier.widthIn(max = 420.dp).fillMaxWidth()
                .clip(CircleShape)
                .background(Color(0xFF2C2C2E))
                .padding(6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            tabs.forEachIndexed { index, (icon, label) ->
                val active = index == selected
                val ink by androidx.compose.animation.animateColorAsState(
                    if (active) Color(0xFF17191C) else Color.White, tween(300), label = "ink",
                )
                val capsule by androidx.compose.animation.animateColorAsState(
                    if (active) Color.White else Color.White.copy(alpha = 0f), tween(300), label = "capsule",
                )
                Row(
                    Modifier.clip(CircleShape)
                        .background(capsule)
                        .selectable(selected = active, role = Role.Tab) { onSelect(index) }
                        .animateContentSize()
                        .height(48.dp)
                        .widthIn(min = 48.dp)
                        .padding(horizontal = if (active) 16.dp else 12.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(icon, contentDescription = if (active) null else label, tint = ink)
                    if (active) {
                        Spacer(Modifier.width(8.dp))
                        Text(label, color = ink, fontWeight = FontWeight.SemiBold, maxLines = 1,
                            style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
    }
}

@Composable
fun OffOrOnAppRoot(viewModel: MainViewModel) {
    val state by viewModel.state.collectAsState()
    var tab by rememberSaveable { mutableStateOf(0) }
    val snackbar = remember { SnackbarHostState() }
    val haptics = LocalHapticFeedback.current
    // Rapid double-taps punch through the AnimatedContent transition and can
    // strand the selection one tab away from the visible screen.
    val lastTabTap = remember { longArrayOf(0L) }
    fun selectTab(index: Int) {
        val t = System.currentTimeMillis()
        if (t - lastTabTap[0] < 250) return
        lastTabTap[0] = t
        if (index != tab) haptics.performHapticFeedback(HapticFeedbackType.ContextClick)
        tab = index
    }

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
                                onClick = { selectTab(index) },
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
                FloatingNavBar(tabIcons, tab, ::selectTab)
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

    Column(Modifier.fillMaxSize().padding(16.dp)) {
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
            EmptyState(Icons.Outlined.LocationOn, "Оберіть свою чергу",
                "Виберіть локацію з номером групи, і тут з’явиться статистика.")
            return@Column
        }
        if (stats.isEmpty()) {
            EmptyState(Icons.Outlined.Insights, "Поки порожньо",
                "Історія накопичується сама після оновлень графіка. Загляньте трохи згодом.")
            return@Column
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            GlassCard(Modifier.weight(1f), tint = offRed(), corner = 24.dp) {
                Column(Modifier.padding(16.dp)) {
                    Text("${totalMin / 60}г ${totalMin % 60}хв", style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.ExtraBold, color = offRed())
                    Text("загалом вимкнено", style = MaterialTheme.typography.bodySmall)
                }
            }
            GlassCard(Modifier.weight(1f), tint = warnAmber(), corner = 24.dp) {
                Column(Modifier.padding(16.dp)) {
                    Text("$totalSlots", style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.ExtraBold, color = warnAmber())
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
                val red = day.totalMinutes > 0
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        listOf(
                            if (red) barRed else barGreenFaint,
                            if (red) barRed.copy(alpha = 0.45f) else barGreenFaint.copy(alpha = 0.5f),
                        ),
                        startY = size.height - h,
                    ),
                    topLeft = Offset(startX + i * barW + barW * 0.15f, size.height - h),
                    size = Size(barW * 0.7f, h),
                    cornerRadius = CornerRadius(8f, 8f),
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            val firstLabel = stats.first().dateIso.takeLast(5)
            val lastLabel = stats.last().dateIso.takeLast(5)
            if (firstLabel == lastLabel) {
                Spacer(Modifier.weight(1f))
                Text(firstLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.weight(1f))
            } else {
                Text(firstLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(lastLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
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
    val now = nowMinutes()
    val homeHaptics = LocalHapticFeedback.current
    LaunchedEffect(state.error) {
        state.error?.let { snackbar.showSnackbar(it) }
    }
    androidx.compose.material3.pulltorefresh.PullToRefreshBox(
        isRefreshing = state.loading,
        onRefresh = { viewModel.refresh(force = true) },
        modifier = Modifier.fillMaxSize(),
    ) {
    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 28.dp),
    ) {
        item {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        selected?.name ?: "Додайте локацію",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.weight(1f),
                    )
                    androidx.compose.material3.FilledIconButton(onClick = { viewModel.refresh(force = true) }) {
                        if (state.loading) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                        else Icon(Icons.Default.Refresh, contentDescription = "Оновити")
                    }
                }
                state.snapshot?.let { snap ->
                    val ageMin = ((System.currentTimeMillis() - snap.fetchedAtEpochMs) / 60_000L).toInt()
                    val stamp = java.time.Instant.ofEpochMilli(snap.fetchedAtEpochMs)
                        .atZone(java.time.ZoneId.of("Europe/Kyiv"))
                        .toLocalTime().format(java.time.format.DateTimeFormatter.ofPattern("HH:mm"))
                    Text(
                        when {
                            ageMin < 1 -> "дані оновлено щойно"
                            ageMin < 120 -> "дані оновлено $stamp"
                            else -> "дані з кешу $stamp · ${ageMin / 60} год тому"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = if (ageMin < 120) MaterialTheme.colorScheme.onSurfaceVariant else warnAmber(),
                    )
                }
                if (state.locations.size > 1) {
                    Spacer(Modifier.height(10.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                    ) {
                        state.locations.forEach { loc ->
                            val isActive = loc.id == selected?.id
                            PillChip(
                                selected = isActive,
                                onClick = {
                                    if (!isActive) {
                                        homeHaptics.performHapticFeedback(HapticFeedbackType.ContextClick)
                                        viewModel.selectLocation(loc.id)
                                    }
                                },
                                label = {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        // groupMap only describes the selected region —
                                        // never paint a dot for a location elsewhere.
                                        val ps = if (loc.region == selected?.region)
                                            state.groupMap[com.offoron.app.data.QueueKey.normalize(loc.group ?: "")]
                                        else null
                                        if (loc.group != null && ps != null && ps != com.offoron.app.data.model.PowerState.UNKNOWN) {
                                            Box(
                                                Modifier.size(8.dp).clip(CircleShape)
                                                    .background(
                                                        if (ps == com.offoron.app.data.model.PowerState.OFF) offRed() else onGreen(),
                                                    ),
                                            )
                                            Spacer(Modifier.size(6.dp))
                                        }
                                        Text(loc.name)
                                    }
                                },
                            )
                        }
                    }
                }
            }
        }
        item {
            HomeHero(
                power = state.status?.state ?: PowerState.UNKNOWN,
                description = state.status?.description,
                hint = viewModel.nextOutageHint(),
                hasSnapshot = state.snapshot != null,
                hasSchedule = !state.snapshot?.days.isNullOrEmpty(),
                loading = state.loading,
                onRetry = { viewModel.refresh(force = true) },
            )
        }
        if (!state.snapshot?.days.isNullOrEmpty()) item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Сьогодні", style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                val dayPairs = viewModel.todaySlots().flatMap { it.slots }.mapNotNull { parseSlot(it) }
                if (dayPairs.isNotEmpty()) {
                    val total = dayPairs.sumOf { it.second - it.first }
                    Box(
                        Modifier.clip(CircleShape)
                            .background(MaterialTheme.colorScheme.secondaryContainer)
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                    ) {
                        Text("~${total / 60}г ${total % 60}хв",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSecondaryContainer)
                    }
                }
            }
        }
        if (selected?.group == null && selected != null) {
            item {
                Text("Для цієї локації не вказано номер групи — тож точний статус «зараз» недоступний. " +
                    "Відкрий «Локації» → додай локацію з номером черги з платіжки або сайту обленерго (буває у форматі 1.2).",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (selected == null) {
            item { Text("Немає збережених локацій — натисни «+» на вкладці «Локації» і вкажи назву, область та номер групи.") }
        } else {
            val today = viewModel.todaySlots().flatMap { it.slots}
            val snapDays = state.snapshot?.days ?: emptyList()
            val groupMissing = selected.group != null && snapDays.isNotEmpty() &&
                snapDays.none { it.group == selected.group }
            if (today.isEmpty()) {
                item {
                    when {
                        snapDays.isEmpty() -> Unit
                        groupMissing -> GlassCard(Modifier.fillMaxWidth(), tint = warnAmber(), corner = 24.dp) {
                            Row(Modifier.padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Outlined.Info, contentDescription = null, tint = warnAmber(),
                                    modifier = Modifier.size(28.dp))
                                Spacer(Modifier.size(14.dp))
                                Column {
                                    Text("Черги ${selected.group} немає в графіку", fontWeight = FontWeight.Bold)
                                    Spacer(Modifier.height(2.dp))
                                    Text("Перевір номер у «Локаціях» — для «${com.offoron.app.data.Regions.name(selected.region)}» опубліковані інші черги.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                        else -> GlassCard(Modifier.fillMaxWidth(), tint = onGreen(), corner = 24.dp) {
                            Row(Modifier.padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.Check, contentDescription = null, tint = onGreen(),
                                    modifier = Modifier.size(28.dp))
                                Spacer(Modifier.size(14.dp))
                                Column {
                                    Text("Сьогодні без вимкнень", fontWeight = FontWeight.Bold)
                                    Spacer(Modifier.height(2.dp))
                                    Text("За графіком світло не чіпатимуть — стежимо далі.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            } else {
                item {
                    GlassCard(Modifier.fillMaxWidth(), corner = 24.dp) {
                        Column(Modifier.padding(18.dp)) {
                            Text("Хронологія дня", style = MaterialTheme.typography.titleSmall)
                            Spacer(Modifier.height(12.dp))
                            DayTimeline(
                                today.mapNotNull { parseSlot(it) },
                                if (selected.group != null) now else null,
                            )
                            Spacer(Modifier.height(4.dp))
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                listOf("00:00", "06:00", "12:00", "18:00", "24:00").forEach {
                                    Text(it, style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
                items(today) { slot ->
                    val pr = parseSlot(slot)
                    val phase = when {
                        pr == null -> 0
                        pr.second <= now -> 2
                        pr.first <= now -> 1
                        else -> 0
                    }
                    GlassCard(
                        Modifier.animateItem().fillMaxWidth(),
                        corner = 18.dp,
                        tint = if (phase == 1) warnAmber() else null,
                    ) {
                        Row(Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                Modifier.width(4.dp).height(38.dp)
                                    .clip(CircleShape)
                                    .background(
                                        when (phase) {
                                            1 -> warnAmber()
                                            2 -> unknownGray()
                                            else -> onGreen()
                                        },
                                    ),
                            )
                            Spacer(Modifier.size(14.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    "${slot.startIso.takeLast(5)} – ${slot.endIso.takeLast(5)}",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = if (phase == 2) MaterialTheme.colorScheme.onSurfaceVariant
                                            else MaterialTheme.colorScheme.onSurface,
                                )
                                pr?.let { (s, e) ->
                                    Text("${(e - s) / 60} год ${(e - s) % 60} хв",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            when (phase) {
                                1 -> Box(
                                    Modifier.clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.secondaryContainer)
                                        .padding(horizontal = 12.dp, vertical = 6.dp),
                                ) {
                                    Text("зараз", style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer)
                                    }
                                2 -> Text("минало", style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
        state.error?.let { err ->
            item { Text(err, color = offRed()) }
        }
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
    LazyColumn(Modifier.fillMaxSize().padding(16.dp)) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Мапа", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold, modifier = Modifier.weight(1f))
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
            LocationMapCard(state.locations, state.groupMap,
                Modifier.fillMaxWidth().clip(androidx.compose.foundation.shape.RoundedCornerShape(24.dp)),
                region = region, selectedId = state.selected?.id)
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
                        Text("Натисни кнопку оновлення вгорі — тут зʼявляться всі черги області з їхнім статусом просто зараз.",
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
            @OptIn(ExperimentalLayoutApi::class)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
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
            Text("На мапі — твої локації з номером черги, нижче — всі черги області. " +
                "Джерело: outage-data-ua, резерв — YASNO.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun ScheduleScreen(state: HomeUiState) {
    val days = state.snapshot?.days?.sortedBy { it.dateIso } ?: emptyList()
    val groups = days.map { it.group }.distinct().sortedWith(com.offoron.app.data.QueueKey.comparator)
    val myGroup = state.selected?.group
    var group by remember(myGroup, days.size) {
        mutableStateOf(if (myGroup != null && days.any { it.group == myGroup }) myGroup else null)
    }
    val now = nowMinutes()
    val todayIso = java.time.LocalDate.now(java.time.ZoneId.of("Europe/Kyiv")).toString()

    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Text("Графік відключень", style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.ExtraBold)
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
                PillChip(selected = group == null, onClick = { group = null }, label = { Text("Всі", maxLines = 1) })
                groups.forEach { g ->
                    PillChip(selected = group == g, onClick = { group = g }, label = { Text("Черга $g", maxLines = 1) })
                }
            }
            Spacer(Modifier.height(12.dp))
        }
        val shown = days.filter { group == null || it.group == group }
        if (shown.isEmpty()) {
            Text(
                if (snap?.days != null && snap.days.isEmpty())
                    "Для області «${com.offoron.app.data.Regions.name(snap.region)}» обленерго ще не опублікувало черги на найближчі дні. Спробуй оновити пізніше або обери іншу область на вкладці «Мапа»."
                else
                    "Графік ще не завантажено. Відкрий вкладку «Головна» і натисни ⏺ оновлення — або перевір, чи для твоєї області є дані на вкладці «Мапа».",
            )
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 28.dp)) {
                items(shown) { day ->
                    GlassCard(Modifier.fillMaxWidth(), corner = 22.dp) {
                        Column(Modifier.padding(14.dp)) {
                            val date = runCatching { LocalDate.parse(day.dateIso) }.getOrNull()
                            val label = date?.let {
                                "${it.dayOfMonth} ${it.month.getDisplayName(TextStyle.SHORT, localeUk)}" +
                                    " · ${it.dayOfWeek.getDisplayName(TextStyle.SHORT, localeUk)}"
                            } ?: day.dateIso
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("$label · Черга ${day.group}", fontWeight = FontWeight.Bold,
                                    modifier = Modifier.weight(1f))
                                if (day.dateIso == todayIso) {
                                    Box(
                                        Modifier.clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.primary)
                                            .padding(horizontal = 10.dp, vertical = 4.dp),
                                    ) {
                                        Text("сьогодні", style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onPrimary)
                                    }
                                }
                            }
                            if (day.slots.isEmpty()) {
                                Spacer(Modifier.height(6.dp))
                                Text("—", color = MaterialTheme.colorScheme.onSurfaceVariant)
                            } else {
                                Spacer(Modifier.height(10.dp))
                                DayTimeline(
                                    day.slots.mapNotNull { parseSlot(it) },
                                    if (day.dateIso == todayIso) now else null,
                                )
                                Spacer(Modifier.height(8.dp))
                                day.slots.forEach { slot ->
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Box(Modifier.size(7.dp).background(warnAmber(), CircleShape))
                                        Spacer(Modifier.size(10.dp))
                                        Text("${slot.startIso.takeLast(5)} – ${slot.endIso.takeLast(5)}",
                                            style = MaterialTheme.typography.bodyMedium)
                                    }
                                    Spacer(Modifier.height(4.dp))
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
    var editing by remember { mutableStateOf<com.offoron.app.data.model.UserLocation?>(null) }
    var name by remember { mutableStateOf("") }
    var groupText by remember { mutableStateOf("") }
    var newRegion by remember { mutableStateOf("kyiv-city") }
    var lead by remember { mutableStateOf(viewModel.leadMinutes()) }

    LazyColumn(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 28.dp)) {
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
                Column {
                ListItem(
                    headlineContent = { Text(loc.name) },
                    supportingContent = {
                        Text("Група ${loc.group ?: "?"} · ${com.offoron.app.data.Regions.name(loc.region)}")
                    },
                    trailingContent = {
                        Row {
                            if (state.selected?.id == loc.id) Text("✓", color = onGreen())
                            IconButton(onClick = {
                                editing = loc
                                name = loc.name
                                groupText = loc.group ?: ""
                                newRegion = loc.region
                            }) {
                                Icon(Icons.Outlined.Edit, contentDescription = "Редагувати")
                            }
                            IconButton(onClick = { viewModel.removeLocation(loc.id) }) {
                                Icon(Icons.Default.Delete, contentDescription = "Видалити")
                            }
                        }
                    },
                )
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(if (loc.notify) "Сповіщення увімкнені" else "Сповіщення вимкнені",
                        modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Switch(checked = loc.notify, enabled = state.alertsEnabled,
                        onCheckedChange = { viewModel.setLocationNotify(loc, it) })
                }
                }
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
        item {
            val context = androidx.compose.ui.platform.LocalContext.current
            GlassCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Text("Тема", fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(12.dp))
                    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                        listOf("Авто", "Світла", "Темна").forEachIndexed { i, title ->
                            SegmentedButton(
                                selected = ThemeChoice.mode == i,
                                onClick = { ThemeChoice.set(context, i) },
                                shape = SegmentedButtonDefaults.itemShape(i, 3),
                            ) { Text(title) }
                        }
                    }
                }
            }
        }
    }

    if (showDialog || editing != null) {
        LaunchedEffect(newRegion) { viewModel.loadQueues(newRegion) }
        AlertDialog(
            onDismissRequest = {
                showDialog = false
                editing = null
                name = ""; groupText = ""
            },
            title = { Text(if (editing != null) "Редагувати локацію" else "Нова локація") },
            text = {
                Column(
                    Modifier.imePadding().safeDrawingPadding().verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Назва (дім, офіс)") })
                    RegionDropdown(selected = newRegion, onSelect = { newRegion = it })
                    if (state.regionQueues.isNotEmpty()) {
                        Text("Обери чергу з графіка:", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        QueuePicker(
                            queues = state.regionQueues,
                            selected = com.offoron.app.data.QueueKey.normalize(groupText),
                            onSelect = { groupText = it },
                        )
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
                        val g = com.offoron.app.data.QueueKey.normalize(groupText)
                        val ed = editing
                        if (ed != null) viewModel.updateLocation(ed.id, name.trim(), g, newRegion)
                        else viewModel.addLocation(name.trim(), g, newRegion)
                        name = ""; groupText = ""
                        editing = null
                        showDialog = false
                    },
                ) { Text(if (editing != null) "Зберегти" else "Додати") }
            },
            dismissButton = { TextButton(onClick = { showDialog = false; editing = null }) { Text("Скасувати") } },
        )
    }
}
