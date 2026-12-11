package com.example.notification

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.app.NotificationManager as AndroidNotificationManager

class ActivityReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val activityName = intent.getStringExtra("activity_name") ?: "Outdoor Activity"
        val windowLabel = intent.getStringExtra("window_label") ?: "Upcoming"
        val cityName = intent.getStringExtra("city_name") ?: "Your City"

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                return
            }
        }

        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pi = PendingIntent.getActivity(
            context,
            2001,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, NotificationManager.CHANNEL_BRIEFING_ID)
            .setSmallIcon(android.R.drawable.ic_menu_compass)
            .setContentTitle("Good window for $activityName in $cityName")
            .setContentText("Forecast window: $windowLabel")
            .setAutoCancel(true)
            .setContentIntent(pi)
            .build()

        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as AndroidNotificationManager
        nm.notify(activityName.hashCode(), notification)
    }
}

object ActivityReminderScheduler {
    fun scheduleReminder(
        context: Context,
        activityName: String,
        windowLabel: String,
        cityName: String,
        triggerAtMillis: Long
    ): Boolean {
        val now = System.currentTimeMillis()
        if (triggerAtMillis <= now) return false

        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, ActivityReminderReceiver::class.java).apply {
            putExtra("activity_name", activityName)
            putExtra("window_label", windowLabel)
            putExtra("city_name", cityName)
        }
        val pi = PendingIntent.getBroadcast(
            context,
            activityName.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        // Inexact alarm respects Doze/battery optimization without requiring SCHEDULE_EXACT_ALARM
        alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pi)
        return true
    }

    fun cancelReminder(context: Context, activityName: String) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, ActivityReminderReceiver::class.java)
        val pi = PendingIntent.getBroadcast(
            context,
            activityName.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        alarmManager.cancel(pi)
    }
}
