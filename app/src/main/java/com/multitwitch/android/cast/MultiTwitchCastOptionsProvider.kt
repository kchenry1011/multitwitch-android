package com.multitwitch.android.cast

import android.content.Context
import com.google.android.gms.cast.CastMediaControlIntent
import com.google.android.gms.cast.framework.CastOptions
import com.google.android.gms.cast.framework.OptionsProvider
import com.google.android.gms.cast.framework.SessionProvider
import com.multitwitch.android.BuildConfig
import com.multitwitch.android.data.StreamPreferences

class MultiTwitchCastOptionsProvider : OptionsProvider {
    override fun getCastOptions(context: Context): CastOptions {
        val prefsId = StreamPreferences(context).getCastAppId()
        val configuredId = prefsId.ifBlank { BuildConfig.CAST_APP_ID.trim() }
        val appId = configuredId.ifBlank {
            CastMediaControlIntent.DEFAULT_MEDIA_RECEIVER_APPLICATION_ID
        }

        return CastOptions.Builder()
            .setReceiverApplicationId(appId)
            .setSupportedNamespaces(listOf(CAST_NAMESPACE))
            .build()
    }

    override fun getAdditionalSessionProviders(context: Context): MutableList<SessionProvider>? {
        return null
    }

    companion object {
        const val CAST_NAMESPACE = "urn:x-cast:com.multitwitch.cast"
    }
}
