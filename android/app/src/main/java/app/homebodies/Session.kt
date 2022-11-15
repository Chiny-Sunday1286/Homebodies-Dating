package app.homebodies

import android.content.Context
import android.content.SharedPreferences
import androidx.appcompat.app.AppCompatDelegate
import org.json.JSONObject

/** Bearer token + cached /me payload + local app prefs (theme, server override). */
object Session {
    private lateinit var prefs: SharedPreferences
    lateinit var app: Context
        private set

    var token: String? = null
        private set
    var me: JSONObject? = null
        private set

    fun init(context: Context) {
        app = context.applicationContext
        prefs = context.applicationContext.getSharedPreferences("hb", Context.MODE_PRIVATE)
        token = prefs.getString("token", null)
    }

    fun prefsStore() = prefs

    fun hasToken() = !token.isNullOrBlank()

    fun setToken(value: String?) {
        token = value
        prefs.edit().putString("token", value).apply()
    }

    fun setMe(value: JSONObject) {
        me = value
        prefs.edit().putString("me_json", value.toString()).apply()
    }

    fun ensureMe(): JSONObject? {
        if (me != null) return me
        val raw = prefs.getString("me_json", null) ?: return null
        me = runCatching { JSONObject(raw) }.getOrNull()
        return me
    }

    /** Fresh signups have no saved settings blob until onboarding runs. */
    fun needsOnboarding(): Boolean =
        ensureMe()?.optJSONObject("settings")?.isNull("intent") != false

    fun isDemo(): Boolean = prefs.getBoolean("demo", false)

    fun setDemo(on: Boolean) = prefs.edit().putBoolean("demo", on).apply()

    fun logout() {
        token = null
        me = null
        prefs.edit().remove("token").remove("me_json").remove("demo").apply()
    }

    fun themeTag(): String = prefs.getString("theme", "system") ?: "system"

    fun setThemeTag(tag: String) = prefs.edit().putString("theme", tag).apply()

    /** The pastel intro plays exactly once, before the first login screen. */
    fun seenWelcome(): Boolean = prefs.getBoolean("seen_welcome", false)

    fun setSeenWelcome() = prefs.edit().putBoolean("seen_welcome", true).apply()

    fun nightMode(): Int = when (themeTag()) {
        "light" -> AppCompatDelegate.MODE_NIGHT_NO
        "dark" -> AppCompatDelegate.MODE_NIGHT_YES
        else -> AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
    }
}
