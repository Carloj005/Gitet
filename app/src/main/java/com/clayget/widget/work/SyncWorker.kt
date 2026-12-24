package com.clayget.widget.work

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.clayget.widget.data.ApiResult
import com.clayget.widget.data.GitHubApiClient
import com.clayget.widget.data.PrefsStore
import com.clayget.widget.widget.ClayGetWidgetProvider
import java.util.concurrent.TimeUnit

class SyncWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val prefs = PrefsStore(applicationContext)
        val token = prefs.token
        val selected = prefs.selectedRepos.toList()

        if (token.isBlank() || selected.isEmpty()) {
            prefs.isRefreshing = false
            prefs.lastError = null
            ClayGetWidgetProvider.updateAllWidgets(applicationContext)
            return Result.success()
        }

        prefs.isRefreshing = true
        ClayGetWidgetProvider.updateAllWidgets(applicationContext)

        return when (val res = GitHubApiClient.fetchRepoStats(token, selected)) {
            is ApiResult.Success -> {
                prefs.saveCachedStats(res.data)
                prefs.lastUpdatedMillis = System.currentTimeMillis()
                prefs.lastError = null
                prefs.isRefreshing = false
                ClayGetWidgetProvider.updateAllWidgets(applicationContext)
                Result.success()
            }
            is ApiResult.Error -> {
                prefs.lastError = res.message
                prefs.isRefreshing = false
                ClayGetWidgetProvider.updateAllWidgets(applicationContext)
                Result.retry()
            }
        }
    }

    companion object {
        private const val PERIODIC_WORK_NAME = "clayget_periodic_sync"
        private const val IMMEDIATE_WORK_NAME = "clayget_immediate_sync"

        fun schedulePeriodic(context: Context, intervalMinutes: Long) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()

            val request = PeriodicWorkRequestBuilder<SyncWorker>(
                intervalMinutes.coerceAtLeast(15L),
                TimeUnit.MINUTES
            )
                .setConstraints(constraints)
                .build()

            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                PERIODIC_WORK_NAME,
                ExistingPeriodicWorkPolicy.UPDATE,
                request
            )
        }

        fun cancelPeriodic(context: Context) {
            WorkManager.getInstance(context).cancelUniqueWork(PERIODIC_WORK_NAME)
        }

        fun triggerImmediateSync(context: Context) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()

            val request = OneTimeWorkRequestBuilder<SyncWorker>()
                .setConstraints(constraints)
                .build()

            WorkManager.getInstance(context).enqueueUniqueWork(
                IMMEDIATE_WORK_NAME,
                ExistingWorkPolicy.REPLACE,
                request
            )
        }
    }
}
