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

    fun fill(settings: JSONObject?) {
        val s = settings ?: JSONObject()
        b.groupIntent.checkTag(s.optString("intent").takeIf { it.isNotEmpty() })
        b.groupWho.checkTag(s.optString("show_gender").ifEmpty { "everyone" })
        b.sliderAmin.value = s.optInt("age_min", 18).coerceIn(18, 99).toFloat()
        b.sliderAmax.value = s.optInt("age_max", 99).coerceIn(18, 99).toFloat()
        b.sliderRad.value = s.optInt("radius_km", 50).coerceIn(1, 100).toFloat()
        b.labelAmin.text = ctx.getString(R.string.age_min_label, b.sliderAmin.value.toInt())
        b.labelAmax.text = ctx.getString(R.string.age_max_label, b.sliderAmax.value.toInt())
        b.labelRad.text = ctx.getString(R.string.radius_label, b.sliderRad.value.toInt())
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
        )
    }
}
