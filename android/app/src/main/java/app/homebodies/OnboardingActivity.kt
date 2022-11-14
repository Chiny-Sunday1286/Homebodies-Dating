package app.homebodies

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import app.homebodies.databinding.ActivityOnboardingBinding
import kotlinx.coroutines.launch
import org.json.JSONObject

class OnboardingActivity : AppCompatActivity() {
    private lateinit var b: ActivityOnboardingBinding
    private lateinit var form: SettingsForm

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Session.init(this)
        b = ActivityOnboardingBinding.inflate(layoutInflater)
        androidx.core.view.WindowCompat.setDecorFitsSystemWindows(window, false)
        setContentView(b.root)
        form = SettingsForm(b.form)
        form.fill(Session.ensureMe()?.optJSONObject("settings"))

        b.btnSave.setOnClickListener { save() }
    }

    private fun save() {
        val settings = form.collect()
        if (settings == null) {
            Toast.makeText(this, R.string.age_range_bad, Toast.LENGTH_SHORT).show()
            return
        }
        b.btnSave.isEnabled = false
        lifecycleScope.launch {
            try {
                Api.put("/settings", JSONObject().put("settings", settings))
                val me = Api.get("/me") as? JSONObject
                if (me != null) Session.setMe(me)
                startActivity(Intent(this@OnboardingActivity, MainActivity::class.java))
                finish()
            } catch (e: Exception) {
                toastError(e)
                b.btnSave.isEnabled = true
            }
        }
    }
}
