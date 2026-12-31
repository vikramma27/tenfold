package tenfold.voice

import java.text.Normalizer

/** Written English as it is spoken in India: numbers, units, times and signs in words. */
internal object EnglishText {
    /** The Latin word boundary; not \b, which means different things on a phone and on a computer. */
    private const val A = "(?<![A-Za-z0-9])"
    private const val Z = "(?![A-Za-z0-9])"
    private val UNITS = table("kcal=calorie,calories;cal=calorie,calories;kg=kilo,kilos;mg=milligram,milligrams;mcg=microgram,micrograms;gm=gram,grams;gms=gram,grams;g=gram,grams;ml=millilitre,millilitres;l=litre,litres;km=kilometre,kilometres;cm=centimetre,centimetres;mins=minute,minutes;min=minute,minutes;hrs=hour,hours;hr=hour,hours;h=hour,hours;tsp=teaspoon,teaspoons;tbsp=tablespoon,tablespoons;oz=ounce,ounces;lb=pound,pounds;lbs=pound,pounds")
    private val UNIT_WORDS = UNITS.values.flatMap { it.split(',') }.toSortedSet().joinToString("|")
    private val DETERMINERS = words("a the another your my this that one an every each first second other").toSet()
    private const val MONTHS = "january|february|march|april|may|june|july|august|september|october|november|december"

    private val DASH = Regex("""\s*[—–]\s+| [—–]| - """)
    private val TIGHT_DASH = Regex("""(?<=[^0-9])[—–](?=\S)""")
    private val EG = Regex("""(?i)${A}e\.g\.,?""")
    private val IE = Regex("""(?i)${A}i\.e\.,?""")
    private val ETC_END = Regex("""(?i)${A}etc\.(?=\s*$)""")
    private val ETC = Regex("""(?i)${A}etc$Z\.?""")
    private val VERSUS = Regex("""(?i)${A}vs$Z\.?""")
    private val APPROX = Regex("""(?i)${A}approx$Z\.?""")
    private val DOCTOR = Regex("""${A}Dr\.(?=\s)""")
    private val MISTER = Regex("""${A}Mr\.(?=\s)""")
    private val MISSUS = Regex("""${A}Mrs\.(?=\s)""")
    private val NUMBER_SIGN = Regex("""${A}No\.\s?(?=[0-9])""")
    private val CLOCK = Regex("""$A([01]?[0-9]|2[0-3]):([0-5][0-9])(?![0-9])(?:\s*([AaPp])\.?[Mm]$Z(?:\.(?=\s+[a-z]))?)?""")
    private val HOUR = Regex("""$A(1[0-2]|[1-9])\s*([AaPp])\.?[Mm]$Z(?:\.(?=\s+[a-z]))?""")
    private val RUPEES = Regex("""(?i)${A}Rs\.?\s*($NUMBER)""")
    private val RANGE = Regex("""([0-9])\s*[-–—]\s*(?=[0-9])""")
    private val UNIT = Regex("""(?i)((?:$NUMBER)?[½¼¾]|$NUMBER)\s?(${choice(UNITS.keys)})$Z(?!')""")
    /** After "20 min" these words make it "twenty minute walk". */
    private val COMPOUND = Regex("""(?i)^\s+(?:walk|run|jog|break|nap|workout|session|stroll|ride|rest|swim|goal|target|portion|serving|pack|packet|bottle|glass|cup)$Z""")
    private val CELSIUS = Regex("""($NUMBER)\s*°\s*[Cc]$Z""")
    private val PERCENT = Regex("""\s?%""")
    private val FRACTION = Regex("""(?:([0-9]+)\s?)?([½¼¾])(\s+(?=[A-Za-z]))?""")
    private val ORDINAL = Regex("""(?i)$A([0-9]{1,5})(?:st|nd|rd|th)$Z""")
    private val YEAR = Regex("""(?i)$A(in|since|until|by|from|of|$MONTHS)(\s+)((?:19|20)[0-9][0-9])$Z(?!\s*(?:$UNIT_WORDS|steps|percent|rupees|[,.][0-9]))""")
    private val MINUS = Regex("""(^|[\s(])-(?=[0-9])""")
    private val OUT_OF = Regex("""([0-9]+)/([0-9]+)""")
    private val PLAIN = Regex(NUMBER)
    private val STRANGE = Regex("""[^A-Za-zÀ-ɏ'.,!?—\-\s]""")
    private val BLANKS = Regex("""\s+""")
    private val GAP = Regex("""\s+([.,!?—])""")
    private val COMMAS = Regex(""",(?:\s*,)+""")
    private val WEAK = Regex("""[,—]\s*([.!?])""")
    private val DOTS = Regex("""\.{2,}""")
    private val SIGNS = listOf("&" to " and ", "+" to " plus ", "=" to " equals ", "×" to " times ", "~" to " about ", "≈" to " about ", "<" to " less than ", ">" to " more than ", "@" to " at ", "/" to " or ", ":" to ",", ";" to ",", "(" to ", ", ")" to ", ")
    private val FIRST = listOf("’" to "'", "‘" to "'", "“" to "", "”" to "", "\"" to "", "\u00A0" to " ", "\u202F" to " ", "…" to ".", "−" to "-", "₹" to " Rs ")

    fun normalize(text: String): String {
        var s = Normalizer.normalize(text, Normalizer.Form.NFC)
        for ((from, to) in FIRST) s = s.replace(from, to)
        s = s.replace(DASH, "— ").replace(TIGHT_DASH, "— ")
        s = s.replace(EG, "for example,").replace(IE, "that is,").replace(ETC_END, "etcetera.").replace(ETC, "etcetera")
        s = s.replace(VERSUS, "versus").replace(APPROX, "about")
        s = s.replace(DOCTOR, "Doctor").replace(MISTER, "Mister").replace(MISSUS, "Missus").replace(NUMBER_SIGN, "number ")
        s = fractionSigns(s)
        s = s.replace(CLOCK) { m -> EnglishNumbers.time(m.groupValues[1].toInt(), m.groupValues[2].toInt(), m.groupValues[3].lowercase()) }
        s = s.replace(HOUR) { m -> EnglishNumbers.cardinal(m.groupValues[1].toInt()) + if (m.groupValues[2].lowercase() == "a") " AM" else " PM" }
        s = s.replace(RUPEES, "$1 rupees").replace(RANGE, "$1 to ")
        s = units(s)
        s = s.replace(CELSIUS, "$1 degrees").replace("°", " degrees").replace(PERCENT, " percent")
        s = fractions(s)
        s = s.replace(ORDINAL) { m -> EnglishNumbers.ordinal(m.groupValues[1].toInt()) }
        s = s.replace(YEAR) { m -> m.groupValues[1] + m.groupValues[2] + EnglishNumbers.year(m.groupValues[3].toInt()) }
        s = s.replace(MINUS, "$1minus ").replace(OUT_OF, "$1 out of $2")
        s = numbers(s)
        for ((from, to) in SIGNS) s = s.replace(from, to)
        s = s.replace(STRANGE, " ").replace(BLANKS, " ").replace(GAP, "$1").replace(COMMAS, ",").replace(WEAK, "$1").replace(DOTS, ".")
        return finish(s.trim(' ', ',', '—'), text)
    }

    private fun units(s: String): String = s.replace(UNIT) { m ->
        val amount = m.groupValues[1]
        val names = UNITS.getValue(m.groupValues[2].lowercase()).split(',')
        val single = amount == "1" || amount == "½" || amount == "¼" || COMPOUND.containsMatchIn(s.substring(m.range.last + 1))
        amount + " " + names[if (single) 0 else 1]
    }

    private fun fractions(s: String): String = s.replace(FRACTION) { m ->
        val whole = m.groupValues[1]
        val sign = m.groupValues[2]
        val space = if (m.groupValues[3].isEmpty()) "" else " "
        val part = when (sign) { "½" -> "a half"; "¼" -> "a quarter"; else -> "three quarters" }
        if (whole.isNotEmpty()) return@replace EnglishNumbers.number(whole) + " and " + part + space
        val previous = s.substring(0, m.range.first).trimEnd().substringAfterLast(' ').lowercase()
        when (sign) {
            "½" -> if (space.isEmpty()) "half" else if (previous in DETERMINERS) "half " else "half a "
            "¼" -> (if (previous in DETERMINERS) "quarter" else "a quarter") + space
            else -> if (space.isEmpty()) "three quarters" else "three quarters of a "
        }
    }

    private fun numbers(s: String): String = s.replace(PLAIN) { m ->
        val before = s.getOrNull(m.range.first - 1)
        val after = s.getOrNull(m.range.last + 1)
        val left = if (before != null && before.isLetter()) " " else ""
        val right = if (after != null && after.isLetter()) " " else ""
        left + EnglishNumbers.number(m.value) + right
    }
}
