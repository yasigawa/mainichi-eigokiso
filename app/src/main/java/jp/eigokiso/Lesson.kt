package jp.eigokiso

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

@Composable fun UnitsScreen(m: AppModel) = Page("単元の一覧", Pic.UNITS, m::home) {
    Note("上から順に進めるのがおすすめです。どこから始めてもかまいません。")
    LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items(m.units) { u ->
            val done = u.no in m.doneUnits
            val next = u == m.nextUnit
            val tone = if (done) Good else if (next) Soft else Cream
            Raised({ m.openUnit(u) }, tone, Modifier.fillMaxWidth(), arrangement = Arrangement.spacedBy(10.dp)) {
                Number(m.place(u.no), tone)
                Column(Modifier.weight(1f).padding(vertical = 2.dp)) {
                    En(wrapTitle(u.title), 18)
                    Note(u.sub)
                    m.lessonOf[u.no]?.takeIf { it.isNotEmpty() }?.let { Note("教科書のめやす: $it") }
                }
                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (done) Badge("できた", Good, Pic.DONE) else {
                        if (next) Badge("おすすめ", Primary)
                        if (u.no in m.readUnits) Badge("説明は読んだ", Cream)
                    }
                }
            }
        }
    }
}

@Composable fun UnitScreen(m: AppModel) {
    val u = m.unit
    val done = u.no in m.doneUnits
    val read = u.no in m.readUnits
    val practiced = m.sessions.any { it.kind == "練習 ${m.place(u.no)}" }
    // 次にやるものだけを濃くする
    val next = if (done) 0 else if (!read) 1 else if (!practiced) 2 else 3
    Page("単元 ${m.place(u.no)}", Pic.UNITS, m::back) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), Arrangement.spacedBy(12.dp)) {
            Panel(gap = 6.dp) {
                En(wrapTitle(u.title), 27, color = Brown)
                Text(mix(u.sub), fontSize = 17.sp)
                if (done) Badge("できた", Good, Pic.DONE)
            }
            Step(1, "説明を読む（${u.pages.size}画面）", Pic.LESSON, next, read) { m.openLesson(u) }
            Step(2, "練習する（10問）", Pic.PRACTICE, next, practiced) { m.startUnit(u, false) }
            Note("間違えた問題は、最後にもう一度出ます。何点でもだいじょうぶです。")
            Step(3, "確認テスト（10問）", Pic.DONE, next, done) { m.startUnit(u, true) }
            Note("8問以上の正解で「できた」の印がつきます。")
        }
    }
}

@Composable private fun Step(n: Int, text: String, pic: Pic, next: Int, finished: Boolean, onClick: () -> Unit) {
    val tone = if (n == next) Primary else if (finished) Good else Cream
    Raised(onClick, tone, Modifier.fillMaxWidth(), minHeight = 58.dp, arrangement = Arrangement.spacedBy(10.dp)) {
        Number(n, tone)
        Art(pic, 34.dp)
        Text(text, Modifier.weight(1f), fontSize = 18.sp, fontWeight = FontWeight.Bold)
        if (finished) Text("済", fontSize = 15.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable fun LessonScreen(m: AppModel) {
    val u = m.unit
    val pager = rememberPagerState { u.pages.size }
    val scope = rememberCoroutineScope()
    val last = pager.currentPage == u.pages.size - 1
    Page(u.title.substringBefore("（"), Pic.LESSON, m::back) {
        LinearProgressIndicator({ (pager.currentPage + 1) / u.pages.size.toFloat() }, Modifier.fillMaxWidth().height(8.dp), Orange, Color.White, drawStopIndicator = {})
        HorizontalPager(pager, Modifier.weight(1f), pageSpacing = 20.dp, verticalAlignment = Alignment.Top) { i ->
            val p = u.pages[i]
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), Arrangement.spacedBy(12.dp)) {
                Text(mix(p.title), fontSize = 24.sp, lineHeight = 32.sp, fontWeight = FontWeight.Bold, color = Brown)
                Text(mix(p.body), fontSize = 18.sp, lineHeight = 29.sp)
                for (e in p.examples) Panel { Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        En(e.en, 26, color = Brown)
                        Text(e.ja, fontSize = 17.sp)
                    }
                    // 「C c」のような文字の組は、大文字だけを読む
                    Speak(m, if (u.no == 1) e.en.take(1).uppercase() else e.en)
                } }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.weight(1f)) { if (pager.currentPage > 0) Sub("← 前") { scope.launch { pager.animateScrollToPage(pager.currentPage - 1) } } }
            Box(Modifier.weight(1f)) {
                if (!last) Big("次 →") { scope.launch { pager.animateScrollToPage(pager.currentPage + 1) } }
                else if (m.lessonFrom == Screen.UNIT) Big("練習する") { m.markRead(u.no); m.startUnit(u, false) }
                else Big("閉じる") { m.back() }
            }
        }
    }
    LaunchedEffect(last) { if (last) m.markRead(u.no) }
}
