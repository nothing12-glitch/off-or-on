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
                        MaterialTheme.colorScheme.background, warnAmber(), 0.07f,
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
                            Box(
                                Modifier.size(132.dp).clip(CircleShape)
                                    .background(
                                        androidx.compose.ui.graphics.lerp(
                                            cardColor(), warnAmber(), 0.14f,
                                        ),
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    Icons.Filled.Lightbulb, contentDescription = null,
                                    tint = warnAmber(), modifier = Modifier.size(72.dp),
                                )
                            }
                            Spacer(Modifier.height(32.dp))
                            Text("Off or On?", style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.ExtraBold)
                            Spacer(Modifier.height(10.dp))
                            Text(
                                "Показує, коли вимкнуть і повернуть світло —\nза графіками outage-data-ua та YASNO, без реклами й зайвого.",
                                textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        1 -> {
                            Box(
                                Modifier.size(104.dp).clip(CircleShape)
                                    .background(
                                        androidx.compose.ui.graphics.lerp(
                                            cardColor(), warnAmber(), 0.14f,
                                        ),
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(Icons.Filled.LocationOn, null, tint = warnAmber(), modifier = Modifier.size(52.dp))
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
                                            cardColor(), warnAmber(), 0.14f,
                                        ),
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(Icons.Filled.Numbers, null, tint = warnAmber(), modifier = Modifier.size(52.dp))
                            }
                            Spacer(Modifier.height(20.dp))
                            Text("Номер групи відключень", style = MaterialTheme.typography.titleLarge,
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
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.fillMaxWidth(0.85f),
                                ) {
                                    ui.regionQueues.forEach { q ->
                                        FilterChip(
                                            selected = groupText == q,
                                            onClick = { groupText = q },
                                            label = { Text(q) },
                                        )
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
                                if (selected) warnAmber()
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
                    Text("Далі", fontWeight = FontWeight.Bold, modifier = Modifier.padding(end = 8.dp))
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
