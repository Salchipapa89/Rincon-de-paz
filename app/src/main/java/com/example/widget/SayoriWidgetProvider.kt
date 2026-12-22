package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.R

object SayoriWidgetStore {
    private const val PREFS_NAME = "sayori_widget_prefs"
    private const val KEY_MESSAGE = "widget_message"
    private const val KEY_MOOD = "widget_mood"
    private const val KEY_QUOTE_INDEX = "widget_quote_index"

    val quotes = listOf(
        "No tienes que hacerlo todo hoy. Un pasito chiquito ya cuenta muchísimo.",
        "Respira hondo tres veces. Tu calma también merece un espacio en la agenda.",
        "¡Me alegra muchísimo que sigas aquí intentándolo! Tómate algo calientito si puedes.",
        "Incluso cuando el cielo se nubla, las nubecitas siempre terminan abriendo paso al sol.",
        "Eres mucho más amable y fuerte de lo que tu cansancio te deja ver hoy.",
        "Celebra un logro diminuto ahora mismo: hidratarte, estirarte o leer este mensajito."
    )

    fun saveDailyMessage(context: Context, message: String) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString(KEY_MESSAGE, message.take(260)).apply()
        SayoriWidgetProvider.refreshAllWidgets(context)
    }

    fun saveMood(context: Context, moodKey: String, message: String) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putString(KEY_MOOD, moodKey)
            .putString(KEY_MESSAGE, message.take(260))
            .apply()
        SayoriWidgetProvider.refreshAllWidgets(context)
    }

    fun nextQuote(context: Context): String {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val nextIndex = (prefs.getInt(KEY_QUOTE_INDEX, 0) + 1) % quotes.size
        val quote = quotes[nextIndex]
        prefs.edit()
            .putInt(KEY_QUOTE_INDEX, nextIndex)
            .putString(KEY_MESSAGE, quote)
            .apply()
        return quote
    }

    fun getMessage(context: Context): String {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getString(KEY_MESSAGE, null)
            ?: context.getString(R.string.widget_default_message)
    }

    fun getMood(context: Context): String {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getString(KEY_MOOD, "CALM") ?: "CALM"
    }
}

class SayoriWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        appWidgetIds.forEach { appWidgetId ->
            updateSingleWidget(context, appWidgetManager, appWidgetId)
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        when (intent.action) {
            ACTION_MOOD_HAPPY -> {
                SayoriWidgetStore.saveMood(
                    context,
                    "HAPPY",
                    "¡Qué bonito verte feliz! Guarda este rayito de sol para cuando lo necesites."
                )
            }
            ACTION_MOOD_CALM -> {
                SayoriWidgetStore.saveMood(
                    context,
                    "CALM",
                    "Qué paz tan linda. Respira despacio y disfruta este momentito tranquilo."
                )
            }
            ACTION_MOOD_SUPPORT -> {
                SayoriWidgetStore.saveMood(
                    context,
                    "SUPPORT",
                    "Aquí estoy contigo. Date permiso de ir suavecito; te mando un abrazo enorme."
                )
            }
            ACTION_NEXT_QUOTE -> {
                SayoriWidgetStore.nextQuote(context)
                refreshAllWidgets(context)
            }
        }
    }

    companion object {
        const val ACTION_MOOD_HAPPY = "com.example.ACTION_WIDGET_MOOD_HAPPY"
        const val ACTION_MOOD_CALM = "com.example.ACTION_WIDGET_MOOD_CALM"
        const val ACTION_MOOD_SUPPORT = "com.example.ACTION_WIDGET_MOOD_SUPPORT"
        const val ACTION_NEXT_QUOTE = "com.example.ACTION_WIDGET_NEXT_QUOTE"
        const val EXTRA_OPEN_CHAT = "extra_open_chat"

        fun refreshAllWidgets(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val component = ComponentName(context, SayoriWidgetProvider::class.java)
            val ids = manager.getAppWidgetIds(component)
            ids.forEach { updateSingleWidget(context, manager, it) }
        }

        private fun updateSingleWidget(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetId: Int
        ) {
            val views = RemoteViews(context.packageName, R.layout.widget_sayori)
            val mood = SayoriWidgetStore.getMood(context)
            val message = SayoriWidgetStore.getMessage(context)

            val moodLabel = when (mood) {
                "HAPPY" -> "Ánimo actual: Feliz ☀"
                "SUPPORT" -> "Ánimo actual: Necesito apoyo ☁"
                else -> "Ánimo actual: En calma 🍃"
            }

            views.setTextViewText(R.id.widget_mood_label, moodLabel)
            views.setTextViewText(R.id.widget_message, message)

            views.setInt(
                R.id.widget_btn_happy,
                "setBackgroundResource",
                if (mood == "HAPPY") R.drawable.widget_chip_active_bg else R.drawable.widget_chip_bg
            )
            views.setInt(
                R.id.widget_btn_calm,
                "setBackgroundResource",
                if (mood == "CALM") R.drawable.widget_chip_active_bg else R.drawable.widget_chip_bg
            )
            views.setInt(
                R.id.widget_btn_support,
                "setBackgroundResource",
                if (mood == "SUPPORT") R.drawable.widget_chip_active_bg else R.drawable.widget_chip_bg
            )

            views.setOnClickPendingIntent(
                R.id.widget_btn_happy,
                broadcastPendingIntent(context, ACTION_MOOD_HAPPY, 101)
            )
            views.setOnClickPendingIntent(
                R.id.widget_btn_calm,
                broadcastPendingIntent(context, ACTION_MOOD_CALM, 102)
            )
            views.setOnClickPendingIntent(
                R.id.widget_btn_support,
                broadcastPendingIntent(context, ACTION_MOOD_SUPPORT, 103)
            )
            views.setOnClickPendingIntent(
                R.id.widget_refresh_btn,
                broadcastPendingIntent(context, ACTION_NEXT_QUOTE, 104)
            )

            val openChatIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(EXTRA_OPEN_CHAT, true)
            }
            val openChatPending = PendingIntent.getActivity(
                context,
                201,
                openChatIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_open_chat_btn, openChatPending)
            views.setOnClickPendingIntent(R.id.widget_message, openChatPending)

            appWidgetManager.updateAppWidget(appWidgetId, views)
        }

        private fun broadcastPendingIntent(
            context: Context,
            action: String,
            requestCode: Int
        ): PendingIntent {
            val intent = Intent(context, SayoriWidgetProvider::class.java).apply {
                this.action = action
            }
            return PendingIntent.getBroadcast(
                context,
                requestCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }
    }
}
