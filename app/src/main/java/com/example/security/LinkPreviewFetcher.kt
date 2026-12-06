package com.example.security

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.net.InetAddress
import java.net.URI
import java.net.URL
import java.net.URLEncoder
import org.json.JSONObject
import javax.net.ssl.HttpsURLConnection

data class LinkPreview(
    val url: String,
    val platform: String,
    val title: String?,
    val description: String?,
    val status: String
)

/** Reads a bounded amount of public HTTPS HTML metadata only. */
object LinkPreviewFetcher {
    private val urlRegex = Regex("""https://[^\s<>"']+""", RegexOption.IGNORE_CASE)
    private const val MAX_LINKS = 3
    private const val MAX_HTML_BYTES = 512 * 1024

    suspend fun buildPromptContext(message: String, security: SecurityShieldManager): String =
        withContext(Dispatchers.IO) {
            val urls = urlRegex.findAll(message)
                .map { it.value.trimEnd('.', ',', ';', ')', ']', '!', '?') }
                .filter { security.isSafeExternalUrl(it) }
                .distinct()
                .take(MAX_LINKS)
                .toList()
            if (urls.isEmpty()) return@withContext ""

            urls.joinToString(separator = "\n\n", prefix = "\n\n[PUBLIC LINK METADATA]\n") { url ->
                val preview = fetchOne(url, security)
                buildString {
                    append("URL: ").append(preview.url).append('\n')
                    append("Platform: ").append(preview.platform).append('\n')
                    preview.title?.let { append("Title: ").append(it).append('\n') }
                    preview.description?.let { append("Description: ").append(it).append('\n') }
                    append("Retrieval: ").append(preview.status)
                }
            }.take(9000)
        }

    private fun fetchOne(url: String, security: SecurityShieldManager): LinkPreview {
        val initial = runCatching { URI(url) }.getOrNull()
            ?: return LinkPreview(url, "Web", null, null, "Invalid URL")
        val platform = identifyPlatform(initial.host.orEmpty())
        if (!security.isSafeExternalUrl(url)) {
            return LinkPreview(url, platform, null, null, "HTTPS policy rejected this URL")
        }

        // Official public oEmbed endpoints provide useful metadata for supported platforms.
        // No login, private API, media download, or access-control bypass is attempted.
        fetchOEmbed(url, platform)?.let { metadata ->
            return LinkPreview(
                url = url,
                platform = platform,
                title = metadata.first,
                description = metadata.second?.let { "Creator: " + it },
                status = "Public oEmbed metadata retrieved; media itself was not downloaded"
            )
        }

        var current = initial
        for (redirect in 0..3) {
            val host = current.host
                ?: return LinkPreview(url, platform, null, null, "Missing host")
            if (!isPublicHost(host)) {
                return LinkPreview(url, platform, null, null, "Host is not a public internet address")
            }
            val connection = runCatching {
                URL(current.toString()).openConnection() as HttpsURLConnection
            }.getOrNull() ?: return LinkPreview(url, platform, null, null, "Could not open HTTPS connection")

            try {
                connection.connectTimeout = 4500
                connection.readTimeout = 4500
                connection.instanceFollowRedirects = false
                connection.setRequestProperty("User-Agent", "IraqiAI-LinkPreview/1.0")
                connection.setRequestProperty("Accept", "text/html,application/xhtml+xml")
                connection.setRequestProperty("Range", "bytes=0-524287")

                val code = connection.responseCode
                if (code in listOf(301, 302, 303, 307, 308)) {
                    val location = connection.getHeaderField("Location")
                        ?: return LinkPreview(url, platform, null, null, "Redirect without destination")
                    val next = runCatching { current.resolve(location) }.getOrNull()
                        ?: return LinkPreview(url, platform, null, null, "Invalid redirect")
                    if (!next.scheme.equals("https", true) || next.userInfo != null) {
                        return LinkPreview(url, platform, null, null, "Redirect rejected by HTTPS policy")
                    }
                    current = next
                    continue
                }
                if (code !in 200..299) {
                    return LinkPreview(url, platform, null, null, "HTTP $code; page may require login or app access")
                }
                val contentType = connection.contentType.orEmpty().lowercase()
                if (!contentType.contains("text/html") && !contentType.contains("application/xhtml")) {
                    return LinkPreview(url, platform, null, null, "Link does not expose readable HTML")
                }

                val html = connection.inputStream.use { input ->
                    val output = ByteArrayOutputStream()
                    val buffer = ByteArray(8192)
                    var total = 0
                    while (true) {
                        val count = input.read(buffer)
                        if (count <= 0 || total >= MAX_HTML_BYTES) break
                        val accepted = minOf(count, MAX_HTML_BYTES - total)
                        output.write(buffer, 0, accepted)
                        total += accepted
                    }
                    output.toString(Charsets.UTF_8.name())
                }
                val title = extractMeta(html, listOf("og:title", "twitter:title"))
                    ?: Regex("""<title[^>]*>(.*?)</title>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
                        .find(html)?.groupValues?.getOrNull(1)?.let(::cleanText)
                val description = extractMeta(html, listOf("og:description", "description", "twitter:description"))
                return LinkPreview(
                    current.toString(), platform, title?.take(300), description?.take(1200),
                    if (title != null || description != null)
                        "Public metadata retrieved; media itself was not downloaded"
                    else "Page loaded but exposed no usable metadata"
                )
            } catch (_: Exception) {
                return LinkPreview(url, platform, null, null, "Could not read public metadata; platform may restrict automated access")
            } finally {
                connection.disconnect()
            }
        }
        return LinkPreview(url, platform, null, null, "Too many redirects")
    }

    private fun isPublicHost(host: String): Boolean {
        if (host.equals("localhost", true) || host.endsWith(".localhost", true) ||
            host.endsWith(".local", true) || host.endsWith(".internal", true)
        ) return false
        return runCatching {
            val addresses = InetAddress.getAllByName(host)
            addresses.isNotEmpty() && addresses.none {
                it.isAnyLocalAddress || it.isLoopbackAddress || it.isLinkLocalAddress ||
                    it.isSiteLocalAddress || it.isMulticastAddress
            }
        }.getOrDefault(false)
    }

    private fun fetchOEmbed(url: String, platform: String): Pair<String?, String?>? {
        val endpointBase = when (platform) {
            "YouTube" -> "https://www.youtube.com/oembed?url="
            "TikTok" -> "https://www.tiktok.com/oembed?url="
            else -> return null
        }
        val endpoint = endpointBase + URLEncoder.encode(url, Charsets.UTF_8.name()) +
            if (platform == "YouTube") "&format=json" else ""
        val connection = runCatching {
            URL(endpoint).openConnection() as HttpsURLConnection
        }.getOrNull() ?: return null
        return try {
            connection.connectTimeout = 4000
            connection.readTimeout = 4000
            connection.instanceFollowRedirects = false
            connection.setRequestProperty("Accept", "application/json")
            connection.setRequestProperty("User-Agent", "IraqiAI-LinkPreview/1.0")
            if (connection.responseCode !in 200..299) return null
            val body = connection.inputStream.bufferedReader().use { it.readText().take(64 * 1024) }
            val json = JSONObject(body)
            val title = json.optString("title").takeIf { it.isNotBlank() && it != "null" }
            val author = json.optString("author_name").takeIf { it.isNotBlank() && it != "null" }
            if (title == null && author == null) null else title to author
        } catch (_: Exception) {
            null
        } finally {
            connection.disconnect()
        }
    }

    private fun identifyPlatform(host: String): String {
        val value = host.lowercase()
        return when {
            value.contains("youtube.") || value == "youtu.be" -> "YouTube"
            value.contains("tiktok.") -> "TikTok"
            value.contains("instagram.") -> "Instagram"
            value.contains("facebook.") || value == "fb.watch" -> "Facebook"
            value.contains("x.com") || value.contains("twitter.") -> "X / Twitter"
            else -> "Web"
        }
    }

    private fun extractMeta(html: String, keys: List<String>): String? {
        for (key in keys) {
            val escaped = Regex.escape(key)
            val patterns = listOf(
                Regex("""<meta[^>]+(?:property|name)=["']$escaped["'][^>]+content=["']([^"']*)["'][^>]*>""", RegexOption.IGNORE_CASE),
                Regex("""<meta[^>]+content=["']([^"']*)["'][^>]+(?:property|name)=["']$escaped["'][^>]*>""", RegexOption.IGNORE_CASE)
            )
            for (pattern in patterns) {
                val value = pattern.find(html)?.groupValues?.getOrNull(1)?.let(::cleanText)
                if (!value.isNullOrBlank()) return value
            }
        }
        return null
    }

    private fun cleanText(raw: String): String = raw
        .replace(Regex("<[^>]+>"), " ")
        .replace("&amp;", "&")
        .replace("&quot;", "\"")
        .replace("&#39;", "'")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&nbsp;", " ")
        .replace(Regex("\\s+"), " ")
        .trim()
}
