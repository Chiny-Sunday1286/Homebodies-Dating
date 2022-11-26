package app.homebodies

import android.content.Context
import android.view.View
import app.homebodies.databinding.ViewSettingsFormBinding
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup
import org.json.JSONObject

fun ChipGroup.tagOfChecked(): String? {
    val id = checkedChipId
    if (id == View.NO_ID) return null
    return findViewById<Chip?>(id)?.tag as? String
}

fun ChipGroup.checkTag(tag: String?) {
    if (tag == null) return
    for (i in 0 until childCount) {
        val child = getChildAt(i)
        if (child is Chip && child.tag == tag) {
            check(child.id)
            return
        }
    }
}

/** Multi-select chips (quiz interests): every checked tag, in view order. */
fun ChipGroup.checkedTags(): List<String> {
    val out = mutableListOf<String>()
    for (i in 0 until childCount) {
        val child = getChildAt(i)
        if (child is Chip && child.isChecked) (child.tag as? String)?.let(out::add)
    }
    return out
}

fun ChipGroup.checkTags(tags: Collection<String>) {
    for (i in 0 until childCount) {
        val child = getChildAt(i)
        if (child is Chip) child.isChecked = tags.contains(child.tag as? String)
    }
}

/** Binds the shared view_settings_form layout (onboarding + account reuse it). */
class SettingsForm(private val b: ViewSettingsFormBinding) {
    private val ctx: Context = b.root.context

    init {
        b.sliderAmin.addOnChangeListener { _, value, _ ->
            b.labelAmin.text = ctx.getString(R.string.age_min_label, value.toInt())
        }
        b.sliderAmax.addOnChangeListener { _, value, _ ->
            b.labelAmax.text = ctx.getString(R.string.age_max_label, value.toInt())
        }
        b.sliderRad.addOnChangeListener { _, value, _ ->
            b.labelRad.text = ctx.getString(R.string.radius_label, value.toInt())
        }
    }

    /** Quiz mode: show exactly one section (the question being asked). */
    fun showSections(vararg ids: Int) {
        val open = ids.toSet()
        for (id in intArrayOf(R.id.secIntent, R.id.secWho, R.id.secInterests,
                              R.id.secAges, R.id.secRadius, R.id.secAdvanced))
            b.root.findViewById<View>(id).visibility =
                if (id in open) View.VISIBLE else View.GONE
    }

    fun fill(settings: JSONObject?) {
        val s = settings ?: JSONObject()
        b.groupIntent.checkTag(s.optString("intent").takeIf { it.isNotEmpty() })
        b.groupWho.checkTag(s.optString("show_gender").ifEmpty { "everyone" })
        val tags = s.optJSONArray("interests")?.let { arr ->
            (0 until arr.length()).mapNotNull { arr.optString(it).takeIf(String::isNotEmpty) }
        } ?: emptyList()
        b.groupInterests.checkTags(tags)
        b.sliderAmin.value = s.optInt("age_min", 18).coerceIn(18, 99).toFloat()
        b.sliderAmax.value = s.optInt("age_max", 99).coerceIn(18, 99).toFloat()
        b.sliderRad.value = s.optInt("radius_km", 50).coerceIn(1, 100).toFloat()
        b.labelAmin.text = ctx.getString(R.string.age_min_label, b.sliderAmin.value.toInt())
        b.labelAmax.text = ctx.getString(R.string.age_max_label, b.sliderAmax.value.toInt())
        b.labelRad.text = ctx.getString(R.string.radius_label, b.sliderRad.value.toInt())
        b.groupHeight.checkTag(s.optString("height_pref", "any"))
        b.groupEducation.checkTags(stringList(s, "education"))
    }

    /** null when minimum age is above the maximum; intent defaults to casual. */
    fun collect(): JSONObject? {
        val ageMin = b.sliderAmin.value.toInt()
        val ageMax = b.sliderAmax.value.toInt()
        if (ageMin > ageMax) return null
        return settingsJson(
            intent = b.groupIntent.tagOfChecked() ?: "casual",
            who = b.groupWho.tagOfChecked() ?: "everyone",
            ageMin = ageMin,
            ageMax = ageMax,
            radiusKm = b.sliderRad.value.toInt(),
            interests = b.groupInterests.checkedTags(),
            heightPref = b.groupHeight.tagOfChecked() ?: "any",
            education = b.groupEducation.checkedTags(),
        )
    }
}
