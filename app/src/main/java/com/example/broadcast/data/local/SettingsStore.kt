package com.example.broadcast.data.local

import android.content.Context
import com.example.broadcast.R

/**
 * 앱 전체에 적용되는 테마 스킨. 연령대가 아니라 무드로 이름 붙인다 —
 * "네온"(다크·강렬), "스튜디오"(차분·절제), "포근"(밝고 대비 높은 친근함).
 */
enum class ThemeSkin(val label: String, val styleResId: Int, val displayFontResId: Int?) {
    NEON("네온", R.style.Theme_Broadcast_Neon, R.font.black_han_sans),
    STUDIO("스튜디오", R.style.Theme_Broadcast_Studio, null),
    WARM("포근", R.style.Theme_Broadcast_Warm, R.font.jua)
}

/**
 * 앱 전역 설정. 화면 몇 개 규모라 DataStore 도입은 과함 — SharedPreferences로 충분하다.
 * 설정값은 PlaybackController/PlaybackService/SleepTimerNotifier가 직접 읽어 즉시 반영한다
 * (별도 옵저버 없이 매 재생 시도/알림 표시 시점에 최신값을 확인하는 방식).
 */
class SettingsStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("settings", Context.MODE_PRIVATE)

    var notificationsEnabled: Boolean
        get() = prefs.getBoolean(KEY_NOTIFICATIONS, true)
        set(value) = prefs.edit().putBoolean(KEY_NOTIFICATIONS, value).apply()

    var backgroundPlaybackEnabled: Boolean
        get() = prefs.getBoolean(KEY_BACKGROUND_PLAYBACK, true)
        set(value) = prefs.edit().putBoolean(KEY_BACKGROUND_PLAYBACK, value).apply()

    var mobileDataEnabled: Boolean
        get() = prefs.getBoolean(KEY_MOBILE_DATA, true)
        set(value) = prefs.edit().putBoolean(KEY_MOBILE_DATA, value).apply()

    var autoReconnectEnabled: Boolean
        get() = prefs.getBoolean(KEY_AUTO_RECONNECT, true)
        set(value) = prefs.edit().putBoolean(KEY_AUTO_RECONNECT, value).apply()

    var themeSkin: ThemeSkin
        get() = runCatching { ThemeSkin.valueOf(prefs.getString(KEY_THEME, ThemeSkin.NEON.name)!!) }
            .getOrDefault(ThemeSkin.NEON)
        set(value) = prefs.edit().putString(KEY_THEME, value.name).apply()

    companion object {
        private const val KEY_NOTIFICATIONS = "notifications_enabled"
        private const val KEY_BACKGROUND_PLAYBACK = "background_playback_enabled"
        private const val KEY_MOBILE_DATA = "mobile_data_enabled"
        private const val KEY_AUTO_RECONNECT = "auto_reconnect_enabled"
        private const val KEY_THEME = "theme_skin"
    }
}
