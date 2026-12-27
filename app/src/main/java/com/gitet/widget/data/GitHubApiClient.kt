package com.gitet.widget.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL

object GitHubApiClient {
    private const val GRAPHQL_ENDPOINT = "https://api.github.com/graphql"
    private const val TIMEOUT_MS = 15_000

    suspend fun fetchUserRepositories(token: String): ApiResult<List<RepoSummary>> =
        withContext(Dispatchers.IO) {
            if (token.isBlank()) {
                return@withContext ApiResult.Error("Inserisci un Personal Access Token GitHub.")
            }

            val query = """
                query {
                  viewer {
                    repositories(
                      first: 100,
                      affiliations: [OWNER, COLLABORATOR, ORGANIZATION_MEMBER],
                      orderBy: { field: UPDATED_AT, direction: DESC }
                    ) {
                      nodes {
                        nameWithOwner
                        name
                        owner { login }
                        stargazerCount
                        isPrivate
                        url
                      }
                    }
                  }
                }
            """.trimIndent()

            val response = executeGraphQl(token, query)
            if (response is ApiResult.Error) return@withContext response

            val root = (response as ApiResult.Success).data
            val nodes = root.optJSONObject("data")
                ?.optJSONObject("viewer")
                ?.optJSONObject("repositories")
                ?.optJSONArray("nodes")

            if (nodes == null) {
                val msg = extractGraphQlError(root) ?: "Risposta GitHub non valida."
                return@withContext ApiResult.Error(msg)
            }

            val repos = buildList {
                for (i in 0 until nodes.length()) {
                    val node = nodes.optJSONObject(i) ?: continue
                    val fullName = node.optString("nameWithOwner")
                    if (fullName.isBlank()) continue
                    add(
                        RepoSummary(
                            fullName = fullName,
                            owner = node.optJSONObject("owner")?.optString("login")
                                ?: fullName.substringBefore('/'),
                            name = node.optString("name").ifBlank { fullName.substringAfter('/') },
                            stars = node.optInt("stargazerCount", 0),
                            isPrivate = node.optBoolean("isPrivate", false),
                            url = node.optString("url", "https://github.com/$fullName")
                        )
                    )
                }
            }
            ApiResult.Success(repos)
        }

    suspend fun fetchRepoStats(token: String, fullNames: List<String>): ApiResult<List<RepoStats>> =
        withContext(Dispatchers.IO) {
            if (token.isBlank()) {
                return@withContext ApiResult.Error("Token mancante")
            }
            val cleaned = fullNames
                .map { it.trim() }
                .filter {
                    val parts = it.split('/')
                    parts.size == 2 && parts[0].isNotBlank() && parts[1].isNotBlank()
                }
                .distinct()
                .sorted()
            if (cleaned.isEmpty()) {
                return@withContext ApiResult.Success(emptyList())
            }

            val queryBuilder = StringBuilder("query {\n")
            cleaned.forEachIndexed { index, fullName ->
                val owner = escapeGraphQlString(fullName.substringBefore('/'))
                val name = escapeGraphQlString(fullName.substringAfter('/'))
                queryBuilder.append(
                    """
                    r$index: repository(owner: "$owner", name: "$name") {
                      nameWithOwner
                      name
                      owner { login }
                      stargazerCount
                      isPrivate
                      url
                      issues(states: OPEN) { totalCount }
                      pullRequests(states: OPEN) { totalCount }
                    }
                    """.trimIndent()
                ).append('\n')
            }
            queryBuilder.append('}')

            val response = executeGraphQl(token, queryBuilder.toString())
            if (response is ApiResult.Error) return@withContext response

            val root = (response as ApiResult.Success).data
            val dataObj = root.optJSONObject("data")
            if (dataObj == null) {
                val msg = extractGraphQlError(root) ?: "Errore risposta GitHub"
                return@withContext ApiResult.Error(msg)
            }

            val stats = buildList {
                cleaned.forEachIndexed { index, fallbackName ->
                    val repoObj = dataObj.optJSONObject("r$index") ?: return@forEachIndexed
                    val fullName = repoObj.optString("nameWithOwner", fallbackName)
                    add(
                        RepoStats(
                            fullName = fullName,
                            owner = repoObj.optJSONObject("owner")?.optString("login")
                                ?: fullName.substringBefore('/'),
                            name = repoObj.optString("name").ifBlank { fullName.substringAfter('/') },
                            stars = repoObj.optInt("stargazerCount", 0),
                            openIssues = repoObj.optJSONObject("issues")?.optInt("totalCount", 0) ?: 0,
                            openPullRequests = repoObj.optJSONObject("pullRequests")?.optInt("totalCount", 0) ?: 0,
                            isPrivate = repoObj.optBoolean("isPrivate", false),
                            url = repoObj.optString("url", "https://github.com/$fullName")
                        )
                    )
                }
            }
            ApiResult.Success(stats)
        }

    private fun executeGraphQl(token: String, query: String): ApiResult<JSONObject> {
        var connection: HttpURLConnection? = null
        return try {
            val url = URL(GRAPHQL_ENDPOINT)
            connection = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = TIMEOUT_MS
                readTimeout = TIMEOUT_MS
                doOutput = true
                setRequestProperty("Authorization", "Bearer $token")
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "Gitet-Android/1.0")
            }

            val payload = JSONObject().put("query", query).toString()
            OutputStreamWriter(connection.outputStream, Charsets.UTF_8).use { writer ->
                writer.write(payload)
                writer.flush()
            }

            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val body = stream?.let {
                BufferedReader(InputStreamReader(it, Charsets.UTF_8)).use { reader -> reader.readText() }
            }.orEmpty()

            when (code) {
                in 200..299 -> {
                    val json = JSONObject(body)
                    if (!json.has("data") && json.has("errors")) {
                        ApiResult.Error(extractGraphQlError(json) ?: "Errore GraphQL GitHub.")
                    } else {
                        ApiResult.Success(json)
                    }
                }
                401 -> ApiResult.Error("Token GitHub non valido o scaduto (401).", retryable = false)
                403 -> ApiResult.Error("Accesso negato o rate limit superato (403).", retryable = false)
                else -> ApiResult.Error("Errore GitHub HTTP $code.")
            }
        } catch (e: Exception) {
            ApiResult.Error("Errore di rete: ${e.localizedMessage ?: "connessione fallita"}")
        } finally {
            connection?.disconnect()
        }
    }

    private fun extractGraphQlError(root: JSONObject): String? {
        val errors = root.optJSONArray("errors") ?: return null
        if (errors.length() == 0) return null
        return errors.optJSONObject(0)?.optString("message")?.takeIf { it.isNotBlank() }
    }

    private fun escapeGraphQlString(value: String): String {
        return value
            .replace("\\", "\\\\")
            .replace("\"", "\\\"")
            .replace("\n", "\\n")
            .replace("\r", "\\r")
            .replace("\t", "\\t")
    }
}
