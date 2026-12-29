package jp.eigokiso

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private class Sheet(val name: String, val note: String, val head: List<String>, val rows: List<List<String>>)

/** 動詞の変化をならべた表。形は WordForms で作る */
private fun forms(name: String, note: String, head: String, f: (String) -> String, vararg groups: Pair<String, String>) =
    Sheet(name, note, listOf("元の形", head, "決まり"), groups.flatMap { (rule, ws) -> ws.split(" ").mapIndexed { i, w -> listOf(w, f(w), if (i == 0) rule else "") } })

private val sheets = listOf(
    Sheet("be動詞", "「だれが」に合わせて選びます。", listOf("だれが", "今", "昔"), listOf(
        listOf("I", "am", "was"), listOf("you", "are", "were"), listOf("he / she / it", "is", "was"), listOf("this / that", "is", "was"),
        listOf("we / they", "are", "were"), listOf("Ken", "is", "was"), listOf("Ken and Emi", "are", "were"),
    )),
    Sheet("代名詞", "左から「〜は」「〜の」「〜を・〜に」「〜のもの」です。", listOf("〜は", "〜の", "〜を", "〜のもの"), listOf(
        listOf("I", "my", "me", "mine"), listOf("you", "your", "you", "yours"), listOf("he", "his", "him", "his"), listOf("she", "her", "her", "hers"),
        listOf("it", "its", "it", "—"), listOf("we", "our", "us", "ours"), listOf("they", "their", "them", "theirs"),
    )),
    forms("三単現の s", "he、she、it、Ken など、「私」と「あなた」以外の1人・1つのときの形です。", "he / she", WordForms::third,
        "s をつける" to "play like speak", "es をつける" to "go do watch teach wash", "y → ies" to "study carry try fly", "特別" to "have"),
    forms("複数形", "2つ以上のときの形です。", "2つ以上", WordForms::plural,
        "s をつける" to "dog book apple", "es をつける" to "box class bus", "y → ies" to "city country baby", "特別" to "child man woman foot tooth leaf fish"),
    forms("ing形", "「今〜しています」で使います。", "ing形", WordForms::ing,
        "ing をつける" to "play study read", "e をとる" to "write make use take", "最後を重ねる" to "run swim sit get stop"),
    forms("過去形", "「〜しました」の形です。he や she のときも同じ形です。", "過去形", WordForms::past,
        "ed をつける" to "play watch visit", "d だけ" to "use like live", "y → ied" to "study carry try", "重ねて ed" to "stop",
        "特別" to WordForms.pasts.keys.joinToString(" ")),
)

@Composable fun ReferenceScreen(m: AppModel) = Page("早見表", Pic.REFERENCE, m::home) {
    var no by remember { mutableIntStateOf(0) }
    val s = sheets[no]
    Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), Arrangement.spacedBy(10.dp)) {
        Panel { Choice("表", sheets.mapIndexed { i, x -> i to x.name }, { it == no }) { no = it } }
        Note(s.note)
        // 4列の表は、大きい文字の設定でも語の途中で折れないように、列をそろえて文字を少し小さくする
        val four = s.head.size == 4
        val first = if (four) 1f else 1.3f
        Panel(gap = 0.dp) {
            Row(Modifier.padding(horizontal = 6.dp, vertical = 4.dp)) { s.head.forEachIndexed { k, h -> Box(Modifier.weight(if (k == 0) first else 1f)) { Note(h) } } }
            // 1行おきにうすい色をつける
            s.rows.forEachIndexed { i, row ->
                Row(
                    Modifier.fillMaxWidth().background(if (i % 2 == 0) Soft.top else Color.Transparent, RoundedCornerShape(8.dp)).padding(horizontal = 6.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) { row.forEachIndexed { k, c -> Box(Modifier.weight(if (k == 0) first else 1f)) { if (isJa(c)) Note(c) else En(c, if (four) 17 else 19) } } }
            }
        }
    }
}
