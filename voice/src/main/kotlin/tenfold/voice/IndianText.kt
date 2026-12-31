package tenfold.voice

/** English for the Indian voice, which reads letters and not sounds. */
internal object IndianText {
    /** Dish names in the spelling this voice says best; each was checked with a speech recogniser. */
    private val DISHES = mapOf("idli" to "idlee", "idlis" to "idlees", "rasam" to "rassam", "dal" to "dhal", "biryani" to "biriyani", "ragi" to "raagi", "sambar" to "saambar", "dosa" to "dohsa", "dosas" to "dohsas")
    private val WORD = Regex("[A-Za-z]+")
    private val BLANKS = Regex("\\s+")

    fun normalize(text: String, letters: Set<Char>): String {
        val s = EnglishText.normalize(text).replace("\u2014", ",").replace(WORD) { m ->
            val w = m.value
            val dish = DISHES[w.lowercase()]
            when {
                dish != null -> if (w[0].isUpperCase()) dish.replaceFirstChar { it.uppercase() } else dish
                w == "AM" -> "ay em"
                w == "PM" -> "pee em"
                w.length in 2..4 && w.all { it in 'A'..'Z' } -> w.toList().joinToString(" ")
                else -> w
            }
        }
        return s.map { if (it in letters) it else ' ' }.joinToString("").replace(BLANKS, " ").trim()
    }
}
