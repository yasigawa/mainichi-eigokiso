package jp.eigokiso

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import java.time.LocalDate
import java.time.YearMonth

@Composable internal fun Page(title: String, pic: Pic, onBack: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 8.dp), Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(onBack, contentPadding = PaddingValues(end = 8.dp)) { Text("← 戻る", fontSize = 16.sp, fontWeight = FontWeight.Bold) }
            Art(pic, 30.dp)
            Text(mix(title), fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Brown)
        }
        content()
    }
}

@Composable fun HomeScreen(m: AppModel) {
    val s = m.settings
    val triedToday = m.sessions.any { it.isDaily && it.date == m.today.toString() }
    val next = m.nextUnit
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 10.dp),
        Arrangement.spacedBy(10.dp),
    ) {
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Art(Pic.CALENDAR, 26.dp)
                Text("${m.today.monthValue}月${m.today.dayOfMonth}日", fontSize = 20.sp, fontWeight = FontWeight.Bold)
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                Art(Pic.FLAME, 26.dp)
                Text("連続合格", fontSize = 16.sp)
                Badge("${m.streak}日", if (m.streak > 0) Good else Soft)
            }
        }
        if (m.opened.isEmpty()) {
            Banner(Soft, Pic.CHARA_START, "はじめよう", "まず1つ、単元の説明を読もう。\n読むと「今日のテスト」ができます。")
            if (next != null) Big("「${next.title}」から始める", Pic.LESSON) { m.openUnit(next) }
            Sub("ほかの単元から始める", Pic.UNITS) { m.screen = Screen.UNITS }
        } else {
            when {
                m.passedToday -> Banner(Good, Pic.CHARA_PASS, "今日は合格", "よくがんばりました")
                triedToday -> Banner(Bad, Pic.CHARA_FAIL, "今日は不合格", "もう一度やってみよう")
                else -> Banner(Soft, Pic.CHARA_YET, "今日はまだ", "今日のテストをやろう")
            }
            // 濃い色のボタンは1つだけ。今日のテストに合格したら、続きの単元をすすめる
            val learn = m.passedToday && next != null
            Raised({ m.startDaily() }, if (learn) Cream else Primary, Modifier.fillMaxWidth(), minHeight = 52.dp) {
                Art(Pic.TEST, 34.dp)
                Text(
                    if (m.passedToday) "今日のテストをもう一度" else if (triedToday) "もう一度挑戦する" else "今日のテストを始める",
                    Modifier.weight(1f, fill = false), fontSize = 18.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center,
                )
                if (!learn) Sparkles()
            }
            Note("${m.dailyCount}問中${Logic.passLine(m.dailyCount, s.percent)}問正解で合格" + (if (s.limit > 0) "・1問${s.limit}秒" else "") +
                if (m.dailyCount < s.count) "（進めた単元の問題がまだ少ないので、${s.count}問より減らしています）" else "")
            if (next != null) Raised({ m.openUnit(next) }, if (learn) Primary else Soft, Modifier.fillMaxWidth(), minHeight = 58.dp) {
                Art(Pic.LESSON, 34.dp)
                Column(Modifier.weight(1f, fill = false)) {
                    Text("続きから学ぶ", fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    Text(mix(wrapTitle(m.unitName(next.no))), fontSize = 18.sp, fontWeight = FontWeight.Bold)
                }
            }
            Sub("単元の一覧（できた ${m.doneUnits.size}/${m.units.size}）", Pic.UNITS) { m.screen = Screen.UNITS }
        }
        Heading("とっくん（10問）")
        for (pair in Skill.entries.chunked(2)) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (k in pair) Raised({ m.startSkill(k) }, Cream, Modifier.weight(1f), k != Skill.LISTEN || m.canListen) {
                Column(Modifier.weight(1f), Arrangement.spacedBy(2.dp), Alignment.CenterHorizontally) {
                    Art(when (k) { Skill.WORD -> Pic.WORD; Skill.SPELL -> Pic.SPELL; Skill.WRITE -> Pic.WRITE; Skill.LISTEN -> Pic.LISTEN }, 38.dp)
                    Text(k.label, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
        if (!m.canListen) Note("ヒアリングは、英語の読み上げが使えるときにできます。「設定」で確かめてください。")
        Heading("しらべる・ふり返る")
        val pill = RoundedCornerShape(50)
        Row(
            Modifier.background(Color.White.copy(alpha = 0.6f), pill).border(1.5.dp, Cream.border, pill).padding(horizontal = 12.dp, vertical = 4.dp),
            Arrangement.spacedBy(6.dp), Alignment.CenterVertically,
        ) {
            Art(Pic.LEARNED, 20.dp)
            Note("覚えた単語 ${m.wordsLearned} / ${m.words.size}")
        }
        Sub("単語帳", Pic.NOTEBOOK) { m.screen = Screen.NOTEBOOK }
        Sub("早見表", Pic.REFERENCE) { m.screen = Screen.REFERENCE }
        Sub("自由に練習", Pic.PRACTICE) { m.screen = Screen.PRACTICE }
        Sub("苦手な問題（${m.weakList.size}）", Pic.WEAK) { m.screen = Screen.WEAK }
        Sub("記録を見る", Pic.RECORD) { m.screen = Screen.RECORD }
        TextButton({ m.screen = Screen.SETTINGS }, Modifier.align(Alignment.End)) {
            Art(Pic.SETTINGS, 24.dp)
            Spacer(Modifier.width(6.dp))
            Text("設定", fontSize = 16.sp, fontWeight = FontWeight.Bold)
        }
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
    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 8.dp), Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            Text(if (quiz.again) "やり直し ${quiz.index - quiz.base + 1} / ${quiz.items.size - quiz.base}" else "${quiz.index + 1} / ${quiz.base}問", fontSize = 16.sp)
            Text("正解 ${quiz.correct}", fontSize = 16.sp)
            TextButton({ confirm = true }) { Text("やめる") }
        }
        LinearProgressIndicator({ (quiz.index + if (done) 1 else 0) / quiz.items.size.toFloat() }, Modifier.fillMaxWidth().height(8.dp), Orange, Color.White, drawStopIndicator = {})
        if (quiz.deadline > 0) Row(Modifier.align(Alignment.CenterHorizontally), Arrangement.spacedBy(6.dp), Alignment.CenterVertically) {
            Art(Pic.TIMER, 26.dp)
            Text(
                "残り ${(left + 999) / 1000}秒", fontSize = 20.sp, fontWeight = FontWeight.Bold,
                color = if (left <= 3000) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
            )
        }
        Column(Modifier.weight(1f).verticalScroll(scroll), Arrangement.spacedBy(8.dp)) {
            if (done) Explain(m, quiz)
            Panel { Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(6.dp), Alignment.CenterHorizontally) {
                Note(hint(item), center = true)
                if (q.type == Type.KIK) ListenButtons(m, q.say)
                else {
                    val size = if (q.question.length > if (isJa(q.question)) 10 else 16) 24 else 32
                    q.question.split("\n").forEachIndexed { i, line -> En(line, if (i == 0) size else 20, color = Brown, center = true) }
                    // アルファベットの訳は答えそのもの、受け答えの訳は答えの意味になるので、答えたあとに出す
                    if (q.type in setOf(Type.ANA, Type.KAK, Type.MAC) && q.unit != 1 && q.ja != q.question) Note(q.ja)
                    if (q.canHearFirst) ListenButtons(m, q.prompt)
                }
            } }
            if (q.type.tiles) Tiles(m, item, done, made) { made = it }
            else item.choices.forEachIndexed { i, c ->
                val right = c == q.answer
                val picked = i == quiz.chosen
                val tone = if (!done) Cream else if (right) Good else if (picked) Bad else Cream
                Raised({ m.answer(i) }, tone, Modifier.fillMaxWidth(), minHeight = 50.dp, arrangement = Arrangement.spacedBy(8.dp)) {
                    if (done && right) Art(Pic.CORRECT, 24.dp) else if (done && picked) Art(Pic.WRONG, 24.dp)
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
            Big("答え合わせ", enabled = made.isNotEmpty()) { m.answerTiles(made) }
        } else Sub("わからない") { m.answer(-1) }
    }
}

@Composable private fun ListenButtons(m: AppModel, en: String) {
    if (m.voiceReady) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        for (slow in listOf(false, true)) Raised({ m.speak(en, slow = slow) }, Cream, minHeight = 44.dp, minWidth = 60.dp, arrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)) {
            Art(Pic.SPEAKER, 24.dp)
            Text(if (slow) "ゆっくり" else "聞く", fontSize = 17.sp, fontWeight = FontWeight.Bold)
        }
    }
}

/** 正しい文と解説。まちがった文だけを見て覚えないよう、正しい文をいちばん大きく出す */
@Composable private fun Explain(m: AppModel, quiz: Quiz) {
    val q = quiz.current.q
    val t = if (quiz.ok) Good else Bad
    Panel(tone = t, gap = 4.dp) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (quiz.chosen != -1) Art(if (quiz.ok) Pic.CORRECT else if (quiz.chosen == -2) Pic.TIMER else Pic.WRONG, 28.dp)
            Text(if (quiz.ok) "正解！" else when (quiz.chosen) { -2 -> "時間切れ"; -1 -> "正しい答え"; else -> "不正解" }, color = t.fg, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        }
        En(q.sentence, 26, color = t.fg)
        if (q.unit != 1) Text(q.ja, color = t.fg, fontSize = 17.sp)
        Text(mix(q.explanation), color = t.fg, fontSize = 17.sp, lineHeight = 25.sp)
        if (m.voiceReady) ListenButtons(m, q.say)
    }
}

/** 並べかえのカードと、つづりの文字 */
@OptIn(ExperimentalLayoutApi::class)
@Composable private fun Tiles(m: AppModel, item: Item, done: Boolean, made: List<Int>, onChange: (List<Int>) -> Unit) {
    val q = item.q
    val ord = q.type == Type.ORD
    val text = made.map { item.tiles[it] }
    Slot {
        // つづりは、残りの文字数を「_」で見せる
        if (ord) En(text.joinToString(" ") + q.sentence.last(), 24)
        else En((text + List((q.answer.length - text.size).coerceAtLeast(0)) { "_" }).joinToString(" "), 30)
    }
    if (q.hasDummy) Note("使わないカードが1まいあります")
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item.tiles.forEachIndexed { i, s ->
            Raised({ onChange(made + i) }, Soft, enabled = !done && i !in made, minHeight = 48.dp, minWidth = 48.dp) { En(s, 22, color = Brown) }
        }
    }
}

@Composable fun ResultScreen(m: AppModel) {
    val quiz = m.quiz ?: return
    val total = quiz.base
    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 10.dp), Arrangement.spacedBy(10.dp)) {
        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item {
                val score = "$total 問中 ${quiz.correct} 問正解"
                val ok = m.passed(quiz)
                when (quiz.mode) {
                    Mode.DAILY -> if (ok) Banner(Good, Pic.CHARA_PASS, "合格", score)
                    else Banner(Bad, Pic.CHARA_FAIL, "不合格", "$score（合格は${Logic.passLine(total, m.settings.percent)}問）" + if (m.passedToday) "\n今日はもう合格しています" else "\nもう一度挑戦しよう")
                    Mode.CHECK -> if (ok) Banner(Good, Pic.CHARA_PASS, "できた！", "${wrapTitle(m.unitName(quiz.unit))}\n$score")
                    else Banner(Bad, Pic.CHARA_PRACTICE, "あと少し", "$score（「できた」は${Logic.passLine(total, 80)}問）\n説明を読み直して、もう一度やってみよう")
                    else -> Banner(Cream, Pic.CHARA_PRACTICE, "${quiz.correct} / $total", quiz.kind)
                }
            }
            item { Heading(if (quiz.missed.isEmpty()) "全問正解！" else "間違えた問題") }
            items(quiz.missed) { q -> QRow(m, q, null, explain = true, lesson = m.unitOf[q.unit]) }
        }
        val u = m.unitOf[quiz.unit]
        val main: Pair<String, () -> Unit>? = when {
            quiz.mode == Mode.DAILY && !m.passedToday -> "もう一度挑戦する" to { m.startDaily() }
            quiz.mode == Mode.PRACTICE && u != null -> "確認テストへ" to { m.startUnit(u, true) }
            quiz.mode == Mode.CHECK && u != null && !m.passed(quiz) -> "もう一度 確認テスト" to { m.startUnit(u, true) }
            quiz.mode == Mode.CHECK -> m.nextUnit?.let { n -> "次の単元へ\n${wrapTitle(n.title)}" to { m.openUnit(n) } }
            else -> null
        }
        val pic = if (quiz.mode == Mode.CHECK && m.passed(quiz)) Pic.LESSON else if (quiz.mode == Mode.DAILY) Pic.TEST else Pic.DONE
        if (main != null) Big(main.first, pic, onClick = main.second)
        if (quiz.missed.isNotEmpty()) {
            val f = { m.startFree("間違いの復習", quiz.missed.shuffled()) }
            if (main != null) Sub("間違いだけ復習", Pic.RETRY, f) else Big("間違いだけ復習", Pic.RETRY, onClick = f)
        }
        Sub("ホームへ") { m.home() }
    }
}

/** 問題の一覧の1行 */
@Composable internal fun QRow(m: AppModel, q: Q, note: String?, explain: Boolean = false, lesson: LessonUnit? = null) = Panel(gap = 4.dp) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Note(q.type.label + if (note != null) "・$note" else "")
            En(q.sentence, 20, color = Brown)
            if (q.unit != 1) Text(q.ja, fontSize = 16.sp)
            if (explain) Text(mix(q.explanation), fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Speak(m, q.say)
    }
    if (lesson != null) LessonLink("「${lesson.title}」の説明を読む") { m.openLesson(lesson) }
}

@Composable internal fun LessonLink(text: String, onClick: () -> Unit) = TextButton(onClick, contentPadding = PaddingValues(horizontal = 4.dp)) {
    Art(Pic.LESSON, 22.dp)
    Spacer(Modifier.width(6.dp))
    Text(mix(text), fontSize = 15.sp, fontWeight = FontWeight.Bold)
}

@Composable internal fun Speak(m: AppModel, en: String) {
    if (m.voiceReady) IconButton({ m.speak(en) }, Modifier.semantics { contentDescription = "発音を聞く" }) { Art(Pic.SPEAKER, 28.dp) }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable internal fun <T> Choice(title: String, options: List<Pair<T, String>>, selected: (T) -> Boolean, onPick: (T) -> Unit) = Column {
    Text(title, fontWeight = FontWeight.Bold, color = Brown)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        for ((v, label) in options) FilterChip(
            selected(v), { onPick(v) }, { Text(mix(label), fontSize = 15.sp, modifier = Modifier.padding(vertical = 8.dp)) },
            shape = RoundedCornerShape(12.dp),
            colors = FilterChipDefaults.filterChipColors(
                containerColor = Cream.top, labelColor = Brown, selectedContainerColor = Orange, selectedLabelColor = Color.White,
            ),
        )
    }
}

internal val counts = listOf(10, 20, 30, 50, 100).map { it to "${it}問" }

@Composable internal fun unitChoices(m: AppModel) = listOf(0 to "基本のことば") + m.units.map { it.no to wrapTitle("${m.place(it.no)} ${it.title}") }

@Composable fun PracticeScreen(m: AppModel) = Page("自由に練習", Pic.PRACTICE, m::home) {
    var us by remember { mutableStateOf(m.opened.ifEmpty { setOf(0) }) }
    var types by remember { mutableStateOf(Type.entries.toSet()) }
    var count by remember { mutableIntStateOf(10) }
    val pool = m.practicePool(us, types)
    Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), Arrangement.spacedBy(12.dp)) {
        Panel {
            Choice("問題の種類（いくつでも）", Type.entries.map { it to it.label }, { it in types }) { types = types.toggle(it) }
            Choice("問題数", counts, { it == count }) { count = it }
            Choice("単元（いくつでも）", unitChoices(m), { it in us }) { us = us.toggle(it) }
        }
        if (Type.KIK in types && !m.canListen) Note("英語の読み上げが使えないので、聞き取りは出ません")
        Note("練習の結果は、今日の合否には関係しません")
    }
    if (pool.size < count) Note("選んだ範囲には${pool.size}問しかありません")
    Big("始める", Pic.PRACTICE, pool.isNotEmpty()) { m.startFree("自由練習", pool.shuffled().take(count)) }
}

@Composable fun WeakScreen(m: AppModel) = Page("苦手な問題", Pic.WEAK, m::home) {
    val list = m.weakList
    if (list.isEmpty()) Panel { Column(Modifier.fillMaxWidth().padding(vertical = 16.dp), Arrangement.spacedBy(12.dp), Alignment.CenterHorizontally) {
        Art(Pic.CHARA_EMPTY, 130.dp)
        Heading("苦手なものはありません")
        Note("間違えた問題がここに出ます。")
    } }
    else {
        Note("3回続けて正解すると消えます。")
        val groups = list.groupBy { it.unit }.toList().sortedByDescending { it.second.size }
        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            for ((no, qs) in groups) {
                item { Heading("${m.unitName(no)}（${qs.size}）") }
                m.unitOf[no]?.let { u -> item { LessonLink("この単元の説明を読む") { m.openLesson(u) } } }
                items(qs) { QRow(m, it, "${m.stats[it.id]!!.wrong}回ミス") }
            }
        }
        Big("苦手だけテスト", Pic.TEST) { m.startFree("苦手テスト", list.take(20).shuffled()) }
    }
}

@Composable fun RecordScreen(m: AppModel) = Page("記録", Pic.RECORD, m::home) {
    var month by remember { mutableStateOf(YearMonth.from(m.today)) }
    val passed = m.passedDates
    val studied = m.sessions.map { it.date }.toSet()
    LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item { Panel(gap = 6.dp) {
            Heading("単元ごとの正解率")
            val rows = (m.units.map { it.no } + 0).mapNotNull { no ->
                val st = m.all.filter { it.unit == no }.mapNotNull { m.stats[it.id] }
                val c = st.sumOf { it.correct }; val n = c + st.sumOf { it.wrong }
                if (n == 0) null else Triple(no, c * 100 / n, n)
            }
            if (rows.isEmpty()) Note("まだ記録がありません")
            for ((no, rate, n) in rows) Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), Arrangement.spacedBy(6.dp), Alignment.CenterVertically) {
                Text(mix(m.unitName(no)), Modifier.weight(1f))
                if (no in m.doneUnits) Art(Pic.DONE, 22.dp, Modifier.semantics { contentDescription = "できた" })
                Text("$rate%（${n}回）")
            }
            Text("覚えた単語 ${m.wordsLearned} / ${m.words.size}", fontWeight = FontWeight.Bold)
            Note("意味の問題に、3回続けて正解した単語")
        } }
        item { Panel {
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                TextButton({ month = month.minusMonths(1) }) { Text("← 前の月") }
                Text("${month.year}年${month.monthValue}月", fontWeight = FontWeight.Bold)
                TextButton({ month = month.plusMonths(1) }, enabled = month < YearMonth.from(m.today)) { Text("次の月 →") }
            }
            Calendar(month, passed, studied)
            Note("○ 合格した日　・ 学習した日")
        } }
        item { Heading("成績") }
        if (m.sessions.isEmpty()) item { Note("まだ記録がありません") }
        items(m.sessions.take(100)) { s ->
            val d = LocalDate.parse(s.date)
            Panel { Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                Text("${d.monthValue}/${d.dayOfMonth}  ${s.kind}")
                Text("${s.correct} / ${s.total}" + if (s.isDaily) (if (s.passed) "  合格" else "  不合格") else if (s.kind.startsWith("確認") && s.passed) "  できた" else "")
            } }
        }
    }
}

@Composable private fun Calendar(month: YearMonth, passed: Set<String>, studied: Set<String>) {
    val lead = month.atDay(1).dayOfWeek.value % 7
    val cells = List<Int?>(lead) { null } + (1..month.lengthOfMonth())
    Column {
        Row { for (w in "日月火水木金土") Text("$w", Modifier.weight(1f), textAlign = TextAlign.Center, fontSize = 13.sp) }
        for (week in cells.chunked(7)) Row {
            for (i in 0 until 7) {
                val d = week.getOrNull(i)
                val key = d?.let { month.atDay(it).toString() }
                val ok = key in passed
                Column(
                    Modifier.weight(1f).padding(2.dp).background(if (ok) Good.bottom else Color.Transparent, RoundedCornerShape(8.dp)).padding(vertical = 2.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    val c = if (ok) Good.fg else MaterialTheme.colorScheme.onSurface
                    Text(d?.toString() ?: "", color = c, fontSize = 14.sp)
                    Text(if (ok) "○" else if (key in studied) "・" else "", color = c, fontSize = 12.sp, lineHeight = 14.sp)
                }
            }
        }
    }
}

/** 1つ以上は必ず選ばれた状態にする */
internal fun <T> Set<T>.toggle(v: T) = if (v !in this) this + v else if (size > 1) this - v else this

@Composable fun SettingsScreen(m: AppModel) = Page("設定", Pic.SETTINGS, m::home) {
    val s = m.settings
    Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), Arrangement.spacedBy(12.dp)) {
        Note("変えるとすぐ保存されます。")
        Panel {
        Heading("今日のテスト")
        Choice("問題数", counts, { it == s.count }) { m.update(s.copy(count = it)) }
        Choice("合格ライン", listOf(70, 80, 90, 100).map { it to "$it%" }, { it == s.percent }) { m.update(s.copy(percent = it)) }
        Text("${m.dailyCount}問中${Logic.passLine(m.dailyCount, s.percent)}問正解で合格", fontWeight = FontWeight.Bold)
        if (m.dailyCount < s.count) Note("進めた単元の問題は、いま${m.dailyCount}問です")
        }
        Panel {
        Heading("すべてのテスト")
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
}
