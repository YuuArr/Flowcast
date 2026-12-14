package io.github.yuuarr.flowcast

import android.app.Application
import io.github.yuuarr.flowcast.data.FlowcastDatabase
import io.github.yuuarr.flowcast.data.FlowcastRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.first
import io.github.yuuarr.flowcast.ui.settings.SettingsStore
import io.github.yuuarr.flowcast.ai.AiFactory
import io.github.yuuarr.flowcast.security.KeyVault
import okhttp3.OkHttpClient
import java.time.Clock
import java.time.Duration
import java.time.Instant

/** Holds the single database and repository (manual dependency injection: the app is small). */
class FlowcastApplication : Application() {
    val appScope = CoroutineScope(SupervisorJob())
    val clock: Clock = Clock.systemDefaultZone()
    val repository by lazy { FlowcastRepository(FlowcastDatabase.open(this)) }
    val settings by lazy { SettingsStore(this) }
    val vault by lazy { KeyVault(this) }
    val http: OkHttpClient by lazy {
        // Thinking models send nothing until the answer is ready, so the read timeout is the wait for
        // the whole answer; 60 s cut off slow but healthy replies. callTimeout caps one attempt.
        OkHttpClient.Builder()
            .connectTimeout(Duration.ofSeconds(20))
            .readTimeout(Duration.ofSeconds(100))
            .callTimeout(Duration.ofSeconds(120))
            .build()
    }
    val ai by lazy { AiFactory(settings, vault, http) }

    /** When the app was last unlocked and in use; null after a cold start, so the lock shows. */
    @Volatile var lastUnlockedAt: Instant? = null

    /** A screen an outside intent asked for (widget, notification, share); FlowcastApp consumes it. */
    val launch = kotlinx.coroutines.flow.MutableStateFlow<LaunchRequest?>(null)

    override fun onCreate() {
        super.onCreate()
        appScope.launch { repository.seedIfEmpty() }
        // Keep the reminder chain alive (also restores it after an app update).
        appScope.launch {
            runCatching {
                io.github.yuuarr.flowcast.notify.DailyReminder.schedule(
                    this@FlowcastApplication, settings.reminderEnabled.first(), settings.reminderHour.first())
            }
        }
    }
}
