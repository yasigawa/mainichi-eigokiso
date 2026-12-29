package jp.eigokiso

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.os.SystemClock
import kotlinx.coroutines.delay
import android.content.Intent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import java.time.LocalDate
import java.time.YearMonth

internal class Tone(val bg: Color, val fg: Color)

@Composable internal fun good() =
    if (isSystemInDarkTheme()) Tone(Color(0xFF1E4620), Color(0xFFC4F0C5)) else Tone(Color(0xFFD9F2DA), Color(0xFF14501A))

@Composable internal fun bad() =
    if (isSystemInDarkTheme()) Tone(Color(0xFF5C1D1D), Color(0xFFFFD3CF)) else Tone(Color(0xFFFFDEDB), Color(0xFF8A1410))

@Composable internal fun Page(title: String, onBack: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 8.dp), Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onBack, contentPadding = PaddingValues(end = 12.dp)) { Text("← 戻る") }
            Text(title, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        }
        content()
    }
}

@Composable internal fun Big(text: String, enabled: Boolean = true, onClick: () -> Unit) =
    Button(onClick, Modifier.fillMaxWidth().heightIn(min = 56.dp), enabled = enabled, shape = RoundedCornerShape(12.dp)) {
        Text(text, fontSize = 18.sp, textAlign = TextAlign.Center)
    }

@Composable internal fun Sub(text: String, onClick: () -> Unit) =
    OutlinedButton(onClick, Modifier.fillMaxWidth().heightIn(min = 52.dp), shape = RoundedCornerShape(12.dp)) {
        Text(text, fontSize = 16.sp)
    }

/** 英語は、大文字の I と小文字の l を見分けやすい書体で出す */
@Composable internal fun En(text: String, size: Int = 20, modifier: Modifier = Modifier, bold: Boolean = true, color: Color = Color.Unspecified, center: Boolean = false) =
    Text(
        text, modifier, fontSize = size.sp, lineHeight = (size * 1.35).sp, color = color, fontWeight = if (bold) FontWeight.Bold else null,
        fontFamily = if (isJa(text)) null else FontFamily.Serif, textAlign = if (center) TextAlign.Center else null,
    )

@Composable internal fun Head(text: String) = Text(text, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)

@Composable internal fun Note(text: String) = Text(text, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp)

/** 合格・不合格の大きな表示 */
@Composable private fun Banner(tone: Tone, mark: String, title: String, sub: String) =
    Column(
        Modifier.fillMaxWidth().background(tone.bg, RoundedCornerShape(16.dp)).padding(vertical = 28.dp, horizontal = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(mark, color = tone.fg, fontSize = 64.sp, lineHeight = 72.sp)
        Text(title, color = tone.fg, fontSize = 40.sp, lineHeight = 48.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        Spacer(Modifier.height(4.dp))
        Text(sub, color = tone.fg, fontSize = 16.sp, textAlign = TextAlign.Center)
    }

@Composable private fun plain() = Tone(MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.colorScheme.onSecondaryContainer)

@Composable fun HomeScreen(m: AppModel) {
    val s = m.settings
    val triedToday = m.sessions.any { it.isDaily && it.date == m.today.toString() }
    val next = m.nextUnit
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        Arrangement.spacedBy(12.dp),
    ) {
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
            Text("${m.today.monthValue}月${m.today.dayOfMonth}日", fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Text("連続合格 ${m.streak}日", fontSize = 18.sp)
        }
        if (m.opened.isEmpty()) {
            Banner(plain(), "ABC", "はじめよう", "まず1つ、単元の説明を読もう。\n読むと「今日のテスト」ができるようになります。")
            if (next != null) Big("「${next.title}」から始める") { m.openUnit(next) }
            Sub("ほかの単元から始める") { m.screen = Screen.UNITS }
        } else {
            when {
                m.passedToday -> Banner(good(), "○", "今日は合格", "よくがんばりました")
                triedToday -> Banner(bad(), "×", "今日は不合格", "もう一度やってみよう")
                else -> Banner(plain(), "!", "今日はまだ", "今日のテストをやろう")
            }
            Big(if (m.passedToday) "今日のテストをもう一度" else if (triedToday) "もう一度挑戦する" else "今日のテストを始める") { m.startDaily() }
            Note("${m.dailyCount}問中${Logic.passLine(m.dailyCount, s.percent)}問正解で合格" + (if (s.limit > 0) "・1問${s.limit}秒" else "") +
                if (m.dailyCount < s.count) "（進めた単元の問題がまだ少ないので、${s.count}問より減らしています）" else "")
            if (next != null) Big("続きから学ぶ\n${m.unitName(next.no)}") { m.openUnit(next) }
            Sub("単元の一覧（できた ${m.doneUnits.size} / ${m.units.size}）") { m.screen = Screen.UNITS }
        }
        Head("とっくん（10問）")
        for (pair in Skill.entries.chunked(2)) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (k in pair) Box(Modifier.weight(1f)) {
                FilledTonalButton(
                    { m.startSkill(k) }, Modifier.fillMaxWidth().heightIn(min = 60.dp), enabled = k != Skill.LISTEN || m.canListen, shape = RoundedCornerShape(12.dp),
                ) { Text(k.label, fontSize = 18.sp, fontWeight = FontWeight.Bold) }
            }
        }
        if (!m.canListen) Note("ヒアリングは、英語の読み上げが使えるときにできます。「設定」で確かめてください。")
        Head("しらべる・ふり返る")
        Sub("単語帳（覚えた単語 ${m.wordsLearned} / ${m.words.size}）") { m.screen = Screen.NOTEBOOK }
        Sub("早見表") { m.screen = Screen.REFERENCE }
        Sub("自由に練習") { m.screen = Screen.PRACTICE }
        Sub("苦手な問題（${m.weakList.size}）") { m.screen = Screen.WEAK }
        Sub("記録を見る") { m.screen = Screen.RECORD }
        TextButton({ m.screen = Screen.SETTINGS }, Modifier.align(Alignment.End)) { Text("設定") }
    }
}

private fun hint(i: Item) = i.q.hint.ifEmpty {
    when (i.q.type) {
        Type.ANA -> "(　　) に入るのは？"
        Type.IMI -> if (isJa(i.q.question)) "英語で言うと？" else "日本語にすると？"
        Type.ORD -> "カードを順に押して、英語の文を作ろう"
        Type.KAK -> "どう書きかえる？"
        Type.MAC -> "この文はまちがっています。正しい文は？"
        Type.UKE -> "どう答える？"
        Type.KIK -> "聞こえた英語は？"
        Type.TSU -> "文字を順に押して、英語をつづろう"
    }
}

@Composable fun QuizScreen(m: AppModel) {
    val quiz = m.quiz ?: return
    val item = quiz.current
    val q = item.q
    val done = quiz.chosen != null
    var left by remember(quiz.deadline) { mutableLongStateOf((quiz.deadline - SystemClock.elapsedRealtime()).coerceAtLeast(0)) }
    if (quiz.deadline > 0 && !done) LaunchedEffect(quiz.deadline) {
        while (left > 0) {
            delay(100)
            left = (quiz.deadline - SystemClock.elapsedRealtime()).coerceAtLeast(0)
        }
        m.answer(-2)
    }
    var confirm by remember { mutableStateOf(false) }
    BackHandler { confirm = true }
    if (confirm) AlertDialog(
        onDismissRequest = { confirm = false },
        title = { Text("やめますか？") },
        text = { Text("途中でやめると、この回の点数は記録されません。") },
        confirmButton = { TextButton({ m.home() }) { Text("やめる") } },
        dismissButton = { TextButton({ confirm = false }) { Text("続ける") } },
    )
    var made by remember(quiz.index) { mutableStateOf(emptyList<Int>()) }
    val scroll = remember(quiz.index) { androidx.compose.foundation.ScrollState(0) }
    LaunchedEffect(done) { if (done) scroll.animateScrollTo(0) }
    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 8.dp), Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            Text(if (quiz.again) "やり直し ${quiz.index - quiz.base + 1} / ${quiz.items.size - quiz.base}" else "${quiz.index + 1} / ${quiz.base}問", fontSize = 16.sp)
            Text("正解 ${quiz.correct}", fontSize = 16.sp)
            TextButton({ confirm = true }) { Text("やめる") }
        }
        LinearProgressIndicator({ (quiz.index + if (done) 1 else 0) / quiz.items.size.toFloat() }, Modifier.fillMaxWidth())
        if (quiz.deadline > 0) Text(
            "残り ${(left + 999) / 1000}秒", Modifier.align(Alignment.CenterHorizontally), fontSize = 20.sp, fontWeight = FontWeight.Bold,
            color = if (left <= 3000) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
        )
        Column(Modifier.weight(1f).verticalScroll(scroll), Arrangement.spacedBy(8.dp)) {
            if (done) Explain(m, quiz)
            Column(Modifier.fillMaxWidth().padding(vertical = 12.dp), Arrangement.spacedBy(6.dp), Alignment.CenterHorizontally) {
                Note(hint(item))
                if (q.type == Type.KIK) ListenButtons(m, q.say)
                else {
                    val size = if (q.question.length > if (isJa(q.question)) 10 else 16) 24 else 32
                    q.question.split("\n").forEachIndexed { i, line -> En(line, if (i == 0) size else 20, center = true) }
                    // アルファベットの訳は答えそのもの、受け答えの訳は答えの意味になるので、答えたあとに出す
                    if (q.type in setOf(Type.ANA, Type.KAK, Type.MAC) && q.unit != 1 && q.ja != q.question) Note(q.ja)
                    if (q.canHearFirst) ListenButtons(m, q.prompt)
                }
            }
            if (q.type.tiles) Tiles(m, item, done, made) { made = it }
            else item.choices.forEachIndexed { i, c ->
                val right = c == q.answer
                val tone = if (!done) null else if (right) good() else if (i == quiz.chosen) bad() else null
                OutlinedButton(
                    { m.answer(i) }, Modifier.fillMaxWidth().heightIn(min = 56.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = tone?.bg ?: Color.Transparent,
                        contentColor = tone?.fg ?: MaterialTheme.colorScheme.onSurface,
                    ),
                ) {
                    val mark = if (!done) "" else if (right) "○ " else if (i == quiz.chosen) "× " else ""
                    if (mark.isNotEmpty()) Text(mark, fontSize = 18.sp)
                    En(c, 20, Modifier.weight(1f), bold = false)
                }
            }
        }
        if (done) Big(if (quiz.index + 1 < quiz.items.size || quiz.mode == Mode.PRACTICE && !quiz.again && quiz.missed.isNotEmpty()) "次へ" else "結果を見る") { m.next() }
        else if (q.type.tiles) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.weight(1f)) { Sub("1つ戻す") { made = made.dropLast(1) } }
                Box(Modifier.weight(1f)) { Sub("わからない") { m.answer(-1) } }
            }
            Big("答え合わせ", made.isNotEmpty()) { m.answerTiles(made) }
        } else Sub("わからない") { m.answer(-1) }
    }
}

@Composable private fun ListenButtons(m: AppModel, en: String) {
    if (m.voiceReady) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilledTonalButton({ m.speak(en) }) { Text("🔊 聞く", fontSize = 18.sp) }
        FilledTonalButton({ m.speak(en, slow = true) }) { Text("ゆっくり", fontSize = 18.sp) }
    }
}

/** 正しい文と解説。まちがった文だけを見て覚えないよう、正しい文をいちばん大きく出す */
@Composable private fun Explain(m: AppModel, quiz: Quiz) {
    val q = quiz.current.q
    val t = if (quiz.ok) good() else bad()
    Column(Modifier.fillMaxWidth().background(t.bg, RoundedCornerShape(12.dp)).padding(14.dp), Arrangement.spacedBy(4.dp)) {
        Text(if (quiz.ok) "○ 正解！" else when (quiz.chosen) { -2 -> "× 時間切れ"; -1 -> "正しい答え"; else -> "× 不正解" }, color = t.fg, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        En(q.sentence, 26, color = t.fg)
        if (q.unit != 1) Text(q.ja, color = t.fg, fontSize = 17.sp)
        Text(q.explanation, color = t.fg, fontSize = 17.sp, lineHeight = 25.sp)
        if (m.voiceReady) ListenButtons(m, q.say)
    }
}

/** 並べかえのカードと、つづりの文字 */
@OptIn(ExperimentalLayoutApi::class)
@Composable private fun Tiles(m: AppModel, item: Item, done: Boolean, made: List<Int>, onChange: (List<Int>) -> Unit) {
    val q = item.q
    val ord = q.type == Type.ORD
    val text = made.map { item.tiles[it] }
    Box(
        Modifier.fillMaxWidth().heightIn(min = 72.dp).background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(12.dp)).padding(14.dp),
        Alignment.CenterStart,
    ) {
        // つづりは、残りの文字数を「_」で見せる
        if (ord) En(text.joinToString(" ") + q.sentence.last(), 24)
        else En((text + List((q.answer.length - text.size).coerceAtLeast(0)) { "_" }).joinToString(" "), 30)
    }
    if (q.hasDummy) Note("使わないカードが1まいあります")
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item.tiles.forEachIndexed { i, s ->
            FilledTonalButton(
                { onChange(made + i) }, Modifier.heightIn(min = 54.dp).widthIn(min = 54.dp), enabled = !done && i !in made,
                shape = RoundedCornerShape(10.dp), contentPadding = PaddingValues(horizontal = 14.dp),
            ) { En(s, 22) }
        }
    }
}

@Composable fun ResultScreen(m: AppModel) {
    val quiz = m.quiz ?: return
    val total = quiz.base
    Column(Modifier.fillMaxSize().padding(20.dp), Arrangement.spacedBy(12.dp)) {
        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item {
                val score = "$total 問中 ${quiz.correct} 問正解"
                val ok = m.passed(quiz)
                when (quiz.mode) {
                    Mode.DAILY -> if (ok) Banner(good(), "○", "合格", score)
                    else Banner(bad(), "×", "不合格", "$score（合格は${Logic.passLine(total, m.settings.percent)}問）" + if (m.passedToday) "\n今日はもう合格しています" else "\nもう一度挑戦しよう")
                    Mode.CHECK -> if (ok) Banner(good(), "○", "できた！", "${m.unitName(quiz.unit)}\n$score")
                    else Banner(bad(), "×", "あと少し", "$score（「できた」は${Logic.passLine(total, 80)}問）\n説明を読み直して、もう一度やってみよう")
                    else -> Column(Modifier.fillMaxWidth().padding(vertical = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Note(quiz.kind)
                        Text("${quiz.correct} / $total", fontSize = 48.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
            item { Text(if (quiz.missed.isEmpty()) "全問正解！" else "間違えた問題", fontWeight = FontWeight.Bold) }
            items(quiz.missed) { q ->
                QRow(m, q, null, explain = true)
                m.unitOf[q.unit]?.let { u -> TextButton({ m.openLesson(u) }) { Text("「${u.title}」の説明を読む") } }
            }
        }
        val u = m.unitOf[quiz.unit]
        val main: Pair<String, () -> Unit>? = when {
            quiz.mode == Mode.DAILY && !m.passedToday -> "もう一度挑戦する" to { m.startDaily() }
            quiz.mode == Mode.PRACTICE && u != null -> "確認テストへ" to { m.startUnit(u, true) }
            quiz.mode == Mode.CHECK && u != null && !m.passed(quiz) -> "もう一度 確認テスト" to { m.startUnit(u, true) }
            quiz.mode == Mode.CHECK -> m.nextUnit?.let { n -> "次の単元へ（${n.title}）" to { m.openUnit(n) } }
            else -> null
        }
        if (main != null) Big(main.first, onClick = main.second)
        if (quiz.missed.isNotEmpty()) {
            val f = { m.startFree("間違いの復習", quiz.missed.shuffled()) }
            if (main != null) Sub("間違いだけ復習", f) else Big("間違いだけ復習", onClick = f)
        }
        Sub("ホームへ") { m.home() }
    }
}

/** 問題の一覧の1行 */
@Composable internal fun QRow(m: AppModel, q: Q, note: String?, explain: Boolean = false) = Column {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Note(q.type.label + if (note != null) "・$note" else "")
            En(q.sentence, 20)
            if (q.unit != 1) Text(q.ja, fontSize = 16.sp)
            if (explain) Text(q.explanation, fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Speak(m, q.say)
    }
    HorizontalDivider(Modifier.padding(top = 8.dp))
}

@Composable internal fun Speak(m: AppModel, en: String) {
    if (m.voiceReady) TextButton({ m.speak(en) }) { Text("🔊", fontSize = 20.sp, modifier = Modifier.semantics { contentDescription = "発音を聞く" }) }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable internal fun <T> Choice(title: String, options: List<Pair<T, String>>, selected: (T) -> Boolean, onPick: (T) -> Unit) = Column {
    Text(title, fontWeight = FontWeight.Bold)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        for ((v, label) in options) FilterChip(selected(v), { onPick(v) }, { Text(label, fontSize = 16.sp, modifier = Modifier.padding(vertical = 8.dp)) })
    }
}

internal val counts = listOf(10, 20, 30, 50, 100).map { it to "${it}問" }

@Composable internal fun unitChoices(m: AppModel) = listOf(0 to "基本のことば") + m.units.map { it.no to m.unitName(it.no) }

@Composable fun PracticeScreen(m: AppModel) = Page("自由に練習", m::home) {
    var us by remember { mutableStateOf(m.opened.ifEmpty { setOf(0) }) }
    var types by remember { mutableStateOf(Type.entries.toSet()) }
    var count by remember { mutableIntStateOf(10) }
    val pool = m.practicePool(us, types)
    Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), Arrangement.spacedBy(16.dp)) {
        Choice("問題の種類（いくつでも）", Type.entries.map { it to it.label }, { it in types }) { types = types.toggle(it) }
        Choice("問題数", counts, { it == count }) { count = it }
        Choice("単元（いくつでも）", unitChoices(m), { it in us }) { us = us.toggle(it) }
        if (Type.KIK in types && !m.canListen) Note("英語の読み上げが使えないので、聞き取りは出ません")
        Note("練習の結果は、今日の合否には関係しません")
    }
    if (pool.size < count) Note("選んだ範囲には${pool.size}問しかありません")
    Big("始める", pool.isNotEmpty()) { m.startFree("自由練習", pool.shuffled().take(count)) }
}

@Composable fun WeakScreen(m: AppModel) = Page("苦手な問題", m::home) {
    val list = m.weakList
    if (list.isEmpty()) Note("苦手なものはありません。間違えた問題がここに出ます。")
    else {
        Note("3回続けて正解すると消えます。")
        val groups = list.groupBy { it.unit }.toList().sortedByDescending { it.second.size }
        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            for ((no, qs) in groups) {
                item { Head("${m.unitName(no)}（${qs.size}）") }
                m.unitOf[no]?.let { u -> item { TextButton({ m.openLesson(u) }) { Text("この単元の説明を読む") } } }
                items(qs) { QRow(m, it, "${m.stats[it.id]!!.wrong}回ミス") }
            }
        }
        Big("苦手だけテスト") { m.startFree("苦手テスト", list.take(20).shuffled()) }
    }
}

@Composable fun RecordScreen(m: AppModel) = Page("記録", m::home) {
    var month by remember { mutableStateOf(YearMonth.from(m.today)) }
    val passed = m.passedDates
    val studied = m.sessions.map { it.date }.toSet()
    LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Head("単元ごとの正解率")
            val rows = (m.units.map { it.no } + 0).mapNotNull { no ->
                val st = m.all.filter { it.unit == no }.mapNotNull { m.stats[it.id] }
                val c = st.sumOf { it.correct }; val n = c + st.sumOf { it.wrong }
                if (n == 0) null else Triple(no, c * 100 / n, n)
            }
            if (rows.isEmpty()) Note("まだ記録がありません")
            for ((no, rate, n) in rows) Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), Arrangement.SpaceBetween) {
                Text(m.unitName(no) + if (no in m.doneUnits) "　できた" else "", Modifier.weight(1f))
                Text("$rate%（${n}回）")
            }
            Text("覚えた単語 ${m.wordsLearned} / ${m.words.size}", fontWeight = FontWeight.Bold)
            Note("意味の問題に、3回続けて正解した単語")
        }
        item {
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                TextButton({ month = month.minusMonths(1) }) { Text("← 前の月") }
                Text("${month.year}年${month.monthValue}月", fontWeight = FontWeight.Bold)
                TextButton({ month = month.plusMonths(1) }, enabled = month < YearMonth.from(m.today)) { Text("次の月 →") }
            }
            Calendar(month, passed, studied)
            Note("○ 合格した日　・ 学習した日")
        }
        item { Head("成績") }
        if (m.sessions.isEmpty()) item { Note("まだ記録がありません") }
        items(m.sessions.take(100)) { s ->
            val d = LocalDate.parse(s.date)
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                Text("${d.monthValue}/${d.dayOfMonth}  ${s.kind}")
                Text("${s.correct} / ${s.total}" + if (s.isDaily) (if (s.passed) "  合格" else "  不合格") else if (s.kind.startsWith("確認") && s.passed) "  できた" else "")
            }
        }
    }
}

@Composable private fun Calendar(month: YearMonth, passed: Set<String>, studied: Set<String>) {
    val lead = month.atDay(1).dayOfWeek.value % 7
    val cells = List<Int?>(lead) { null } + (1..month.lengthOfMonth())
    val g = good()
    Column {
        Row { for (w in "日月火水木金土") Text("$w", Modifier.weight(1f), textAlign = TextAlign.Center, fontSize = 13.sp) }
        for (week in cells.chunked(7)) Row {
            for (i in 0 until 7) {
                val d = week.getOrNull(i)
                val key = d?.let { month.atDay(it).toString() }
                val ok = key in passed
                Column(
                    Modifier.weight(1f).padding(2.dp).background(if (ok) g.bg else Color.Transparent, RoundedCornerShape(8.dp)).padding(vertical = 2.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    val c = if (ok) g.fg else MaterialTheme.colorScheme.onSurface
                    Text(d?.toString() ?: "", color = c, fontSize = 14.sp)
                    Text(if (ok) "○" else if (key in studied) "・" else "", color = c, fontSize = 12.sp, lineHeight = 14.sp)
                }
            }
        }
    }
}

/** 1つ以上は必ず選ばれた状態にする */
internal fun <T> Set<T>.toggle(v: T) = if (v !in this) this + v else if (size > 1) this - v else this

@Composable fun SettingsScreen(m: AppModel) = Page("設定", m::home) {
    val s = m.settings
    Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), Arrangement.spacedBy(16.dp)) {
        Note("変えるとすぐ保存されます。")
        Head("今日のテスト")
        Choice("問題数", counts, { it == s.count }) { m.update(s.copy(count = it)) }
        Choice("合格ライン", listOf(70, 80, 90, 100).map { it to "$it%" }, { it == s.percent }) { m.update(s.copy(percent = it)) }
        Text("${m.dailyCount}問中${Logic.passLine(m.dailyCount, s.percent)}問正解で合格", fontWeight = FontWeight.Bold)
        if (m.dailyCount < s.count) Note("進めた単元の問題は、いま${m.dailyCount}問です")
        HorizontalDivider()
        Head("すべてのテスト")
        Choice("1問の制限時間（並べかえとつづりは2倍）", listOf(0, 5, 10, 15, 20, 30, 60).map { it to if (it == 0) "なし" else "${it}秒" }, { it == s.limit }) { m.update(s.copy(limit = it)) }
        Choice("正解・不正解の音", listOf(true to "あり", false to "なし"), { it == s.sound }) { m.update(s.copy(sound = it)) }
        Choice("英語を自動で読み上げる", listOf(true to "あり", false to "なし"), { it == s.voice }) { m.update(s.copy(voice = it)) }
        if (!s.voice) Note("読み上げを「なし」にしている間は、聞き取りの問題が出ません。")
        if (!m.voiceReady) {
            val ctx = LocalContext.current
            Note("このスマホでは、まだ英語の読み上げが使えません。読み上げの設定で、英語（米国）の音声を入れてください。")
            Sub("読み上げの設定を開く") {
                runCatching { ctx.startActivity(Intent("com.android.settings.TTS_SETTINGS")) }
            }
        }
    }
}
