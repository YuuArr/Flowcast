package io.github.yuuarr.flowcast.notify

import android.app.Notification
import android.content.ComponentName
import android.content.Context
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import io.github.yuuarr.flowcast.FlowcastApplication
import io.github.yuuarr.flowcast.core.ai.AiContext
import io.github.yuuarr.flowcast.core.ai.DraftTx
import io.github.yuuarr.flowcast.core.ai.NotificationParser
import io.github.yuuarr.flowcast.core.ai.QuickParse
import io.github.yuuarr.flowcast.data.NotifDraftEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId

/** Turns one notification into a waiting draft, or null. Pure, so it can be tested without Android. */
object PaymentNotifications {
    private val money = Regex("""(?i)\b(rp|idr)\.?\s?\d""")

    fun looksLikeMoney(title: String?, text: String?) = money.containsMatchIn("${title.orEmpty()} ${text.orEmpty()}")

    fun draft(app: String, title: String?, text: String?, at: LocalDateTime): NotifDraftEntity? {
        val p = NotificationParser.parse(title, text) ?: return null
        val minute = at.withSecond(0).withNano(0)
        return NotifDraftEntity(app = app, type = p.type, amount = p.amount, merchant = p.merchant, occurredAt = minute,
            dedupeKey = "$app|${p.type}|${p.amount}|$minute")
    }

    /** A waiting draft as a review draft: category guessed from the name, wallet matched by the app's name. */
    fun toDraft(d: NotifDraftEntity, ctx: AiContext): DraftTx {
        val category = d.merchant?.let { QuickParse.guessCategory(it, d.type, ctx) }
            ?: ctx.categories.firstOrNull { it == "Lainnya" }
        val wallet = ctx.wallets.firstOrNull { w -> d.app.contains(w, ignoreCase = true) || w.contains(d.app, ignoreCase = true) }
        return DraftTx(d.type, d.amount, category, wallet, d.merchant, "dari notifikasi ${d.app}", d.occurredAt, flagged = false, reason = null)
    }

    fun hasAccess(context: Context): Boolean {
        val enabled = Settings.Secure.getString(context.contentResolver, "enabled_notification_listeners").orEmpty()
        return enabled.contains(ComponentName(context, Listener::class.java).flattenToString())
    }

    /**
     * Listens to notifications of the chosen apps only. The text is parsed on the phone and dropped;
     * only amount, direction, the other party's name and the time are stored for review.
     */
    class Listener : NotificationListenerService() {
        override fun onNotificationPosted(sbn: StatusBarNotification) {
            if (sbn.packageName == packageName) return
            val n = sbn.notification ?: return
            if (n.flags and Notification.FLAG_GROUP_SUMMARY != 0) return
            val extras = n.extras ?: return
            val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()
            val text = (extras.getCharSequence(Notification.EXTRA_BIG_TEXT) ?: extras.getCharSequence(Notification.EXTRA_TEXT))?.toString()
            if (!looksLikeMoney(title, text)) return
            val app = applicationContext as FlowcastApplication
            val pkg = sbn.packageName
            val at = LocalDateTime.ofInstant(Instant.ofEpochMilli(sbn.postTime), ZoneId.systemDefault())
            app.appScope.launch {
                if (!app.settings.notifReader.first()) return@launch
                if (pkg !in app.settings.notifApps.first()) { app.settings.addNotifSeen(pkg); return@launch }
                val label = NotificationParser.KNOWN_APPS[pkg] ?: runCatching {
                    packageManager.getApplicationLabel(packageManager.getApplicationInfo(pkg, 0)).toString()
                }.getOrDefault(pkg)
                draft(label, title, text, at)?.let { app.repository.addNotifDraft(it) }
            }
        }
    }
}
