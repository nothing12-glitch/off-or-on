package com.offoron.app.ui

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Numbers
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OnboardingScreen(viewModel: MainViewModel) {
    var name by remember { mutableStateOf("Дім") }
    var region by remember { mutableStateOf("kyiv-city") }
    var groupText by remember { mutableStateOf("") }
    val pagerState = rememberPagerState(pageCount = { 3 })
    val scope = rememberCoroutineScope()
    val ui by viewModel.state.collectAsState()

    LaunchedEffect(region) {
        groupText = ""
        viewModel.loadQueues(region)
    }

    Box(
        Modifier.fillMaxSize().background(
            Brush.verticalGradient(
                listOf(
                    androidx.compose.ui.graphics.lerp(
                        MaterialTheme.colorScheme.background, MaterialTheme.colorScheme.primary, 0.07f,
                    ),
                    MaterialTheme.colorScheme.background,
                ),
            ),
        ),
    ) {
        Column(
            Modifier.fillMaxSize().safeDrawingPadding().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            HorizontalPager(state = pagerState, modifier = Modifier.weight(1f)) { page ->
                Column(
                    Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    when (page) {
                        0 -> {
                            NightScene(Modifier.fillMaxWidth().height(300.dp))
                            Spacer(Modifier.height(24.dp))
                            Text("Off or On?", style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.ExtraBold)
                            Spacer(Modifier.height(10.dp))
                            Text(
                                "Дізнавайтеся, коли вимкнуть світло, і встигайте все зарядити.",
                                textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        1 -> {
                            Box(
                                Modifier.size(104.dp).clip(CircleShape)
                                    .background(
                                        androidx.compose.ui.graphics.lerp(
                                            cardColor(), MaterialTheme.colorScheme.primary, 0.14f,
                                        ),
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(Icons.Filled.LocationOn, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(52.dp))
                            }
                            Spacer(Modifier.height(20.dp))
                            Text("Де ти?", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(20.dp))
                            RegionDropdown(selected = region, onSelect = { region = it })
                            Spacer(Modifier.height(16.dp))
                            OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Назва локації (дім, офіс)") }, modifier = Modifier.imePadding())
                            Spacer(Modifier.height(12.dp))
                            Text("Область будь-коли можна змінити на вкладці «Мапа».",
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        else -> {
                            Box(
                                Modifier.size(104.dp).clip(CircleShape)
                                    .background(
                                        androidx.compose.ui.graphics.lerp(
                                            cardColor(), MaterialTheme.colorScheme.primary, 0.14f,
                                        ),
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(Icons.Filled.Numbers, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(52.dp))
                            }
                            Spacer(Modifier.height(20.dp))
                            Text("Яка у вас черга?", style = MaterialTheme.typography.titleLarge,
                                textAlign = TextAlign.Center, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(10.dp))
                            Text(
                                "Обери свою чергу зі списку нижче — він взятий з актуального графіка для області " +
                                    "«${com.offoron.app.data.Regions.name(region)}». Якщо немає у списку, впиши вручну " +
                                    "(27 або 1.2 з платіжки). Можна пропустити і додати пізніше.",
                                textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                style = MaterialTheme.typography.bodyMedium,
                            )
                            Spacer(Modifier.height(16.dp))
                            if (ui.regionQueues.isNotEmpty()) {
                                val chosen = com.offoron.app.data.QueueKey.normalize(groupText)
                                ui.regionQueues.chunked(2).forEach { pair ->
                                    Row(Modifier.fillMaxWidth().padding(bottom = 8.dp),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        pair.forEach { q ->
                                            val on = q == chosen
                                            Button(
                                                onClick = { groupText = q },
                                                modifier = Modifier.weight(1f).height(60.dp),
                                                shape = androidx.compose.foundation.shape.RoundedCornerShape(22.dp),
                                                colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                                                    containerColor = if (on) MaterialTheme.colorScheme.primary else cardColor(),
                                                    contentColor = if (on) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                                ),
                                            ) { Text(q, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Black) }
                                        }
                                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                                    }
                                }
                                Spacer(Modifier.height(12.dp))
                            }
                            OutlinedTextField(
                                value = groupText,
                                onValueChange = { raw ->
                                    groupText = raw.filter { it.isDigit() || it == '.' || it == ',' }.take(5)
                                },
                                label = { Text("або впиши вручну, напр. 1.2") },
                                singleLine = true,
                                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                                    keyboardType = androidx.compose.ui.text.input.KeyboardType.Decimal,
                                ),
                                modifier = Modifier.fillMaxWidth(0.5f).imePadding(),
                            )
                        }
                    }
                }
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.padding(bottom = 18.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                repeat(3) { i ->
                    val selected = pagerState.currentPage == i
                    val dotWidth by androidx.compose.animation.core.animateDpAsState(
                        if (selected) 26.dp else 8.dp,
                        androidx.compose.animation.core.spring(
                            dampingRatio = 0.6f, stiffness = 380f,
                        ),
                        label = "dot",
                    )
                    Box(
                        Modifier
                            .height(8.dp)
                            .width(dotWidth)
                            .clip(CircleShape)
                            .background(
                                if (selected) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.outlineVariant
                            ),
                    )
                }
            }
            Button(
                onClick = {
                    if (pagerState.currentPage < 2) {
                        scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) }
                    } else {
                        viewModel.finishOnboarding(name.trim().ifBlank { "Дім" }, region,
                            com.offoron.app.data.QueueKey.normalize(groupText))
                    }
                },
                modifier = Modifier.fillMaxWidth().height(56.dp),
                shape = androidx.compose.foundation.shape.RoundedCornerShape(28.dp),
            ) {
                if (pagerState.currentPage < 2) {
                    Text(if (pagerState.currentPage == 0) "Обрати свою чергу" else "Далі", fontWeight = FontWeight.Bold, modifier = Modifier.padding(end = 8.dp))
                    Icon(Icons.Filled.ArrowForward, contentDescription = null)
                } else {
                    Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.padding(end = 8.dp))
                    Text("Готово!", fontWeight = FontWeight.Bold)
                }
            }
            TextButton(onClick = { viewModel.skipOnboarding() }, modifier = Modifier.padding(top = 8.dp)) {
                Text("Пропустити", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/** Night village: a spark runs down the wires and the windows light up one house after another. */
@Composable
private fun NightScene(modifier: Modifier) {
    var time by remember { mutableStateOf(0f) }
    LaunchedEffect(Unit) {
        val motion = android.animation.ValueAnimator.areAnimatorsEnabled()
        if (!motion) time = 0.7f
        var start = 0L
        while (motion) {
            androidx.compose.runtime.withFrameMillis {
                if (start == 0L) start = it
                time = ((it - start) % 8000L) / 8000f
            }
        }
    }
    androidx.compose.foundation.Canvas(
        modifier.clip(androidx.compose.foundation.shape.RoundedCornerShape(36.dp)),
    ) {
        val w = size.width
        val h = size.height
        fun at(x: Float, y: Float) = androidx.compose.ui.geometry.Offset(x * w, y * h)
        val color = androidx.compose.ui.graphics.Color(0xFFFFC66B)
        drawRect(Brush.verticalGradient(listOf(
            androidx.compose.ui.graphics.Color(0xFF050914), androidx.compose.ui.graphics.Color(0xFF1D2B4A))))
        repeat(24) { i ->
            drawCircle(androidx.compose.ui.graphics.Color.White.copy(alpha = 0.6f), 2f,
                at((i * 0.379f) % 1f, (i * 0.213f) % 0.4f))
        }
        drawCircle(androidx.compose.ui.graphics.Color(0xFFE9EEF7), 0.07f * h, at(0.82f, 0.14f))
        val pole = androidx.compose.ui.graphics.Color(0xFF6A5A4A)
        drawLine(pole, at(0.5f, 0.24f), at(0.5f, 0.95f), 10f)
        drawLine(pole, at(0.42f, 0.27f), at(0.58f, 0.27f), 8f)
        listOf(0.05f to 0.48f, 0.69f to 0.45f, 0.14f to 0.74f, 0.62f to 0.75f).forEachIndexed { i, (x, y) ->
            val roofTop = at(x + 0.13f, y - 0.11f)
            val top = at(0.5f, 0.27f)
            drawLine(androidx.compose.ui.graphics.Color(0xFF56627D), top, roofTop, 2f)
            val arrive = 0.1f + i * 0.13f
            val run = (time - (arrive - 0.1f)) / 0.1f
            if (run in 0f..1f) {
                drawCircle(androidx.compose.ui.graphics.Color(0xFFFFF2B0), 8f,
                    androidx.compose.ui.geometry.lerp(top, roofTop, run))
            }
            val lit = time >= arrive && time < 0.9f
            if (lit) drawCircle(color.copy(alpha = 0.14f), 0.2f * w, at(x + 0.13f, y + 0.08f))
            val roof = androidx.compose.ui.graphics.Path().apply {
                moveTo((x - 0.02f) * w, y * h)
                lineTo(roofTop.x, roofTop.y)
                lineTo((x + 0.28f) * w, y * h)
                close()
            }
            drawPath(roof, androidx.compose.ui.graphics.Color(0xFF3A2F35))
            drawRect(androidx.compose.ui.graphics.Color(0xFF242B3D), at(x, y),
                androidx.compose.ui.geometry.Size(0.26f * w, 0.17f * h))
            listOf(0.035f, 0.155f).forEach { dx ->
                drawRect(if (lit) color else androidx.compose.ui.graphics.Color(0xFF121826), at(x + dx, y + 0.04f),
                    androidx.compose.ui.geometry.Size(0.07f * w, 0.07f * h))
            }
        }
    }
}
