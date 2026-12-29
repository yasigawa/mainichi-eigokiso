package jp.eigokiso

import org.junit.Assert.*
import org.junit.Test
import java.io.File
import kotlin.random.Random

class LogicTest {
    private val dir = File("src/main/assets")
    private val order = Logic.parseOrder(File(dir, "order.txt").readText())
    private val units = File(dir, "units").listFiles()!!.sorted().map { Logic.parseUnit(it.readText()) }
    private val words = Logic.parseWords(File(dir, "words.txt").readText())
    private val qs = units.flatMap { it.questions }
    private val all = qs + Logic.wordQuestions(words, qs.filter { it.type == Type.TSU }.map { it.answer }.toSet())

    @Test fun 単元と順番() {
        assertEquals((1..20).toList(), units.map { it.no })
        assertEquals((1..20).toList(), order.map { it.first }.sorted())
        for (u in units) {
            assertTrue("${u.no} 問題数", u.questions.size >= 30)
            assertTrue("${u.no} 説明", u.pages.size in 3..5 && u.pages.all { it.body.isNotBlank() && it.examples.isNotEmpty() })
            // 聞き取りが使えないスマホでも足りる
            assertTrue("${u.no} 聞き取り以外", u.questions.count { it.type != Type.KIK } >= 30)
        }
    }

    @Test fun 問題の形() {
        assertEquals(all.size, all.map { it.id }.toSet().size)
        assertEquals(words.size, words.map { it.en }.toSet().size)
        for (q in all) {
            assertTrue(q.id, q.step in 1..3 && q.ja.isNotBlank() && q.sentence.isNotBlank() && q.explanation.isNotBlank() && q.answers.all { it.isNotBlank() })
            assertTrue(q.id, q.type == Type.KIK || q.question.isNotBlank())
            // 解説は2文まで（アルファベットをのぞく）
            assertTrue("${q.id} ${q.explanation}", q.explanation.count { it == '。' } <= 4)
        }
    }

    @Test fun 選ぶ問題は正解が1つだけ() {
        for (q in all.filter { !it.type.tiles }) repeat(3) {
            val i = Logic.item(q, words, Random(it))
            assertTrue("${q.id} ${i.choices}", i.choices.size in 2..6 && i.choices.toSet().size == i.choices.size)
            assertEquals(q.id, 1, i.choices.count { c -> c == i.q.answer })
        }
    }

    @Test fun 並べかえとつづり() {
        fun norm(s: String) = s.lowercase().trimEnd('.', '?')
        for (q in all.filter { it.type.tiles }) repeat(3) { n ->
            val i = Logic.item(q, words, Random(n))
            for (a in q.answers) {
                val parts = if (q.type == Type.ORD) a.split(" ") else a.map { "$it" }
                val left = i.tiles.indices.toMutableList()
                val made = parts.map { p -> left.first { i.tiles[it] == p }.also(left::remove) }
                assertTrue(q.id, i.right(made))
                assertFalse(q.id, i.right(made.dropLast(1)))
                assertTrue(q.id, left.size in if (q.type == Type.ORD) 0..1 else 2..3)
            }
            if (q.type == Type.ORD) {
                assertEquals(q.id, norm(q.sentence), norm(q.answer))
                assertFalse(q.id, i.right(q.answer.split(" ").indices.toList()))
            } else assertEquals(q.sentence, q.answer)
        }
    }

    @Test fun 穴うめを埋めると正しい文になる() {
        for (q in qs.filter { it.type == Type.ANA && it.unit != 1 }) assertEquals(q.id, q.sentence, q.question.replace("(　　)", q.answer))
    }

    @Test fun 出題中に答えを聞かせない() {
        // アルファベットは、名前を聞いても大文字・小文字の形はわからない
        for (q in all.filter { it.canHearFirst && it.type != Type.KIK && it.unit != 1 }) assertNotEquals(q.id, q.answer, q.prompt)
        assertFalse(all.first { it.type == Type.ORD }.canHearFirst)
        assertTrue(isJa("11")); assertFalse(isJa("eleven"))
    }

    /** 手で書いた正解の表 */
    @Test fun 語の形() {
        fun check(f: (String) -> String, table: String) = table.split(" ").forEach { val (a, b) = it.split(">"); assertEquals(b, f(a)) }
        check(WordForms::plural, "dog>dogs box>boxes class>classes bus>buses city>cities country>countries baby>babies boy>boys child>children man>men woman>women foot>feet tooth>teeth leaf>leaves fish>fish watch>watches piano>pianos dish>dishes")
        check(WordForms::third, "play>plays study>studies watch>watches go>goes do>does wash>washes teach>teaches have>has fly>flies carry>carries try>tries like>likes finish>finishes enjoy>enjoys")
        check(WordForms::ing, "run>running swim>swimming write>writing make>making play>playing study>studying see>seeing sit>sitting get>getting stop>stopping take>taking use>using read>reading be>being eat>eating open>opening visit>visiting ride>riding")
        check(WordForms::past, "play>played study>studied stop>stopped use>used like>liked go>went have>had do>did come>came see>saw get>got eat>ate drink>drank make>made take>took buy>bought write>wrote read>read speak>spoke say>said give>gave meet>met run>ran swim>swam sing>sang know>knew teach>taught sleep>slept sit>sat stand>stood ride>rode draw>drew fly>flew visit>visited enjoy>enjoyed open>opened carry>carried")
    }

    /** 基本単語にも説明にもない語。落とさずに一覧で見せる */
    @Test fun 知らない語の一覧() {
        fun tokens(s: String) = Regex("[A-Za-z']+").findAll(s).map { it.value.lowercase().removeSuffix("'s") }.toList()
        val known = words.flatMap { w -> tokens(w.en) + listOf(WordForms.plural(w.en), WordForms.third(w.en), WordForms.ing(w.en), WordForms.past(w.en)).map { it.lowercase() } }.toMutableSet()
        val names = setOf("ken", "emi", "tom", "mike", "brown", "ms", "mr", "kyoto", "nara", "shiro")
        val out = StringBuilder()
        for (u in order.map { o -> units.first { it.no == o.first } }) {
            known += u.pages.flatMap { p -> p.examples.flatMap { tokens(it.en) } }
            val un = u.questions.filter { it.unit > 1 }.flatMap { q -> tokens(q.sentence).map { it to q.sentence } }.filter { it.first !in known && it.first !in names }
            for ((w, s) in un.distinctBy { it.first }) out.append("単元${u.no}\t$w\t$s\n")
        }
        File(System.getProperty("java.io.tmpdir"), "eigokiso-unknown.txt").writeText(out.toString())
    }

    @Test fun 今日のテストの割合() {
        val pool = (0 until 300).map { Q("q$it", 4, Type.ANA, 1, "a", "あ", listOf("a"), "s$it", "x") }
        val stats = (0 until 100).associate { "q$it" to Stat(weak = true) } + (100 until 200).associate { "q$it" to Stat(1, 0, 1) }
        for (n in listOf(10, 20, 100)) {
            val d = Logic.daily(pool, stats, n, emptySet(), Random(1))
            assertEquals(n, d.toSet().size)
            assertEquals(n * 3 / 10, d.count { stats[it.id]?.weak == true })
            assertEquals(n * 4 / 10, d.count { stats[it.id]?.weak == false })
        }
        val first = Logic.daily(pool, stats, 50, emptySet(), Random(1)).map { it.id }.toSet()
        assertTrue(Logic.daily(pool, stats, 50, first, Random(2)).none { it.id in first })
        assertEquals(5, Logic.daily(pool.take(5), stats, 10, emptySet(), Random(1)).size)
        // 選んだ範囲の外からは出ない
        val u4 = qs.filter { it.unit == 4 }
        assertTrue(Logic.daily(u4, emptyMap(), 20, emptySet(), Random(1)).let { d -> d.size == 20 && d.all { it.unit == 4 } })
        assertEquals(10, Logic.daily(u4, emptyMap(), 10, emptySet(), Random(3)).map { it.sentence }.toSet().size)
    }

    @Test fun 単元の10問() {
        for (u in units) Logic.unitSet(u.questions, emptyMap(), 10, Random(1)).let { s ->
            assertEquals(10, s.toSet().size)
            assertEquals(s.map { it.step }.sorted(), s.map { it.step })
            assertTrue("${u.no}", s.map { it.type }.toSet().size >= 3)
        }
    }

    @Test fun 合格ラインと苦手() {
        assertEquals(8, Logic.passLine(10, 80)); assertEquals(9, Logic.passLine(11, 80)); assertEquals(100, Logic.passLine(100, 100)); assertEquals(7, Logic.passLine(10, 70))
        var s = Stat().answered(false, 1); assertTrue(s.weak)
        s = s.answered(true, 2).answered(true, 3); assertTrue(s.weak); assertFalse(s.learned)
        s = s.answered(true, 4); assertFalse(s.weak); assertTrue(s.learned)
        assertTrue(s.answered(false, 5).let { it.weak && !it.learned })
    }
}
