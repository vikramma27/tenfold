package tenfold.core

/** How well a word was said. */
enum class Rate { NOTHING, OFF, NEAR, GOOD, SPOT }
/** What the teacher answers. [title] and [ta] say the same; [more] helps; [weak]: the syllable to work on, or -1; [again]: whether it is worth asking once more. */
class Verdict(val rate: Rate, val title: String, val ta: String, val more: String, val weak: Int, val again: Boolean)

/** Turns what was heard into what a friendly teacher would say. It never claims more than the ear can know. */
object Coach {
    /** The word in its syllables, "plum·met", as stretches of letters. */
    fun parts(word: String, syl: String): List<IntRange> { val l = syl.split('·').filter { it.isNotEmpty() }; if (l.size < 2 || l.sumOf { it.length } != word.length) return listOf(word.indices); var at = 0; return l.map { (at until at + it.length).also { _ -> at += it.length } } }
    /** For each syllable, how much of it was there. */
    private fun shares(parts: List<IntRange>, letters: BooleanArray) = parts.map { r -> r.count { letters.getOrElse(it) { false } } / r.count().coerceAtLeast(1).toDouble() }

    /**
     * [free]: what the ear understood without knowing the word. [hinted]: knowing which word it was waiting for, it recognised it. [tries]: 1 for the first.
     * [say]: the respelling, "PLUM-it", to name a part the way it sounds.
     */
    fun judge(word: String, syl: String, say: String, free: Heard.Result, hinted: Boolean, tries: Int): Verdict {
        val parts = parts(word, syl); val sh = shares(parts, free.letters); val sounds = say.lowercase().split('-').filter { it.isNotEmpty() }
        val low = sh.min(); val weak = if (parts.size > 1 && low < .7 && sh.count { it > low + .15 } > 0) sh.indexOf(low) else -1
        val part = if (weak < 0) "" else sounds.getOrNull(weak).takeIf { sounds.size == parts.size } ?: word.substring(parts[weak].first, parts[weak].last + 1)
        val where = when { weak < 0 -> ""; weak == 0 -> "the beginning, “$part”"; weak == parts.size - 1 -> "the end, “$part”"; else -> "the middle, “$part”" }
        val heard = free.best.isNotEmpty() && free.best != word
        return when {
            free.share >= .95 -> Verdict(Rate.SPOT, when (tries) { 1 -> "Spot on, first try!"; 2 -> "There it is. Spot on!"; else -> "You got it. Spot on!" }, "மிகச் சரி!", if (tries == 1) "Every part was clear." else "You stayed with it, and it worked.", -1, false)
            free.good -> Verdict(Rate.GOOD, "Right. That was clear.", "சரி, தெளிவாக இருந்தது", if (weak >= 0) "To make it perfect, give $where a little more." else "People will understand you.", weak, false)
            hinted -> Verdict(Rate.GOOD, if (tries == 1) "Right." else "Yes, that is it.", "சரி", if (weak >= 0) "I understood it. Say $where a little more clearly." else "I understood it. Say it a little slower and it will be perfect.", weak, false)
            free.best.isEmpty() -> Verdict(Rate.NOTHING, "I could not make that out.", "சரியாகக் கேட்கவில்லை", "Hold the phone a little closer, and say it slowly.", -1, tries < 3)
            tries >= 3 -> Verdict(if (free.share >= .5) Rate.NEAR else Rate.OFF, "Good effort. Leave it for now.", "நல்ல முயற்சி", "Short words are hard for me too, so it may be my ears. We will try this one again another day.", weak, false)
            free.share >= .5 -> Verdict(Rate.NEAR, "Almost.", "கிட்டத்தட்ட சரி", if (weak >= 0) "I missed $where. Listen, then say it again." else "I heard “${free.best}”. Listen, then say it again.", weak, true)
            else -> Verdict(Rate.OFF, "Not yet.", "இன்னும் சரியாக இல்லை", if (heard) "I heard “${free.best}”. Listen closely, then say it again." else "Listen closely, then say it again.", weak, true)
        }
    }
    val busy = Verdict(Rate.NOTHING, "The microphone is busy.", "மைக்ரோஃபோன் இப்போது கிடைக்கவில்லை", "It is not you. Another app may be using it. Try again in a moment.", -1, false)
    val silent = Verdict(Rate.NOTHING, "I did not hear you.", "உங்கள் குரல் கேட்கவில்லை", "Say it after the tone, a little louder.", -1, true)
}
