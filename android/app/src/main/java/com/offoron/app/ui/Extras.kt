package com.offoron.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.offoron.app.data.model.UserLocation

/** Tiles with the current state of each location; tap to switch to it. */
@Composable
internal fun LocationTiles(locations: List<UserLocation>, viewModel: MainViewModel, refreshKey: Any?) {
    val lines by produceState(emptyList<Triple<UserLocation, Boolean?, String>>(), locations, refreshKey) {
        value = viewModel.statusLines(locations)
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        lines.chunked(2).forEach { pair ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                pair.forEach { (loc, light, text) ->
                    Column(
                        Modifier.weight(1f).background(cardColor(), RoundedCornerShape(24.dp))
                            .clickable { viewModel.selectLocation(loc.id) }.padding(16.dp),
                    ) {
                        Box(Modifier.size(12.dp).background(
                            when (light) { true -> onGreen(); false -> offRed(); null -> MaterialTheme.colorScheme.outline },
                            RoundedCornerShape(6.dp)))
                        Spacer(Modifier.height(8.dp))
                        Text(loc.name, fontWeight = FontWeight.ExtraBold, maxLines = 1)
                        Text(text, style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

/** Shown once after the first launch. */
@Composable
internal fun NotifySetup(viewModel: MainViewModel, onDone: () -> Unit) {
    var lead by remember { mutableStateOf(viewModel.leadMinutes()) }
    Column(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)
            .systemBarsPadding().padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text("Коли вас попередити?", style = MaterialTheme.typography.headlineLarge,
            color = MaterialTheme.colorScheme.onBackground)
        Text("Повідомимо, коли світло вимкнуть чи увімкнуть, і нагадаємо заздалегідь. Усе можна змінити пізніше.",
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(5, 10, 15, 30).forEach { m ->
                FilterChip(selected = lead == m, onClick = { lead = m }, label = { Text("$m хв") })
            }
        }
        Spacer(Modifier.weight(1f))
        Button(
            onClick = { viewModel.setLeadMinutes(lead); viewModel.setAlerts(true); onDone() },
            modifier = Modifier.fillMaxWidth().height(60.dp),
        ) { Text("Увімкнути сповіщення", fontWeight = FontWeight.ExtraBold) }
        TextButton(onClick = { viewModel.setAlerts(false); onDone() },
            modifier = Modifier.align(Alignment.CenterHorizontally)) { Text("Пізніше") }
    }
}
