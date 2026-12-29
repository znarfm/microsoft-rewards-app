package com.znarfm.bing.utils

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.znarfm.bing.BuildConfig
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object UpdateChecker {

    private const val GITHUB_LATEST_RELEASE_URL =
        "https://api.github.com/repos/znarfm/microsoft-rewards-app/releases/latest"
    private const val GITHUB_RELEASES_LIST_URL =
        "https://api.github.com/repos/znarfm/microsoft-rewards-app/releases?per_page=30"
    private const val USER_AGENT = "com.znarfm.bing"
    private const val TIMEOUT_MS = 10_000
    private const val BUFFER_SIZE = 8192
    private const val MAX_JSON_DEPTH = 64

    private val FULL_CHANGELOG_REGEX = Regex("""^\s*\*\*Full Changelog\*\*\s*:.*$""", RegexOption.IGNORE_CASE)
    private val WHATS_CHANGED_HEADER_REGEX = Regex("""^\s*#{1,3}\s*What's Changed\s*$""", RegexOption.IGNORE_CASE)
    private val PR_BULLET_REGEX = Regex(
        """^(\s*[-*]\s+)(.+?)(?:\s+by\s+@\S+)?\s+in\s+(https://github\.com/[^\s)]+/pull/(\d+))\s*$"""
    )

    data class ReleaseNotesEntry(
        val tagName: String,
        val body: String
    )

    data class ReleaseInfo(
        val tagName: String,
        val versionName: String,
        val releaseNotes: String,
        val htmlUrl: String,
        val downloadUrl: String,
        val assetName: String,
        val changelogEntries: List<ReleaseNotesEntry> = emptyList()
    )

    fun isTrustedHttpsUrl(urlStr: String): Boolean {
        return try {
            val url = URL(urlStr.trim())
            if (!url.protocol.equals("https", ignoreCase = true)) return false
            val host = url.host.lowercase()
            host == "github.com" ||
                host == "api.github.com" ||
                host == "githubusercontent.com" ||
                host.endsWith(".githubusercontent.com")
        } catch (_: Throwable) {
            false
        }
    }

    fun resolveRedirectUrl(baseUrl: String, location: String): String? {
        val trimmed = location.trim()
        if (trimmed.isEmpty()) return null
        return try {
            URL(URL(baseUrl), trimmed).toString()
        } catch (_: Throwable) {
            null
        }
    }

    fun compareVersions(left: String, right: String): Int {
        val leftParts = parseVersionParts(left)
        val rightParts = parseVersionParts(right)
        val maxLen = maxOf(leftParts.size, rightParts.size)
        for (i in 0 until maxLen) {
            val l = leftParts.getOrElse(i) { 0 }
            val r = rightParts.getOrElse(i) { 0 }
            if (l != r) return l.compareTo(r)
        }
        return 0
    }

    fun isNewerVersion(currentVersion: String, latestTagOrVersion: String): Boolean =
        compareVersions(latestTagOrVersion, currentVersion) > 0

    private fun parseVersionParts(versionStr: String): List<Int> {
        val clean = versionStr.trim()
            .removePrefix("v")
            .removePrefix("V")
            .substringBefore("-")
            .substringBefore("+")

        return clean.split(".")
            .mapNotNull { it.toIntOrNull() }
    }

    fun cleanupReleaseNotes(rawBody: String): String {
        if (rawBody.isBlank()) return ""
        val cleanedLines = rawBody
            .replace("\r\n", "\n")
            .replace("\r", "\n")
            .lines()
            .mapNotNull { line ->
                when {
                    FULL_CHANGELOG_REGEX.matches(line) -> null
                    WHATS_CHANGED_HEADER_REGEX.matches(line) -> null
                    else -> {
                        val prMatch = PR_BULLET_REGEX.matchEntire(line)
                        if (prMatch != null) {
                            val bullet = prMatch.groupValues[1]
                            val desc = prMatch.groupValues[2].trim()
                            val url = prMatch.groupValues[3]
                            val prNum = prMatch.groupValues[4]
                            "$bullet$desc ([#$prNum]($url))"
                        } else {
                            line.trimEnd()
                        }
                    }
                }
            }

        val result = mutableListOf<String>()
        var lastWasBlank = true
        for (line in cleanedLines) {
            val isBlank = line.isBlank()
            if (isBlank && lastWasBlank) continue
            result.add(line)
            lastWasBlank = isBlank
        }
        while (result.isNotEmpty() && result.last().isBlank()) {
            result.removeAt(result.lastIndex)
        }
        return result.joinToString("\n")
    }

    fun selectBestApkAsset(assets: List<Pair<String, String>>, supportedAbis: List<String>): Pair<String, String>? {
        val apkAssets = assets.filter { it.first.endsWith(".apk", ignoreCase = true) }
        if (apkAssets.isEmpty()) return null

        for (abi in supportedAbis) {
            val match = apkAssets.firstOrNull { it.first.contains(abi, ignoreCase = true) }
            if (match != null) return match
        }

        val universal = apkAssets.firstOrNull { it.first.contains("universal", ignoreCase = true) }
        if (universal != null) return universal

        return apkAssets.firstOrNull()
    }

    private fun extractAssets(root: Map<*, *>): List<Pair<String, String>> {
        val assetsRaw = root["assets"] as? List<*> ?: emptyList<Any?>()
        return assetsRaw.mapNotNull { entry ->
            val obj = entry as? Map<*, *> ?: return@mapNotNull null
            val name = obj["name"] as? String
            val downloadUrl = obj["browser_download_url"] as? String
            if (!name.isNullOrBlank() && !downloadUrl.isNullOrBlank()) {
                Pair(name, downloadUrl)
            } else {
                null
            }
        }
    }

    fun parseLatestReleaseJson(jsonStr: String, currentVersion: String, supportedAbis: List<String>): ReleaseInfo? {
        val root = JsonParser(jsonStr).parseValue() as? Map<*, *> ?: return null
        val tagName = root["tag_name"] as? String ?: return null
        if (!isNewerVersion(currentVersion, tagName)) return null
        val htmlUrl = root["html_url"] as? String ?: ""
        val cleanedBody = cleanupReleaseNotes(root["body"] as? String ?: "")

        val selectedAsset = selectBestApkAsset(extractAssets(root), supportedAbis) ?: return null
        val versionName = tagName.removePrefix("v").removePrefix("V")

        return ReleaseInfo(
            tagName = tagName,
            versionName = versionName,
            releaseNotes = cleanedBody,
            htmlUrl = htmlUrl,
            downloadUrl = selectedAsset.second,
            assetName = selectedAsset.first,
            changelogEntries = listOf(ReleaseNotesEntry(tagName = tagName, body = cleanedBody))
        )
    }

    fun parseReleasesListJson(jsonStr: String, currentVersion: String, supportedAbis: List<String>): ReleaseInfo? {
        val items = JsonParser(jsonStr).parseValue() as? List<*> ?: return null
        val qualifying = items.mapNotNull { item ->
            val obj = item as? Map<*, *> ?: return@mapNotNull null
            val isDraft = obj["draft"] as? Boolean ?: false
            val isPrerelease = obj["prerelease"] as? Boolean ?: false
            val tagName = (obj["tag_name"] as? String)?.trim().orEmpty()
            if (isDraft || isPrerelease || tagName.isEmpty()) return@mapNotNull null
            if (!isNewerVersion(currentVersion, tagName)) return@mapNotNull null
            obj
        }.sortedWith { a, b ->
            val aTag = a["tag_name"] as String
            val bTag = b["tag_name"] as String
            compareVersions(bTag, aTag)
        }

        if (qualifying.isEmpty()) return null

        val target = qualifying.firstOrNull { obj ->
            selectBestApkAsset(extractAssets(obj), supportedAbis) != null
        } ?: return null

        val targetTag = target["tag_name"] as String
        val selectedAsset = selectBestApkAsset(extractAssets(target), supportedAbis) ?: return null
        val htmlUrl = target["html_url"] as? String ?: ""
        val targetCleanedBody = cleanupReleaseNotes(target["body"] as? String ?: "")
        val versionName = targetTag.removePrefix("v").removePrefix("V")

        val changelogEntries = qualifying
            .filter { obj ->
                compareVersions(obj["tag_name"] as String, targetTag) <= 0
            }
            .map { obj ->
                ReleaseNotesEntry(
                    tagName = (obj["tag_name"] as String).trim(),
                    body = cleanupReleaseNotes(obj["body"] as? String ?: "")
                )
            }

        return ReleaseInfo(
            tagName = targetTag,
            versionName = versionName,
            releaseNotes = targetCleanedBody,
            htmlUrl = htmlUrl,
            downloadUrl = selectedAsset.second,
            assetName = selectedAsset.first,
            changelogEntries = changelogEntries
        )
    }

    private class JsonParser(private val input: String) {
        private var pos = 0
        private var depthExceeded = false

        fun parseValue(): Any? = parseValue(0)

        private fun parseValue(depth: Int): Any? {
            if (depthExceeded || depth > MAX_JSON_DEPTH) {
                depthExceeded = true
                return null
            }
            skipWhitespace()
            if (pos >= input.length) return null
            val result = when (input[pos]) {
                '{' -> parseObject(depth)
                '[' -> parseArray(depth)
                '"' -> parseString()
                't', 'f' -> parseBoolean()
                'n' -> parseNull()
                '-', in '0'..'9' -> parseNumber()
                else -> null
            }
            return if (depthExceeded) null else result
        }

        private fun parseObject(depth: Int): Map<String, Any?>? {
            if (input[pos] != '{') return null
            pos++
            val map = LinkedHashMap<String, Any?>()
            skipWhitespace()
            if (pos < input.length && input[pos] == '}') {
                pos++
                return map
            }
            while (pos < input.length) {
                skipWhitespace()
                if (pos >= input.length || input[pos] != '"') return null
                val key = parseString() ?: return null
                skipWhitespace()
                if (pos >= input.length || input[pos] != ':') return null
                pos++
                val value = parseValue(depth + 1)
                if (depthExceeded) return null
                map[key] = value
                skipWhitespace()
                if (pos >= input.length) return null
                when (input[pos]) {
                    ',' -> pos++

                    '}' -> {
                        pos++
                        return map
                    }

                    else -> return null
                }
            }
            return null
        }

        private fun parseArray(depth: Int): List<Any?>? {
            if (input[pos] != '[') return null
            pos++
            val list = ArrayList<Any?>()
            skipWhitespace()
            if (pos < input.length && input[pos] == ']') {
                pos++
                return list
            }
            while (pos < input.length) {
                list.add(parseValue(depth + 1))
                if (depthExceeded) return null
                skipWhitespace()
                if (pos >= input.length) return null
                when (input[pos]) {
                    ',' -> pos++

                    ']' -> {
                        pos++
                        return list
                    }

                    else -> return null
                }
            }
            return null
        }

        private fun parseString(): String? {
            if (pos >= input.length || input[pos] != '"') return null
            pos++
            val sb = StringBuilder()
            while (pos < input.length) {
                val c = input[pos++]
                when (c) {
                    '"' -> return sb.toString()

                    '\\' -> {
                        if (pos >= input.length) return null
                        when (val esc = input[pos++]) {
                            '"', '\\', '/' -> sb.append(esc)

                            'b' -> sb.append('\b')

                            'f' -> sb.append('\u000C')

                            'n' -> sb.append('\n')

                            'r' -> sb.append('\r')

                            't' -> sb.append('\t')

                            'u' -> {
                                if (pos + 4 <= input.length) {
                                    val code = input.substring(pos, pos + 4).toIntOrNull(16)
                                    if (code != null) {
                                        sb.append(code.toChar())
                                        pos += 4
                                    } else {
                                        sb.append('u')
                                    }
                                } else {
                                    return null
                                }
                            }

                            else -> sb.append(esc)
                        }
                    }

                    else -> sb.append(c)
                }
            }
            return null
        }

        private fun parseBoolean(): Boolean? = when {
            input.startsWith("true", pos) -> {
                pos += 4
                true
            }

            input.startsWith("false", pos) -> {
                pos += 5
                false
            }

            else -> null
        }

        private fun parseNull(): Any? {
            if (input.startsWith("null", pos)) {
                pos += 4
            }
            return null
        }

        private fun parseNumber(): Number? {
            val start = pos
            if (pos < input.length && input[pos] == '-') pos++
            while (pos < input.length && input[pos] in '0'..'9') pos++
            var isDouble = false
            if (pos < input.length && input[pos] == '.') {
                isDouble = true
                pos++
                while (pos < input.length && input[pos] in '0'..'9') pos++
            }
            if (pos < input.length && (input[pos] == 'e' || input[pos] == 'E')) {
                isDouble = true
                pos++
                if (pos < input.length && (input[pos] == '+' || input[pos] == '-')) pos++
                while (pos < input.length && input[pos] in '0'..'9') pos++
            }
            val raw = input.substring(start, pos)
            return if (isDouble) raw.toDoubleOrNull() else raw.toLongOrNull() ?: raw.toDoubleOrNull()
        }

        private fun skipWhitespace() {
            while (pos < input.length && input[pos].isWhitespace()) {
                pos++
            }
        }
    }

    private fun httpGet(urlStr: String): String {
        val url = URL(urlStr)
        val connection = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = TIMEOUT_MS
            readTimeout = TIMEOUT_MS
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("User-Agent", USER_AGENT)
            instanceFollowRedirects = true
        }
        return try {
            val responseCode = connection.responseCode
            if (responseCode !in 200..299) {
                val err = connection.errorStream?.bufferedReader()?.use { it.readText() }
                throw IllegalStateException("GitHub API HTTP $responseCode: $err")
            }
            connection.inputStream.bufferedReader().use { it.readText() }
        } finally {
            connection.disconnect()
        }
    }

    suspend fun fetchLatestRelease(currentVersion: String = BuildConfig.VERSION_NAME): Result<ReleaseInfo?> =
        withContext(Dispatchers.IO) {
            runCatching {
                val abis = Build.SUPPORTED_ABIS.toList()
                val listResult = runCatching {
                    val listJson = httpGet(GITHUB_RELEASES_LIST_URL)
                    parseReleasesListJson(listJson, currentVersion, abis)
                }
                if (listResult.isSuccess) {
                    listResult.getOrNull()
                } else {
                    val latestJson = httpGet(GITHUB_LATEST_RELEASE_URL)
                    parseLatestReleaseJson(latestJson, currentVersion, abis)
                }
            }
        }

    suspend fun downloadApk(context: Context, downloadUrl: String, onProgress: (Float) -> Unit): Result<File> =
        withContext(Dispatchers.IO) {
            runCatching {
                val updatesDir = File(context.cacheDir, "updates").apply {
                    if (!exists()) mkdirs()
                }
                val apkFile = File(updatesDir, "update.apk")
                if (apkFile.exists()) {
                    apkFile.delete()
                }

                var currentUrl = downloadUrl
                var connection: HttpURLConnection
                var redirects = 0
                val maxRedirects = 5

                while (true) {
                    if (!isTrustedHttpsUrl(currentUrl)) {
                        throw IllegalArgumentException("Refusing non-HTTPS download URL: $currentUrl")
                    }
                    val url = URL(currentUrl)
                    connection = (url.openConnection() as HttpURLConnection).apply {
                        connectTimeout = TIMEOUT_MS
                        readTimeout = TIMEOUT_MS
                        setRequestProperty("User-Agent", USER_AGENT)
                        instanceFollowRedirects = false
                    }

                    val code = connection.responseCode
                    if (code in 300..399) {
                        val location = connection.getHeaderField("Location")
                        connection.disconnect()
                        val resolvedUrl = location?.let { resolveRedirectUrl(currentUrl, it) }
                        if (resolvedUrl != null && redirects < maxRedirects) {
                            currentUrl = resolvedUrl
                            redirects++
                            continue
                        } else {
                            throw IllegalStateException("Too many redirects or missing location: $code")
                        }
                    }

                    if (code !in 200..299) {
                        connection.disconnect()
                        throw IllegalStateException("Download failed with HTTP $code")
                    }
                    break
                }

                try {
                    val contentLength = connection.contentLengthLong
                    val inputStream: InputStream = connection.inputStream
                    val outputStream = FileOutputStream(apkFile)

                    outputStream.use { out ->
                        inputStream.use { inp ->
                            val buffer = ByteArray(BUFFER_SIZE)
                            var bytesRead: Int
                            var totalRead = 0L

                            while (inp.read(buffer).also { bytesRead = it } != -1) {
                                out.write(buffer, 0, bytesRead)
                                totalRead += bytesRead
                                if (contentLength > 0L) {
                                    val progress = (totalRead.toFloat() / contentLength.toFloat()).coerceIn(0f, 1f)
                                    onProgress(progress)
                                }
                            }
                        }
                    }
                    apkFile
                } finally {
                    connection.disconnect()
                }
            }
        }

    fun installApk(context: Context, apkFile: File): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            if (!context.packageManager.canRequestPackageInstalls()) {
                val manageIntent = Intent(
                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:${context.packageName}")
                ).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(manageIntent)
                return false
            }
        }

        val contentUri: Uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            apkFile
        )

        val installIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(contentUri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }

        context.startActivity(installIntent)
        return true
    }
}
