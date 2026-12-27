package com.offoron.app.ui

import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlin.math.abs

@Composable
fun GamesScreen() {
    var game by remember { mutableStateOf(0) }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState(), enabled = game == 0).padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(listOf("Ігри", "Змійка", "2048", "Сапер", "Судоку", "Лови світло", "Пінг-понг")[game],
            style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Black)
        when (game) {
            0 -> listOf(
                "Змійка" to "Їжте яблука й не врізайтесь",
                "2048" to "Складайте однакові числа",
                "Сапер" to "Знайдіть усі міни",
                "Судоку" to "Класичне поле 9×9",
                "Лови світло" to "Хто швидший: 20 секунд",
                "Пінг-понг" to "Не пропустіть м’яч",
            ).forEachIndexed { i, (name, about) ->
                Column(
                    Modifier.fillMaxWidth().background(cardColor(), RoundedCornerShape(28.dp))
                        .clickable { game = i + 1 }.padding(24.dp),
                ) {
                    Text(name, style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.primary)
                    Text(about, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            1 -> Snake()
            2 -> Game2048()
            3 -> Mines()
            4 -> Sudoku()
            5 -> CatchLight()
            else -> PingPong()
        }
        if (game != 0) TextButton({ game = 0 }) { Text("Усі ігри") }
    }
}

@Composable
private fun Snake() {
    val n = 15
    var body by remember { mutableStateOf(listOf(7 to 7)) }
    var food by remember { mutableStateOf(3 to 3) }
    var dir by remember { mutableStateOf(1 to 0) }
    var moved by remember { mutableStateOf(1 to 0) }
    var over by remember { mutableStateOf(false) }
    var running by remember { mutableStateOf(false) }
    LaunchedEffect(over, running) {
        while (running && !over) {
            // a little faster with every apple
            delay((260L - (body.size - 1) * 6).coerceAtLeast(120L))
            val head = body.first().first + dir.first to body.first().second + dir.second
            moved = dir
            val eats = head == food
            val rest = if (eats) body else body.dropLast(1)
            if (head.first !in 0 until n || head.second !in 0 until n || head in rest) {
                over = true
            } else {
                body = listOf(head) + rest
                if (eats) {
                    val free = (0 until n * n).map { it % n to it / n }.filter { it !in body }
                    if (free.isEmpty()) over = true else food = free.random()
                }
            }
        }
    }
    val accent = MaterialTheme.colorScheme.primary
    val bg = cardColor()
    val apple = offRed()
    val best = rememberBest("snake", body.size - 1)
    Text("Рахунок: ${body.size - 1} · Рекорд: $best")
    Canvas(Modifier.widthIn(max = 320.dp).fillMaxWidth().aspectRatio(1f)) {
        val c = size.width / n
        drawRect(bg)
        fun cell(p: Pair<Int, Int>, color: androidx.compose.ui.graphics.Color) =
            drawRect(color, Offset(p.first * c + 1, p.second * c + 1), Size(c - 2, c - 2))
        body.forEach { cell(it, accent) }
        cell(food, apple)
    }
    if (over) Button({ body = listOf(7 to 7); dir = 1 to 0; moved = 1 to 0; over = false; running = false }) { Text("Ще раз") }
    else FilledTonalButton({ running = !running }) { Text(if (running) "Пауза" else "Старт") }
    fun turn(x: Int, y: Int) { if (x != -moved.first || y != -moved.second) { dir = x to y; if (!over) running = true } }
    FilledTonalButton({ turn(0, -1) }) { Text("▲") }
    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        FilledTonalButton({ turn(-1, 0) }) { Text("◀") }
        FilledTonalButton({ turn(0, 1) }) { Text("▼") }
        FilledTonalButton({ turn(1, 0) }) { Text("▶") }
    }
}

private fun spawn(b: List<Int>): List<Int> {
    val free = b.indices.filter { b[it] == 0 }
    if (free.isEmpty()) return b
    val at = free.random()
    return b.mapIndexed { i, v -> if (i == at) (if ((0..9).random() == 0) 4 else 2) else v }
}

/** dir: 0 left, 1 right, 2 up, 3 down. */
private fun slide(b: List<Int>, dir: Int): List<Int> {
    val out = b.toMutableList()
    repeat(4) { line ->
        val idx = (0..3).map { if (dir < 2) line * 4 + it else it * 4 + line }
            .let { if (dir % 2 == 1) it.reversed() else it }
        val values = idx.map { b[it] }.filter { it != 0 }.toMutableList()
        var i = 0
        while (i < values.size - 1) {
            if (values[i] == values[i + 1]) { values[i] *= 2; values.removeAt(i + 1) }
            i++
        }
        idx.forEachIndexed { k, p -> out[p] = values.getOrElse(k) { 0 } }
    }
    return out
}

@Composable
private fun Game2048() {
    var board by remember { mutableStateOf(spawn(spawn(List(16) { 0 }))) }
    val over = (0..3).all { slide(board, it) == board }
    val best = rememberBest("2048", board.maxOf { it })
    Text(if (over) "Ходів більше немає · Рекорд: $best" else "Найбільша плитка за весь час: $best")
    Column(
        Modifier.widthIn(max = 360.dp).fillMaxWidth().pointerInput(Unit) {
            var total = Offset.Zero
            detectDragGestures(
                onDragStart = { total = Offset.Zero },
                onDragEnd = {
                    if (total.getDistance() > 40f) {
                        val d = if (abs(total.x) > abs(total.y)) (if (total.x < 0) 0 else 1)
                        else (if (total.y < 0) 2 else 3)
                        val next = slide(board, d)
                        if (next != board) board = spawn(next)
                    }
                },
            ) { change, amount -> change.consume(); total += amount }
        },
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        board.chunked(4).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                row.forEach { v ->
                    Box(
                        Modifier.weight(1f).aspectRatio(1f).background(
                            if (v == 0) cardColor() else MaterialTheme.colorScheme.secondaryContainer,
                            RoundedCornerShape(16.dp)),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (v > 0) Text("$v", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Black)
                    }
                }
            }
        }
    }
    Button({ board = spawn(spawn(List(16) { 0 })) }) { Text("Нова гра") }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Mines() {
    val n = 8
    var mines by remember { mutableStateOf(emptySet<Int>()) }
    var open by remember { mutableStateOf(emptySet<Int>()) }
    var flags by remember { mutableStateOf(emptySet<Int>()) }
    fun near(i: Int) = (-1..1).flatMap { dy -> (-1..1).map { dx -> i % n + dx to i / n + dy } }
        .filter { it.first in 0 until n && it.second in 0 until n }
        .map { it.second * n + it.first }
    val lost = open.any { it in mines }
    val won = !lost && mines.isNotEmpty() && open.size == n * n - mines.size
    fun dig(start: Int) {
        if (lost || won || start in flags) return
        // mines are placed on the first tap, so that tap is always safe
        if (mines.isEmpty()) mines = (0 until n * n).filter { it !in near(start) }.shuffled().take(10).toSet()
        val seen = open.toMutableSet()
        val queue = mutableListOf(start)
        while (queue.isNotEmpty()) {
            val i = queue.removeAt(queue.lastIndex)
            if (seen.add(i) && i !in mines && near(i).none { it in mines }) queue.addAll(near(i))
        }
        open = seen
    }
    Text(when { lost -> "Бабах! Спробуйте ще"; won -> "Перемога!"; else -> "Мін: 10. Довгий тап ставить прапорець" })
    Column(Modifier.widthIn(max = 360.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(3.dp)) {
        (0 until n * n).chunked(n).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                row.forEach { i ->
                    val shown = i in open || (lost && i in mines)
                    Box(
                        Modifier.weight(1f).aspectRatio(1f)
                            .background(if (shown) cardColor() else MaterialTheme.colorScheme.secondaryContainer,
                                RoundedCornerShape(8.dp))
                            .combinedClickable(
                                onClick = { dig(i) },
                                onLongClick = { if (i !in open) flags = if (i in flags) flags - i else flags + i },
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        val count = near(i).count { it in mines }
                        Text(when {
                            shown && i in mines -> "●"
                            shown -> if (count > 0) "$count" else ""
                            i in flags -> "⚑"
                            else -> ""
                        }, fontWeight = FontWeight.Black)
                    }
                }
            }
        }
    }
    Button({ mines = emptySet(); open = emptySet(); flags = emptySet() }) { Text("Нова гра") }
}

/** The best result for a game, kept between launches. */
@Composable
private fun rememberBest(game: String, score: Int): Int {
    val context = androidx.compose.ui.platform.LocalContext.current
    val prefs = remember { context.getSharedPreferences("games", android.content.Context.MODE_PRIVATE) }
    var best by remember { mutableStateOf(prefs.getInt(game, 0)) }
    LaunchedEffect(score) {
        if (score > best) {
            best = score
            prefs.edit().putInt(game, score).apply()
        }
    }
    return best
}

@Composable
internal fun Sudoku() {
    var seed by remember { mutableStateOf(0) }
    val solution = remember(seed) {
        fun order() = (0..2).shuffled().flatMap { g -> (0..2).shuffled().map { g * 3 + it } }
        val rows = order()
        val cols = order()
        val digits = (1..9).shuffled()
        rows.flatMap { r -> cols.map { c -> digits[(r * 3 + r / 3 + c) % 9] } }
    }
    val fixed = remember(seed) { (0 until 81).shuffled().take(42).toSet() }
    var cells by remember(seed) { mutableStateOf(List(81) { if (it in fixed) solution[it] else 0 }) }
    var picked by remember(seed) { mutableStateOf(-1) }
    Text(if (cells == solution) "Розв’язано!" else "Оберіть клітинку, потім цифру")
    Column(Modifier.widthIn(max = 380.dp).fillMaxWidth()) {
        (0 until 81).chunked(9).forEachIndexed { r, row ->
            Row(Modifier.padding(top = if (r % 3 == 0) 4.dp else 1.dp)) {
                row.forEach { i ->
                    Box(
                        Modifier.weight(1f).padding(start = if (i % 3 == 0) 4.dp else 1.dp).aspectRatio(1f)
                            .background(if (i == picked) MaterialTheme.colorScheme.secondaryContainer else cardColor())
                            .clickable(enabled = i !in fixed) { picked = i },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(if (cells[i] == 0) "" else "${cells[i]}",
                            fontWeight = if (i in fixed) FontWeight.Black else FontWeight.Normal,
                            color = when {
                                i in fixed -> MaterialTheme.colorScheme.onSurface
                                cells[i] != solution[i] -> offRed()
                                else -> MaterialTheme.colorScheme.primary
                            })
                    }
                }
            }
        }
    }
    listOf((1..5).toList(), (6..9).toList() + 0).forEach { row ->
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            row.forEach { d ->
                FilledTonalButton({ if (picked >= 0) cells = cells.mapIndexed { i, v -> if (i == picked) d else v } },
                    contentPadding = PaddingValues(0.dp), modifier = Modifier.size(52.dp)) {
                    Text(if (d == 0) "✕" else "$d")
                }
            }
        }
    }
    Button({ seed++ }) { Text("Нова гра") }
}

@Composable
internal fun CatchLight() {
    var left by remember { mutableStateOf(0) }
    var score by remember { mutableStateOf(0) }
    var lamp by remember { mutableStateOf(4) }
    LaunchedEffect(left) {
        if (left > 0) { delay(1000); left-- }
    }
    Text("Спіймано: $score · Час: $left с")
    Column(Modifier.widthIn(max = 320.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        (0..8).chunked(3).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { i ->
                    Box(Modifier.weight(1f).aspectRatio(1f).background(
                        if (left > 0 && i == lamp) MaterialTheme.colorScheme.primary else cardColor(),
                        RoundedCornerShape(24.dp))
                        .clickable { if (left > 0 && i == lamp) { score++; lamp = (0..8).filter { it != i }.random() } })
                }
            }
        }
    }
    if (left == 0) Button({ score = 0; left = 20 }) { Text("Старт") }
}

@Composable
internal fun PingPong() {
    var ball by remember { mutableStateOf(Offset(0.5f, 0.5f)) }
    var paddle by remember { mutableStateOf(0.5f) }
    var score by remember { mutableStateOf(0) }
    var running by remember { mutableStateOf(false) }
    LaunchedEffect(running) {
        var v = Offset(0.008f, -0.011f)
        while (running) {
            delay(16)
            var next = ball + v
            if (next.x < 0.03f || next.x > 0.97f) v = Offset(-v.x, v.y)
            if (next.y < 0.03f) v = Offset(v.x, -v.y)
            if (v.y > 0 && next.y > 0.92f) {
                if (abs(next.x - paddle) < 0.16f) { v = Offset(v.x, -v.y) * 1.04f; score++ }
                else { running = false; next = Offset(0.5f, 0.5f) }
            }
            ball = next
        }
    }
    val accent = MaterialTheme.colorScheme.primary
    val bg = cardColor()
    Text("Відбито: $score. Ведіть пальцем по полю")
    Canvas(Modifier.widthIn(max = 320.dp).fillMaxWidth().aspectRatio(0.8f).pointerInput(Unit) {
        detectDragGestures { change, _ ->
            change.consume()
            paddle = (change.position.x / size.width).coerceIn(0.14f, 0.86f)
        }
    }) {
        drawRect(bg)
        drawCircle(accent, size.width * 0.03f, Offset(ball.x * size.width, ball.y * size.height))
        drawRect(accent, Offset((paddle - 0.14f) * size.width, 0.93f * size.height),
            Size(0.28f * size.width, 0.025f * size.height))
    }
    if (!running) Button({ score = 0; ball = Offset(0.5f, 0.5f); running = true }) { Text("Старт") }
}
