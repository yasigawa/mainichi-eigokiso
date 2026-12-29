package jp.eigokiso

import android.content.Context
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// ---- 色 ----

internal val Brown = Color(0xFF5A3418)
private val Ink = Color(0xFF33291F)
internal val Orange = Color(0xFFB54C0A)

internal val AppColors = lightColorScheme(
    primary = Color(0xFFA8480A), onPrimary = Color.White,
    background = Color(0xFFFFF6E6), onBackground = Ink,
    surface = Color(0xFFFFFAF2), onSurface = Ink,
    surfaceVariant = Color(0xFFFBEFE3), onSurfaceVariant = Color(0xFF6B5546),
    surfaceContainerHigh = Color(0xFFFFFAF2),
    outline = Color(0xFFD9BDAA), outlineVariant = Color(0xFFEBD9CB),
    error = Color(0xFFB3261E),
)

/** 画面全体の背景 */
internal val Backdrop = Brush.linearGradient(
    0f to Color(0xFFFFF8E6), 0.5f to Color(0xFFFFEBD6), 1f to Color(0xFFE6F2D9),
)

/** ボタンや枠の色の組。edge は下側の厚みの色 */
internal class Tone(val top: Color, val bottom: Color, val edge: Color, val border: Color, val fg: Color)

internal val Cream = Tone(Color(0xFFFFFCF6), Color(0xFFFCEFE4), Color(0xFFDDBFAC), Color(0xFFE5CBBB), Brown)
/** いちばん大切なボタン。白い文字との明るさの差は、上の色でも 4.7:1 */
internal val Primary = Tone(Color(0xFFBF520A), Color(0xFFA8430A), Color(0xFF752D04), Color(0xFFB54C0A), Color.White)
/** 2番目に目立たせるものと、「今日はまだ」「はじめよう」。急がせないよう、赤にはしない */
internal val Soft = Tone(Color(0xFFFFF3DD), Color(0xFFFFE0BC), Color(0xFFE2AC75), Color(0xFFEDBB86), Color(0xFF7A4312))
internal val Good = Tone(Color(0xFFE6F8E3), Color(0xFFC9EDC8), Color(0xFF8CC98D), Color(0xFF8FD091), Color(0xFF14501A))
internal val Bad = Tone(Color(0xFFFFEFE8), Color(0xFFFFDCCF), Color(0xFFE8AE9A), Color(0xFFF0B9A6), Color(0xFF8A3324))

// ---- 絵 ----

/**
 * 画面で使う絵。assets/pic/ に「ファイル名.png」か「ファイル名.webp」を置くと表示される。
 * まだファイルがない絵は、代わりに emoji を出す。
 */
enum class Pic(val file: String, val emoji: String) {
    CHARA_START("chara_start", "👋"), CHARA_YET("chara_yet", "✏️"), CHARA_PASS("chara_pass", "🎉"), CHARA_FAIL("chara_fail", "😢"),
    CHARA_PRACTICE("chara_practice", "💪"), CHARA_EMPTY("chara_empty", "😌"),
    CALENDAR("ic_calendar", "📅"), FLAME("ic_flame", "🔥"), TEST("ic_test", "📝"), LEARNED("ic_learned", "📙"),
    NOTEBOOK("ic_notebook", "📚"), PRACTICE("ic_practice", "✏️"), WEAK("ic_weak", "🔍"), RECORD("ic_record", "🏆"),
    SETTINGS("ic_settings", "⚙️"),
    SPEAKER("ic_speaker", "🔊"), CORRECT("ic_correct", "⭕"), WRONG("ic_wrong", "❌"),
    TIMER("ic_timer", "⏰"), RETRY("ic_retry", "🔁"), CARDS("ic_cards", "🃏"),
    UNITS("ic_units", "🚩"), LESSON("ic_lesson", "📖"), DONE("ic_done", "🏅"), REFERENCE("ic_reference", "📋"),
    WORD("ic_word", "🍎"), SPELL("ic_spell", "🔤"), WRITE("ic_write", "💬"), LISTEN("ic_listen", "🎧"),
}

private object Pics {
    private val cache = mutableMapOf<Pic, ImageBitmap?>()
    fun get(ctx: Context, p: Pic): ImageBitmap? = cache.getOrPut(p) {
        listOf("webp", "png").firstNotNullOfOrNull { ext ->
            runCatching { ctx.assets.open("pic/${p.file}.$ext").use { BitmapFactory.decodeStream(it)?.asImageBitmap() } }.getOrNull()
        }
    }
}

/** 飾りの絵。読み上げの対象にはしない */
@Composable internal fun Art(p: Pic, height: Dp, modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    val image = remember(p) { Pics.get(ctx, p) }
    if (image != null) Image(image, null, modifier.height(height), filterQuality = FilterQuality.Medium)
    else {
        // 文字の大きさの設定に関係なく、枠に収める
        val size = with(LocalDensity.current) { (height * 0.76f).toSp() }
        Box(modifier.height(height), Alignment.Center) {
            Text(p.emoji, Modifier.clearAndSetSemantics {}, fontSize = size, lineHeight = size * 1.2f, maxLines = 1, softWrap = false)
        }
    }
}

// ---- 文字 ----

private val english = Regex("[A-Za-z][A-Za-z0-9'’.,?!/ -]*")

/** 日本語にまざった英語も、大文字の I と小文字の l を見分けやすい書体にする */
internal fun mix(text: String) = buildAnnotatedString {
    append(text)
    for (e in english.findAll(text)) addStyle(SpanStyle(fontFamily = FontFamily.Serif), e.range.first, e.range.last + 1)
}

/** 長い単元名は、日本語の意味の（ の前で改行する。「（〜」の途中で折れると読みにくい */
internal fun wrapTitle(title: String) = if (title.length > 14) title.replace("（", "\n（") else title

/** 英語は、大文字の I と小文字の l を見分けやすい書体で出す */
@Composable internal fun En(text: String, size: Int = 20, modifier: Modifier = Modifier, bold: Boolean = true, color: Color = Color.Unspecified, center: Boolean = false) =
    Text(
        if (isJa(text)) mix(text) else AnnotatedString(text), modifier, fontSize = size.sp, lineHeight = (size * 1.35).sp, color = color,
        fontWeight = if (bold) FontWeight.Bold else null, fontFamily = if (isJa(text)) null else FontFamily.Serif, textAlign = if (center) TextAlign.Center else null,
    )

@Composable internal fun Note(text: String, center: Boolean = false) = Text(mix(text), textAlign = if (center) TextAlign.Center else null, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp, lineHeight = 20.sp)

// ---- 部品 ----

/** 下に厚みのある、押すと沈むボタン。minWidth を決めると、横いっぱいに広げずに中身の幅にする */
@Composable internal fun Raised(
    onClick: () -> Unit, tone: Tone, modifier: Modifier = Modifier, enabled: Boolean = true, minHeight: Dp = 46.dp, minWidth: Dp? = null,
    arrangement: Arrangement.Horizontal = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
    content: @Composable RowScope.() -> Unit,
) {
    val shape = RoundedCornerShape(14.dp)
    val touch = remember { MutableInteractionSource() }
    val down by touch.collectIsPressedAsState()
    Box(
        modifier.alpha(if (enabled) 1f else 0.45f).clip(shape).background(if (down) Color.Transparent else tone.edge)
            .clickable(touch, LocalIndication.current, enabled, role = Role.Button, onClick = onClick)
            .padding(top = if (down) 4.dp else 0.dp, bottom = if (down) 0.dp else 4.dp),
    ) {
        CompositionLocalProvider(LocalContentColor provides tone.fg) {
            Row(
                (if (minWidth == null) Modifier.fillMaxWidth() else Modifier.widthIn(min = minWidth)).heightIn(min = minHeight)
                    .background(Brush.verticalGradient(listOf(tone.top, tone.bottom)), shape)
                    .border(1.5.dp, tone.border, shape).padding(horizontal = 14.dp, vertical = 6.dp),
                arrangement, Alignment.CenterVertically, content,
            )
        }
    }
}

/** 画面でいちばん大切なボタン */
@Composable internal fun Big(text: String, pic: Pic? = null, enabled: Boolean = true, onClick: () -> Unit) =
    Raised(onClick, Primary, Modifier.fillMaxWidth(), enabled, 52.dp) {
        if (pic != null) Art(pic, 32.dp)
        Text(mix(text), Modifier.weight(1f, fill = false), fontSize = 18.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
    }

@Composable internal fun Sub(text: String, pic: Pic? = null, onClick: () -> Unit) =
    Raised(onClick, Cream, Modifier.fillMaxWidth()) {
        if (pic != null) Art(pic, 32.dp)
        Text(mix(text), Modifier.weight(1f, fill = false), fontSize = 17.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
    }

/** 内容をまとめる枠。tone がなければ白っぽい枠 */
@Composable internal fun Panel(modifier: Modifier = Modifier, tone: Tone? = null, gap: Dp = 12.dp, content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier.fillMaxWidth().background(tone?.top ?: Color.White.copy(alpha = 0.78f), shape).border(1.5.dp, (tone ?: Cream).border, shape)
            .padding(horizontal = 12.dp, vertical = 12.dp),
        Arrangement.spacedBy(gap), content = content,
    )
}

@Composable internal fun Heading(text: String) = Text(mix(text), fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Brown)

/** 白いふちのついた大きな文字 */
@Composable internal fun OutlinedTitle(text: String, tone: Tone) {
    val style = TextStyle(fontSize = 40.sp, lineHeight = 48.sp, fontWeight = FontWeight.Black, textAlign = TextAlign.Center)
    val width = with(LocalDensity.current) { 8.dp.toPx() }
    Box(contentAlignment = Alignment.Center) {
        Text(text, Modifier.clearAndSetSemantics {}, style = style.copy(color = Color.White, drawStyle = Stroke(width, join = StrokeJoin.Round)))
        Text(text, style = style.copy(brush = Brush.verticalGradient(listOf(lerp(tone.fg, Color.White, 0.22f), tone.fg))))
    }
}

/** 今日の状態や合否を大きく見せる枠 */
@Composable internal fun Banner(tone: Tone, pic: Pic, title: String, sub: String) {
    val shape = RoundedCornerShape(20.dp)
    Box(Modifier.fillMaxWidth().background(tone.edge, shape).padding(bottom = 5.dp)) {
        Column(
            Modifier.fillMaxWidth().clip(shape).background(Brush.verticalGradient(listOf(tone.top, tone.bottom)))
                .drawBehind { decorate(tone) }.border(2.dp, tone.border, shape).padding(horizontal = 12.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Art(pic, 88.dp)
            OutlinedTitle(title, tone)
            Text(mix(sub), color = tone.fg, fontSize = 15.sp, lineHeight = 21.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        }
    }
}

/** 枠の中の水玉・しま・丸・星 */
private fun DrawScope.decorate(tone: Tone) {
    val c = tone.border.copy(alpha = 0.45f)
    val w = size.width
    val h = size.height
    val u = 1.dp.toPx()
    drawCircle(c.copy(alpha = 0.22f), 62 * u, Offset(8 * u, 4 * u))
    drawCircle(c.copy(alpha = 0.22f), 58 * u, Offset(w - 4 * u, h))
    drawCircle(c, 70 * u, Offset(12 * u, 2 * u), style = Stroke(1.5f * u))
    drawCircle(c, 64 * u, Offset(w - 6 * u, h - 4 * u), style = Stroke(1.5f * u))
    for (i in 0..5) for (j in 0..3) drawCircle(c, 1.6f * u, Offset(w - (66 - i * 9) * u, (14 + j * 9) * u))
    for (i in 0..5) drawLine(c, Offset((14 + i * 9) * u, h - 8 * u), Offset((26 + i * 9) * u, h - 26 * u), 2.5f * u, StrokeCap.Round)
    val gold = Color(0xFFF6BE4B)
    sparkle(Offset(w * 0.16f, h * 0.26f), 9 * u, gold)
    sparkle(Offset(w * 0.86f, h * 0.36f), 8 * u, gold)
    sparkle(Offset(w * 0.09f, h * 0.55f), 5 * u, tone.border)
    sparkle(Offset(w * 0.93f, h * 0.58f), 5 * u, tone.border)
}

private fun DrawScope.sparkle(at: Offset, r: Float, color: Color) {
    val k = r * 0.2f
    drawPath(Path().apply {
        moveTo(at.x, at.y - r)
        quadraticTo(at.x + k, at.y - k, at.x + r, at.y)
        quadraticTo(at.x + k, at.y + k, at.x, at.y + r)
        quadraticTo(at.x - k, at.y + k, at.x - r, at.y)
        quadraticTo(at.x - k, at.y - k, at.x, at.y - r)
        close()
    }, color)
}

/** 「できた」などの小さな印 */
@Composable internal fun Badge(text: String, tone: Tone, pic: Pic? = null) = Row(
    Modifier.background(tone.bottom, RoundedCornerShape(8.dp)).border(1.dp, tone.border, RoundedCornerShape(8.dp)).padding(horizontal = 8.dp, vertical = 3.dp),
    Arrangement.spacedBy(4.dp), Alignment.CenterVertically,
) {
    if (pic != null) Art(pic, 20.dp)
    Text(text, color = tone.fg, fontSize = 15.sp, fontWeight = FontWeight.Bold)
}

/** 単元や手順の番号 */
@Composable internal fun Number(n: Int, tone: Tone) = Box(
    Modifier.defaultMinSize(34.dp, 34.dp).background(tone.fg, RoundedCornerShape(50)).padding(horizontal = 6.dp), Alignment.Center,
) { Text("$n", color = tone.top, fontSize = 16.sp, fontWeight = FontWeight.Bold) }

/** 答えを並べる欄。押すカードと区別できるよう、平らで点線の枠にする */
@Composable internal fun Slot(content: @Composable BoxScope.() -> Unit) = Box(
    Modifier.fillMaxWidth().heightIn(min = 72.dp).background(Color.White, RoundedCornerShape(12.dp)).drawBehind {
        val w = 2.dp.toPx()
        drawRoundRect(
            Soft.edge, Offset(w / 2, w / 2), Size(size.width - w, size.height - w), CornerRadius(12.dp.toPx()),
            Stroke(w, pathEffect = PathEffect.dashPathEffect(floatArrayOf(7.dp.toPx(), 5.dp.toPx()))),
        )
    }.padding(14.dp), Alignment.CenterStart, content = content,
)

/** ボタンの横につけるキラキラ */
@Composable internal fun Sparkles() = Spacer(
    Modifier.size(28.dp).drawBehind {
        val gold = Color(0xFFFFE08A)
        sparkle(Offset(size.width * 0.35f, size.height * 0.35f), size.width * 0.32f, gold)
        sparkle(Offset(size.width * 0.8f, size.height * 0.6f), size.width * 0.2f, gold)
        sparkle(Offset(size.width * 0.38f, size.height * 0.88f), size.width * 0.13f, gold)
    }
)
