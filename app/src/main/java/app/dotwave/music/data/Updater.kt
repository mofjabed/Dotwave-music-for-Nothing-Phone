package app.dotwave.music.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import app.dotwave.music.BuildConfig
import app.dotwave.music.data.online.Http
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import okhttp3.Request
import java.io.File

/** A newer version published on GitHub Releases. */
data class AppUpdate(val versionCode: Int, val versionName: String, val notes: String, val apkUrl: String, val sizeBytes: Long)

sealed interface UpdateState {
    data object Idle : UpdateState
    data object Checking : UpdateState
    data object UpToDate : UpdateState
    data class Available(val update: AppUpdate) : UpdateState
    data class Downloading(val update: AppUpdate, val progress: Float) : UpdateState
    data class ReadyToInstall(val update: AppUpdate) : UpdateState
    data class Failed(val message: String, val update: AppUpdate? = null) : UpdateState
}

/**
 * Checks the app's public GitHub repository for a newer release and installs it.
 * Release tags are "v1.0.<versionCode>" (set by the GitHub Actions workflow).
 */
class Updater(private val context: Context, private val scope: CoroutineScope) {
    @Serializable private data class Asset(val name: String, @SerialName("browser_download_url") val url: String, val size: Long = 0)
    @Serializable private data class Release(
        @SerialName("tag_name") val tag: String,
        val name: String? = null,
        val body: String? = null,
        val draft: Boolean = false,
        val prerelease: Boolean = false,
        val assets: List<Asset> = emptyList(),
    )

    private val _state = MutableStateFlow<UpdateState>(UpdateState.Idle)
    val state: StateFlow<UpdateState> = _state
    private var job: Job? = null
    private var lastCheck = 0L

    private val apkFile get() = File(context.cacheDir, "updates/Dotwave.apk")

    /**
     * [force] = user tapped "Check for updates". Otherwise (app opened or brought back)
     * checks at most every 10 minutes.
     */
    fun check(force: Boolean = false) {
        if (job?.isActive == true) return
        val st = _state.value
        if (st is UpdateState.Downloading || st is UpdateState.ReadyToInstall) return
        val now = System.currentTimeMillis()
        if (!force && now - lastCheck < 10 * 60 * 1000L) return
        lastCheck = now
        job = scope.launch {
            if (force) _state.value = UpdateState.Checking
            val result = runCatching { latest() }
            _state.value = result.fold(
                onSuccess = { u -> if (u == null || u.versionCode <= BuildConfig.VERSION_CODE) UpdateState.UpToDate else UpdateState.Available(u) },
                onFailure = { e ->
                    if (force) UpdateState.Failed("Couldn't check for updates (${e.message ?: "no connection"}). Try again.")
                    else if (st is UpdateState.Available) st else UpdateState.Idle
                },
            )
        }
    }

    /**
     * Newest release. Tries GitHub's API first (has the size and notes); if that fails, for
     * example because many phones share one mobile-network address and use up GitHub's
     * limit of 60 API calls an hour, reads the version from the public "latest release" link.
     */
    private suspend fun latest(): AppUpdate? {
        val api = runCatching { parseRelease(Http.get(LATEST_API)) }
        api.getOrNull()?.let { return it }
        val tag = withContext(Dispatchers.IO) {
            noRedirects.newCall(Request.Builder().url(LATEST_PAGE).build()).execute().use { r ->
                if (r.code !in 300..399) error(api.exceptionOrNull()?.message ?: "HTTP ${r.code}")
                tagFromLocation(r.header("Location")) ?: error("no release")
            }
        }
        val code = versionCodeOf(tag) ?: return null
        return AppUpdate(code, tag.removePrefix("v"), "", "https://github.com/$REPO/releases/download/$tag/Dotwave.apk", 0)
    }

    private val noRedirects by lazy { Http.client.newBuilder().followRedirects(false).followSslRedirects(false).build() }

    fun download(u: AppUpdate) {
        if (job?.isActive == true) return
        job = scope.launch {
            _state.value = UpdateState.Downloading(u, 0f)
            val ok = runCatching {
                withContext(Dispatchers.IO) {
                    val out = apkFile.apply { parentFile?.mkdirs(); delete() }
                    val part = File(out.path + ".part")
                    Http.client.newCall(Request.Builder().url(u.apkUrl).build()).execute().use { resp ->
                        if (!resp.isSuccessful) error("HTTP ${resp.code}")
                        val body = resp.body ?: error("empty")
                        val total = body.contentLength().takeIf { it > 0 } ?: u.sizeBytes
                        body.byteStream().use { input ->
                            part.outputStream().use { output ->
                                val buf = ByteArray(64 * 1024)
                                var done = 0L
                                var lastPct = -1
                                while (isActive) {
                                    val n = input.read(buf)
                                    if (n < 0) break
                                    output.write(buf, 0, n)
                                    done += n
                                    if (total > 0) {
                                        val pct = (done * 100 / total).toInt()
                                        if (pct != lastPct) { lastPct = pct; _state.value = UpdateState.Downloading(u, pct / 100f) }
                                    }
                                }
                            }
                        }
                    }
                    check(part.renameTo(out)) { "rename failed" }
                }
            }.isSuccess
            _state.value = if (ok) UpdateState.ReadyToInstall(u) else UpdateState.Failed("Download failed. Try again.", u)
            if (ok) install()
        }
    }

    /** Opens Android's installer. If installs from Dotwave aren't allowed yet, opens that setting first. */
    fun install() {
        val u = (state.value as? UpdateState.ReadyToInstall)?.update ?: return
        if (!apkFile.exists()) { _state.value = UpdateState.Available(u); return }
        if (Build.VERSION.SDK_INT >= 26 && !context.packageManager.canRequestPackageInstalls()) {
            val i = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}"))
            context.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            return
        }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", apkFile)
        val i = Intent(Intent.ACTION_VIEW).setDataAndType(uri, "application/vnd.android.package-archive")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(i) }.onFailure { _state.value = UpdateState.Failed("Couldn't open the installer.", u) }
    }

    fun dismiss() { if (_state.value !is UpdateState.Downloading) _state.value = UpdateState.Idle }

    companion object {
        const val REPO = "mofjabed/Dotwave-music-for-Nothing-Phone"
        private const val LATEST_API = "https://api.github.com/repos/$REPO/releases/latest"
        private const val LATEST_PAGE = "https://github.com/$REPO/releases/latest"

        /** "v1.0.12" → 12 (the workflow tags releases v1.0.<versionCode>). */
        fun versionCodeOf(tag: String): Int? = tag.substringAfterLast('.').toIntOrNull()

        /** ".../releases/tag/v1.0.12" → "v1.0.12". */
        fun tagFromLocation(location: String?): String? =
            location?.substringAfter("/releases/tag/", "")?.substringBefore('?')?.takeIf { it.isNotBlank() }

        /** Parses GitHub's latest-release JSON. Null when it has no APK or isn't a final release. */
        fun parseRelease(json: String): AppUpdate? {
            val r = Http.json.decodeFromString<Release>(json)
            val code = versionCodeOf(r.tag) ?: return null
            val apk = r.assets.firstOrNull { it.name.endsWith(".apk") } ?: return null
            if (r.draft || r.prerelease) return null
            return AppUpdate(code, r.tag.removePrefix("v"), r.body.orEmpty().trim(), apk.url, apk.size)
        }
    }
}
