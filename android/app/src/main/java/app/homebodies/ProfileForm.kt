package app.homebodies

import androidx.core.widget.doAfterTextChanged
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.button.MaterialButton
import com.google.android.material.chip.Chip
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import app.homebodies.databinding.ViewProfileFormBinding
import org.json.JSONArray
import org.json.JSONObject

/**
 * The profile-depth half of a profile: pronouns, up to three prompts, and the
 * optional lifestyle answers. Deliberately local-first — the same JSON goes to
 * `/profile` on a server build and simply sits in the demo profile offline.
 */
class ProfileForm(private val b: ViewProfileFormBinding) {

    private val slots = arrayOf(
        b.btnPrompt1 to b.inputPrompt1,
        b.btnPrompt2 to b.inputPrompt2,
        b.btnPrompt3 to b.inputPrompt3,
    )
    private val questions = arrayOfNulls<String>(3)
    private val lifestyle = linkedMapOf<String, String>()
    private var pronounChips: List<Chip> = emptyList()

    init {
        val ctx = b.root.context
        pronounChips = ctx.resources.getStringArray(R.array.pronoun_options).map { label ->
            Chip(ctx).apply {
                text = label
                tag = label
                isCheckable = true
                b.groupPronouns.addView(this)
            }
        }
        // Typing your own pronouns outranks the list, so clear the list.
        b.inputPronounCustom.doAfterTextChanged {
            if ((it?.toString()?.trim()?.length ?: 0) > 0) b.groupPronouns.clearCheck()
        }
        val lifeFields = listOf(
            b.btnLifeDrinks to Triple(R.string.life_drinks, R.array.life_drinks_options, "drinks"),
            b.btnLifeSmoking to Triple(R.string.life_smoking, R.array.life_smoking_options, "smoking"),
            b.btnLifeFitness to Triple(R.string.life_fitness, R.array.life_fitness_options, "fitness"),
            b.btnLifeKids to Triple(R.string.life_kids, R.array.life_kids_options, "kids"),
        )
        for ((button, field) in lifeFields) {
            val (titleRes, optionsRes, key) = field
            button.setOnClickListener {
                val ctx2 = button.context
                val options = ctx2.resources.getStringArray(optionsRes)
                val current = lifestyle[key]
                val labels = (options + ctx2.getString(R.string.life_not_said))
                val checked = options.indexOf(current).let { if (it >= 0) it else labels.size - 1 }
                MaterialAlertDialogBuilder(ctx2)
                    .setTitle(titleRes)
                    .setSingleChoiceItems(labels, checked) { d, which ->
                        d.dismiss()
                        lifestyle[key] = if (which == labels.size - 1) "" else options[which]
                        paintLife(button, titleRes, lifestyle[key])
                    }
                    .show()
            }
        }
        slots.forEachIndexed { i, (button, answer) ->
            button.setOnClickListener { pickPrompt(i, button, answer) }
        }
    }

    // ---- binding ----------------------------------------------------------

    fun fill(me: JSONObject) {
        val pronouns = me.optString("pronouns")
        pronounChips.forEach { chip -> chip.isChecked = chip.tag == pronouns }
        if (pronouns.isNotEmpty() && pronounChips.none { it.tag == pronouns }) {
            b.inputPronounCustom.setText(pronouns)
        }
        val prompts = promptsOf(me)
        for (i in questions.indices) {
            val p = prompts.getOrNull(i)
            questions[i] = p?.q
            slots[i].second.setText(p?.a.orEmpty())
            paintPrompt(i, questions[i])
        }
        lifestyle.clear()
        val life = me.optJSONObject("lifestyle")
        if (life != null) {
            for (key in listOf("drinks", "smoking", "fitness", "kids")) {
                val v = life.optString(key)
                if (v.isNotEmpty()) lifestyle[key] = v
            }
        }
        paintAllLife()
    }

    /** The profile half of a `/profile` PUT body. */
    fun collect(): JSONObject {
        val custom = b.inputPronounCustom.text?.toString()?.trim().orEmpty()
        val pronouns = custom.ifEmpty {
            pronounChips.firstOrNull { it.isChecked }?.tag?.toString().orEmpty()
        }
        val prompts = JSONArray()
        for (i in questions.indices) {
            val q = questions[i] ?: continue
            val a = slots[i].second.text?.toString()?.trim().orEmpty()
            if (a.isEmpty()) continue
            prompts.put(JSONObject().put("q", q).put("a", a))
        }
        val life = JSONObject()
        lifestyle.forEach { (k, v) -> if (v.isNotEmpty()) life.put(k, v) }
        return JSONObject()
            .put("pronouns", pronouns)
            .put("prompts", prompts)
            .put("lifestyle", life)
    }

    // ---- pickers ----------------------------------------------------------

    private fun pickPrompt(i: Int, button: MaterialButton, answer: TextInputEditText) {
        val ctx = button.context
        val bank = ctx.resources.getStringArray(R.array.prompt_bank).toList()
        val taken = questions.filterNotNull().toSet() - questions[i]
        val options = bank.filter { it !in taken } + ctx.getString(R.string.profile_prompt_clear)
        val labels = options.toTypedArray()
        MaterialAlertDialogBuilder(ctx)
            .setTitle(R.string.profile_prompt_pick)
            .setItems(labels) { d, which ->
                d.dismiss()
                questions[i] = if (which == labels.size - 1) null else options[which]
                if (questions[i] == null) answer.setText("")
                paintPrompt(i, questions[i])
            }
            .show()
    }

    // ---- painting ---------------------------------------------------------

    private fun paintPrompt(i: Int, question: String?) {
        slots[i].first.text = question ?: b.root.context.getString(R.string.profile_prompt_pick)
    }

    private fun paintLife(button: MaterialButton, titleRes: Int, value: String?) {
        val title = b.root.context.getString(titleRes)
        button.text = if (value.isNullOrEmpty()) title else "$title: $value"
    }

    private fun paintAllLife() {
        paintLife(b.btnLifeDrinks, R.string.life_drinks, lifestyle["drinks"])
        paintLife(b.btnLifeSmoking, R.string.life_smoking, lifestyle["smoking"])
        paintLife(b.btnLifeFitness, R.string.life_fitness, lifestyle["fitness"])
        paintLife(b.btnLifeKids, R.string.life_kids, lifestyle["kids"])
    }
}
