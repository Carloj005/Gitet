package com.gitet.widget.data

data class RepoSummary(
    val fullName: String,
    val owner: String,
    val name: String,
    val stars: Int,
    val isPrivate: Boolean,
    val url: String
)

data class RepoStats(
    val fullName: String,
    val owner: String,
    val name: String,
    val stars: Int,
    val openIssues: Int,
    val openPullRequests: Int,
    val isPrivate: Boolean,
    val url: String
)

sealed class ApiResult<out T> {
    data class Success<T>(val data: T) : ApiResult<T>()
    data class Error(val message: String, val retryable: Boolean = true) : ApiResult<Nothing>()
}
