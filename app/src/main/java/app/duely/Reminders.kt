package app.duely

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) = syncReminders(context)
}

fun syncReminders(context: Context) {
    val now = LocalDateTime.now()
    val today = now.toLocalDate()
    val reached = now.toLocalTime() >= ReminderTime
    val prefs = context.getSharedPreferences("reminders", Context.MODE_PRIVATE)
    if (reached && prefs.getLong(LastDay, Long.MIN_VALUE) != today.toEpochDay()) {
        prefs.edit().putLong(LastDay, today.toEpochDay()).apply()
        notify(context, context.subscriptionStore().load().remindersOn(today))
    }
    val next = (if (reached) today.plusDays(1) else today).atTime(ReminderTime)
    val wake = PendingIntent.getBroadcast(
        context,
        0,
        Intent(context, ReminderReceiver::class.java),
        PendingIntent.FLAG_IMMUTABLE,
    )
    context.getSystemService(AlarmManager::class.java).setAndAllowWhileIdle(
        AlarmManager.RTC_WAKEUP,
        next.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(),
        wake,
    )
}

private fun notify(context: Context, reminders: List<Reminder>) {
    if (reminders.isEmpty()) return
    val manager = context.getSystemService(NotificationManager::class.java)
    manager.createNotificationChannel(
        NotificationChannel(Channel, "Renewal reminders", NotificationManager.IMPORTANCE_DEFAULT),
    )
    val open = PendingIntent.getActivity(
        context,
        0,
        context.packageManager.getLaunchIntentForPackage(context.packageName),
        PendingIntent.FLAG_IMMUTABLE,
    )
    reminders.forEach { reminder ->
        val sub = reminder.charge.subscription
        manager.notify(
            sub.id.hashCode(),
            Notification.Builder(context, Channel)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle(reminder.title)
                .setContentText("${formatCents(sub.cents)} on ${reminder.charge.date.format(DueDate)}")
                .setContentIntent(open)
                .setAutoCancel(true)
                .build(),
        )
    }
}

private const val Channel = "renewals"
private const val LastDay = "lastDay"
private val ReminderTime = LocalTime.of(9, 0)
private val DueDate = DateTimeFormatter.ofPattern("EEEE, MMM d", Locale.US)
