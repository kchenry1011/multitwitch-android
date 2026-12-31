package com.multitwitch.android.data

import android.content.Context
import com.multitwitch.android.model.ChannelParser
import com.multitwitch.android.model.StreamSource
import org.json.JSONArray
import org.json.JSONObject

class StreamPreferences(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun getLastSources(): List<StreamSource> {
        val raw = prefs.getString(KEY_LAST_CHANNELS, "").orEmpty()
        if (raw.isBlank()) return emptyList()
        return raw.split(",")
            .mapNotNull { ChannelParser.parseStoredId(it) }
            .distinctBy { it.id }
    }

    fun saveLastSources(sources: List<StreamSource>) {
        prefs.edit()
            .putString(KEY_LAST_CHANNELS, sources.joinToString(",") { it.id })
            .apply()
    }

    fun getFavorites(): List<StreamSource> {
        val raw = prefs.getString(KEY_FAVORITES, "").orEmpty()
        if (raw.isBlank()) return emptyList()
        return try {
            val arr = JSONArray(raw)
            val result = ArrayList<StreamSource>(arr.length())
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val id = obj.optString("id", "").trim()
                val title = obj.optString("title", "").trim().takeIf { it.isNotBlank() }
                val parsed = ChannelParser.parseStoredId(id) ?: continue
                result.add(
                    if (title != null) parsed.copy(initialTitle = title) else parsed
                )
            }
            result.distinctBy { it.id }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun saveFavorites(favorites: List<StreamSource>) {
        val arr = JSONArray()
        for (fav in favorites.distinctBy { it.id }) {
            arr.put(
                JSONObject().apply {
                    put("id", fav.id)
                    put("title", fav.defaultDisplayName)
                }
            )
        }
        prefs.edit().putString(KEY_FAVORITES, arr.toString()).apply()
    }

    fun isChatVisible(): Boolean = prefs.getBoolean(KEY_SHOW_CHAT, true)

    fun setChatVisible(visible: Boolean) {
        prefs.edit().putBoolean(KEY_SHOW_CHAT, visible).apply()
    }

    fun isPortraitSingleMode(): Boolean = prefs.getBoolean(KEY_PORTRAIT_SINGLE_MODE, false)

    fun setPortraitSingleMode(singleMode: Boolean) {
        prefs.edit().putBoolean(KEY_PORTRAIT_SINGLE_MODE, singleMode).apply()
    }

    fun isLandscapeChatOverlay(): Boolean = prefs.getBoolean(KEY_LANDSCAPE_CHAT_OVERLAY, false)

    fun setLandscapeChatOverlay(overlay: Boolean) {
        prefs.edit().putBoolean(KEY_LANDSCAPE_CHAT_OVERLAY, overlay).apply()
    }

    fun getChatOverlayAlpha(): Float = prefs.getFloat(KEY_CHAT_OVERLAY_ALPHA, 0.45f)

    fun setChatOverlayAlpha(alpha: Float) {
        prefs.edit().putFloat(KEY_CHAT_OVERLAY_ALPHA, alpha).apply()
    }

    fun isLandscapeChatOnLeft(): Boolean = prefs.getBoolean(KEY_LANDSCAPE_CHAT_LEFT, false)

    fun setLandscapeChatOnLeft(onLeft: Boolean) {
        prefs.edit().putBoolean(KEY_LANDSCAPE_CHAT_LEFT, onLeft).apply()
    }

    fun getCastAppId(): String = prefs.getString(KEY_CAST_APP_ID, "").orEmpty().trim()

    fun setCastAppId(appId: String) {
        prefs.edit().putString(KEY_CAST_APP_ID, appId.trim().uppercase()).apply()
    }

    fun getLastTvHost(): String = prefs.getString(KEY_LAST_TV_HOST, "").orEmpty().trim()

    fun setLastTvHost(host: String) {
        prefs.edit().putString(KEY_LAST_TV_HOST, host.trim()).apply()
    }

    companion object {
        private const val PREFS_NAME = "multitwitch_prefs"
        private const val KEY_LAST_CHANNELS = "last_channels"
        private const val KEY_SHOW_CHAT = "show_chat"
        private const val KEY_PORTRAIT_SINGLE_MODE = "portrait_single_mode"
        private const val KEY_LANDSCAPE_CHAT_OVERLAY = "landscape_chat_overlay"
        private const val KEY_CHAT_OVERLAY_ALPHA = "chat_overlay_alpha"
        private const val KEY_LANDSCAPE_CHAT_LEFT = "landscape_chat_left"
        private const val KEY_CAST_APP_ID = "cast_app_id"
        private const val KEY_LAST_TV_HOST = "last_tv_host"
        private const val KEY_FAVORITES = "favorite_sources"
    }
}
