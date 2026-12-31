package tenfold.voice

import java.io.File
import java.io.InputStream
import java.util.zip.GZIPInputStream

/** The small word lists that travel inside the module. */
internal object Tables {
    /** Loan words as people write them in Tamil. */
    val tamil: Map<String, String> by lazy { read(resource("tamil.tsv")) }

    /** The larger Latin to Tamil list that comes with the Tamil model, or nothing. */
    fun lexicon(file: File): Map<String, String> =
        if (!file.isFile) emptyMap() else read(GZIPInputStream(file.inputStream().buffered())).mapValues { it.value.substringBefore('\t') }

    private fun resource(name: String): InputStream =
        checkNotNull(Tables::class.java.getResourceAsStream("/tenfold/voice/$name")) { "missing $name" }

    private fun read(stream: InputStream): Map<String, String> = stream.bufferedReader(Charsets.UTF_8).useLines { lines ->
        val out = HashMap<String, String>(1024)
        for (line in lines) {
            val tab = line.indexOf('\t')
            if (tab > 0 && line[0] != '#') out[line.substring(0, tab)] = line.substring(tab + 1)
        }
        out
    }
}
