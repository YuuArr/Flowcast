package io.github.yuuarr.flowcast.notify

import io.github.yuuarr.flowcast.R
import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import io.github.yuuarr.flowcast.FlowcastApplication
import io.github.yuuarr.flowcast.LaunchRequest
import io.github.yuuarr.flowcast.MainActivity
import io.github.yuuarr.flowcast.core.Reminder
import io.github.yuuarr.flowcast.core.model.DebtKind
import io.github.yuuarr.flowcast.data.FlowcastRepository
import io.github.yuuarr.flowcast.ui.plan.loadPlan
import io.github.yuuarr.flowcast.widget.SafeWidget
import kotlinx.coroutines.flow.first
import java.time.Duration
import java.time.LocalDateTime

/** What today's reminder would say: nothing recorded yet, bills waiting, debts due by tomorrow. */
suspend fun reminderMessage(repo: FlowcastRepository, payday: Int?, now: LocalDateTime): Reminder.Message? {
    val today = now.toLocalDate()
    val plan = loadPlan(repo, payday, today)
    val recorded = repo.allTransactionsFlow().first().any { it.occurredAt.toLocalDate() == today && !it.isAdjustment }
    val bills = plan.pending.filter { !it.date.isAfter(today) }.map { Reminder.Item(it.recurring.name, it.recurring.amount) }
    val debts = plan.debts.filter { d -> d.kind == DebtKind.OWE && !d.settled && d.due?.isAfter(today.plusDays(1)) == false }
        .sortedBy { it.due }
        .map { Reminder.DebtDue(it.person, it.amount, it.due!!) }
    return Reminder.message(recorded, bills, debts, today)
}

object DailyReminder {
    private const val WORK = "daily_reminder"
    private const val CHANNEL = "reminder"
    private const val ID = 1

    /** Plans the next run, or cancels it when the reminder is off. Safe to call many times. */
    fun schedule(context: Context, enabled: Boolean, hour: Int, now: LocalDateTime = LocalDateTime.now()) {
        val work = WorkManager.getInstance(context)
        if (!enabled) { work.cancelUniqueWork(WORK); return }
        val delay = Duration.between(now, Reminder.nextAt(now, hour))
        work.enqueueUniqueWork(WORK, ExistingWorkPolicy.REPLACE,
            OneTimeWorkRequestBuilder<Worker>().setInitialDelay(delay).build())
    }

    fun canNotify(context: Context) = Build.VERSION.SDK_INT < 33 ||
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    internal fun show(context: Context, message: Reminder.Message) {
        if (!canNotify(context)) return
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel(CHANNEL, "Pengingat harian", NotificationManager.IMPORTANCE_DEFAULT))
        val open = PendingIntent.getActivity(context, 0,
            Intent(context, MainActivity::class.java).setAction(LaunchRequest.ACTION_OPEN_PLAN)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val n = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_launcher_monochrome)
            .setContentTitle(message.title)
            .setContentText(message.body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message.body))
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        try { NotificationManagerCompat.from(context).notify(ID, n) } catch (_: SecurityException) { }
    }

    class Worker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
        override suspend fun doWork(): Result {
            val app = applicationContext as FlowcastApplication
            val now = LocalDateTime.now(app.clock)
            if (app.settings.reminderEnabled.first()) {
                reminderMessage(app.repository, app.settings.payday.first(), now)?.let { show(applicationContext, it) }
            }
            SafeWidget.refresh(applicationContext)
            // Plan tomorrow's run (a one-off chain keeps the hour exact instead of a drifting 24 h period).
            schedule(applicationContext, app.settings.reminderEnabled.first(), app.settings.reminderHour.first(), now.plusMinutes(1))
            return Result.success()
        }
    }
}
