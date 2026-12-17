package com.example.data.remote

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class ResolvedApkTarget(
    val downloadUrl: String,
    val label: String,
    val isDirectApk: Boolean
)

object GitHubReleaseResolver {

    /**
     * Extracts (owner, repo) from inputs like:
     * - "octocat/apex-rush"
     * - "https://github.com/octocat/apex-rush"
     * - "https://github.com/octocat/apex-rush/releases"
     */
    fun parseOwnerAndRepo(rawInput: String): Pair<String, String>? {
        val trimmed = rawInput.trim().removeSuffix("/")
        if (trimmed.isEmpty()) return null

        // Direct .apk or release download asset URL should be used as-is, not treated as repo root
        if (trimmed.endsWith(".apk", ignoreCase = true) || trimmed.contains("/releases/download/")) {
            return null
        }

        val cleaned = trimmed
            .removePrefix("https://")
            .removePrefix("http://")
            .removePrefix("github.com/")

        val parts = cleaned.split("/").filter { it.isNotBlank() }
        if (parts.size < 2) return null
        val owner = parts[0]
        val repo = parts[1].removeSuffix(".git")
        if (owner.contains(" ") || repo.contains(" ")) return null
        return owner to repo
    }

    suspend fun resolveApkUrl(rawInput: String): Result<ResolvedApkTarget> = withContext(Dispatchers.IO) {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("Enter a GitHub repo (owner/repo) or direct APK URL."))
        }

        // If user pasted a direct .apk URL (or non-repo URL), return it directly
        if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
            if (trimmed.endsWith(".apk", ignoreCase = true) || trimmed.contains("/releases/download/")) {
                val fileName = trimmed.substringAfterLast('/').ifBlank { "release.apk" }
                return@withContext Result.success(
                    ResolvedApkTarget(
                        downloadUrl = trimmed,
                        label = fileName,
                        isDirectApk = true
                    )
                )
            }
        }

        val ownerRepo = parseOwnerAndRepo(trimmed)
            ?: return@withContext Result.failure(
                IllegalArgumentException("Use owner/repo format (e.g. user/apex-rush) or paste a direct .apk URL.")
            )

        val apiUrl = "https://api.github.com/repos/${ownerRepo.first}/${ownerRepo.second}/releases/latest"
        var conn: HttpURLConnection? = null
        try {
            conn = (URL(apiUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 8000
                readTimeout = 8000
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "ApexRush-Android")
            }

            val code = conn.responseCode
            if (code == 404) {
                return@withContext Result.failure(
                    IllegalStateException("No published GitHub release found for ${ownerRepo.first}/${ownerRepo.second}.")
                )
            }
            if (code !in 200..299) {
                return@withContext Result.failure(
                    IllegalStateException("GitHub API returned HTTP $code.")
                )
            }

            val body = conn.inputStream.bufferedReader().use { it.readText() }
            val json = JSONObject(body)
            val tagName = json.optString("tag_name", "latest")
            val releaseUrl = json.optString("html_url", "https://github.com/${ownerRepo.first}/${ownerRepo.second}/releases")
            val assets = json.optJSONArray("assets")

            if (assets != null) {
                for (i in 0 until assets.length()) {
                    val asset = assets.getJSONObject(i)
                    val assetName = asset.optString("name", "")
                    val downloadUrl = asset.optString("browser_download_url", "")
                    if (assetName.endsWith(".apk", ignoreCase = true) && downloadUrl.isNotBlank()) {
                        return@withContext Result.success(
                            ResolvedApkTarget(
                                downloadUrl = downloadUrl,
                                label = "$tagName • $assetName",
                                isDirectApk = true
                            )
                        )
                    }
                }
            }

            // Fallback to release page URL if release exists without an .apk asset attached yet
            Result.success(
                ResolvedApkTarget(
                    downloadUrl = releaseUrl,
                    label = "$tagName (Release page — attach .apk asset for direct download)",
                    isDirectApk = false
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            conn?.disconnect()
        }
    }
}
