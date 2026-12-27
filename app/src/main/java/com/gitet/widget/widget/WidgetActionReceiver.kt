package com.gitet.widget.widget

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.Uri
import com.gitet.widget.data.PrefsStore
import com.gitet.widget.work.SyncWorker

class WidgetActionReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            ACTION_REFRESH -> {
                val prefs = PrefsStore(context)
                prefs.isRefreshing = true
                GitetWidgetProvider.updateAllWidgets(context)
                SyncWorker.triggerImmediateSync(context)
            }
            ACTION_OPEN_REPO -> {
                val rawUrl = intent.getStringExtra(EXTRA_REPO_URL) ?: return
                val uri = Uri.parse(rawUrl)
                if (uri.scheme != "https" || uri.host != "github.com") return
                val viewIntent = Intent(Intent.ACTION_VIEW, uri).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                runCatching { context.startActivity(viewIntent) }
            }
        }
    }

    companion object {
        const val ACTION_REFRESH = "com.gitet.widget.ACTION_REFRESH"
        const val ACTION_OPEN_REPO = "com.gitet.widget.ACTION_OPEN_REPO"
        const val EXTRA_REPO_URL = "com.gitet.widget.EXTRA_REPO_URL"
    }
}
