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

    /** [force] = user tapped "Check now"; otherwise checks at most every 6 hours. */
    fun check(force: Boolean = false) {
        if (job?.isActive == true) return
        val now = System.currentTimeMillis()
        if (!force && now - lastCheck < 6 * 60 * 60 * 1000L) return
        lastCheck = now
        job = scope.launch {
            if (force) _state.value = UpdateState.Checking
            val result = runCatching {
                val r = Http.json.decodeFromString<Release>(Http.get(LATEST))
                val code = r.tag.substringAfterLast('.').toIntOrNull() ?: 0
                val apk = r.assets.firstOrNull { it.name.endsWith(".apk") }
                if (r.draft || r.prerelease || apk == null || code <= BuildConfig.VERSION_CODE) null
                else AppUpdate(code, r.tag.removePrefix("v"), r.body.orEmpty().trim(), apk.url, apk.size)
            }
            _state.value = result.fold(
                onSuccess = { u -> if (u == null) UpdateState.UpToDate else UpdateState.Available(u) },
                onFailure = { if (force) UpdateState.Failed("Couldn't check for updates. Check your internet.") else UpdateState.Idle },
            )
        }
    }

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
        private const val LATEST = "https://api.github.com/repos/$REPO/releases/latest"
    }
}
