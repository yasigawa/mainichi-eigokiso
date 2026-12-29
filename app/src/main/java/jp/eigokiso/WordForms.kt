package jp.eigokiso

/** 複数形・三人称単数の s・ing形・過去形を、規則と例外の表から作る */
object WordForms {
    private val plurals = mapOf(
        "child" to "children", "man" to "men", "woman" to "women", "person" to "people", "foot" to "feet", "tooth" to "teeth",
        "leaf" to "leaves", "fish" to "fish", "mouse" to "mice", "sheep" to "sheep",
    )
    val pasts = linkedMapOf(
        "go" to "went", "have" to "had", "do" to "did", "come" to "came", "see" to "saw", "get" to "got", "eat" to "ate", "drink" to "drank",
        "make" to "made", "take" to "took", "buy" to "bought", "write" to "wrote", "read" to "read", "speak" to "spoke", "say" to "said",
        "give" to "gave", "meet" to "met", "run" to "ran", "swim" to "swam", "sing" to "sang", "know" to "knew", "teach" to "taught",
        "sleep" to "slept", "sit" to "sat", "stand" to "stood", "ride" to "rode", "draw" to "drew", "fly" to "flew",
    )
    private val twice = setOf("run", "swim", "sit", "get", "stop", "put", "cut")
    private fun consonantY(w: String) = w.length > 1 && w.endsWith("y") && w[w.length - 2] !in "aeiou"
    private fun needsEs(w: String) = listOf("s", "x", "z", "ch", "sh").any(w::endsWith)

    fun plural(w: String) = plurals[w] ?: if (consonantY(w)) w.dropLast(1) + "ies" else if (needsEs(w)) w + "es" else w + "s"
    fun third(w: String) = when {
        w == "have" -> "has"
        w == "be" -> "is"
        consonantY(w) -> w.dropLast(1) + "ies"
        needsEs(w) || w.endsWith("o") -> w + "es"
        else -> w + "s"
    }
    fun ing(w: String) = when {
        w in twice -> w + w.last() + "ing"
        w.endsWith("e") && !w.endsWith("ee") && w != "be" -> w.dropLast(1) + "ing"
        else -> w + "ing"
    }
    fun past(w: String) = pasts[w] ?: when {
        w in twice -> w + w.last() + "ed"
        w.endsWith("e") -> w + "d"
        consonantY(w) -> w.dropLast(1) + "ied"
        else -> w + "ed"
    }
}
