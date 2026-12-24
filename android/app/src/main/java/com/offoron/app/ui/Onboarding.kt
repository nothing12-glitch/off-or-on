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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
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
            Brush.verticalGradient(listOf(Color(0xFF0B0F14), Color(0xFF101826), Color(0xFF0D1219))),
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
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.size(140.dp).background(
                                    Brush.radialGradient(listOf(Color(0x66FFC93C), Color.Transparent)),
                                    CircleShape,
                                ),
                            ) {
                                Icon(
                                    Icons.Filled.Lightbulb, contentDescription = null,
                                    tint = Color(0xFFFFD60A), modifier = Modifier.size(84.dp),
                                )
                            }
                            Spacer(Modifier.height(24.dp))
                            Text("Off or On?", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold)
                            Spacer(Modifier.height(10.dp))
                            Text(
                                "Показує, коли вимкнуть і повернуть світло —\nза графіками outage-data-ua та YASNO, без реклами й зайвого.",
                                textAlign = TextAlign.Center, color = Color(0xFF8A94A8),
                            )
                        }
                        1 -> {
                            Icon(Icons.Filled.LocationOn, null, tint = Color(0xFFFFC93C), modifier = Modifier.size(64.dp))
                            Spacer(Modifier.height(20.dp))
                            Text("Де ти?", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(20.dp))
                            RegionDropdown(selected = region, onSelect = { region = it })
                            Spacer(Modifier.height(16.dp))
                            OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Назва локації (дім, офіс)") }, modifier = Modifier.imePadding())
                            Spacer(Modifier.height(12.dp))
                            Text("Область будь-коли можна змінити на вкладці «Мапа».",
                                style = MaterialTheme.typography.bodySmall, color = Color(0xFF8A94A8))
                        }
                        else -> {
                            Icon(Icons.Filled.Numbers, null, tint = Color(0xFFEF6C00), modifier = Modifier.size(64.dp))
                            Spacer(Modifier.height(20.dp))
                            Text("Номер групи відключень", style = MaterialTheme.typography.titleLarge,
                                textAlign = TextAlign.Center, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(10.dp))
                            Text(
                                "Обери свою чергу зі списку нижче — він взятий з актуального графіка для області " +
                                    "«${com.offoron.app.data.Regions.name(region)}». Якщо немає у списку, впиши вручну " +
                                    "(27 або 1.2 з платіжки). Можна пропустити і додати пізніше.",
                                textAlign = TextAlign.Center, color = Color(0xFF8A94A8),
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
            Button(
                onClick = {
                    if (pagerState.currentPage < 2) {
                        scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) }
                    } else {
                        viewModel.finishOnboarding(name.trim().ifBlank { "Дім" }, region,
                            com.offoron.app.data.QueueKey.normalize(groupText))
                    }
                },
                modifier = Modifier.fillMaxWidth().height(52.dp),
            ) {
                Text(if (pagerState.currentPage < 2) "Далі" else "Готово!", fontWeight = FontWeight.Bold)
            }
            TextButton(onClick = { viewModel.skipOnboarding() }, modifier = Modifier.padding(top = 8.dp)) {
                Text("Пропустити", color = Color(0xFF8A94A8))
            }
        }
    }
}
