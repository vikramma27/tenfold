package tenfold.voice

/** Digits, with commas in any grouping (1,240 or 1,50,000) and decimals. */
internal const val NUMBER = "[0-9]+(?:,[0-9]+)*(?:\\.[0-9]+)?"

internal fun words(s: String): List<String> = s.split(' ')

/** "a=b;c=d" as a map. */
internal fun table(s: String): Map<String, String> = s.split(';').associate { it.substringBefore('=') to it.substringAfter('=') }

/** The keys as one regex alternative, longest first. */
internal fun choice(keys: Collection<String>): String = keys.sortedByDescending { it.length }.joinToString("|")

/** Keeps a comma at the end of a piece, so that the voice stays up, and gives open ends a full stop. */
internal fun finish(spoken: String, written: String): String = when {
    spoken.none { it.isLetter() } -> ""
    written.trimEnd().last() in ",;:—–" -> "$spoken,"
    spoken.last() in ".!?" -> spoken
    else -> "$spoken."
}

private val HALVES = listOf("1/2" to "½", "1/4" to "¼", "3/4" to "¾").map { (written, sign) ->
    Triple(Regex("(?<![0-9/.,])([0-9]+)[ \u00A0]+$written(?![0-9/])"), Regex("(?<![0-9/.,])$written(?![0-9/])"), sign)
}

/** 1/2 and 1 1/2 as ½ and 1½. */
internal fun fractionSigns(text: String): String {
    var s = text
    for ((mixed, _, sign) in HALVES) s = s.replace(mixed, "$1$sign")
    for ((_, plain, sign) in HALVES) s = s.replace(plain, sign)
    return s
}

internal object EnglishNumbers {
    private val ONES = words("zero one two three four five six seven eight nine ten eleven twelve thirteen fourteen fifteen sixteen seventeen eighteen nineteen")
    private val TENS = words("twenty thirty forty fifty sixty seventy eighty ninety")
    private val ORDINALS = table("one=first;two=second;three=third;five=fifth;eight=eighth;nine=ninth;twelve=twelfth")

    /** Up to 99,99,999 in words, with lakh as in India; larger ones digit by digit. */
    fun cardinal(n: Int): String = when {
        n < 20 -> ONES[n]
        n < 100 -> TENS[n / 10 - 2] + if (n % 10 == 0) "" else " " + ONES[n % 10]
        n < 1000 -> ONES[n / 100] + " hundred" + if (n % 100 == 0) "" else " and " + cardinal(n % 100)
        n < 100_000 -> cardinal(n / 1000) + " thousand" + rest(n % 1000)
        n < 10_000_000 -> cardinal(n / 100_000) + " lakh" + rest(n % 100_000)
        else -> digits(n.toString())
    }

    private fun rest(n: Int): String = if (n == 0) "" else (if (n < 100) " and " else " ") + cardinal(n)

    private fun digits(s: String): String = s.map { ONES[it - '0'] }.joinToString(" ")

    /** A [NUMBER] as written. */
    fun number(written: String): String {
        val s = written.replace(",", "")
        val whole = s.substringBefore('.')
        val part = s.substringAfter('.', "")
        val head = if (whole.length > 8) digits(whole) else cardinal(whole.toInt())
        return if (part.isEmpty()) head else head + " point " + digits(part)
    }

    fun ordinal(n: Int): String {
        val all = cardinal(n)
        val head = all.substringBeforeLast(' ', "")
        val last = all.substringAfterLast(' ')
        val word = ORDINALS[last] ?: if (last.endsWith("y")) last.dropLast(1) + "ieth" else last + "th"
        return if (head.isEmpty()) word else "$head $word"
    }

    fun year(n: Int): String {
        val century = n / 100
        val rest = n % 100
        if (century == 20 && rest < 10) return cardinal(n)
        return cardinal(century) + " " + when {
            rest == 0 -> "hundred"
            rest < 10 -> "oh " + cardinal(rest)
            else -> cardinal(rest)
        }
    }

    fun time(hour: Int, minute: Int, half: String): String {
        val h = cardinal((hour + 11) % 12 + 1)
        val tail = when {
            half == "a" || (half.isEmpty() && hour == 0) -> " AM"
            half == "p" || hour > 12 -> " PM"
            else -> ""
        }
        return when {
            minute == 0 -> h + tail.ifEmpty { " o'clock" }
            minute < 10 -> h + " oh " + cardinal(minute) + tail
            else -> h + " " + cardinal(minute) + tail
        }
    }
}

internal object TamilNumbers {
    const val PULLI = '\u0BCD'
    const val U = '\u0BC1'
    private const val VOWELS = "அஆஇஈஉஊஎஏஐஒஓஔ"
    /** The sign of each letter in [VOWELS]; the first one has none. */
    private const val SIGNS = "\u0000\u0BBE\u0BBF\u0BC0\u0BC1\u0BC2\u0BC6\u0BC7\u0BC8\u0BCA\u0BCB\u0BCC"
    private val ONES = words("பூஜ்ஜியம் ஒன்று இரண்டு மூன்று நான்கு ஐந்து ஆறு ஏழு எட்டு ஒன்பது பத்து பதினொன்று பன்னிரண்டு பதிமூன்று பதினான்கு பதினைந்து பதினாறு பதினேழு பதினெட்டு பத்தொன்பது")
    private val TENS = words("இருபது முப்பது நாற்பது ஐம்பது அறுபது எழுபது எண்பது தொண்ணூறு")
    private val HUNDREDS = words("நூறு இருநூறு முந்நூறு நானூறு ஐநூறு அறுநூறு எழுநூறு எண்ணூறு தொள்ளாயிரம்")
    private const val ELEVENISH = "\u0BCAன்று"

    /** Two words spoken as one: the final u or pulli of [a] gives way to the first vowel of [b]. */
    fun join(a: String, b: String): String {
        if (a.isEmpty() || b.isEmpty() || (a.last() != PULLI && a.last() != U)) return a + b
        val i = VOWELS.indexOf(b[0])
        if (i < 0) return a + b
        return a.dropLast(1) + (if (i == 0) "" else SIGNS[i].toString()) + b.substring(1)
    }

    /** The form in front of a smaller number: நூறு, நூற்று; ஆயிரம், ஆயிரத்து. */
    private fun before(w: String): String = when {
        w.endsWith("று") -> w.dropLast(2) + "ற்று"
        w.endsWith("து") -> w.dropLast(2) + "த்து"
        w.endsWith("ம்") -> w.dropLast(2) + "த்து"
        else -> w
    }

    fun cardinal(n: Int): String = when {
        n < 20 -> ONES[n]
        n < 100 -> {
            val ten = TENS[n / 10 - 2]
            when (val one = n % 10) {
                0 -> ten
                3, 4 -> before(ten) + " " + ONES[one]
                else -> join(before(ten), ONES[one])
            }
        }
        n < 1000 -> below(HUNDREDS[n / 100 - 1], n % 100)
        n < 100_000 -> below(thousands(n / 1000), n % 1000)
        n < 10_000_000 -> below((if (n < 200_000) "ஒரு" else cardinal(n / 100_000)) + " லட்சம்", n % 100_000)
        else -> digits(n.toString())
    }

    private fun below(head: String, rest: Int): String = if (rest == 0) head else before(head) + " " + cardinal(rest)

    private fun thousands(k: Int): String {
        if (k == 1) return "ஆயிரம்"
        if (k == 5) return "ஐயாயிரம்"
        val w = cardinal(k)
        return if (w.endsWith(ELEVENISH)) join(w.dropLast(ELEVENISH.length) + PULLI, "ஓராயிரம்") else join(w, "ஆயிரம்")
    }

    private fun digits(s: String): String = s.map { ONES[it - '0'] }.joinToString(" ")

    /** A [NUMBER] as written. */
    fun number(written: String): String {
        val s = written.replace(",", "")
        val whole = s.substringBefore('.')
        val part = s.substringAfter('.', "")
        val head = if (whole.length > 7) digits(whole) else cardinal(whole.toInt())
        return if (part.isEmpty()) head else head + " புள்ளி " + digits(part)
    }

    /** 2½ is இரண்டரை, 7¼ ஏழேகால், ½ alone அரை. */
    fun fraction(whole: Int, sign: Char): String {
        val alone = when (sign) { '½' -> "அரை"; '¼' -> "கால்"; else -> "முக்கால்" }
        if (whole == 0) return alone
        val w = cardinal(whole)
        if (w.last() != U) return "$w $alone"
        return when (sign) {
            '½' -> w.dropLast(1) + "ரை"
            '¼' -> join(w, "ஏகால்")
            else -> join(w, "ஏமுக்கால்")
        }
    }

    /** [ending] is ஆவது or ஆம். */
    fun ordinal(n: Int, ending: String): String = join(if (n == 1) "முதல்" else cardinal(n), ending)

    /** [word] is மணி with its ending, as it stood in the text, or empty. */
    fun time(hour: Int, minute: Int, half: String, word: String): String {
        val h24 = when {
            half == "p" && hour < 12 -> hour + 12
            half == "a" && hour == 12 -> 0
            else -> hour
        }
        val day = if (half.isEmpty() && h24 <= 12) "" else when (h24) {
            in 4..11 -> "காலை "
            in 12..15 -> "மதியம் "
            in 16..18 -> "சாயங்காலம் "
            else -> "இரவு "
        }
        val h = (h24 + 11) % 12 + 1
        val o = word.ifEmpty { "மணி" }
        return day + when (minute) {
            0 -> cardinal(h) + " " + o
            15 -> fraction(h, '¼') + " " + o
            30 -> fraction(h, '½') + " " + o
            45 -> fraction(h, '¾') + " " + o
            else -> cardinal(h) + " மணி " + cardinal(minute) + if (word.startsWith("மணிக்கு")) " நிமிஷத்துக்கு" else " நிமிஷம்"
        }
    }
}
