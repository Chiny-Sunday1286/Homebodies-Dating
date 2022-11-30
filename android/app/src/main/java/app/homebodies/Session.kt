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

    /** First-run quiz flag: set once the quiz is saved or skipped.
     *  (Fresh signups also have no settings blob until the quiz runs.) */
    fun quizDone(): Boolean = prefs.getBoolean("quiz_done", false)

    fun setQuizDone() {
        prefs.edit().putBoolean("quiz_done", true).apply()
    }

    fun needsOnboarding(): Boolean =
        ensureMe()?.optJSONObject("settings")?.isNull("intent") != false

    fun isDemo(): Boolean = prefs.getBoolean("demo", false)

    fun setDemo(on: Boolean) = prefs.edit().putBoolean("demo", on).apply()

    /**
     * Profile edits in the offline build: kept locally so the GUI behaves the
     * same with or without a server, and merged back over the demo profile.
     */
    fun profilePatch(): JSONObject =
        runCatching { JSONObject(prefs.getString("profile_patch", "{}") ?: "{}") }
            .getOrElse { JSONObject() }

    fun setProfilePatch(patch: JSONObject) {
        val merged = profilePatch()
        for (key in patch.keys()) merged.put(key, patch.get(key))
        prefs.edit().putString("profile_patch", merged.toString()).apply()
        me?.let {
            val updated = JSONObject(it.toString())
            for (key in patch.keys()) updated.put(key, patch.get(key))
            setMe(updated)
        }
    }

    fun logout() {
        token = null
        me = null
        Photos.clearLocal()
        prefs.edit()
            .remove("token").remove("me_json").remove("demo").remove("profile_patch").apply()
    }

    /** Dark is the flagship look (the photos carry the screen); the account
     screen offers light/system, and "system" is still one tap away. */
    fun themeTag(): String = prefs.getString("theme", "dark") ?: "dark"

    fun setThemeTag(tag: String) = prefs.edit().putString("theme", tag).apply()

    /** The pastel intro plays exactly once, before the first login screen. */
    fun seenWelcome(): Boolean = prefs.getBoolean("seen_welcome", false)

    fun setSeenWelcome() = prefs.edit().putBoolean("seen_welcome", true).apply()

    fun nightMode(): Int = when (themeTag()) {
        "light" -> AppCompatDelegate.MODE_NIGHT_NO
        "dark" -> AppCompatDelegate.MODE_NIGHT_YES
        else -> AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
    }

    // --- notification categories (spec 5.7) --------------------------------
    fun notifMatches(): Boolean = prefs.getBoolean("notif_matches", true)
    fun setNotifMatches(on: Boolean) = prefs.edit().putBoolean("notif_matches", on).apply()

    fun notifMessages(): Boolean = prefs.getBoolean("notif_messages", true)
    fun setNotifMessages(on: Boolean) = prefs.edit().putBoolean("notif_messages", on).apply()

    fun notifSafety(): Boolean = prefs.getBoolean("notif_safety", true)
    fun setNotifSafety(on: Boolean) = prefs.edit().putBoolean("notif_safety", on).apply()

    fun notifAccount(): Boolean = prefs.getBoolean("notif_account", true)
    fun setNotifAccount(on: Boolean) = prefs.edit().putBoolean("notif_account", on).apply()

    // --- discovery pause (spec 5.3) ----------------------------------------
    fun paused(): Boolean = prefs.getBoolean("discovery_paused", false)
    fun setPaused(on: Boolean) = prefs.edit().putBoolean("discovery_paused", on).apply()
}
