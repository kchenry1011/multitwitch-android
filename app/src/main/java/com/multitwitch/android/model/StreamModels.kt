package com.multitwitch.android.model

import android.net.Uri

enum class StreamPlatform {
    TWITCH,
    YOUTUBE
}

data class StreamSource(
    val platform: StreamPlatform,
    val sourceId: String,
    val initialTitle: String? = null
) {
    /** Canonical unique key stored in prefs and used to key WebViews (e.g. "twitch:shroud" or "yt:dQw4w9WgXcQ"). */
    val id: String
        get() = when (platform) {
            StreamPlatform.TWITCH -> "twitch:$sourceId"
            StreamPlatform.YOUTUBE -> "yt:$sourceId"
        }

    val defaultDisplayName: String
        get() = initialTitle?.takeIf { it.isNotBlank() } ?: when (platform) {
            StreamPlatform.TWITCH -> sourceId
            StreamPlatform.YOUTUBE -> "YouTube ($sourceId)"
        }
}

data class StreamItem(
    val id: String,
    val platform: StreamPlatform,
    val sourceId: String,
    val displayName: String,
    val isMuted: Boolean = true,
    val isReady: Boolean = false,
    val isOffline: Boolean = false
) {
    val isYouTube: Boolean get() = platform == StreamPlatform.YOUTUBE
    val isTwitch: Boolean get() = platform == StreamPlatform.TWITCH

    companion object {
        fun fromSource(source: StreamSource, isMuted: Boolean): StreamItem {
            return StreamItem(
                id = source.id,
                platform = source.platform,
                sourceId = source.sourceId,
                displayName = source.defaultDisplayName,
                isMuted = isMuted
            )
        }
    }
}

object ChannelParser {
    private val validTwitchChannelRegex = Regex("^[a-z0-9_]{1,25}$")
    private val validYouTubeIdRegex = Regex("^[a-zA-Z0-9_-]{11}$")
    private val urlInTextRegex = Regex("https?://[^\\s<>\"'()]+", RegexOption.IGNORE_CASE)
    private val ignoredTwitchSegments = setOf(
        "home", "index", "index.html", "index.php", "about", "faq", "videos", "clips", "popout", "embed"
    )

    /**
     * Parses free-form text, comma/space lists, Twitch usernames, multitwitch.tv / twitch.tv URLs,
     * YouTube watch/live/shorts/youtu.be URLs, or "yt:<videoId>" prefixes into ordered, deduplicated StreamSources.
     */
    fun parseSources(rawInput: String, fallbackTitle: String? = null): List<StreamSource> {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return emptyList()

        val results = LinkedHashMap<String, StreamSource>()
        val foundUrls = urlInTextRegex.findAll(trimmed).map { it.value }.toList()

        // Detect natural-language share prose around a URL (e.g., "Check this out https://youtu.be/...")
        // vs. an intentional multi-stream list (e.g., "https://twitch.tv/lirik @summit1g" or "shroud, https://youtu.be/...").
        val nonUrlRemainder = urlInTextRegex.replace(trimmed, " ").trim()
        val nonUrlWords = nonUrlRemainder.split(Regex("\\s+")).filter { it.isNotBlank() }
        val looksLikeShareProse = foundUrls.isNotEmpty() &&
            !trimmed.contains(',') &&
            !trimmed.contains(';') &&
            nonUrlWords.size >= 2 &&
            nonUrlWords.none {
                it.startsWith("@") ||
                    it.startsWith("yt:", ignoreCase = true) ||
                    it.startsWith("youtube:", ignoreCase = true) ||
                    it.startsWith("twitch:", ignoreCase = true)
            }

        if (looksLikeShareProse) {
            for (url in foundUrls) {
                extractFromToken(url, fallbackTitle).forEach { src ->
                    results.putIfAbsent(src.id, src)
                }
            }
            return results.values.toList()
        }

        val tokens = trimmed.split(Regex("[\\s,;]+")).filter { it.isNotBlank() }
        for (token in tokens) {
            extractFromToken(token, fallbackTitle).forEach { src ->
                results.putIfAbsent(src.id, src)
            }
        }

        return results.values.toList()
    }

    /**
     * Parses a persisted canonical ID ("twitch:shroud", "yt:dQw4w9WgXcQ") or legacy plain channel name ("shroud").
     */
    fun parseStoredId(stored: String): StreamSource? {
        val trimmed = stored.trim()
        if (trimmed.isEmpty()) return null
        return when {
            trimmed.startsWith("yt:", ignoreCase = true) -> {
                val vid = trimmed.substringAfter(":").trim()
                if (validYouTubeIdRegex.matches(vid)) StreamSource(StreamPlatform.YOUTUBE, vid) else null
            }
            trimmed.startsWith("youtube:", ignoreCase = true) -> {
                val vid = trimmed.substringAfter(":").trim()
                if (validYouTubeIdRegex.matches(vid)) StreamSource(StreamPlatform.YOUTUBE, vid) else null
            }
            trimmed.startsWith("twitch:", ignoreCase = true) -> {
                val ch = normalizeTwitchChannel(trimmed.substringAfter(":"))
                ch?.let { StreamSource(StreamPlatform.TWITCH, it) }
            }
            else -> {
                normalizeTwitchChannel(trimmed)?.let { StreamSource(StreamPlatform.TWITCH, it) }
            }
        }
    }

    /**
     * Parses streams from an Android Intent URI (multitwitch.tv, twitch.tv, youtube.com, youtu.be).
     */
    fun parseUri(uri: Uri?, fallbackTitle: String? = null): List<StreamSource> {
        if (uri == null) return emptyList()
        return parseSources(uri.toString(), fallbackTitle)
    }

    /**
     * Extracts a YouTube 11-character video ID from any YouTube URL format, or returns null.
     */
    fun extractYouTubeVideoId(urlOrToken: String): String? {
        val trimmed = urlOrToken.trim()
        if (trimmed.startsWith("yt:", ignoreCase = true)) {
            val id = trimmed.substringAfter(":").trim()
            return if (validYouTubeIdRegex.matches(id)) id else null
        }
        if (trimmed.startsWith("youtube:", ignoreCase = true)) {
            val id = trimmed.substringAfter(":").trim()
            return if (validYouTubeIdRegex.matches(id)) id else null
        }

        val normalized = if (trimmed.startsWith("http://", true) || trimmed.startsWith("https://", true)) {
            trimmed
        } else if (trimmed.contains("youtube.com", true) || trimmed.contains("youtu.be", true)) {
            "https://$trimmed"
        } else {
            return null
        }

        val withoutFragment = normalized.substringBefore("#")
        val schemeStripped = withoutFragment.substringAfter("://")
        val host = schemeStripped.substringBefore("/").substringBefore("?").lowercase()
        val pathAndQuery = schemeStripped.substringAfter("/", "")
        val path = pathAndQuery.substringBefore("?")
        val query = pathAndQuery.substringAfter("?", "")

        if (host == "youtu.be" || host == "www.youtu.be") {
            val candidate = path.substringBefore("/").trim()
            return if (validYouTubeIdRegex.matches(candidate)) candidate else null
        }

        if (host == "youtube.com" || host.endsWith(".youtube.com") || host == "youtube-nocookie.com" || host.endsWith(".youtube-nocookie.com")) {
            // Check ?v=VIDEO_ID query parameter
            if (query.isNotEmpty()) {
                for (pair in query.split("&")) {
                    val key = pair.substringBefore("=")
                    val value = pair.substringAfter("=", "")
                    if (key == "v" && validYouTubeIdRegex.matches(value)) {
                        return value
                    }
                }
            }
            // Check /live/ID, /shorts/ID, /embed/ID, /v/ID
            val segments = path.split("/").filter { it.isNotEmpty() }
            if (segments.size >= 2 && segments[0].lowercase() in setOf("live", "shorts", "embed", "v")) {
                val candidate = segments[1]
                if (validYouTubeIdRegex.matches(candidate)) {
                    return candidate
                }
            }
        }

        return null
    }

    /** Backwards-compatible helper used by existing unit tests. */
    fun parseInput(rawInput: String): List<String> {
        return parseSources(rawInput).map { it.sourceId }
    }

    private fun extractFromToken(token: String, fallbackTitle: String?): List<StreamSource> {
        val trimmed = token.trim().trimEnd('.', ')', ']', '>', ',')
        if (trimmed.isEmpty()) return emptyList()

        // 1. Check YouTube first (URL or yt:/youtube: prefix)
        extractYouTubeVideoId(trimmed)?.let { videoId ->
            return listOf(StreamSource(StreamPlatform.YOUTUBE, videoId, initialTitle = fallbackTitle))
        }

        // 2. Explicit twitch: prefix
        if (trimmed.startsWith("twitch:", ignoreCase = true)) {
            val ch = normalizeTwitchChannel(trimmed.substringAfter(":"))
            return ch?.let { listOf(StreamSource(StreamPlatform.TWITCH, it)) } ?: emptyList()
        }

        // 3. Twitch / MultiTwitch URLs or plain channel names
        var cleaned = trimmed
        if (cleaned.startsWith("http://", ignoreCase = true) ||
            cleaned.startsWith("https://", ignoreCase = true)
        ) {
            cleaned = cleaned.substringAfter("://")
        }
        cleaned = cleaned.substringBefore("?").substringBefore("#")

        val lower = cleaned.lowercase()
        val pathPart = when {
            lower.startsWith("www.multitwitch.tv/") -> cleaned.substring("www.multitwitch.tv/".length)
            lower.startsWith("multitwitch.tv/") -> cleaned.substring("multitwitch.tv/".length)
            lower.startsWith("www.twitch.tv/") -> cleaned.substring("www.twitch.tv/".length)
            lower.startsWith("m.twitch.tv/") -> cleaned.substring("m.twitch.tv/".length)
            lower.startsWith("twitch.tv/") -> cleaned.substring("twitch.tv/".length)
            // Avoid accidentally treating unrelated URLs (e.g. youtube.com/feed) as Twitch channels
            cleaned.contains(".") -> return emptyList()
            else -> cleaned
        }

        return pathPart.split("/")
            .mapNotNull(::normalizeTwitchChannel)
            .map { StreamSource(StreamPlatform.TWITCH, it) }
    }

    fun normalizeTwitchChannel(raw: String): String? {
        val candidate = raw.trim().removePrefix("@").lowercase()
        if (candidate.isEmpty() || candidate in ignoredTwitchSegments) return null
        return if (validTwitchChannelRegex.matches(candidate)) candidate else null
    }
}
