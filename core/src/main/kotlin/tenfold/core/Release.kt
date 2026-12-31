package tenfold.core

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

/** What a published version says about itself, read from `update.json` beside it. [news]: what is new, by language. */
@Serializable data class Release(val code: Int, val name: String, val size: Long, val sha256: String, val url: String, val minSdk: Int = 28, val news: Map<String, List<String>> = emptyMap()) {
    fun news(tamil: Boolean) = (if (tamil) news["ta"] else news["en"])?.takeIf { it.isNotEmpty() } ?: news["en"].orEmpty()
}

object Releases {
    enum class Fit { NEW, /** The one that runs here. */ SAME, OLD, /** This phone's Android is too old for it. */ PHONE_TOO_OLD }
    private val NAME = Regex("[0-9]{1,4}(\\.[0-9]{1,4}){1,3}"); private val SUM = Regex("[0-9a-f]{64}"); private const val MOST = 400_000_000L
    /** Null for anything odd. A file may only come from [from], whatever the text says. */
    fun read(text: String, from: String): Release? = runCatching { json.decodeFromString(Release.serializer(), text) }.getOrNull()?.takeIf { r ->
        r.code > 0 && NAME.matches(r.name) && r.size in 1..MOST && SUM.matches(r.sha256) && from.isNotEmpty() && r.url.startsWith(from) && ".." !in r.url && r.url.none { it.isWhitespace() || it == '\\' || it == '@' } }
        ?.let { r -> r.copy(news = r.news.mapValues { (_, l) -> l.take(12).map { it.take(300) } }) }
    fun fit(r: Release, code: Int, sdk: Int) = when { r.code == code -> Fit.SAME; r.code < code -> Fit.OLD; sdk < r.minSdk -> Fit.PHONE_TOO_OLD; else -> Fit.NEW }
}
