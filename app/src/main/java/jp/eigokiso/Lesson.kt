package jp.eigokiso

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

@Composable fun UnitsScreen(m: AppModel) = Page("単元の一覧", m::home) {
    Note("上から順に進めるのがおすすめです。どこから始めてもかまいません。")
    LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items(m.units) { u ->
            OutlinedCard({ m.openUnit(u) }, Modifier.fillMaxWidth()) {
                Row(Modifier.padding(14.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(m.unitName(u.no), fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        Note(u.sub)
                        m.lessonOf[u.no]?.takeIf { it.isNotEmpty() }?.let { Note("教科書のめやす: $it") }
                    }
                    if (u.no in m.doneUnits) Mark("できた") else if (u.no in m.readUnits) Note("説明は読んだ")
                    else if (u == m.nextUnit) Text("おすすめ", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable private fun Mark(text: String) = good().let {
    Text("○ $text", Modifier.background(it.bg, RoundedCornerShape(8.dp)).padding(horizontal = 10.dp, vertical = 6.dp), color = it.fg, fontWeight = FontWeight.Bold)
}

@Composable fun UnitScreen(m: AppModel) {
    val u = m.unit
    Page("単元 ${m.place(u.no)}", m::back) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), Arrangement.spacedBy(14.dp)) {
            Text(u.title, fontSize = 28.sp, lineHeight = 36.sp, fontWeight = FontWeight.Bold)
            Text(u.sub, fontSize = 17.sp)
            if (u.no in m.doneUnits) Mark("できた")
            Spacer(Modifier.height(4.dp))
            Big("1 説明を読む（${u.pages.size}画面）") { m.openLesson(u) }
            Big("2 練習する（10問）") { m.startUnit(u, false) }
            Note("間違えた問題は、最後にもう一度出ます。何点でもだいじょうぶです。")
            Big("3 確認テスト（10問）") { m.startUnit(u, true) }
            Note("8問以上の正解で「できた」の印がつきます。")
        }
    }
}

@Composable fun LessonScreen(m: AppModel) {
    val u = m.unit
    val pager = rememberPagerState { u.pages.size }
    val scope = rememberCoroutineScope()
    val last = pager.currentPage == u.pages.size - 1
    Page(u.title, m::back) {
        LinearProgressIndicator({ (pager.currentPage + 1) / u.pages.size.toFloat() }, Modifier.fillMaxWidth())
        HorizontalPager(pager, Modifier.weight(1f), pageSpacing = 20.dp, verticalAlignment = Alignment.Top) { i ->
            val p = u.pages[i]
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), Arrangement.spacedBy(16.dp)) {
                Text(p.title, fontSize = 24.sp, lineHeight = 32.sp, fontWeight = FontWeight.Bold)
                Text(p.body, fontSize = 18.sp, lineHeight = 29.sp)
                for (e in p.examples) Row(
                    Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(12.dp)).padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        En(e.en, 26)
                        Text(e.ja, fontSize = 17.sp)
                    }
                    // 「C c」のような文字の組は、大文字だけを読む
                    Speak(m, if (u.no == 1) e.en.take(1).uppercase() else e.en)
                }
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
