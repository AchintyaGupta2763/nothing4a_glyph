package com.example.glyphequalizer

import android.Manifest
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.widget.RemoteViews
import androidx.core.content.ContextCompat

/** Minimal home-screen control and six-band audio meter. */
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
                // Runtime permission must be granted from the activity first. A widget
                // tap opens the app instead of attempting capture without permission.
                val hasAudioPermission = ContextCompat.checkSelfPermission(
                    context, Manifest.permission.RECORD_AUDIO
                ) == PackageManager.PERMISSION_GRANTED
                if (!hasAudioPermission) {
                    openApp(context)
                    return
                }
                val service = Intent(context, GlyphVisualizerService::class.java).apply {
                    action = GlyphVisualizerService.ACTION_START
                    putExtra(
                        GlyphVisualizerService.EXTRA_SENSITIVITY,
                        GlyphWidgetState.sensitivity(context)
                    )
                }
                ContextCompat.startForegroundService(context, service)
            }

            ACTION_STOP -> {
                val service = Intent(context, GlyphVisualizerService::class.java).apply {
                    action = GlyphVisualizerService.ACTION_STOP
                }
                context.startService(service)
            }

            ACTION_OPEN_APP -> openApp(context)
        }
    }

    private fun openApp(context: Context) {
        val launch = context.packageManager.getLaunchIntentForPackage(context.packageName)
            ?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        launch?.let(context::startActivity)
    }

    companion object {
        const val ACTION_START = "com.example.glyphequalizer.widget.START"
        const val ACTION_STOP = "com.example.glyphequalizer.widget.STOP"
        const val ACTION_OPEN_APP = "com.example.glyphequalizer.widget.OPEN"

        private val BAND_IDS = intArrayOf(
            R.id.widget_band_1, R.id.widget_band_2, R.id.widget_band_3,
            R.id.widget_band_4, R.id.widget_band_5, R.id.widget_band_6
        )

        fun updateAll(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val component = ComponentName(context, GlyphWidgetProvider::class.java)
            manager.getAppWidgetIds(component).forEach { id ->
                updateWidget(context, manager, id)
            }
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
            views.setTextViewText(R.id.widget_toggle, if (enabled) "STOP" else "START")
            views.setImageViewResource(
                R.id.widget_status_dot,
                if (enabled) android.R.drawable.presence_online
                else android.R.drawable.presence_invisible
            )

            val levels = GlyphWidgetState.levels(context)
            BAND_IDS.forEachIndexed { index, viewId ->
                views.setProgressBar(viewId, 255, levels[index], false)
            }

            val toggleIntent = Intent(context, GlyphWidgetProvider::class.java).apply {
                action = if (enabled) ACTION_STOP else ACTION_START
            }
            val togglePendingIntent = PendingIntent.getBroadcast(
                context,
                appWidgetId,
                toggleIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_toggle, togglePendingIntent)

            val openIntent = Intent(context, GlyphWidgetProvider::class.java).apply {
                action = ACTION_OPEN_APP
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

/** Persistent bridge between the service, widget and app settings. */
object GlyphWidgetState {
    private const val PREFS = "glyph_widget_state"
    private const val KEY_ENABLED = "enabled"
    private const val KEY_SENSITIVITY = "sensitivity"
    private const val KEY_BAND_PREFIX = "band_"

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

    fun levels(context: Context): IntArray {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return IntArray(6) { index ->
            prefs.getInt(KEY_BAND_PREFIX + index, 0).coerceIn(0, 255)
        }
    }

    fun setLevels(context: Context, values: IntArray) {
        val manager = AppWidgetManager.getInstance(context)
        val component = ComponentName(context, GlyphWidgetProvider::class.java)
        if (manager.getAppWidgetIds(component).isEmpty()) return

        val edit = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
        for (index in 0 until 6) {
            edit.putInt(KEY_BAND_PREFIX + index, values.getOrElse(index) { 0 }.coerceIn(0, 255))
        }
        edit.apply()
        GlyphWidgetProvider.updateAll(context)
    }

    fun clearLevels(context: Context) = setLevels(context, IntArray(6))
}
