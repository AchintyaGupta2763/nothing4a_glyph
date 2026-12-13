package com.example.glyphequalizer

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import androidx.core.content.ContextCompat

/**
 * Small home-screen controller for the Glyph Equalizer.
 *
 * The widget deliberately uses explicit service actions. Audio capture and Glyph SDK
 * ownership remain in GlyphVisualizerService; the widget never opens a second Visualizer.
 */
class GlyphWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        appWidgetIds.forEach { id -> updateWidget(context, appWidgetManager, id) }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        when (intent.action) {
            ACTION_START -> {
                val service = Intent(context, GlyphVisualizerService::class.java).apply {
                    action = GlyphVisualizerService.ACTION_START
                    putExtra(
                        GlyphVisualizerService.EXTRA_SENSITIVITY,
                        GlyphWidgetState.sensitivity(context)
                    )
                }
                ContextCompat.startForegroundService(context, service)
                GlyphWidgetState.setEnabled(context, true)
                updateAll(context)
            }
            ACTION_STOP -> {
                val service = Intent(context, GlyphVisualizerService::class.java).apply {
                    action = GlyphVisualizerService.ACTION_STOP
                }
                context.startService(service)
                GlyphWidgetState.setEnabled(context, false)
                updateAll(context)
            }
            ACTION_OPEN_APP -> {
                val launch = context.packageManager.getLaunchIntentForPackage(context.packageName)
                    ?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                launch?.let(context::startActivity)
            }
        }
    }

    override fun onDisabled(context: Context) {
        super.onDisabled(context)
        // Do not stop playback when the last widget is removed; the app/service may
        // still be in use independently.
    }

    companion object {
        const val ACTION_START = "com.example.glyphequalizer.widget.START"
        const val ACTION_STOP = "com.example.glyphequalizer.widget.STOP"
        const val ACTION_OPEN_APP = "com.example.glyphequalizer.widget.OPEN"

        fun updateAll(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val component = ComponentName(context, GlyphWidgetProvider::class.java)
            val ids = manager.getAppWidgetIds(component)
            ids.forEach { updateWidget(context, manager, it) }
        }

        private fun updateWidget(
            context: Context,
            manager: AppWidgetManager,
            appWidgetId: Int
        ) {
            val views = RemoteViews(context.packageName, R.layout.widget_glyph_equalizer)
            val enabled = GlyphWidgetState.isEnabled(context)
            views.setTextViewText(
                R.id.widget_status,
                if (enabled) "GLYPH ACTIVE" else "GLYPH READY"
            )
            views.setTextViewText(
                R.id.widget_toggle,
                if (enabled) "STOP" else "START"
            )
            views.setImageViewResource(
                R.id.widget_status_dot,
                if (enabled) android.R.drawable.presence_online
                else android.R.drawable.presence_invisible
            )

            val action = if (enabled) ACTION_STOP else ACTION_START
            val toggleIntent = Intent(context, GlyphWidgetProvider::class.java).apply {
                this.action = action
            }
            val togglePendingIntent = PendingIntent.getBroadcast(
                context,
                appWidgetId,
                toggleIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_toggle, togglePendingIntent)

            val openIntent = Intent(context, GlyphWidgetProvider::class.java).apply {
                this.action = ACTION_OPEN_APP
            }
            val openPendingIntent = PendingIntent.getBroadcast(
                context,
                appWidgetId + 10_000,
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_root, openPendingIntent)
            manager.updateAppWidget(appWidgetId, views)
        }
    }
}

/** Small persistent bridge for widget state and the app's sensitivity preference. */
object GlyphWidgetState {
    private const val PREFS = "glyph_widget_state"
    private const val KEY_ENABLED = "enabled"
    private const val KEY_SENSITIVITY = "sensitivity"

    fun isEnabled(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getBoolean(KEY_ENABLED, false)

    fun setEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_ENABLED, enabled).apply()
    }

    fun sensitivity(context: Context): Float =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getFloat(KEY_SENSITIVITY, 1.0f)

    fun setSensitivity(context: Context, sensitivity: Float) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putFloat(KEY_SENSITIVITY, sensitivity).apply()
    }
}
