package com.wa.la

import android.app.Application
import android.content.Context
import android.os.Build
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.gif.AnimatedImageDecoder
import coil3.gif.GifDecoder
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import com.wa.la.core.calling.CallStateManager
import com.wa.la.core.logging.AppLogManager
import com.wa.la.data.db.WaUiDatabase
import com.wa.la.data.media.EagerMediaVault
import com.wa.la.data.media.SoundPoolManager
import com.wa.la.domain.security.AppLockManager
import com.wa.la.domain.stealth.StealthMatrixManager
import com.wa.la.ui.theme.LocaleHelper
import com.wa.la.core.i18n.AppStrings

class WaBeastApp : Application(), SingletonImageLoader.Factory {
    override fun attachBaseContext(base: Context) {
        AppStrings.init(base)
        super.attachBaseContext(LocaleHelper.wrapContext(base))
    }

    override fun newImageLoader(context: PlatformContext): ImageLoader {
        return ImageLoader.Builder(context)
            .components {
                add(
                    OkHttpNetworkFetcherFactory(
                        callFactory = { com.wa.la.core.network.WuppHttpClient.shared }
                    )
                )
                if (Build.VERSION.SDK_INT >= 28) {
                    add(AnimatedImageDecoder.Factory())
                } else {
                    add(GifDecoder.Factory())
                }
            }
            .build()
    }

    override fun onCreate() {
        super.onCreate()
        if (BuildConfig.DEBUG) enableStrictModeLogging()
        AppLogManager.installCrashHandler(this)
        registerActivityLifecycleCallbacks(com.wa.la.core.service.AppVisibilityTracker)
        EagerMediaVault.ensureDirectories(this)
        StealthMatrixManager.init(this)
        AppLockManager.init(this)
        // Loading the six UI sounds decodes audio files. Do it off the main thread so the first
        // frame isn't waiting on it; play calls before it finishes are simply silent.
        val appCtx = applicationContext
        // Start loading the engine's native library (about 16 MB) now, off the main thread, so
        // it overlaps the rest of start-up instead of blocking the first screen when the
        // activity first touches the bridge (A9.4).
        Thread({ com.wa.bridge.whatsbridge.Whatsbridge.isNativeLoaded }, "wupp-engine-load").start()
        Thread({
            SoundPoolManager.init(appCtx)
            // Render the chat doodle tile now, so the first chat opens with it already drawn.
            com.wa.la.ui.components.DoodleTiles.get(appCtx.resources.displayMetrics.density)
            com.wa.la.data.media.VoiceTranscriptionManager.init(appCtx)
            com.wa.la.core.appicon.AppIconManager.repair(appCtx)
        }, "wupp-sound-init").apply { priority = Thread.MIN_PRIORITY }.start()
        com.wa.la.domain.scheduling.ScheduledMessageManager.init(this)
        WaUiDatabase.getInstance(this)
        com.wa.la.data.db.DbMaintenanceScheduler.scheduleWeeklyAsync(appCtx)
    }

    /**
     * Debug builds log (never crash) whenever the main thread touches disk or network, or a
     * closeable/activity leaks. Each of those is a frame that can stutter.
     */
    private fun enableStrictModeLogging() {
        android.os.StrictMode.setThreadPolicy(
            android.os.StrictMode.ThreadPolicy.Builder()
                .detectDiskReads()
                .detectDiskWrites()
                .detectNetwork()
                .detectCustomSlowCalls()
                .penaltyLog()
                .build()
        )
        android.os.StrictMode.setVmPolicy(
            android.os.StrictMode.VmPolicy.Builder()
                .detectLeakedClosableObjects()
                .detectActivityLeaks()
                .penaltyLog()
                .build()
        )
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        CallStateManager.onTrimMemory(level)
    }
}
