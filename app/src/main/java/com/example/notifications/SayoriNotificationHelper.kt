package com.example.notifications

import android.Manifest
import android.app.AlarmManager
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
import com.example.MainActivity
import com.example.R
import java.util.Calendar

object SayoriNotificationHelper {
    const val CHANNEL_ID = "alba_wellness_channel"
    const val EXTRA_TITLE = "extra_notif_title"
    const val EXTRA_MESSAGE = "extra_notif_message"
    const val EXTRA_ID = "extra_notif_id"

    private const val DAILY_MOTIVATION_REQUEST_CODE = 7701

    private val motivationalPool = listOf(
        "¡Buenos días! Hoy no tienes que ser perfecto, solo seguir siendo tú.",
        "Respira hondo tres veces. Tu calma es más importante que la prisa del día.",
        "Un pasito chiquito en tus metas hoy ya es una victoria que merece celebrarse.",
        "Recuerda tomar un sorbito de agua y soltar los hombros un segundo.",
        "Si el día se siente nublado, aquí guardamos un poquito de sol para ti.",
        "Estamos muy orgullosas de que sigas intentándolo, incluso en los días suaves."
    )

    fun createChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                context.getString(R.string.notif_channel_name),
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = context.getString(R.string.notif_channel_desc)
            }
            val manager = context.getSystemService(NotificationManager::class.java)
            manager?.createNotificationChannel(channel)
        }
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun showNotification(context: Context, title: String, message: String, notificationId: Int) {
        createChannel(context)
        if (!hasNotificationPermission(context)) return

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notif_bow)
            .setContentTitle(title)
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(contentPendingIntent)

        NotificationManagerCompat.from(context).notify(notificationId, builder.build())
    }

    fun scheduleReminder(
        context: Context,
        reminderId: String,
        title: String,
        message: String,
        hour: Int,
        minute: Int
    ) {
        val alarmManager = context.getSystemService(AlarmManager::class.java) ?: return
        val requestCode = reminderId.hashCode() and 0x7FFFFFFF
        val intent = Intent(context, SayoriNotificationReceiver::class.java).apply {
            putExtra(EXTRA_TITLE, title)
            putExtra(EXTRA_MESSAGE, message)
            putExtra(EXTRA_ID, requestCode)
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val calendar = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour.coerceIn(0, 23))
            set(Calendar.MINUTE, minute.coerceIn(0, 59))
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= System.currentTimeMillis()) {
                add(Calendar.DAY_OF_YEAR, 1)
            }
        }

        alarmManager.setInexactRepeating(
            AlarmManager.RTC_WAKEUP,
            calendar.timeInMillis,
            AlarmManager.INTERVAL_DAY,
            pendingIntent
        )
    }

    fun cancelReminder(context: Context, reminderId: String) {
        val alarmManager = context.getSystemService(AlarmManager::class.java) ?: return
        val requestCode = reminderId.hashCode() and 0x7FFFFFFF
        val intent = Intent(context, SayoriNotificationReceiver::class.java)
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (pendingIntent != null) {
            alarmManager.cancel(pendingIntent)
            pendingIntent.cancel()
        }
    }

    fun scheduleDailyMotivation(context: Context, intervalHours: Int, companionName: String = "Rincón Alba") {
        val alarmManager = context.getSystemService(AlarmManager::class.java) ?: return
        val safeHours = intervalHours.coerceIn(1, 24)
        val intent = Intent(context, SayoriNotificationReceiver::class.java).apply {
            putExtra(EXTRA_TITLE, "Un mensajito de $companionName")
            putExtra(EXTRA_MESSAGE, motivationalPool.random())
            putExtra(EXTRA_ID, DAILY_MOTIVATION_REQUEST_CODE)
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            DAILY_MOTIVATION_REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val intervalMs = safeHours * AlarmManager.INTERVAL_HOUR
        val triggerAt = System.currentTimeMillis() + intervalMs
        alarmManager.setInexactRepeating(
            AlarmManager.RTC_WAKEUP,
            triggerAt,
            intervalMs,
            pendingIntent
        )
    }

    fun cancelDailyMotivation(context: Context) {
        val alarmManager = context.getSystemService(AlarmManager::class.java) ?: return
        val intent = Intent(context, SayoriNotificationReceiver::class.java)
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            DAILY_MOTIVATION_REQUEST_CODE,
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (pendingIntent != null) {
            alarmManager.cancel(pendingIntent)
            pendingIntent.cancel()
        }
    }

    fun sendInstantMotivationTest(context: Context, companionName: String = "Rincón Alba") {
        showNotification(
            context = context,
            title = "$companionName te manda ánimo",
            message = motivationalPool.random(),
            notificationId = (System.currentTimeMillis() % 100000).toInt()
        )
    }
}
