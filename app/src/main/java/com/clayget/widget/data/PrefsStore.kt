package com.clayget.widget.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

class PrefsStore(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    var token: String
        get() = prefs.getString(KEY_TOKEN, "") ?: ""
        set(value) {
            prefs.edit().putString(KEY_TOKEN, value.trim()).apply()
        }

    var selectedRepos: Set<String>
        get() = prefs.getStringSet(KEY_SELECTED_REPOS, emptySet())?.toSet() ?: emptySet()
        set(value) {
            prefs.edit().putStringSet(KEY_SELECTED_REPOS, value.toSet()).apply()
        }

    var refreshIntervalMinutes: Long
        get() = prefs.getLong(KEY_REFRESH_INTERVAL, 30L)
        set(value) {
            prefs.edit().putLong(KEY_REFRESH_INTERVAL, value.coerceAtLeast(15L)).apply()
        }

    var lastUpdatedMillis: Long
        get() = prefs.getLong(KEY_LAST_UPDATED, 0L)
        set(value) {
            prefs.edit().putLong(KEY_LAST_UPDATED, value).apply()
        }

    var lastError: String?
        get() = prefs.getString(KEY_LAST_ERROR, null)
        set(value) {
            prefs.edit().putString(KEY_LAST_ERROR, value).apply()
        }

    var isRefreshing: Boolean
        get() = prefs.getBoolean(KEY_IS_REFRESHING, false)
        set(value) {
            prefs.edit().putBoolean(KEY_IS_REFRESHING, value).apply()
        }

    fun saveCachedStats(stats: List<RepoStats>) {
        val array = JSONArray()
        for (item in stats) {
            val obj = JSONObject().apply {
                put("fullName", item.fullName)
                put("owner", item.owner)
                put("name", item.name)
                put("stars", item.stars)
                put("openIssues", item.openIssues)
                put("openPullRequests", item.openPullRequests)
                put("isPrivate", item.isPrivate)
                put("url", item.url)
            }
            array.put(obj)
        }
        prefs.edit().putString(KEY_CACHED_STATS, array.toString()).apply()
    }

    fun getCachedStats(): List<RepoStats> {
        val raw = prefs.getString(KEY_CACHED_STATS, null) ?: return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList(array.length()) {
                for (i in 0 until array.length()) {
                    val obj = array.getJSONObject(i)
                    add(
                        RepoStats(
                            fullName = obj.getString("fullName"),
                            owner = obj.getString("owner"),
                            name = obj.getString("name"),
                            stars = obj.optInt("stars", 0),
                            openIssues = obj.optInt("openIssues", 0),
                            openPullRequests = obj.optInt("openPullRequests", 0),
                            isPrivate = obj.optBoolean("isPrivate", false),
                            url = obj.optString("url", "https://github.com/${obj.getString("fullName")}")
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    fun saveAvailableRepos(repos: List<RepoSummary>) {
        val array = JSONArray()
        for (item in repos) {
            val obj = JSONObject().apply {
                put("fullName", item.fullName)
                put("owner", item.owner)
                put("name", item.name)
                put("stars", item.stars)
                put("isPrivate", item.isPrivate)
                put("url", item.url)
            }
            array.put(obj)
        }
        prefs.edit().putString(KEY_AVAILABLE_REPOS, array.toString()).apply()
    }

    fun getAvailableRepos(): List<RepoSummary> {
        val raw = prefs.getString(KEY_AVAILABLE_REPOS, null) ?: return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList(array.length()) {
                for (i in 0 until array.length()) {
                    val obj = array.getJSONObject(i)
                    add(
                        RepoSummary(
                            fullName = obj.getString("fullName"),
                            owner = obj.getString("owner"),
                            name = obj.getString("name"),
                            stars = obj.optInt("stars", 0),
                            isPrivate = obj.optBoolean("isPrivate", false),
                            url = obj.optString("url", "https://github.com/${obj.getString("fullName")}")
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    companion object {
        private const val PREFS_NAME = "clayget_prefs"
        private const val KEY_TOKEN = "github_token"
        private const val KEY_SELECTED_REPOS = "selected_repos"
        private const val KEY_REFRESH_INTERVAL = "refresh_interval_minutes"
        private const val KEY_LAST_UPDATED = "last_updated_millis"
        private const val KEY_LAST_ERROR = "last_error"
        private const val KEY_IS_REFRESHING = "is_refreshing"
        private const val KEY_CACHED_STATS = "cached_stats_json"
        private const val KEY_AVAILABLE_REPOS = "available_repos_json"
    }
}
