package jp.eigokiso

import org.json.JSONArray
import org.json.JSONObject
import kotlin.random.Random

enum class Type(val label: String) {
    ANA("穴うめ"), IMI("意味"), ORD("並べかえ"), KAK("書きかえ"), MAC("まちがい直し"), UKE("受け答え"), KIK("聞き取り"), TSU("つづり");
    /** カードや文字のボタンを順に押して答える */
    val tiles get() = this == ORD || this == TSU
}

/** とっくん。ホームからすぐ始められる */
enum class Skill(val label: String) { WORD("英単語"), SPELL("スペル"), WRITE("英作文"), LISTEN("ヒアリング") }

/** 基本単語。unit=0 は「基本のことば」 */
data class Word(val en: String, val ja: String, val unit: Int, val pos: String) {
    /** 意味を1つずつに分けたもの。同じ意味の語を選択肢に並べないために使う */
    val meanings = ja.replace(Regex("[(（].*?[)）]"), "").split("、").map { it.replace("〜", "").trim() }.toSet()
}

data class Example(val en: String, val ja: String)
data class LessonPage(val title: String, val body: String, val examples: List<Example>)
data class LessonUnit(val no: Int, val title: String, val sub: String, val pages: List<LessonPage>, val questions: List<Q>)

/** answers は正解。並べかえだけ2つ以上ありうる。word があるものは、選択肢を出題のときに作る */
data class Q(
    val id: String, val unit: Int, val type: Type, val step: Int, val question: String, val ja: String,
    val answers: List<String>, val sentence: String, val explanation: String,
    val wrong: List<String> = emptyList(), val cards: List<String> = emptyList(), val extra: List<String> = emptyList(),
    val hint: String = "", val say: String = sentence, val word: Word? = null,
) {
    val answer get() = answers[0]
    /** 出題中に英語を聞かせても答えがわからないもの */
    val canHearFirst get() = type == Type.KIK || type == Type.UKE || type == Type.IMI && !isJa(question)
    val prompt get() = when {
        type == Type.UKE || type == Type.IMI && say == sentence -> question
        else -> say
    }
    /** 余分なカードがまざっているか */
    val hasDummy get() = type == Type.ORD && cards.size > answer.split(" ").size
}

/** 日本語（または 11 のような数字だけ）の文か */
fun isJa(s: String) = s.any { it in 'ぁ'..'ヿ' || it in '一'..'鿿' } || s.none { it in 'a'..'z' || it in 'A'..'Z' }

data class Stat(val correct: Int = 0, val wrong: Int = 0, val streak: Int = 0, val weak: Boolean = false, val lastSeen: Long = 0) {
    val learned get() = streak >= GRADUATE
    fun answered(ok: Boolean, now: Long): Stat {
        val s = if (ok) streak + 1 else 0
        return Stat(correct + if (ok) 1 else 0, wrong + if (ok) 0 else 1, s, if (ok) weak && s < GRADUATE else true, now)
    }
    companion object { const val GRADUATE = 3 }
}

/** 画面に出す形にした1問。choices は選ぶ問題の選択肢、tiles は並べるカードや文字 */
data class Item(val q: Q, val choices: List<String>, val tiles: List<String>) {
    fun right(made: List<Int>): Boolean {
        val t = made.map { tiles[it] }
        return if (q.type == Type.ORD) t.joinToString(" ") in q.answers else t.joinToString("") == q.answer
    }
}

object Logic {
    fun parseWords(text: String): List<Word> {
        var unit = 0; var pos = ""
        return buildList {
            for (raw in text.lines()) {
                val line = raw.trim()
                if (line.isEmpty() || line.startsWith("#")) continue
                if (line.startsWith("[")) line.trim('[', ']').split(" ").let { unit = it[0].toInt(); pos = it[1] }
                else line.split("=", limit = 2).let { add(Word(it[0], it[1], unit, pos)) }
            }
        }
    }

    /** 単元の順番と、教科書のめやす */
    fun parseOrder(text: String) = text.lines().map { it.trim() }.filter { it.isNotEmpty() && !it.startsWith("#") }
        .map { l -> l.split("=", limit = 2).let { it[0].toInt() to it[1].trim() } }

    private fun JSONArray?.strings() = if (this == null) emptyList() else List(length()) { getString(it) }
    private fun <T> JSONArray.objects(f: (JSONObject) -> T) = List(length()) { f(getJSONObject(it)) }

    fun parseUnit(text: String): LessonUnit = JSONObject(text).let { u ->
        LessonUnit(
            u.getInt("unit"), u.getString("title"), u.getString("sub"),
            u.getJSONArray("pages").objects { p ->
                LessonPage(p.getString("title"), p.getString("body"), p.getJSONArray("examples").objects { Example(it.getString("en"), it.getString("ja")) })
            },
            u.getJSONArray("questions").objects { q ->
                Q(
                    q.getString("id"), q.getInt("unit"), Type.valueOf(q.getString("type")), q.getInt("step"), q.getString("question"), q.getString("ja"),
                    q.getJSONArray("answer").strings(), q.getString("sentence"), q.getString("explanation"),
                    q.optJSONArray("wrong").strings(), q.optJSONArray("cards").strings(), q.optJSONArray("extra").strings(),
                    q.optString("hint"), if (q.has("say")) q.getString("say") else q.getString("sentence"),
                )
            },
        )
    }

    /** 単語から作る問題。taken にある語のつづり問題は、単元のほうにあるので作らない */
    fun wordQuestions(words: List<Word>, taken: Set<String>): List<Q> = words.flatMap { w ->
        fun q(id: String, type: Type, question: String, answer: String, ex: String) =
            Q(id, w.unit, type, if (type == Type.TSU) spellStep(w.en) else 1, question, w.ja, listOf(answer), w.en, ex, word = w, extra = if (type == Type.TSU) extraLetters(w.en) else emptyList())
        val mean = "${w.en} は「${w.ja}」という意味です。"
        buildList {
            add(q("w-${w.en}", Type.IMI, w.en, w.ja, mean))
            add(q("w-${w.en}-kik", Type.KIK, "", w.ja, mean))
            if (w.en !in taken && w.en.length in 2..10 && w.en.all { it.isLetter() })
                add(q("w-${w.en}-tsu", Type.TSU, w.ja, w.en, "${w.en} は ${w.en.toList().joinToString("-")} とつづります。"))
        }
    }

    /** 短い語ほどやさしい */
    private fun spellStep(en: String) = if (en.length <= 4) 1 else if (en.length <= 6) 2 else 3

    /** つづり問題にまぜる余分な文字。語ごとにいつも同じ */
    private fun extraLetters(en: String) =
        "aeioubcdfghklmnprstwy".filter { it !in en.lowercase() }.toList().shuffled(Random(en.hashCode())).take(if (en.length > 5) 3 else 2).map { "$it" }

    fun item(q: Q, words: List<Word>, rnd: Random): Item {
        if (q.type.tiles) return Item(q, emptyList(), mix((if (q.type == Type.ORD) q.cards else q.answer.map { "$it" } + q.extra), q, rnd))
        val w = q.word ?: return Item(q, (q.wrong + q.answer).shuffled(rnd), emptyList())
        val used = w.meanings.toMutableSet()
        val picks = mutableListOf<Word>()
        val (same, rest) = words.shuffled(rnd).filter { it.en != w.en }.partition { it.pos == w.pos }
        for (c in same + rest) if (picks.size < 3 && c.meanings.none { it in used }) { picks += c; used += c.meanings }
        // 意味の問題は、日本語→英語にもする
        val toEn = q.type == Type.IMI && rnd.nextBoolean()
        val shown = if (toEn) q.copy(question = w.ja, answers = listOf(w.en)) else q
        return Item(shown, (picks.map { if (toEn) it.en else it.ja } + shown.answer).shuffled(rnd), emptyList())
    }

    /** まぜたカードが、はじめから正解の順にならないようにする */
    private fun mix(tiles: List<String>, q: Q, rnd: Random): List<String> {
        repeat(20) {
            val t = tiles.shuffled(rnd)
            val n = if (q.type == Type.ORD) q.answer.split(" ").size else q.answer.length
            if (!Item(q, emptyList(), t).right((0 until minOf(n, t.size)).toList())) return t
        }
        return tiles.reversed()
    }

    fun passLine(total: Int, percent: Int) = (total * percent + 99) / 100

    /**
     * 今日のテスト: 苦手3割・復習4割・新しい問題3割。足りない分はほかから補う。
     * avoid は直前のテストの問題。同じ英文の問題は、できるだけ1回に1つにする
     */
    fun daily(pool: List<Q>, stats: Map<String, Stat>, n: Int, avoid: Set<String>, rnd: Random): List<Q> {
        val (old, fresh) = pool.shuffled(rnd).partition { it.id in avoid }
        fun st(q: Q) = stats[q.id]
        val weak = fresh.filter { st(it)?.weak == true }.sortedBy { st(it)!!.lastSeen }
        val review = fresh.filter { st(it)?.weak == false }.sortedBy { st(it)!!.lastSeen }
        val new = fresh.filter { st(it) == null }.sortedBy { it.step }
        val out = LinkedHashSet<Q>(); val seen = HashSet<String>()
        fun take(from: List<Q>, k: Int, distinct: Boolean = true) {
            var left = k
            for (q in from) { if (left <= 0 || out.size >= n) return; if (q !in out && (!distinct || q.sentence !in seen)) { out += q; seen += q.sentence; left-- } }
        }
        val nWeak = n * 3 / 10; val nReview = n * 4 / 10
        take(weak, nWeak); take(review, nReview); take(new, n - nWeak - nReview)
        val all = new + review + weak + old
        take(all, n); take(all, n, distinct = false)
        return out.toList().shuffled(rnd)
    }

    /** 単元の練習・確認テスト: いろいろな種類がまざるように選び、やさしい順にならべる */
    fun unitSet(pool: List<Q>, stats: Map<String, Stat>, n: Int, rnd: Random): List<Q> {
        val byType = pool.shuffled(rnd).sortedBy { stats[it.id]?.lastSeen ?: 0 }.groupBy { it.type }.values.map { it.toMutableList() }.shuffled(rnd)
        val out = mutableListOf<Q>(); val seen = HashSet<String>()
        while (out.size < n && byType.any { it.isNotEmpty() }) for (l in byType) {
            if (out.size >= n || l.isEmpty()) continue
            val i = l.indexOfFirst { it.sentence !in seen }.coerceAtLeast(0)
            out += l.removeAt(i).also { seen += it.sentence }
        }
        return out.sortedBy { it.step }
    }
}
