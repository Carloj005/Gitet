package com.clayget.widget.widget

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.RemoteViews
import android.widget.RemoteViewsService
import com.clayget.widget.R
import com.clayget.widget.data.PrefsStore
import com.clayget.widget.data.RepoStats
import java.util.Locale

class ClayGetWidgetService : RemoteViewsService() {
    override fun onGetViewFactory(intent: Intent): RemoteViewsFactory {
        return ClayGetRepoListFactory(applicationContext)
    }
}

private class ClayGetRepoListFactory(
    private val context: Context
) : RemoteViewsService.RemoteViewsFactory {

    private var items: List<RepoStats> = emptyList()

    override fun onCreate() {
        loadItems()
    }

    override fun onDataSetChanged() {
        loadItems()
    }

    private fun loadItems() {
        val prefs = PrefsStore(context)
        val selected = prefs.selectedRepos
        items = prefs.getCachedStats()
            .filter { selected.isEmpty() || it.fullName in selected }
            .sortedBy { it.fullName.lowercase(Locale.ROOT) }
    }

    override fun onDestroy() {
        items = emptyList()
    }

    override fun getCount(): Int = items.size

    override fun getViewAt(position: Int): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_repo_item)
        if (position !in items.indices) return views

        val item = items[position]
        views.setTextViewText(R.id.repo_name, item.name)
        views.setTextViewText(R.id.repo_owner, item.owner)
        views.setTextViewText(R.id.repo_issues_count, formatCount(item.openIssues))
        views.setTextViewText(R.id.repo_prs_count, formatCount(item.openPullRequests))
        views.setTextViewText(R.id.repo_stars_count, formatCount(item.stars))

        // Highlight badges slightly when issues/PRs exist
        views.setInt(
            R.id.badge_issues,
            "setBackgroundResource",
            if (item.openIssues > 0) R.drawable.bg_badge_issue_active else R.drawable.bg_badge_muted
        )
        views.setInt(
            R.id.badge_prs,
            "setBackgroundResource",
            if (item.openPullRequests > 0) R.drawable.bg_badge_pr_active else R.drawable.bg_badge_muted
        )

        val fillInIntent = Intent().apply {
            data = Uri.parse(item.url)
        }
        views.setOnClickFillInIntent(R.id.repo_item_root, fillInIntent)

        return views
    }

    override fun getLoadingView(): RemoteViews? = null

    override fun getViewTypeCount(): Int = 1

    override fun getItemId(position: Int): Long = items.getOrNull(position)?.fullName?.hashCode()?.toLong() ?: position.toLong()

    override fun hasStableIds(): Boolean = true

    private fun formatCount(value: Int): String = when {
        value >= 1_000_000 -> String.format(Locale.US, "%.1fM", value / 1_000_000f)
        value >= 10_000 -> String.format(Locale.US, "%dk", value / 1_000)
        value >= 1_000 -> String.format(Locale.US, "%.1fk", value / 1_000f)
        else -> value.toString()
    }
}
