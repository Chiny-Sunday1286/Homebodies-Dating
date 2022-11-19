package app.homebodies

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
    val likedYou: Boolean,
    val photos: List<String>,
    val languages: List<String>,
    val city: String,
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
            likedYou = o.optBoolean("liked_you"),
            photos = Photos.refsOf(o),
            languages = Photos.speakOf(o),
            city = o.optString("city"),
        )
    }

    /** Approximate area only — never a precise location (spec 4.4). */
    fun areaLabel(): String = when {
        city.isNotEmpty() && distanceKm > 0 -> "$distanceKm km away · near $city"
        city.isNotEmpty() -> "near $city"
        else -> "$distanceKm km away"
    }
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
) {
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

fun settingsJson(
    intent: String, who: String, ageMin: Int, ageMax: Int, radiusKm: Int,
    interests: List<String> = emptyList(),
) =
    JSONObject()
        .put("intent", intent)
        .put("show_gender", who)
        .put("age_min", ageMin)
        .put("age_max", ageMax)
        .put("radius_km", radiusKm)
        .put("interests", org.json.JSONArray(interests))
