package com.devop.m_feishin.diagnostics

import android.app.ActivityManager
import android.app.ApplicationExitInfo
import android.app.usage.UsageStatsManager
import android.content.BroadcastReceiver
import android.content.ComponentCallbacks2
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.Configuration
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.util.Log
import androidx.core.content.ContextCompat
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.HttpDataSource
import androidx.media3.datasource.TransferListener
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.BufferedWriter
import java.io.File
import java.io.FileWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine

private const val TAG = "M-Diagnostics"
private const val MAX_FILE_BYTES = 1_500_000L
private const val MAIN_LAG_THRESHOLD_MS = 300L

/**
 * Always-on, low-overhead playback diagnostics written to a rotating file in app storage
 * (`files/diagnostics/playback.log` + `playback.1.log`, ~3 MB total) so field issues can be
 * reconstructed after the fact. Exported from Settings → Advanced → Export playback diagnostics.
 *
 * All file I/O and device-state queries run on a single low-priority background thread.
 * Stream URLs are reduced to an allowlist of query params so credentials never hit the log.
 */
@UnstableApi
@Singleton
class PlaybackDiagnostics @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val dir = File(context.filesDir, "diagnostics")
    private val current = File(dir, "playback.log")
    private val previous = File(dir, "playback.1.log")

    private val executor = Executors.newSingleThreadScheduledExecutor { r ->
        Thread(r, "m-diagnostics").apply {
            isDaemon = true
            priority = Thread.MIN_PRIORITY
        }
    }

    // Only touched on the executor thread.
    private var writer: BufferedWriter? = null
    private val timeFormat = SimpleDateFormat("MM-dd HH:mm:ss.SSS", Locale.US)

    private val am = context.getSystemService(ActivityManager::class.java)
    private val pm = context.getSystemService(PowerManager::class.java)
    private val cm = context.getSystemService(ConnectivityManager::class.java)

    init {
        log("APP", "process start version=${versionName()} sdk=${Build.VERSION.SDK_INT} " +
            "device=${Build.MANUFACTURER} ${Build.MODEL}")
        executor.execute { logPreviousExits() }
        registerSystemCallbacks()
        startMainThreadWatchdog()
    }

    fun log(tag: String, message: String) {
        val ts = System.currentTimeMillis()
        Log.d(TAG, "$tag $message")
        executor.execute { write(ts, tag, message) }
    }

    /** Logs [playerState] (captured by the caller on the main thread) plus current device state. */
    fun snapshot(tag: String, playerState: String) {
        val ts = System.currentTimeMillis()
        executor.execute { write(ts, tag, "$playerState | ${deviceState()}") }
    }

    /** Joins the log files into one shareable file under cacheDir/exports. */
    suspend fun export(): File = suspendCoroutine { cont ->
        executor.execute {
            write(System.currentTimeMillis(), "EXPORT", deviceState())
            writer?.flush()
            val outDir = File(context.cacheDir, "exports").apply { mkdirs() }
            outDir.listFiles()?.forEach { it.delete() }
            val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())
            val out = File(outDir, "m-feishin-diagnostics-$stamp.txt")
            out.outputStream().use { os ->
                listOf(previous, current).filter { it.exists() }.forEach { f ->
                    f.inputStream().use { it.copyTo(os) }
                }
            }
            cont.resume(out)
        }
    }

    fun sizeBytes(): Long = (if (current.exists()) current.length() else 0L) +
        (if (previous.exists()) previous.length() else 0L)

    // ─── HTTP layer ────────────────────────────────────────────────────────────

    /**
     * Observes each HTTP transfer: response code and range headers (whether the server honoured
     * a mid-file resume), bytes and throughput. Attach to the upstream HTTP data source factory.
     */
    val httpTransferListener: TransferListener = object : TransferListener {
        private val started = ConcurrentHashMap<DataSpec, Long>()
        private val bytes = ConcurrentHashMap<DataSpec, AtomicLong>()

        override fun onTransferInitializing(source: DataSource, dataSpec: DataSpec, isNetwork: Boolean) {}

        override fun onTransferStart(source: DataSource, dataSpec: DataSpec, isNetwork: Boolean) {
            if (!isNetwork) return
            started[dataSpec] = SystemClock.elapsedRealtime()
            bytes[dataSpec] = AtomicLong()
            val code = (source as? HttpDataSource)?.responseCode ?: -1
            val headers = source.responseHeaders
            fun h(name: String) = headers.entries
                .firstOrNull { it.key.equals(name, ignoreCase = true) }?.value?.firstOrNull() ?: "-"
            log(
                "HTTP",
                "open code=$code reqPos=${dataSpec.position} reqLen=${dataSpec.length} " +
                    "contentRange=${h("Content-Range")} contentLength=${h("Content-Length")} " +
                    "acceptRanges=${h("Accept-Ranges")} type=${h("Content-Type")} " +
                    "url=${sanitize(dataSpec.uri)}",
            )
        }

        override fun onBytesTransferred(source: DataSource, dataSpec: DataSpec, isNetwork: Boolean, bytesTransferred: Int) {
            if (isNetwork) bytes[dataSpec]?.addAndGet(bytesTransferred.toLong())
        }

        override fun onTransferEnd(source: DataSource, dataSpec: DataSpec, isNetwork: Boolean) {
            if (!isNetwork) return
            val start = started.remove(dataSpec) ?: return
            val n = bytes.remove(dataSpec)?.get() ?: 0L
            val ms = (SystemClock.elapsedRealtime() - start).coerceAtLeast(1)
            log("HTTP", "close bytes=$n ms=$ms kbps=${n * 8 / ms} reqPos=${dataSpec.position}")
        }
    }

    // ─── Internals ─────────────────────────────────────────────────────────────

    private fun write(ts: Long, tag: String, message: String) {
        runCatching {
            val w = writer ?: openWriter()
            w.write(timeFormat.format(Date(ts)))
            w.write(' '.code)
            w.write(tag)
            w.write(' '.code)
            w.write(message)
            w.newLine()
            w.flush()
            if (current.length() > MAX_FILE_BYTES) rotate()
        }.onFailure { Log.w(TAG, "write failed", it) }
    }

    private fun openWriter(): BufferedWriter {
        dir.mkdirs()
        return BufferedWriter(FileWriter(current, /* append = */ true)).also { writer = it }
    }

    private fun rotate() {
        writer?.close()
        writer = null
        previous.delete()
        current.renameTo(previous)
    }

    private fun deviceState(): String = buildString {
        runCatching {
            val mem = ActivityManager.MemoryInfo().also { am?.getMemoryInfo(it) }
            val rt = Runtime.getRuntime()
            append("mem avail=${mem.availMem / MB}MB low=${mem.lowMemory} ")
            append("heap=${(rt.totalMemory() - rt.freeMemory()) / MB}/${rt.maxMemory() / MB}MB ")
        }
        runCatching {
            if (Build.VERSION.SDK_INT >= 29) append("thermal=${pm?.currentThermalStatus} ")
            append("screenOn=${pm?.isInteractive} powerSave=${pm?.isPowerSaveMode} ")
            append("doze=${pm?.isDeviceIdleMode} ")
            append("batteryOptExempt=${pm?.isIgnoringBatteryOptimizations(context.packageName)} ")
        }
        runCatching {
            if (Build.VERSION.SDK_INT >= 28) {
                append("bgRestricted=${am?.isBackgroundRestricted} ")
                val usm = context.getSystemService(UsageStatsManager::class.java)
                append("standbyBucket=${usm?.appStandbyBucket} ")
            }
        }
        runCatching {
            val battery = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            if (battery != null) {
                val level = battery.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
                val plugged = battery.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0
                val temp = battery.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) / 10f
                append("battery=$level% plugged=$plugged battTemp=${temp}C ")
            }
        }
        runCatching {
            val caps = cm?.getNetworkCapabilities(cm.activeNetwork)
            if (caps == null) {
                append("net=none")
            } else {
                val transport = when {
                    caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "wifi"
                    caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "cell"
                    caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN) -> "vpn"
                    else -> "other"
                }
                append("net=$transport down=${caps.linkDownstreamBandwidthKbps}kbps ")
                append("validated=${caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)} ")
                append("dataSaver=${cm.restrictBackgroundStatus}")
            }
        }
    }

    /** HyperOS/MIUI may kill the process; record why the previous runs ended. */
    private fun logPreviousExits() {
        if (Build.VERSION.SDK_INT < 30) return
        runCatching {
            am?.getHistoricalProcessExitReasons(context.packageName, 0, 3)?.forEach { info ->
                write(
                    System.currentTimeMillis(), "APP",
                    "previous exit at=${timeFormat.format(Date(info.timestamp))} " +
                        "reason=${exitReason(info.reason)} desc=${info.description} " +
                        "pss=${info.pss / 1024}MB rss=${info.rss / 1024}MB",
                )
            }
        }
    }

    private fun exitReason(reason: Int): String = when (reason) {
        ApplicationExitInfo.REASON_LOW_MEMORY -> "LOW_MEMORY"
        ApplicationExitInfo.REASON_ANR -> "ANR"
        ApplicationExitInfo.REASON_CRASH -> "CRASH"
        ApplicationExitInfo.REASON_CRASH_NATIVE -> "CRASH_NATIVE"
        ApplicationExitInfo.REASON_EXCESSIVE_RESOURCE_USAGE -> "EXCESSIVE_RESOURCE_USAGE"
        ApplicationExitInfo.REASON_EXIT_SELF -> "EXIT_SELF"
        ApplicationExitInfo.REASON_SIGNALED -> "SIGNALED"
        ApplicationExitInfo.REASON_USER_REQUESTED -> "USER_REQUESTED"
        ApplicationExitInfo.REASON_USER_STOPPED -> "USER_STOPPED"
        ApplicationExitInfo.REASON_OTHER -> "OTHER"
        else -> "code$reason"
    }

    private fun registerSystemCallbacks() {
        context.registerComponentCallbacks(object : ComponentCallbacks2 {
            override fun onTrimMemory(level: Int) = snapshot("MEMORY", "trimMemory level=$level")
            override fun onConfigurationChanged(newConfig: Configuration) {}
            @Deprecated("Deprecated in Java")
            override fun onLowMemory() = snapshot("MEMORY", "onLowMemory")
        })
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED)
            addAction(PowerManager.ACTION_DEVICE_IDLE_MODE_CHANGED)
        }
        ContextCompat.registerReceiver(
            context,
            object : BroadcastReceiver() {
                override fun onReceive(context: Context, intent: Intent) {
                    log("SYSTEM", intent.action?.substringAfterLast('.') ?: "unknown")
                }
            },
            filter,
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
    }

    /**
     * Measures main-thread responsiveness: posts a probe every second and logs when it runs late.
     * Uses uptime, so time spent in device sleep doesn't count as lag.
     */
    private fun startMainThreadWatchdog() {
        val main = Handler(Looper.getMainLooper())
        val pending = AtomicBoolean(false)
        executor.scheduleWithFixedDelay({
            if (!pending.compareAndSet(false, true)) return@scheduleWithFixedDelay
            val postedAt = SystemClock.uptimeMillis()
            main.post {
                val lag = SystemClock.uptimeMillis() - postedAt
                pending.set(false)
                if (lag >= MAIN_LAG_THRESHOLD_MS) log("MAIN_LAG", "ms=$lag")
            }
        }, 1, 1, TimeUnit.SECONDS)
    }

    private fun versionName(): String = runCatching {
        context.packageManager.getPackageInfo(context.packageName, 0).versionName
    }.getOrNull() ?: "?"

    companion object {
        private const val MB = 1024 * 1024
        private val SAFE_QUERY_PARAMS = setOf(
            "id", "format", "maxBitRate", "timeOffset", "estimateContentLength",
            "static", "audioBitRate", "audioCodec",
        )

        /** Drops credentials (u/t/s/api_key/…) from stream URLs. */
        fun sanitize(uri: Uri?): String {
            if (uri == null) return "-"
            return runCatching {
                val kept = uri.queryParameterNames.filter { it in SAFE_QUERY_PARAMS }
                    .joinToString("&") { "$it=${uri.getQueryParameter(it)}" }
                "${uri.path}?$kept"
            }.getOrDefault("?")
        }
    }
}
