package tenfold.voice

/** One spoken language. Not thread safe: call [speak] from one thread at a time. */
interface Voice : AutoCloseable {
    /** Samples per second of the audio returned by [speak]. */
    val rate: Int

    /**
     * One piece from [Speech.sentences] as mono samples in -1..1.
     * An unknown [voice] speaks with the default one. [speed] above 1 is faster (0.5 to 2).
     * [stop] is asked often, also from a helper thread; once it says true the result is empty.
     */
    fun speak(sentence: String, voice: String, speed: Float = 1f, stop: () -> Boolean = { false }): FloatArray
}

object Speech {
    private const val FIRST = 60
    private const val LONGEST = 200
    private const val SHORTEST = 12

    private val FENCE = Regex("""(?m)^[ \t]*(?:```|~~~).*$""")
    private val IMAGE = Regex("""!\[([^\]]*)\]\([^)]*\)""")
    private val LINK = Regex("""\[([^\]]+)\]\([^)]*\)""")
    private val URL = Regex("""(?:https?://|www\.)\S+""")
    private val TAG = Regex("""</?[A-Za-z][^>\n]*>""")
    private val RULE = Regex("""(?m)^[ \t]*(?:[-*_][ \t]*){3,}$""")
    private val TABLE_RULE = Regex("""(?m)^[ \t]*\|?[ \t]*:?-{2,}:?[ \t]*(?:\|[ \t]*:?-{2,}:?[ \t]*)*\|?[ \t]*$""")
    private val LEAD = Regex("""(?m)^[ \t]*(?:#{1,6}[ \t]+|>[ \t]*|[-*+•‣▪●][ \t]+|[0-9]{1,2}[.)][ \t]+)+""")
    private val STRONG = Regex("""\*{1,3}|~~|`+""")
    private val UNDER = Regex("""(?<![A-Za-z0-9])_{1,3}(?=\S)|(?<=\S)_{1,3}(?![A-Za-z0-9])""")
    private val BLANKS = Regex("""\s+""")
    private val ABBREVIATION = Regex("""(?i)(?:^|[^A-Za-z])(?:dr|mr|mrs|ms|st|no|vs|approx|rs|e\.g|i\.e)$""")

    /** True when the Tamil voice must read [s]: one Tamil letter is enough. */
    fun isTamil(s: String): Boolean = s.any { it in '\u0B80'..'\u0BFF' }

    /** [text] without markdown and emoji, in pieces to speak one after another. The first one is short. */
    fun sentences(text: String): List<String> {
        val pieces = ArrayList<String>()
        for (line in plain(text).split('\n')) {
            val trimmed = line.replace(BLANKS, " ").trim()
            if (trimmed.isEmpty()) continue
            for (sentence in cutSentences(trimmed)) if (sentence.any { it.isLetterOrDigit() || it in FRACTIONS }) pieces += sentence
        }
        val out = ArrayList<String>()
        for (piece in pieces) {
            var rest = piece
            if (out.isEmpty() && rest.length > FIRST) {
                val cut = clauses(rest).firstOrNull { it >= SHORTEST }
                if (cut != null && rest.length - cut >= SHORTEST) {
                    out += rest.substring(0, cut).trim()
                    rest = rest.substring(cut).trim()
                }
            }
            out += wrap(rest, LONGEST)
        }
        return out
    }

    /** Pieces of at most [longest] characters, cut after commas, else at spaces. */
    internal fun wrap(text: String, longest: Int): List<String> {
        val out = ArrayList<String>()
        var rest = text.trim()
        while (rest.length > longest) {
            var cut = clauses(rest).lastOrNull { it in SHORTEST..longest } ?: -1
            if (cut < 0) cut = rest.lastIndexOf(' ', longest)
            if (cut <= 0) {
                cut = longest
                // Never between a letter and its vowel sign, nor inside a surrogate pair.
                while (cut > 1 && (rest[cut].isLowSurrogate() || isMark(rest[cut]))) cut--
            }
            out += rest.substring(0, cut).trim()
            rest = rest.substring(cut).trim()
        }
        if (rest.isNotEmpty()) out += rest
        return out
    }

    private fun isMark(c: Char): Boolean = when (Character.getType(c).toByte()) {
        Character.NON_SPACING_MARK, Character.COMBINING_SPACING_MARK, Character.ENCLOSING_MARK -> true
        else -> false
    }

    /** The positions right after a comma, semicolon, colon or dash that is not part of a number or time. */
    private fun clauses(s: String): List<Int> {
        val out = ArrayList<Int>()
        for (i in 1 until s.length - 1) {
            val c = s[i]
            if (c == ',' || c == ';' || c == ':') {
                if (s[i + 1] != ' ') continue
                val before = s[i - 1]
                val after = s.getOrNull(i + 2) ?: ' '
                if (before.isDigit() && after.isDigit()) continue
                out += i + 1
            } else if (c == '—' || (c == '–' && s[i - 1] == ' ')) {
                out += i + 1
            }
        }
        return out
    }

    private fun cutSentences(s: String): List<String> {
        val out = ArrayList<String>()
        var start = 0
        var i = 0
        while (i < s.length) {
            val c = s[i]
            if (c != '.' && c != '!' && c != '?' && c != '…' && c != '।') { i++; continue }
            var end = i + 1
            while (end < s.length && s[end] in ".!?…।") end++
            val single = c == '.' && end == i + 1
            while (end < s.length && s[end] in "\"'”’)]") end++
            val next = s.getOrNull(end)
            var ends = next == null || next == ' ' || (next in '\u0B80'..'\u0BFF' && !(i > 0 && s[i - 1].isDigit()))
            if (ends && single && next != null) {
                val after = s.getOrNull(end + if (next == ' ') 1 else 0)
                if (after != null && after in 'a'..'z') ends = false
                if (ABBREVIATION.containsMatchIn(s.substring(start, i))) ends = false
            }
            if (ends) {
                out += s.substring(start, end).trim()
                start = end
            }
            i = end
        }
        if (start < s.length) out += s.substring(start).trim()
        return out
    }

    private fun plain(text: String): String {
        var s = text.replace("\r\n", "\n").replace('\r', '\n')
        s = s.replace(FENCE, "").replace(IMAGE, "\$1").replace(LINK, "\$1").replace(URL, "").replace(TAG, " ")
        s = s.replace(TABLE_RULE, "").replace(RULE, "").replace(LEAD, "")
        s = s.replace(STRONG, "").replace(UNDER, "")
        s = s.split('\n').joinToString("\n") { line ->
            if (line.count { it == '|' } < 2) line.replace('|', ' ')
            else line.trim().trim('|').split('|').map { it.trim() }.filter { it.isNotEmpty() }.joinToString(", ")
        }
        return withoutEmoji(s)
    }

    private fun withoutEmoji(s: String): String {
        val out = StringBuilder(s.length)
        var i = 0
        while (i < s.length) {
            val c = s.codePointAt(i)
            i += Character.charCount(c)
            when (c) {
                0x200D, 0x20E3, in 0xFE00..0xFE0F -> Unit
                in 0x2190..0x21FF, in 0x2300..0x23FF, in 0x2500..0x27BF, in 0x2B00..0x2BFF, in 0x1F000..0x1FAFF, in 0xE0000..0xE007F -> out.append(' ')
                else -> out.appendCodePoint(c)
            }
        }
        return out.toString()
    }

    private const val FRACTIONS = "½¼¾"
}
