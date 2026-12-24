package com.clayget.widget.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.view.View
import android.widget.RemoteViews
import com.clayget.widget.MainActivity
import com.clayget.widget.R
import com.clayget.widget.data.PrefsStore
import com.clayget.widget.work.SyncWorker
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class ClayGetWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        val prefs = PrefsStore(context)
        if (prefs.token.isNotBlank() && prefs.selectedRepos.isNotEmpty()) {
            SyncWorker.schedulePeriodic(context, prefs.refreshIntervalMinutes)
            SyncWorker.triggerImmediateSync(context)
        }
        for (appWidgetId in appWidgetIds) {
            updateWidget(context, appWidgetManager, appWidgetId)
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_REFRESH) {
            val prefs = PrefsStore(context)
            prefs.isRefreshing = true
            updateAllWidgets(context)
            SyncWorker.triggerImmediateSync(context)
        }
    }

    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        val prefs = PrefsStore(context)
        if (prefs.token.isNotBlank() && prefs.selectedRepos.isNotEmpty()) {
            SyncWorker.schedulePeriodic(context, prefs.refreshIntervalMinutes)
        }
    }

    override fun onDisabled(context: Context) {
        super.onDisabled(context)
        SyncWorker.cancelPeriodic(context)
    }

    companion object {
        const val ACTION_REFRESH = "com.clayget.widget.ACTION_REFRESH"

        fun updateAllWidgets(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val component = ComponentName(context, ClayGetWidgetProvider::class.java)
            val ids = manager.getAppWidgetIds(component)
            if (ids.isEmpty()) return
            for (id in ids) {
                updateWidget(context, manager, id)
            }
            @Suppress("DEPRECATION")
            manager.notifyAppWidgetViewDataChanged(ids, R.id.widget_repo_list)
        }

        private fun updateWidget(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetId: Int
        ) {
            val prefs = PrefsStore(context)
            val views = RemoteViews(context.packageName, R.layout.widget_clayget)

            // Open app intent (header / settings / empty state)
            val configIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
            }
            val configPendingIntent = PendingIntent.getActivity(
                context,
                appWidgetId,
                configIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_btn_settings, configPendingIntent)
            views.setOnClickPendingIntent(R.id.widget_empty_view, configPendingIntent)

            // Refresh button intent
            val refreshIntent = Intent(context, ClayGetWidgetProvider::class.java).apply {
                action = ACTION_REFRESH
            }
            val refreshPendingIntent = PendingIntent.getBroadcast(
                context,
                appWidgetId + 1000,
                refreshIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_btn_refresh, refreshPendingIntent)

            // Subtitle: status / last update time
            val statusText = when {
                prefs.isRefreshing -> context.getString(R.string.widget_syncing)
                !prefs.lastError.isNullOrBlank() -> prefs.lastError!!
                prefs.lastUpdatedMillis > 0L -> {
                    val time = SimpleDateFormat("HH:mm", Locale.getDefault())
                        .format(Date(prefs.lastUpdatedMillis))
                    context.getString(R.string.widget_updated_at, time)
                }
                prefs.token.isBlank() -> context.getString(R.string.widget_not_configured)
                else -> context.getString(R.string.widget_tap_refresh)
            }
            views.setTextViewText(R.id.widget_subtitle, statusText)
            views.setTextColor(
                R.id.widget_subtitle,
                context.getColor(
                    if (!prefs.lastError.isNullOrBlank() && !prefs.isRefreshing) {
                        R.color.gh_error
                    } else {
                        R.color.gh_text_secondary
                    }
                )
            )

            // Refresh icon / progress toggle
            views.setViewVisibility(
                R.id.widget_progress,
                if (prefs.isRefreshing) View.VISIBLE else View.GONE
            )
            views.setViewVisibility(
                R.id.widget_btn_refresh,
                if (prefs.isRefreshing) View.GONE else View.VISIBLE
            )

            // Empty message
            val emptyMessage = when {
                prefs.token.isBlank() -> context.getString(R.string.widget_empty_no_token)
                prefs.selectedRepos.isEmpty() -> context.getString(R.string.widget_empty_no_repos)
                else -> context.getString(R.string.widget_empty_loading)
            }
            views.setTextViewText(R.id.widget_empty_text, emptyMessage)

            // RemoteViews adapter for scrollable repo list
            val serviceIntent = Intent(context, ClayGetWidgetService::class.java).apply {
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                data = Uri.parse(toUri(Intent.URI_INTENT_SCHEME))
            }
            @Suppress("DEPRECATION")
            views.setRemoteAdapter(R.id.widget_repo_list, serviceIntent)
            views.setEmptyView(R.id.widget_repo_list, R.id.widget_empty_view)

            // Click template for opening individual GitHub repos
            val viewRepoTemplate = Intent(Intent.ACTION_VIEW).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            val viewRepoPendingIntent = PendingIntent.getActivity(
                context,
                appWidgetId + 2000,
                viewRepoTemplate,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
            )
            views.setPendingIntentTemplate(R.id.widget_repo_list, viewRepoPendingIntent)

            appWidgetManager.updateAppWidget(appWidgetId, views)
        }
    }
}
