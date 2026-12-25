package io.github.omegadestroyer.pairfree.updates

import android.content.Context
import io.github.omegadestroyer.pairfree.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.net.HttpURLConnection
import java.net.URL

/** Versions used in release tags and Android's version name. */
internal data class ReleaseVersion(val major: Int, val minor: Int, val patch: Int, val stage: Int, val revision: Int) :
    Comparable<ReleaseVersion> {
    override fun compareTo(other: ReleaseVersion): Int =
        compareValuesBy(this, other, ReleaseVersion::major, ReleaseVersion::minor, ReleaseVersion::patch,
            ReleaseVersion::stage, ReleaseVersion::revision)

    companion object {
        private val pattern = Regex("""^[vV]?(\d+)\.(\d+)\.(\d+)(?:[ ._-]*(alpha|beta|rc)(?:[ ._-]*(\d+))?)?$""", RegexOption.IGNORE_CASE)
        fun parse(name: String, prerelease: Boolean = false): ReleaseVersion? {
            val match = pattern.matchEntire(name.trim()) ?: return null
            val (major, minor, patch, stage, revision) = match.destructured
            val level = when (stage.lowercase()) {
                "alpha" -> 0
                "beta" -> 1
                "rc" -> 2
                else -> if (prerelease) 1 else 3
            }
            return ReleaseVersion(major.toIntOrNull() ?: return null, minor.toIntOrNull() ?: return null,
                patch.toIntOrNull() ?: return null, level, revision.toIntOrNull() ?: 0)
        }
    }
}

internal data class AvailableRelease(val tag: String)

/** Checks the public GitHub releases at most once per 24 hours while the app is in use. */
internal object GitHubUpdates {
    private const val DAY = 24 * 60 * 60 * 1000L
    private val mutex = Mutex()
    private val mutable = MutableStateFlow<AvailableRelease?>(null)
    val available = mutable.asStateFlow()

    suspend fun check(context: Context) = withContext(Dispatchers.IO) {
        mutex.withLock {
            val prefs = context.getSharedPreferences("github_updates", Context.MODE_PRIVATE)
            val installed = ReleaseVersion.parse(BuildConfig.VERSION_NAME) ?: return@withLock
            fun newer(tag: String, beta: Boolean) =
                ReleaseVersion.parse(tag, beta)?.takeIf { it > installed }
            val cached = prefs.getString("tag", null)
            mutable.value = if (cached != null && newer(cached, prefs.getBoolean("beta", false)) != null)
                AvailableRelease(cached) else null
            val now = System.currentTimeMillis()
            val last = prefs.getLong("attempt", 0)
            if (last != 0L && now - last in 0 until DAY) return@withLock
            prefs.edit().putLong("attempt", now).apply()
            val releases = runCatching { fetch() }.getOrNull() ?: return@withLock
            var best: ReleaseVersion? = null
            var tag: String? = null
            var beta = false
            for (i in 0 until releases.length()) {
                val release = releases.optJSONObject(i) ?: continue
                if (release.optBoolean("draft")) continue
                val assets = release.optJSONArray("assets") ?: continue
                if ((0 until assets.length()).none { assets.optJSONObject(it)?.optString("name")?.endsWith(".apk", true) == true }) continue
                val candidateTag = release.optString("tag_name")
                val candidateBeta = release.optBoolean("prerelease")
                val version = newer(candidateTag, candidateBeta) ?: continue
                if (best == null || version > best) {
                    best = version
                    tag = candidateTag
                    beta = candidateBeta
                }
            }
            mutable.value = tag?.let(::AvailableRelease)
            prefs.edit().putString("tag", tag).putBoolean("beta", beta).apply()
        }
    }

    private fun fetch(): JSONArray {
        val connection = URL("https://api.github.com/repos/${BuildConfig.GITHUB_REPOSITORY}/releases?per_page=30")
            .openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = 10_000
            connection.readTimeout = 10_000
            connection.setRequestProperty("Accept", "application/vnd.github+json")
            connection.setRequestProperty("User-Agent", "SoundBeats-C30/${BuildConfig.VERSION_NAME.replace(' ', '-')}")
            check(connection.responseCode == HttpURLConnection.HTTP_OK)
            val body = connection.inputStream.bufferedReader().use { reader ->
                val result = StringBuilder()
                val buffer = CharArray(8192)
                while (result.length < 2_000_000) {
                    val count = reader.read(buffer)
                    if (count < 0) break
                    result.append(buffer, 0, count)
                }
                result.toString()
            }
            return JSONArray(body)
        } finally {
            connection.disconnect()
        }
    }
}
