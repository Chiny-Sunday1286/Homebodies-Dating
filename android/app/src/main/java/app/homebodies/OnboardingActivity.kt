package app.homebodies

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.core.content.ContextCompat
import androidx.activity.result.contract.ActivityResultContracts
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.WindowCompat
import androidx.lifecycle.lifecycleScope
import app.homebodies.databinding.ActivityOnboardingBinding
import kotlinx.coroutines.launch
import org.json.JSONObject

/**
 * The first-run quiz: five standard questions, one per step — intention,
 * who to show, age range, distance, interests. Answers land in the same
 * settings blob the account screen edits, so nothing here is special state.
 *
 * Back on the first step is "Skip": it marks the quiz seen and opens the
 * deck with defaults, so the quiz never nags on relaunch.
 */
class OnboardingActivity : AppCompatActivity() {

    private lateinit var b: ActivityOnboardingBinding
    private lateinit var form: SettingsForm

    /** One step = the form sections it shows + its heading copy. */
    private data class Step(val title: Int, val sub: Int, val sections: IntArray)

    private lateinit var steps: Array<Step>
    private var step = 0

    /** Coarse location only: it feeds an approximate area, never a pin. */
    private val askLocation =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            b.form.locationNote.setText(
                if (granted) R.string.location_on else R.string.location_off_approx)
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Session.init(this)
        b = ActivityOnboardingBinding.inflate(layoutInflater)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        setContentView(b.root)
        steps = arrayOf(
            Step(R.string.quiz_intent_title, R.string.quiz_intent_sub,
                intArrayOf(R.id.secIntent)),
            Step(R.string.quiz_who_title, R.string.quiz_who_sub,
                intArrayOf(R.id.secWho)),
            Step(R.string.quiz_age_title, R.string.quiz_age_sub,
                intArrayOf(R.id.secAges)),
            Step(R.string.quiz_radius_title, R.string.quiz_radius_sub,
                intArrayOf(R.id.secRadius)),
            Step(R.string.quiz_interests_title, R.string.quiz_interests_sub,
                intArrayOf(R.id.secInterests)),
        )
        form = SettingsForm(b.form).apply {
            // step 1's heading is the quiz title itself
            b.form.labelIntentHeading.visibility = View.GONE
            fill(Session.ensureMe()?.optJSONObject("settings"))
        }
        b.btnBack.setOnClickListener {
            if (step == 0) skip() else showStep(step - 1)
        }
        b.btnNext.setOnClickListener {
            if (step < steps.lastIndex) showStep(step + 1) else finishQuiz()
        }
        showStep(0)
    }

    private fun showStep(i: Int) {
        android.util.Log.d("HB", "quiz step -> $i")
        val s = steps[i]
        step = i
        form.showSections(*s.sections)
        b.quizProgress.text = getString(R.string.quiz_progress, i + 1, steps.size)
        b.quizTitle.setText(s.title)
        b.quizSub.setText(s.sub)
        if (i == 3 && ContextCompat.checkSelfPermission(
                this, Manifest.permission.ACCESS_COARSE_LOCATION) != PackageManager.PERMISSION_GRANTED)
            askLocation.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
        b.btnBack.setText(if (i == 0) R.string.quiz_skip else R.string.quiz_back)
        b.btnNext.setText(if (i == steps.lastIndex) R.string.quiz_done_btn
                          else R.string.quiz_continue)
        b.scroll.scrollTo(0, 0)
    }

    /** Merge answers into the local profile between steps (offline-first). */
    private fun applyLocally(settings: JSONObject) {
        val me = Session.ensureMe() ?: JSONObject()
        me.put("settings", settings)
        Session.setMe(me)
    }

    private fun skip() {
        android.util.Log.d("HB", "quiz skip")
        Session.setQuizDone()
        openDeck()
    }

    private fun finishQuiz() {
        android.util.Log.d("HB", "quiz finish at step $step")
        val settings = form.collect()
        if (settings == null) {
            Toast.makeText(this, R.string.age_range_bad, Toast.LENGTH_SHORT).show()
            return
        }
        applyLocally(settings)
        Session.setQuizDone()
        b.btnNext.isEnabled = false
        lifecycleScope.launch {
            try {
                // real accounts push to the server; offline builds just keep
                // the local answers (the demo path never reaches a server)
                Api.put("/settings", JSONObject().put("settings", settings))
                val me = Api.get("/me") as? JSONObject
                if (me != null) Session.setMe(me)
            } catch (_: Exception) {
            }
            openDeck()
        }
    }

    private fun openDeck() {
        startActivity(Intent(this, MainActivity::class.java))
        finish()
    }
}
