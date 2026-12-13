package io.github.yuuarr.flowcast.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import io.github.yuuarr.flowcast.FlowcastApplication
import io.github.yuuarr.flowcast.LaunchRequest
import io.github.yuuarr.flowcast.MainActivity
import io.github.yuuarr.flowcast.R
import io.github.yuuarr.flowcast.core.Rupiah
import io.github.yuuarr.flowcast.ui.plan.PlanState
import io.github.yuuarr.flowcast.ui.plan.loadPlan
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalDate

/** The three lines the widget shows. Amounts are hidden when the user hides balances or locks the app. */
data class WidgetText(val amount: String, val sub: String, val warn: Boolean)

fun widgetText(plan: PlanState?, masked: Boolean): WidgetText {
    val safe = plan?.safe ?: return WidgetText("Rp—", "Buka Flowcast untuk menghitung", false)
    if (masked) return WidgetText("Rp•••••", "Disembunyikan · buka aplikasi untuk melihat", false)
    return when {
        safe.free <= 0 -> WidgetText(Rupiah.format(0), "Belum cukup untuk tagihan & tabungan", true)
        safe.leftToday < 0 -> WidgetText(Rupiah.format(0), "Lewat ${Rupiah.format(-safe.leftToday)} hari ini", true)
        else -> WidgetText(Rupiah.format(safe.leftToday), "${Rupiah.format(safe.perDay)}/hari · ${safe.daysLeft} hari lagi", false)
    }
}

/** Home-screen widget: today's safe-to-spend amount with "Tambah cepat" and "Catat" buttons. */
class SafeWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val app = context.applicationContext as FlowcastApplication
        val done = goAsync()
        app.appScope.launch {
            try { render(context, manager, ids) } finally { done.finish() }
        }
    }

    companion object {
        /** Redraws every placed widget; cheap no-op when there are none. */
        fun refresh(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, SafeWidget::class.java))
            if (ids.isEmpty()) return
            val app = context.applicationContext as FlowcastApplication
            app.appScope.launch { render(context, manager, ids) }
        }

        private suspend fun render(context: Context, manager: AppWidgetManager, ids: IntArray) {
            val app = context.applicationContext as FlowcastApplication
            val masked = app.settings.hideBalance.first() || app.settings.lockEnabled.first()
            val plan = runCatching { loadPlan(app.repository, app.settings.payday.first(), LocalDate.now(app.clock)) }.getOrNull()
            val text = widgetText(plan, masked)
            val views = RemoteViews(context.packageName, R.layout.widget_safe).apply {
                setTextViewText(R.id.widget_amount, text.amount)
                setTextColor(R.id.widget_amount, if (text.warn) 0xFFFF8A80.toInt() else 0xFFD4F36B.toInt())
                setTextViewText(R.id.widget_sub, text.sub)
                setOnClickPendingIntent(R.id.widget_root, open(context, LaunchRequest.ACTION_OPEN_PLAN, 1))
                setOnClickPendingIntent(R.id.widget_quick, open(context, LaunchRequest.ACTION_QUICK_ADD, 2))
                setOnClickPendingIntent(R.id.widget_add, open(context, LaunchRequest.ACTION_NEW_EXPENSE, 3))
            }
            manager.updateAppWidget(ids, views)
        }

        private fun open(context: Context, action: String, code: Int): PendingIntent =
            PendingIntent.getActivity(context, code,
                Intent(context, MainActivity::class.java).setAction(action)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
    }
}
