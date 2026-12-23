package com.offoron.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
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

@Composable
fun OnboardingScreen(viewModel: MainViewModel) {
    var name by remember { mutableStateOf("Дім") }
    var region by remember { mutableStateOf("kyiv") }
    var groupText by remember { mutableStateOf("") }
    val pagerState = rememberPagerState(pageCount = { 3 })
    val scope = rememberCoroutineScope()

    Box(
        Modifier.fillMaxSize().background(
            Brush.verticalGradient(listOf(Color(0xFF0B0F14), Color(0xFF101826), Color(0xFF0D1219))),
        ),
    ) {
        Column(
            Modifier.fillMaxSize().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            HorizontalPager(state = pagerState, modifier = Modifier.weight(1f)) { page ->
                Column(
                    Modifier.fillMaxSize(),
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
                                "Знає, коли вимкнуть і повернуть світло —\nза графіками YASNO та ДТЕК, без зайвого.",
                                textAlign = TextAlign.Center, color = Color(0xFF8A94A8),
                            )
                        }
                        1 -> {
                            Icon(Icons.Filled.LocationOn, null, tint = Color(0xFFFFC93C), modifier = Modifier.size(64.dp))
                            Spacer(Modifier.height(20.dp))
                            Text("Де ти?", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(20.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(selected = region == "kyiv", onClick = { region = "kyiv" }, label = { Text("Київ") })
                                FilterChip(selected = region == "dnipro", onClick = { region = "dnipro" }, label = { Text("Дніпро") })
                            }
                            Spacer(Modifier.height(16.dp))
                            OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Назва локації (дім, офіс)") })
                        }
                        else -> {
                            Icon(Icons.Filled.Numbers, null, tint = Color(0xFFEF6C00), modifier = Modifier.size(64.dp))
                            Spacer(Modifier.height(20.dp))
                            Text("Номер групи відключень", style = MaterialTheme.typography.titleLarge,
                                textAlign = TextAlign.Center, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(10.dp))
                            Text(
                                "Є у платіжках, на сайті ДТЕК або в чаті ОСББ.\nМожна пропустити і додати пізніше.",
                                textAlign = TextAlign.Center, color = Color(0xFF8A94A8),
                                style = MaterialTheme.typography.bodyMedium,
                            )
                            Spacer(Modifier.height(20.dp))
                            OutlinedTextField(
                                value = groupText,
                                onValueChange = { groupText = it.filter(Char::isDigit).take(2) },
                                label = { Text("напр. 27") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(0.4f),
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
                        viewModel.finishOnboarding(name.trim().ifBlank { "Дім" }, region, groupText.toIntOrNull())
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
