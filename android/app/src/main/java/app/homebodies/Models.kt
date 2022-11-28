package app.homebodies

import android.content.Context
import org.json.JSONObject

data class Card(
    val id: Int,
    val username: String,
    val name: String,
    val age: Int,
    val gender: String,
    /** Quiz intention this person is here for ('relationship'|'casual'|'friendship'). */
    val intent: String,
    val bio: String,
    val distanceKm: Int,
    val interests: List<String>,
    val promptQ: String,
    val promptA: String,
    /** Pronouns as the person wrote them; empty means they left it unset. */
    val pronouns: String,
    /** Up to three prompt-and-answer pairs, first one mirrors promptQ/promptA. */
    val prompts: List<PromptQA>,
    /** Lifestyle answers as display pairs: ("Drinks", "Socially"). */
    val lifestyle: List<Pair<String, String>>,
    val likedYou: Boolean,
    val photos: List<String>,
    val languages: List<String>,
    val city: String,
    /** Height in cm as they set it; 0 means they did not share it. */
    val heightCm: Int,
    /** Education tag ('high_school'…); empty means they did not share it. */
    val education: String,
) {
    companion object {
        fun from(o: JSONObject) = Card(
            id = o.getInt("id"),
            username = o.optString("username"),
            name = o.optString("display_name"),
            age = o.optInt("age"),
            gender = o.optString("gender"),
            intent = o.optString("intent"),
            bio = o.optString("bio"),
            distanceKm = o.optInt("distance_km"),
            interests = o.optJSONArray("interests").let { arr ->
                if (arr == null) emptyList()
                else (0 until arr.length()).map { arr.getString(it) }
            },
            promptQ = o.optString("prompt_q"),
            promptA = o.optString("prompt_a"),
            pronouns = o.optString("pronouns"),
            prompts = promptsOf(o),
            lifestyle = lifestyleOf(o),
            likedYou = o.optBoolean("liked_you"),
            photos = Photos.refsOf(o),
            languages = Photos.speakOf(o),
            city = o.optString("city"),
            heightCm = o.optInt("height_cm"),
            education = o.optString("education"),
        )
    }

    /** Approximate area only — never a precise location (spec 4.4). */
    fun areaLabel(): String = when {
        city.isNotEmpty() && distanceKm > 0 -> "$distanceKm km away · near $city"
        city.isNotEmpty() -> "near $city"
        else -> "$distanceKm km away"
    }

    /** "178 cm", or empty when they did not share a height. */
    fun heightLabel(): String = if (heightCm > 0) "$heightCm cm" else ""
}

/** Education tag to display copy; unknown tags show nothing. */
fun educationLabel(ctx: Context, tag: String): String = when (tag) {
    "high_school" -> ctx.getString(R.string.filters_edu_high_school)
    "trade" -> ctx.getString(R.string.filters_edu_trade)
    "college" -> ctx.getString(R.string.filters_edu_college)
    "grad" -> ctx.getString(R.string.filters_edu_grad)
    else -> ""
}

private val COZY_EMOJI = listOf("🕯️", "☕️", "🫖", "🌿", "📚", "🧣", "🕰️", "🪴", "🧶", "🍂", "🌙", "🐈")

fun cozyEmoji(seed: String): String =
    COZY_EMOJI[(seed.hashCode() and 0x7fffffff) % COZY_EMOJI.size]

fun genderLabel(o: JSONObject): String = when (o.optString("gender")) {
    "woman" -> "woman"
    "man" -> "man"
    "nonbinary" -> "nonbinary"
    else -> ""
}

data class MatchItem(
    val convId: Int,
    val card: Card,
    val canMessage: Boolean,
    val expired: Boolean,
    val hoursLeft: Int?,
    val lastBody: String?,
    val lastMine: Boolean,
    val unread: Int = 0,
    val createdAt: Long = 0L,
) {
    /** Inbox timestamp, coarse on purpose: "3h", never a clock reading. */
    fun timeLabel(): String {
        if (createdAt <= 0L) return ""
        val mins = ((System.currentTimeMillis() - createdAt) / 60_000L).coerceAtLeast(0L)
        return when {
            mins < 60 -> "${mins}m"
            mins < 1440 -> "${mins / 60}h"
            else -> "${mins / 1440}d"
        }
    }

    companion object {
        fun from(o: JSONObject): MatchItem {
            val last = o.optJSONObject("last_message")
            return MatchItem(
                convId = o.getInt("conversation_id"),
                card = Card.from(o.getJSONObject("user")),
                canMessage = o.optBoolean("can_message"),
                expired = o.optBoolean("expired"),
                hoursLeft = if (o.isNull("hours_left")) null else o.optInt("hours_left"),
                lastBody = last?.optString("body")?.takeIf { it.isNotEmpty() },
                lastMine = last?.optBoolean("mine") ?: false,
                unread = o.optInt("unread"),
                createdAt = last?.optLong("created_at") ?: 0L,
            )
        }
    }
}

data class Msg(val id: Int, val mine: Boolean, val body: String, val at: Long) {
    companion object {
        fun from(o: JSONObject) = Msg(
            id = o.getInt("id"),
            mine = o.optBoolean("mine"),
            body = o.optString("body"),
            at = o.optLong("created_at"),
        )
    }
}

data class PromptQA(val q: String, val a: String)

/** The `prompts` array if present, otherwise the legacy single prompt. */
fun promptsOf(o: JSONObject): List<PromptQA> {
    val arr = o.optJSONArray("prompts")
    if (arr != null) {
        val out = (0 until arr.length()).mapNotNull { i ->
            val p = arr.optJSONObject(i) ?: return@mapNotNull null
            val q = p.optString("q").trim()
            val a = p.optString("a").trim()
            if (q.isEmpty() || a.isEmpty()) null else PromptQA(q, a)
        }
        if (out.isNotEmpty()) return out
    }
    val q = o.optString("prompt_q").trim()
    val a = o.optString("prompt_a").trim()
    return if (q.isEmpty() || a.isEmpty()) emptyList() else listOf(PromptQA(q, a))
}

private val LIFESTYLE_KEYS = listOf(
    "drinks" to "Drinks", "smoking" to "Smoking", "fitness" to "Fitness", "kids" to "Kids",
)

/** Lifestyle answers in the order the form asks them; empty if all left unset. */
fun lifestyleOf(o: JSONObject): List<Pair<String, String>> {
    val obj = o.optJSONObject("lifestyle") ?: return emptyList()
    return LIFESTYLE_KEYS.mapNotNull { (key, label) ->
        obj.optString(key).takeIf { it.isNotEmpty() }?.let { label to it }
    }
}

fun stringList(o: JSONObject, key: String): List<String> {
    val arr = o.optJSONArray(key)
    return if (arr == null) emptyList()
    else (0 until arr.length()).map { arr.optString(it) }.filter { it.isNotEmpty() }
}

/**
 * How much of a profile is filled in, as a percentage plus the one thing
 * worth adding next. Bumble's meter, minus the pressure: it never blocks
 * anyone from swiping.
 */
fun profileStrength(o: JSONObject): Pair<Int, Int?> {
    var score = 0
    // (what it is worth, how to ask for it) — the suggestion is the biggest gap.
    val missing = mutableListOf<Pair<Int, Int>>()
    if (Photos.refsOf(o).size >= 2) score += 25 else missing += 25 to R.string.strength_hint_photos
    if (o.optString("bio").trim().length >= 40) score += 20 else missing += 20 to R.string.strength_hint_bio
    // Interests live in the settings blob; a server profile may also carry them.
    val interests = stringList(o, "interests").ifEmpty {
        stringList(o.optJSONObject("settings") ?: JSONObject(), "interests")
    }
    if (interests.size >= 5) score += 20 else missing += 20 to R.string.strength_hint_interests
    if (promptsOf(o).size >= 2) score += 20 else missing += 20 to R.string.strength_hint_prompts
    if (o.optString("pronouns").isNotEmpty()) score += 5 else missing += 5 to R.string.strength_hint_pronouns
    if (lifestyleOf(o).size >= 2) score += 10 else missing += 10 to R.string.strength_hint_lifestyle
    return score to missing.maxByOrNull { it.first }?.second
}

fun settingsJson(
    intent: String, who: String, ageMin: Int, ageMax: Int, radiusKm: Int,
    interests: List<String> = emptyList(),
    heightPref: String = "any",
    education: List<String> = emptyList(),
) =
    JSONObject()
        .put("intent", intent)
        .put("show_gender", who)
        .put("age_min", ageMin)
        .put("age_max", ageMax)
        .put("radius_km", radiusKm)
        .put("interests", org.json.JSONArray(interests))
        .put("height_pref", heightPref)
        .put("education", org.json.JSONArray(education))
