package jp.eigokiso

import android.app.Application
import android.media.AudioAttributes
import android.media.SoundPool
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.speech.tts.TextToSpeech
import java.util.Locale
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import java.time.LocalDate
import kotlin.random.Random

enum class Screen { HOME, UNITS, UNIT, LESSON, QUIZ, RESULT, PRACTICE, RECORD, WEAK, NOTEBOOK, REFERENCE, SETTINGS }

data class Settings(
    val count: Int = 10,
    val percent: Int = 80,
    /** 1問の制限時間（秒）。0=なし。並べかえとつづりは2倍 */
    val limit: Int = 0,
    val sound: Boolean = true,
    /** 英語を自動で読み上げる。なしのときは聞き取り問題を出さない */
    val voice: Boolean = true,
)

enum class Mode { DAILY, PRACTICE, CHECK, FREE }

data class Quiz(
    val mode: Mode,
    val kind: String,
    val date: String,
    val items: List<Item>,
    /** はじめに用意した問題数。これより後ろは、間違えた問題のやり直し */
    val base: Int = items.size,
    val unit: Int = 0,
    val index: Int = 0,
    val correct: Int = 0,
    val missed: List<Q> = emptyList(),
    /** 答えた選択肢。null=未回答、-1=わからない、-2=時間切れ、-3=並べて答えた */
    val chosen: Int? = null,
    val ok: Boolean = false,
    /** 時間切れになる時刻（elapsedRealtime）。0=制限なし */
    val deadline: Long = 0,
) {
    val current get() = items[index]
    val again get() = index >= base
}

class AppModel(app: Application) : AndroidViewModel(app) {
    private val store = Store(app)
    private fun asset(f: String) = getApplication<Application>().assets.open(f).bufferedReader().use { it.readText() }
    /** 単元の番号 → 教科書のめやす。すすめる順 */
    val lessonOf = Logic.parseOrder(asset("order.txt")).toMap()
    val units = lessonOf.keys.map { Logic.parseUnit(asset("units/u%02d.json".format(Locale.US, it))) }
    val unitOf = units.associateBy { it.no }
    val words = Logic.parseWords(asset("words.txt"))
    val all: List<Q> = units.flatMap { it.questions }.let { qs ->
        qs + Logic.wordQuestions(words, qs.filter { it.type == Type.TSU }.map { it.answer }.toSet())
    }
    private val byId = all.associateBy { it.id }
    /** 画面に出す番号。データの番号ではなく、すすめる順 */
    fun place(no: Int) = units.indexOfFirst { it.no == no } + 1
    fun unitName(no: Int) = if (no == 0) "基本のことば" else "単元${place(no)}　${unitOf[no]?.title}"

    private val sounds = SoundPool.Builder().setMaxStreams(2).setAudioAttributes(
        AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()
    ).build()
    private val soundIds = listOf(R.raw.correct, R.raw.wrong, R.raw.passed, R.raw.failed).associateWith { sounds.load(app, it, 1) }
    private fun play(res: Int) { if (settings.sound) sounds.play(soundIds.getValue(res), 1f, 1f, 1, 0, 1f) }

    var voiceReady by mutableStateOf(false); private set
    private var tts: TextToSpeech? = null

    init { connectVoice() }

    /** 端末の読み上げ機能につなぐ。使えなければ voiceReady は false のまま */
    fun connectVoice() {
        if (voiceReady) return
        tts?.shutdown()
        val main = Handler(Looper.getMainLooper())
        tts = TextToSpeech(getApplication()) { status -> main.post { setUpVoice(status) } }
    }

    private fun setUpVoice(status: Int) {
        val t = tts ?: return
        if (status != TextToSpeech.SUCCESS || t.setLanguage(Locale.US) < TextToSpeech.LANG_AVAILABLE) return
        // ネットなしで使える音声を優先する
        if (t.voice?.isNetworkConnectionRequired == true) t.voices?.firstOrNull {
            it.locale == Locale.US && !it.isNetworkConnectionRequired && TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED !in it.features
        }?.let { t.voice = it }
                voiceReady = true
    }

    /** after=true なら、正解・不正解の音のあとに読む */
    fun speak(en: String, after: Boolean = false, slow: Boolean = false) {
        if (!voiceReady) return
        val t = tts ?: return
        t.stop()
        t.setSpeechRate(if (slow) 0.5f else 0.85f)
        if (after) t.playSilentUtterance(600, TextToSpeech.QUEUE_ADD, "wait")
        t.speak(en, TextToSpeech.QUEUE_ADD, null, "en")
    }

    private fun speakPrompt() {
        val q = quiz?.current?.q ?: return
        if (settings.voice && (q.type == Type.KIK || q.type == Type.IMI && q.canHearFirst)) speak(q.prompt)
    }

    private fun loadSet(k: String) = store.get(k)?.split("\n")?.filter { it.isNotEmpty() }?.toSet() ?: emptySet()
    var stars by mutableStateOf(loadSet("stars")); private set
    fun toggleStar(w: Word) {
        stars = if (w.en in stars) stars - w.en else stars + w.en
        store.set("stars", stars.joinToString("\n"))
    }

    /** 説明を最後まで読んだ単元と、確認テストに合格した単元 */
    var readUnits by mutableStateOf(loadSet("read").map { it.toInt() }.toSet()); private set
    var doneUnits by mutableStateOf(loadSet("done").map { it.toInt() }.toSet()); private set
    val opened get() = readUnits + doneUnits
    /** いちばん先まで進めた単元から数えて、まだ「できた」になっていない単元。前の単元を飛ばした子を戻さない */
    val nextUnit: LessonUnit? get() {
        val at = units.indexOfLast { it.no in opened }.coerceAtLeast(0)
        return (units.drop(at) + units.take(at)).firstOrNull { it.no !in doneUnits }
    }
    fun markRead(no: Int) {
        readUnits = readUnits + no
        store.set("read", readUnits.joinToString("\n"))
    }

    var unit by mutableStateOf(units[0]); private set
    /** 説明を開いた画面。閉じるとそこへ戻る */
    var lessonFrom = Screen.UNIT; private set
    fun openUnit(u: LessonUnit) { unit = u; screen = Screen.UNIT }
    fun openLesson(u: LessonUnit) { lessonFrom = screen; unit = u; screen = Screen.LESSON }

    var screen by mutableStateOf(Screen.HOME)
    var today by mutableStateOf(LocalDate.now()); private set
    var stats by mutableStateOf(store.stats()); private set
    var sessions by mutableStateOf(store.sessions()); private set
    var settings by mutableStateOf(loadSettings()); private set
    var quiz by mutableStateOf<Quiz?>(null); private set

    val passedDates get() = sessions.filter { it.isDaily && it.passed }.map { it.date }.toSet()
    val passedToday get() = today.toString() in passedDates
    val canListen get() = voiceReady && settings.voice
    private fun usable(q: Q) = q.type != Type.KIK || canListen
    val weakList get() = stats.filterValues { it.weak }.keys.mapNotNull { byId[it] }.sortedByDescending { stats[it.id]!!.wrong }
    val wordsLearned get() = words.count { stats["w-${it.en}"]?.learned == true }

    /** 進めた単元の問題。足りなければ、その単元の単語で補う */
    private fun dailyPool(): List<Q> {
        val main = all.filter { it.word == null && it.unit in opened && usable(it) }
        return if (main.size >= settings.count) main else main + all.filter { it.word != null && it.unit in opened && usable(it) }
    }
    val dailyCount get() = minOf(settings.count, dailyPool().size)

    /** 連続合格日数。今日まだ合格していなくても、昨日までの連続は残す */
    val streak: Int get() {
        val p = passedDates
        var d = if (passedToday) today else today.minusDays(1)
        var n = 0
        while (d.toString() in p) { n++; d = d.minusDays(1) }
        return n
    }

    fun refreshDate() { today = LocalDate.now() }

    fun startDaily() {
        refreshDate()
        val qs = Logic.daily(dailyPool(), stats, settings.count, loadSet("last_daily"), Random)
        store.set("last_daily", qs.joinToString("\n") { it.id })
        start(Mode.DAILY, Session.DAILY, qs)
    }

    fun startUnit(u: LessonUnit, check: Boolean) {
        val qs = Logic.unitSet(u.questions.filter(::usable), stats, 10, Random)
        start(if (check) Mode.CHECK else Mode.PRACTICE, (if (check) "確認テスト " else "練習 ") + place(u.no), qs, u.no)
    }

    /** とっくん: 進めた単元と基本のことばから出す。まだ進めていなければ、単元2と4のやさしいものを出す */
    fun startSkill(s: Skill) {
        fun match(q: Q) = when (s) {
            Skill.WORD -> q.word != null && q.type == Type.IMI
            Skill.SPELL -> q.type == Type.TSU
            Skill.WRITE -> q.type == Type.ORD
            Skill.LISTEN -> q.type == Type.KIK && canListen
        }
        val hit = all.filter(::match)
        val from = opened.ifEmpty { setOf(2) } + 0
        val pool = hit.filter { it.unit in from }
        val qs = if (pool.size >= 10) pool else pool + hit.filter { it.unit in setOf(2, 4) && it !in pool }
        start(Mode.FREE, s.label, Logic.daily(qs, stats, 10, loadSet("last_${s.name}"), Random).also { p ->
            store.set("last_${s.name}", p.joinToString("\n") { it.id })
        }.sortedBy { it.step })
    }

    fun startWords(kind: String, list: List<Word>) {
        val ids = list.map { "w-${it.en}" }.toSet()
        start(Mode.FREE, kind, all.filter { it.id in ids }.shuffled())
    }

    fun startFree(kind: String, qs: List<Q>) = start(Mode.FREE, kind, qs.filter(::usable))
    fun practicePool(us: Set<Int>, types: Set<Type>) = all.filter { it.unit in us && it.type in types && usable(it) }

    private fun start(mode: Mode, kind: String, qs: List<Q>, unit: Int = 0) {
        if (qs.isEmpty()) return
        val items = qs.map { Logic.item(it, words, Random) }
        quiz = Quiz(mode, kind, LocalDate.now().toString(), items, unit = unit, deadline = newDeadline(items[0]))
        screen = Screen.QUIZ
        speakPrompt()
    }

    private fun newDeadline(i: Item) =
        if (settings.limit == 0) 0 else SystemClock.elapsedRealtime() + settings.limit * (if (i.q.type.tiles) 2000L else 1000L)

    fun answer(i: Int) { quiz?.current?.let { finish(i, i >= 0 && it.choices[i] == it.q.answer) } }
    fun answerTiles(made: List<Int>) { quiz?.current?.let { finish(-3, it.right(made)) } }

    private fun finish(chosen: Int, ok: Boolean) {
        val quiz = quiz ?: return
        if (quiz.chosen != null) return
        val q = quiz.current.q
        val s = (stats[q.id] ?: Stat()).answered(ok, System.currentTimeMillis())
        play(if (ok) R.raw.correct else R.raw.wrong)
        store.saveStat(q.id, s)
        stats = stats + (q.id to s)
        if (settings.voice) speak(q.say, after = true)
        this.quiz = quiz.copy(
            chosen = chosen, ok = ok,
            correct = quiz.correct + if (ok && !quiz.again) 1 else 0,
            missed = if (ok || quiz.again) quiz.missed else quiz.missed + byId.getValue(q.id),
        )
    }

    fun next() {
        var q = quiz ?: return
        if (q.chosen == null) return
        // 練習では、間違えた問題を最後にもう一度出す
        if (q.mode == Mode.PRACTICE && q.index + 1 == q.base && q.items.size == q.base)
            q = q.copy(items = q.items + q.missed.map { Logic.item(it, words, Random) })
        if (q.index + 1 < q.items.size) {
            quiz = q.copy(index = q.index + 1, chosen = null, deadline = newDeadline(q.items[q.index + 1]))
            tts?.stop()
            speakPrompt()
            return
        }
        quiz = q
        val s = Session(q.date, q.kind, q.correct, q.base, passed(q))
        tts?.stop()
        store.addSession(s)
        if (q.mode == Mode.DAILY || q.mode == Mode.CHECK) play(if (s.passed) R.raw.passed else R.raw.failed)
        if (q.mode == Mode.CHECK && s.passed) {
            doneUnits = doneUnits + q.unit
            store.set("done", doneUnits.joinToString("\n"))
        }
        sessions = listOf(s) + sessions
        refreshDate()
        screen = Screen.RESULT
    }

    /** 確認テストはいつも8割で合格 */
    fun passed(q: Quiz) = q.correct >= Logic.passLine(q.base, if (q.mode == Mode.CHECK) 80 else settings.percent)

    fun home() { tts?.stop(); quiz = null; refreshDate(); screen = Screen.HOME }

    fun back() = when (screen) {
        Screen.UNIT -> { screen = Screen.UNITS }
        Screen.LESSON -> { tts?.stop(); screen = lessonFrom }
        else -> home()
    }

    fun update(s: Settings) {
        settings = s
        store.set("count", s.count.toString()); store.set("percent", s.percent.toString())
        store.set("limit", s.limit.toString()); store.set("sound", s.sound.toString())
        store.set("voice", s.voice.toString())
    }

    private fun loadSettings() = Settings().let { d ->
        Settings(
            store.get("count")?.toInt() ?: d.count,
            store.get("percent")?.toInt() ?: d.percent,
            store.get("limit")?.toInt() ?: d.limit,
            store.get("sound")?.toBoolean() ?: d.sound,
            store.get("voice")?.toBoolean() ?: d.voice,
        )
    }

    override fun onCleared() { store.close(); sounds.release(); tts?.shutdown() }
}
