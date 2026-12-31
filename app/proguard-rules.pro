# Keep JavaScriptInterface methods for Twitch player bridge
-keepclassmembers class com.multitwitch.android.player.TwitchPlayerBridge {
    @android.webkit.JavascriptInterface <methods>;
}
