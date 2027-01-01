package tenfold.core

/** The order of a lesson. Words that fade are saved between the new ones, so that what was learnt stays while more is added. */
object Course {
    /** How many fading words one lesson saves. With fewer, ten new ones a day push the old ones out. */
    const val SAVE = 20
    class Turn(val word: String, val teach: Boolean)

    /** [due]: fading, the weakest first. [waiting]: met today, not recalled yet. [fresh]: never seen. */
    fun plan(due: List<String>, waiting: List<String>, fresh: List<String>, save: Int = SAVE): List<Turn> {
        val out = ArrayList<Turn>(); val old = ArrayDeque(due.distinct().take(save)); val wait = ArrayDeque(waiting)
        fun ask(q: ArrayDeque<String>) { q.removeFirstOrNull()?.let { out += Turn(it, false) } }
        repeat(4) { ask(old) }; repeat(2) { ask(wait) }
        for ((i, w) in fresh.withIndex()) { out += Turn(w, true); wait += w; val n = fresh.size - i; repeat((old.size + n - 1) / n) { ask(old) }; if (wait.size >= 3) ask(wait) }
        while (old.isNotEmpty()) ask(old); while (wait.isNotEmpty()) ask(wait)
        return out
    }

    /** The one after [last] in the list, so that no message repeats the one before while there are others. */
    fun turn(list: List<String>, last: String?): String? = if (list.isEmpty()) null else list[(list.indexOf(last) + 1) % list.size]
}
