package com.subkeeper.app.notify

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.subkeeper.app.MainActivity
import com.subkeeper.app.R
import com.subkeeper.app.SubKeeperApplication
import com.subkeeper.app.data.Settings
import com.subkeeper.app.data.SubscriptionStore
import com.subkeeper.app.util.DateText
import com.subkeeper.app.util.L10n.t
import com.subkeeper.app.util.Money
import java.time.LocalDateTime
import java.time.ZoneId

data class ReminderPlan(val id: String, val title: String, val body: String, val fireAt: LocalDateTime)

object Reminders {
    const val CHANNEL = "billing-reminders"
    private const val MAX_PENDING = 60

    fun plans(now: LocalDateTime = LocalDateTime.now()): List<ReminderPlan> {
        val result = mutableListOf<ReminderPlan>()
        val today = now.toLocalDate()
        for (s in SubscriptionStore.items) {
            if (!s.reminderEnabled || s.isPaused) continue
            for (payment in s.upcomingPayments(3, today)) {
                val day = payment.minusDays(s.reminderDaysBefore.toLong())
                val fireAt = day.atStartOfDay().plusMinutes(Settings.reminderMinutes.toLong())
                if (!fireAt.isAfter(now)) continue
                val whenText = if (s.reminderDaysBefore == 0) t("今天", "today")
                else "${DateText.relative(payment, day)} (${DateText.monthDay(payment)})"
                val price = Money.format(s.price, s.currencyCode)
                val title = if (s.isTrialActive(today) && payment == s.start) t("${s.name} 试用即将结束", "${s.name} trial is ending")
                else t("${s.name} 即将扣费", "${s.name} renews soon")
                result += ReminderPlan(s.id, title, t("$price 将于${whenText}扣费", "$price will be charged $whenText"), fireAt)
                break
            }
        }
        return result.sortedBy { it.fireAt }.take(MAX_PENDING)
    }

    fun canNotify(context: Context): Boolean =
        Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    fun ensureChannel(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL, context.getString(R.string.channel_reminders), NotificationManager.IMPORTANCE_DEFAULT)
        )
    }

    /** Cancels every alarm this app set before and sets one per upcoming reminder. */
    fun reschedule(context: Context) {
        val alarms = context.getSystemService(AlarmManager::class.java)
        val prefs = context.getSharedPreferences("reminders", Context.MODE_PRIVATE)
        repeat(prefs.getInt("count", 0)) { i -> alarms.cancel(pending(context, i, null)) }
        val plans = plans()
        plans.forEachIndexed { i, plan ->
            val millis = plan.fireAt.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
            alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, millis, pending(context, i, plan))
        }
        prefs.edit().putInt("count", plans.size).apply()
    }

    private fun pending(context: Context, index: Int, plan: ReminderPlan?): PendingIntent {
        val intent = Intent(context, ReminderReceiver::class.java).setAction("reminder-$index")
        if (plan != null) {
            intent.putExtra("id", plan.id).putExtra("title", plan.title).putExtra("body", plan.body)
        }
        return PendingIntent.getBroadcast(context, index, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (!Reminders.canNotify(context)) return
        Reminders.ensureChannel(context)
        val open = PendingIntent.getActivity(
            context, 0, Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, Reminders.CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(intent.getStringExtra("title"))
            .setContentText(intent.getStringExtra("body"))
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        runCatching {
            NotificationManagerCompat.from(context).notify((intent.getStringExtra("id") ?: "").hashCode(), notification)
        }
    }
}

/** Alarms don't survive a reboot or an app update, so set them again. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        (context.applicationContext as SubKeeperApplication).ensureLoaded()
        Reminders.reschedule(context)
    }
}
