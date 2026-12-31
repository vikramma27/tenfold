package tenfold.voice

import java.text.Normalizer

/**
 * Written Tamil, with Latin words in between, as the exact characters the Tamil voice reads.
 * [letters]: what the voice knows. [lexicon]: more Latin words in Tamil letters.
 */
internal class TamilText(private val letters: Set<Char>, lexicon: Map<String, String> = emptyMap()) {
    private val latin = Latin(lexicon)

    fun normalize(text: String): String {
        var s = Normalizer.normalize(text, Normalizer.Form.NFC).replace(INVISIBLE, "")
        for ((from, to) in FIRST) s = s.replace(from, to)
        s = s.replace(TAMIL_DIGIT) { m -> ('0' + (m.value[0] - '\u0BE6')).toString() }
        s = fractionSigns(s)
        // "இரவு 7:30 pm" has the part of the day already.
        s = s.replace(DAY_PART) { m -> m.groupValues[1] + " " + m.groupValues[2] + if (':' in m.groupValues[2]) "" else ":00" }
        s = s.replace(CLOCK) { m -> TamilNumbers.time(m.groupValues[1].toInt(), m.groupValues[2].toInt(), m.groupValues[3].lowercase(), m.groupValues[4]) }
        s = s.replace(HOUR) { m -> TamilNumbers.time(m.groupValues[1].toInt(), 0, m.groupValues[2].lowercase(), m.groupValues[3]) }
        s = s.replace(RUPEES, "$1 ரூபாய்").replace(RANGE, "$1 முதல் ")
        s = s.replace(UNIT) { m -> m.groupValues[1] + " " + UNITS.getValue(m.groupValues[2].lowercase()) }
        s = s.replace(HALF) { m -> (if (m.groupValues[1] == "0") "" else m.groupValues[1]) + "½" }
        s = s.replace(PERCENT, " சதவீதம்").replace(DEGREES, " டிகிரி ")
        s = s.replace(FRACTION) { m -> TamilNumbers.fraction(m.groupValues[1].ifEmpty { "0" }.toInt(), m.groupValues[2][0]) }
        s = s.replace(ORDINAL) { m -> TamilNumbers.ordinal(m.groupValues[1].toInt(), if (m.groupValues[2].endsWith("வது")) "ஆவது" else "ஆம்") }
        s = s.replace(MINUS, "$1மைனஸ் ")
        s = numbers(s)
        s = s.replace(LATIN) { m -> glue(latin.word(m.groupValues[1]), m.groupValues[2]) }
        s = s.replace(HYPHEN) { m -> m.groupValues[1] + (if (m.groupValues[2] in ENDINGS) "" else " ") + m.groupValues[2] }
        for ((from, to) in SIGNS) s = s.replace(from, to)
        s = s.replace(DASH, ", ")
        val fitted = StringBuilder(s.length)
        for (c in s) fitted.append(if (c in letters) c else ' ')
        s = fitted.toString().replace(BLANKS, " ").replace(GAP, "$1").replace(COMMAS, ",").replace(WEAK, "$1").replace(DOTS, ".")
        return finish(s.trim(' ', ',', '-'), text)
    }

    private fun numbers(s: String): String = s.replace(PLAIN) { m ->
        val before = s.getOrNull(m.range.first - 1)
        val rest = s.substring(m.range.last + 1)
        val one = m.value == "1" && ONE_THING.containsMatchIn(rest)
        val left = if (before != null && before.isLetter()) " " else ""
        val right = if (rest.isNotEmpty() && (rest[0] in 'a'..'z' || rest[0] in 'A'..'Z')) " " else ""
        left + (if (one) "ஒரு" else TamilNumbers.number(m.value)) + right
    }

    /** A loan word with a Tamil ending: பிரேக்ஃபாஸ்ட் + க்கு is பிரேக்ஃபாஸ்டுக்கு. */
    private fun glue(word: String, ending: String): String = when {
        ending.isEmpty() || word.isEmpty() -> word + ending
        word.last() == TamilNumbers.PULLI && ending.startsWith("க்கு") -> word.dropLast(1) + TamilNumbers.U + ending
        else -> TamilNumbers.join(word, ending)
    }

    private companion object {
        const val T = "\u0B80-\u0BFF"
        const val Z = "(?![A-Za-z0-9])"
        val UNITS = table("kcal=கலோரி;cal=கலோரி;kg=கிலோ;mg=மில்லிகிராம்;mcg=மைக்ரோகிராம்;gms=கிராம்;gm=கிராம்;g=கிராம்;ml=மில்லி;l=லிட்டர்;km=கிலோமீட்டர்;cm=சென்டிமீட்டர்;mins=நிமிஷம்;min=நிமிஷம்;hrs=மணி நேரம்;hr=மணி நேரம்;h=மணி நேரம்;tsp=டீஸ்பூன்;tbsp=டேபிள்ஸ்பூன்")
        val ENDINGS = words("க்கு ஐ ல இல் ஆ ஆக ஓட உடன் கு லிருந்து இருந்து யில் க்காக").toSet()
        val INVISIBLE = Regex("[\u200B-\u200D\u2060\uFEFF\u00AD\uFE0F]")
        val TAMIL_DIGIT = Regex("[\u0BE6-\u0BEF]")
        val CLOCK = Regex("""(?<![0-9:])([01]?[0-9]|2[0-3]):([0-5][0-9])(?![0-9])(?:\s*([AaPp])\.?[Mm]$Z)?(?:\s*-?\s*(மணி[$T]*))?""")
        val HOUR = Regex("""(?<![0-9:.,])(1[0-2]|[1-9])\s*([AaPp])\.?[Mm]$Z(?:\s*-?\s*(மணி[$T]*))?""")
        val DAY_PART = Regex("""(காலை|காலையில|காலையில்|மதியம்|மாலை|மாலையில்|சாயங்காலம்|இரவு|ராத்திரி|நைட்)\s+([0-9]{1,2}(?::[0-9]{2})?)\s*[AaPp]\.?[Mm]$Z""")
        /** 1.5 லிட்டர் is ஒன்றரை லிட்டர். */
        val HALF = Regex("""(?<![0-9.,])([0-9]{1,2})\.5(?=\s+(?:மணி|கப்|லிட்டர்|கிலோ|ஸ்பூன்|டீஸ்பூன்|டேபிள்ஸ்பூன்|கிளாஸ்))""")
        val RUPEES = Regex("""(?:₹|(?<![A-Za-z])[Rr]s\.?)\s*($NUMBER)""")
        val RANGE = Regex("""([0-9])\s*[-–—]\s*(?=[0-9])""")
        val UNIT = Regex("""(?i)([0-9½¼¾])\s?(${choice(UNITS.keys)})(?![A-Za-z'])""")
        val PERCENT = Regex("""\s?%""")
        val DEGREES = Regex("""\s*°\s*(?:[Cc]$Z)?""")
        val FRACTION = Regex("""(?:([0-9]+)\s?)?([½¼¾])""")
        val ORDINAL = Regex("""(?<![0-9.,])([0-9]{1,5})\s?-?(ஆவது|வது|ஆம்|ம்)(?![$T])""")
        val MINUS = Regex("""(^|[\s(])-(?=[0-9])""")
        val PLAIN = Regex(NUMBER)
        /** What follows a 1 that is spoken ஒரு: a thing, not முதல் or சதவீதம். */
        val ONE_THING = Regex("""^\s+(?!முதல்|சதவீதம்)[${T}A-Za-z]""")
        val LATIN = Regex("""([A-Za-z]+(?:'[A-Za-z]+)*)-?([$T]*)""")
        val HYPHEN = Regex("""([$T])-([$T]+)""")
        val DASH = Regex("""\s*[—–]\s*|\s+-\s+""")
        val BLANKS = Regex("""\s+""")
        val GAP = Regex("""\s+([.,!?])""")
        val COMMAS = Regex(""",(?:\s*,)+""")
        val WEAK = Regex(""",\s*([.!?])""")
        val DOTS = Regex("""\.{2,}""")
        val FIRST = listOf("\u00A0" to " ", "\u202F" to " ", "−" to "-", "’" to "'", "‘" to "'", "“" to "", "”" to "", "\"" to "", "…" to ".")
        val SIGNS = listOf("&" to " மற்றும் ", "+" to " பிளஸ் ", "~" to " சுமார் ", "≈" to " சுமார் ", "=" to " ", "/" to " ", ";" to ",", ":" to ",", "(" to " , ", ")" to " , ")
    }
}

/** Latin words in Tamil letters: the word lists first, then letter names, then rules. */
internal class Latin(private val lexicon: Map<String, String>) {
    fun word(written: String): String {
        val w = written.lowercase()
        val plain = w.replace("'", "")
        val own = Tables.tamil
        val capitals = written.length in 2..4 && written.all { it in 'A'..'Z' }
        if (capitals && (w in ACRONYMS || (w !in own && w !in lexicon))) return spell(plain)
        val known = own[w] ?: lexicon[w] ?: lexicon[plain]
        if (known != null) return known
        if (plain.length == 1 || plain.none { it in "aeiouy" }) return spell(plain)
        if (plain.endsWith("s")) own[plain.dropLast(1)]?.let { return it + "ஸ்" }
        return rules(plain)
    }

    private fun spell(w: String): String = w.map { NAMES[it - 'a'] }.joinToString(" ")

    internal fun rules(word: String): String {
        val w = word.replace("tion", "shan")
        val out = StringBuilder()
        var i = 0
        while (i < w.length) {
            val c = w[i]
            val next = w.getOrNull(i + 1)
            if (c == next && !vowel(c)) {
                if (c in "ptklmn") out.append(CONSONANTS.getValue(c.toString()))
                i++
                continue
            }
            if (vowel(c)) {
                val group = VOWEL_ORDER.first { w.startsWith(it, i) }
                val end = i + group.length
                var sound = VOWELS.getValue(group)
                if (end == w.length) when (group) {
                    "a" -> sound = "ஆ"
                    "o" -> sound = "ஓ"
                    "e" -> sound = if ((0 until i).any { vowel(w[it]) }) "" else "ஈ"
                } else if (group == "o" && !vowel(w[end]) && end + 1 < w.length && vowel(w[end + 1])) sound = "ஓ"
                append(out, sound)
                i = end
                continue
            }
            if (c == 'y' && i > 0 && !vowel(w[i - 1]) && (next == null || !vowel(next))) {
                append(out, "இ")
                i++
                continue
            }
            if (c == 'c' && next != null && next in "eiy") {
                out.append("ஸ்")
                i++
                continue
            }
            val group = CONSONANT_ORDER.first { w.startsWith(it, i) }
            out.append(if (group == "n") nasal(w, i) else CONSONANTS.getValue(group))
            i += group.length
        }
        return out.toString()
    }

    private fun nasal(w: String, i: Int): String = when {
        i == 0 || w.startsWith("th", i + 1) || w.startsWith("dh", i + 1) -> "ந்"
        w.startsWith("j", i + 1) || w.startsWith("ch", i + 1) -> "ஞ்"
        w.startsWith("t", i + 1) || w.startsWith("d", i + 1) -> "ண்"
        w.startsWith("k", i + 1) || w.startsWith("g", i + 1) -> "ங்"
        else -> "ன்"
    }

    private fun append(out: StringBuilder, sound: String) {
        if (sound.isEmpty()) return
        if (out.isNotEmpty() && out.last() == TamilNumbers.PULLI) {
            val joined = TamilNumbers.join(out.toString(), sound)
            out.setLength(0)
            out.append(joined)
        } else {
            out.append(sound)
        }
    }

    private fun vowel(c: Char): Boolean = c in "aeiou"

    private companion object {
        val ACRONYMS = words("am pm us it bmi bp ai id tv").toSet()
        val NAMES = "ஏ,பி,சி,டி,ஈ,எஃப்,ஜி,எச்,ஐ,ஜே,கே,எல்,எம்,என்,ஓ,பி,க்யூ,ஆர்,எஸ்,டி,யூ,வி,டபிள்யூ,எக்ஸ்,வை,இசட்".split(',')
        val CONSONANTS = table("ndr=ந்த்ர்;chh=ச்;tch=ச்;ch=ச்;sh=ஷ்;zh=ழ்;th=த்;kh=க்;gh=க்;dh=த்;bh=ப்;ph=ஃப்;ck=க்;ng=ங்க்;qu=க்வ்;wh=வ்;b=ப்;c=க்;d=ட்;f=ஃப்;g=க்;h=ஹ்;j=ஜ்;k=க்;l=ல்;m=ம்;n=ன்;p=ப்;q=க்;r=ர்;s=ஸ்;t=ட்;v=வ்;w=வ்;x=க்ஸ்;y=ய்;z=ஜ்")
        val VOWELS = table("aa=ஆ;ai=ஐ;ay=ஏ;au=ஔ;ee=ஈ;ea=ஈ;ei=ஏ;ie=ஈ;ii=ஈ;oo=ஊ;ou=ஔ;oa=ஓ;ow=ஓ;uu=ஊ;a=அ;e=எ;i=இ;o=ஒ;u=உ")
        val CONSONANT_ORDER = CONSONANTS.keys.sortedByDescending { it.length }
        val VOWEL_ORDER = VOWELS.keys.sortedByDescending { it.length }
    }
}
