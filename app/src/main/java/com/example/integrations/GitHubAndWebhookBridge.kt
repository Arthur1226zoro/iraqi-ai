package com.example.integrations

import android.util.Base64
import com.example.model.GitHubRepoSummary
import com.example.model.IntegrationEndpoint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.net.InetAddress
import java.net.URI
import java.util.concurrent.TimeUnit

class GitHubAndWebhookBridge {
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .writeTimeout(25, TimeUnit.SECONDS)
        .build()

    private val jsonMedia = "application/json; charset=utf-8".toMediaType()

    suspend fun verifyGitHubToken(token: String): Result<String> = withContext(Dispatchers.IO) {
        try {
            val req = Request.Builder()
                .url("https://api.github.com/user")
                .header("Authorization", "Bearer ${token.trim()}")
                .header("Accept", "application/vnd.github+json")
                .header("X-GitHub-Api-Version", "2022-11-28")
                .get()
                .build()
            client.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    return@withContext Result.failure(IllegalStateException("GitHub HTTP ${resp.code}: ${extractMessage(body)}"))
                }
                val json = JSONObject(body)
                val login = json.optString("login", "unknown")
                val name = json.optString("name", login)
                Result.success("$name (@$login)")
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun listRepositories(token: String): Result<List<GitHubRepoSummary>> = withContext(Dispatchers.IO) {
        try {
            val req = Request.Builder()
                .url("https://api.github.com/user/repos?sort=updated&per_page=25")
                .header("Authorization", "Bearer ${token.trim()}")
                .header("Accept", "application/vnd.github+json")
                .header("X-GitHub-Api-Version", "2022-11-28")
                .get()
                .build()
            client.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    return@withContext Result.failure(IllegalStateException("GitHub HTTP ${resp.code}: ${extractMessage(body)}"))
                }
                val arr = JSONArray(body)
                val list = (0 until arr.length()).map { i ->
                    val obj = arr.getJSONObject(i)
                    GitHubRepoSummary(
                        fullName = obj.optString("full_name"),
                        isPrivate = obj.optBoolean("private"),
                        defaultBranch = obj.optString("default_branch", "main"),
                        description = obj.optString("description").takeIf { it != "null" }.orEmpty(),
                        htmlUrl = obj.optString("html_url")
                    )
                }
                Result.success(list)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun createRepository(
        token: String,
        name: String,
        description: String,
        isPrivate: Boolean
    ): Result<GitHubRepoSummary> = withContext(Dispatchers.IO) {
        try {
            val payload = JSONObject().apply {
                put("name", name.trim())
                put("description", description.trim())
                put("private", isPrivate)
                put("auto_init", true)
            }.toString()

            val req = Request.Builder()
                .url("https://api.github.com/user/repos")
                .header("Authorization", "Bearer ${token.trim()}")
                .header("Accept", "application/vnd.github+json")
                .header("X-GitHub-Api-Version", "2022-11-28")
                .post(payload.toRequestBody(jsonMedia))
                .build()

            client.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    return@withContext Result.failure(IllegalStateException("GitHub HTTP ${resp.code}: ${extractMessage(body)}"))
                }
                val obj = JSONObject(body)
                Result.success(
                    GitHubRepoSummary(
                        fullName = obj.optString("full_name"),
                        isPrivate = obj.optBoolean("private"),
                        defaultBranch = obj.optString("default_branch", "main"),
                        description = obj.optString("description").orEmpty(),
                        htmlUrl = obj.optString("html_url")
                    )
                )
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun upsertFile(
        token: String,
        ownerRepo: String,
        filePath: String,
        branch: String,
        commitMessage: String,
        fileContent: String
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            val cleanRepo = ownerRepo.trim().trim('/')
            val cleanPath = filePath.trim().trimStart('/')
            require(cleanRepo.contains("/")) { "Repository must be in owner/repo format" }
            require(cleanPath.isNotBlank() && !cleanPath.contains("..")) { "Invalid file path" }

            // 1. Check if file already exists to retrieve sha
            var existingSha: String? = null
            val getReq = Request.Builder()
                .url("https://api.github.com/repos/$cleanRepo/contents/$cleanPath?ref=$branch")
                .header("Authorization", "Bearer ${token.trim()}")
                .header("Accept", "application/vnd.github+json")
                .get()
                .build()
            client.newCall(getReq).execute().use { resp ->
                if (resp.isSuccessful) {
                    val obj = JSONObject(resp.body?.string().orEmpty())
                    existingSha = obj.optString("sha").takeIf { it.isNotBlank() }
                }
            }

            // 2. PUT create or update file
            val encoded = Base64.encodeToString(fileContent.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
            val payload = JSONObject().apply {
                put("message", commitMessage.ifBlank { "Update $cleanPath via Iraqi AI" })
                put("content", encoded)
                put("branch", branch.ifBlank { "main" })
                if (existingSha != null) {
                    put("sha", existingSha)
                }
            }.toString()

            val putReq = Request.Builder()
                .url("https://api.github.com/repos/$cleanRepo/contents/$cleanPath")
                .header("Authorization", "Bearer ${token.trim()}")
                .header("Accept", "application/vnd.github+json")
                .put(payload.toRequestBody(jsonMedia))
                .build()

            client.newCall(putReq).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    return@withContext Result.failure(IllegalStateException("GitHub HTTP ${resp.code}: ${extractMessage(body)}"))
                }
                val htmlUrl = JSONObject(body).optJSONObject("content")?.optString("html_url").orEmpty()
                Result.success(htmlUrl.ifBlank { "Committed $cleanPath to $cleanRepo ($branch)" })
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun executeEndpoint(
        endpoint: IntegrationEndpoint,
        bodyOverride: String? = null
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            val uri = URI(endpoint.url.trim())
            val scheme = uri.scheme?.lowercase().orEmpty()
            require(scheme == "https" || scheme == "http") { "Only http/https URLs are allowed" }
            val host = uri.host ?: throw IllegalArgumentException("Invalid host in URL")
            require(!isBlockedLocalOrPrivateHost(host)) { "Private, loopback, and metadata addresses are blocked for security" }

            val builder = Request.Builder().url(uri.toString())
            if (endpoint.headersJson.isNotBlank()) {
                val headersObj = JSONObject(endpoint.headersJson)
                headersObj.keys().forEach { key ->
                    builder.header(key, headersObj.optString(key))
                }
            }

            val method = endpoint.method.uppercase()
            val payload = bodyOverride ?: endpoint.defaultPayload
            when (method) {
                "GET" -> builder.get()
                "DELETE" -> builder.delete(if (payload.isNotBlank()) payload.toRequestBody(jsonMedia) else null)
                "PUT" -> builder.put(payload.toRequestBody(jsonMedia))
                else -> builder.post(payload.toRequestBody(jsonMedia))
            }

            client.newCall(builder.build()).execute().use { resp ->
                val respBody = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    return@withContext Result.failure(IllegalStateException("HTTP ${resp.code}: ${respBody.take(300)}"))
                }
                Result.success("HTTP ${resp.code}: ${respBody.take(600).ifBlank { "OK" }}")
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun isBlockedLocalOrPrivateHost(host: String): Boolean {
        val lower = host.lowercase()
        if (lower == "localhost" || lower.endsWith(".local") || lower == "169.254.169.254") return true
        return try {
            val addr = InetAddress.getByName(host)
            addr.isLoopbackAddress || addr.isLinkLocalAddress || addr.isSiteLocalAddress || addr.isAnyLocalAddress
        } catch (_: Exception) {
            false
        }
    }

    private fun extractMessage(raw: String): String = try {
        JSONObject(raw).optString("message", raw.take(160))
    } catch (_: Exception) {
        raw.take(160)
    }
}
