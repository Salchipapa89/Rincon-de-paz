package com.example.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class SayoriNotificationReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val title = intent.getStringExtra(SayoriNotificationHelper.EXTRA_TITLE)
            ?: "Un mensajito de Rincón Alba"
        val message = intent.getStringExtra(SayoriNotificationHelper.EXTRA_MESSAGE)
            ?: "Recuerda ir pasito a pasito hoy. ¡Tú puedes!"
        val notifId = intent.getIntExtra(
            SayoriNotificationHelper.EXTRA_ID,
            (System.currentTimeMillis() % 100000).toInt()
        )
        SayoriNotificationHelper.showNotification(context, title, message, notifId)
    }
}
