package io.github.yuuarr.flowcast

import android.app.Application
import io.github.yuuarr.flowcast.data.FlowcastDatabase
import io.github.yuuarr.flowcast.data.FlowcastRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import io.github.yuuarr.flowcast.ui.settings.SettingsStore
import java.time.Clock
import java.time.Instant

/** Holds the single database and repository (manual dependency injection: the app is small). */
class FlowcastApplication : Application() {
    val appScope = CoroutineScope(SupervisorJob())
    val clock: Clock = Clock.systemDefaultZone()
    val repository by lazy { FlowcastRepository(FlowcastDatabase.open(this)) }
    val settings by lazy { SettingsStore(this) }

    /** When the app was last unlocked and in use; null after a cold start, so the lock shows. */
    @Volatile var lastUnlockedAt: Instant? = null

    override fun onCreate() {
        super.onCreate()
        appScope.launch { repository.seedIfEmpty() }
    }
}
