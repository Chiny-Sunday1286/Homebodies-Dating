package app.homebodies

import org.json.JSONObject
import java.util.Calendar

/**
 * The daily Discover list (v0.7.0). A pure, testable builder: give it my
 * settings, the pool of people and today's seed and it returns ordered
 * sections, each card carrying the reason it is here.
 *
 * Priority is fixed (same intentions → shared interests → near you → they
 * liked you); a person appears once and the first section that claims them
 * wins. Filters (age, distance, height, education) are applied to the whole
 * pool first, so a filtered-out person cannot slip in through another section. Only after dedupe is the section order rotated by the calendar day so
 * the tab reads as refreshed daily — the same day always gives the same list,
 * fully offline, with no timers or countdowns.
 */
object Discover {

    enum class Kind { INTENT, INTERESTS, NEAR, LIKED }

    data class Item(val card: Card, val reasonRes: Int, val reasonArg: String = "")

    data class Section(val titleRes: Int, val kind: Kind, val items: List<Item>)

    /** Seed = the local calendar day; identical all day, changes at midnight. */
    fun todaySeed(): Int {
        val c = Calendar.getInstance()
        return c.get(Calendar.YEAR) * 367 + c.get(Calendar.DAY_OF_YEAR)
    }

    /**
     * Discovery filters. Everything defaults to "no filter", and a person who
     * did not share a height simply cannot match a height band.
     */
    data class Filters(
        val ageMin: Int,
        val ageMax: Int,
        val radiusKm: Int,
        /** 'any' | 'short' | 'mid' | 'tall' */
        val heightBand: String,
        val education: List<String>,
    ) {
        /** Centimetre band the height chip selects, or null for "any". */
        val heightRange: IntRange?
            get() = when (heightBand) {
                "short" -> 0..164
                "mid" -> 165..180
                "tall" -> 181..250
                else -> null
            }

        /** How many optional filters are switched on, for the status line. */
        val active: Int
            get() = (if (heightRange != null) 1 else 0) + (if (education.isNotEmpty()) 1 else 0)

        companion object {
            fun of(me: JSONObject?): Filters =
                ofSettings(me?.optJSONObject("settings") ?: JSONObject())

            fun ofSettings(s: JSONObject): Filters = Filters(
                ageMin = s.optInt("age_min", 18),
                ageMax = s.optInt("age_max", 99).coerceAtLeast(s.optInt("age_min", 18)),
                radiusKm = s.optInt("radius_km", 50),
                heightBand = s.optString("height_pref", "any"),
                education = stringList(s, "education"),
            )
        }
    }

    /** The single gate: a card that fails here never turns up anywhere. */
    fun keeps(f: Filters, c: Card): Boolean {
        if (c.age !in f.ageMin..f.ageMax) return false
        if (c.distanceKm > f.radiusKm) return false
        f.heightRange?.let { band ->
            if (c.heightCm <= 0 || !band.contains(c.heightCm)) return false
        }
        if (f.education.isNotEmpty() && !f.education.contains(c.education)) return false
        return true
    }

    /** True once the quiz has at least one answer Discover can work with. */
    fun answered(me: JSONObject?): Boolean {
        val s = me?.optJSONObject("settings") ?: return false
        if (s.optString("intent").isNotEmpty()) return true
        val arr = s.optJSONArray("interests") ?: return false
        return arr.length() > 0
    }

    fun sections(
        me: JSONObject?,
        people: List<Card>,
        blockedIds: Set<Int> = emptySet(),
        seed: Int = todaySeed(),
    ): List<Section> {
        val s = me?.optJSONObject("settings") ?: JSONObject()
        val f = Filters.ofSettings(s)
        val intent = s.optString("intent")
        val radius = f.radiusKm
        val myInterests = interestsOf(s)
        val pool = people.filter { keeps(f, it) }

        val seen = mutableSetOf<Int>()
        val out = mutableListOf<Section>()

        fun take(
            titleRes: Int,
            kind: Kind,
            predicate: (Card) -> Boolean,
            reason: (Card) -> Pair<Int, String>,
        ) {
            val items = pool.asSequence()
                .filter { !blockedIds.contains(it.id) && !seen.contains(it.id) }
                .filter(predicate)
                .map { c -> val (r, arg) = reason(c); Item(c, r, arg) }
                .toList()
            if (items.isEmpty()) return
            items.forEach { seen.add(it.card.id) }
            out.add(Section(titleRes, kind, items))
        }

        take(
            R.string.discover_section_intent, Kind.INTENT,
            { intent.isNotEmpty() && it.intent == intent },
        ) { R.string.discover_reason_intent to "" }

        take(
            R.string.discover_section_interests, Kind.INTERESTS,
            { sharedInterest(it, myInterests) != null },
        ) { c -> R.string.discover_reason_interest to (sharedInterest(c, myInterests) ?: "") }

        take(
            R.string.discover_section_near, Kind.NEAR,
            { it.distanceKm <= radius },
        ) { c -> R.string.discover_reason_near to c.distanceKm.toString() }

        take(
            R.string.discover_section_liked, Kind.LIKED,
            { it.likedYou },
        ) { R.string.discover_reason_liked to "" }

        return rotateDaily(out, seed)
    }

    private fun interestsOf(s: JSONObject): List<String> {
        val arr = s.optJSONArray("interests") ?: return emptyList()
        return (0 until arr.length())
            .mapNotNull { arr.optString(it).trim().takeIf(String::isNotEmpty) }
    }

    /** Exact or word-ish overlap, case-insensitive: "tea" meets "tea snobbery". */
    private fun sharedInterest(card: Card, mine: List<String>): String? {
        for (m in mine) {
            for (c in card.interests) {
                val a = m.lowercase()
                val b = c.lowercase()
                if (a == b) return c
                if (a.length >= 3 && b.length >= 3 && (a.contains(b) || b.contains(a))) return c
            }
        }
        return null
    }

    /**
     * Rotate section order and each section's cards by the day seed. A rotation
     * (not a shuffle) keeps the result stable for a given day and reproducible
     * without a network or a clock read beyond the date.
     */
    private fun rotateDaily(sections: List<Section>, seed: Int): List<Section> {
        if (sections.isEmpty()) return sections
        val offset = ((seed % sections.size) + sections.size) % sections.size
        val ordered = sections.drop(offset) + sections.take(offset)
        return ordered.map { sec ->
            if (sec.items.size < 2) sec
            else {
                val k = ((seed % sec.items.size) + sec.items.size) % sec.items.size
                sec.copy(items = sec.items.drop(k) + sec.items.take(k))
            }
        }
    }
}
