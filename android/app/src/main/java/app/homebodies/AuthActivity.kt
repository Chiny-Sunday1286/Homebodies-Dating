package app.homebodies

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.text.Spannable
import android.text.SpannableStringBuilder
import android.text.InputType
import android.text.method.LinkMovementMethod
import android.text.style.ClickableSpan
import android.view.View
import android.view.WindowManager
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import app.homebodies.databinding.ActivityAuthBinding
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.launch
import org.json.JSONObject

class AuthActivity : AppCompatActivity() {
    private lateinit var b: ActivityAuthBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Session.init(this)
        // First run in? The pastel intro comes first, login right after it.
        if (!Session.seenWelcome()) {
            Session.setSeenWelcome()
            startActivity(Intent(this, WelcomeActivity::class.java))
            finish()
            return
        }
        // A demo (offline) session survives restarts: no reason to ask again.
        if (Session.isDemo()) {
            startActivity(Intent(this, MainActivity::class.java))
            finish()
            return
        }
        b = ActivityAuthBinding.inflate(layoutInflater)
        androidx.core.view.WindowCompat.setDecorFitsSystemWindows(window, false)
        setContentView(b.root)

        b.legalLinks.text = legalLinks()
        b.legalLinks.movementMethod = LinkMovementMethod.getInstance()

        b.authTabs.setOnCheckedStateChangeListener { _, ids ->
            val reg = ids.firstOrNull() == b.tabRegister.id
            b.paneLogin.visibility = if (reg) View.GONE else View.VISIBLE
            b.paneRegister.visibility = if (reg) View.VISIBLE else View.GONE
            b.paneForgot.visibility = View.GONE
        }
        b.linkForgot.setOnClickListener { b.paneForgot.visibility = View.VISIBLE }
        b.btnLogin.setOnClickListener { android.util.Log.d("HB", "tap login"); login() }
        b.btnRegister.setOnClickListener { android.util.Log.d("HB", "tap register"); register() }
        b.btnForgot.setOnClickListener { forgot() }
        b.linkOffline.setOnClickListener { guestLogin() }
        b.btnGoogle.setOnClickListener { googleGuest() }
    }

    /** Guest login: any name, any age — no server, no rules, walk right in. */
    private fun guestLogin() {
        val pad = (20 * resources.displayMetrics.density).toInt()
        val name = EditText(this).apply {
            hint = getString(R.string.display_name)
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PERSON_NAME
        }
        val age = EditText(this).apply {
            hint = getString(R.string.age)
            inputType = InputType.TYPE_CLASS_NUMBER
        }
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad, pad, 0)
            addView(name)
            addView(age)
        }
        val scroll = ScrollView(this).apply { addView(box) }
        val dlg = MaterialAlertDialogBuilder(this)
            .setTitle(R.string.guest_title)
            .setView(scroll)
            .setNegativeButton(android.R.string.cancel, null)
            .setPositiveButton(R.string.guest_enter) { _, _ ->
                val me = Demo.me()
                name.text?.toString()?.trim()
                    ?.takeIf { it.isNotEmpty() }?.let { me.put("display_name", it) }
                age.text?.toString()?.trim()?.toIntOrNull()?.let { me.put("age", it) }
                Session.setDemo(true)
                Session.setMe(me)
                startActivity(Intent(this, MainActivity::class.java))
                finish()
            }
            .create()
        // Keep Cancel/Enter visible while the soft keyboard is up.
        dlg.window?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        dlg.show()
    }

    /** Google sign-in waits for the server; guests are free to wander meanwhile. */
    private fun googleGuest() {
        toastRes(R.string.google_guest_toast)
        browseOffline()
    }

    /** No account, no network: wander the whole app on bundled samples. */
    private fun browseOffline() {
        Session.setDemo(true)
        Session.setMe(Demo.me())
        startActivity(Intent(this, MainActivity::class.java))
        finish()
    }

    override fun onResume() {
        super.onResume()
        // A token we haven't proven yet? Try to walk straight in.
        if (Session.hasToken() && Session.me == null) probe()
    }

    private fun probe() = lifecycleScope.launch {
        try {
            val me = Api.get("/me") as? JSONObject ?: return@launch
            Session.setMe(me)
            goNext()
        } catch (_: Exception) {
            // stay on the auth screens
        }
    }

    private fun goNext() {
        val target = if (Session.needsOnboarding()) OnboardingActivity::class.java
                     else MainActivity::class.java
        startActivity(Intent(this, target))
        finish()
    }

    private fun afterAuth(json: JSONObject) = lifecycleScope.launch {
        val token = json.optString("session").takeIf { it.isNotEmpty() } ?: return@launch
        Session.setToken(token)
        try {
            val me = Api.get("/me") as? JSONObject ?: return@launch
            Session.setMe(me)
            goNext()
        } catch (e: Exception) {
            toastError(e as? Exception ?: Exception())
        }
    }

    private fun login() {
        val email = b.loginEmail.text?.toString()?.trim().orEmpty()
        val pw = b.loginPassword.text?.toString().orEmpty()
        if (email.isEmpty() || pw.isEmpty()) return
        val body = JSONObject().put("email", email).put("password", pw)
        lifecycleScope.launch {
            try {
                afterAuth(Api.post("/login", body) as JSONObject)
            } catch (e: Exception) {
                toastError(e)
            }
        }
    }

    private fun register() {
        val email = b.regEmail.text?.toString()?.trim().orEmpty()
        val username = b.regUsername.text?.toString()?.trim().orEmpty()
        val display = b.regDisplayName.text?.toString()?.trim().orEmpty()
        val pw = b.regPassword.text?.toString().orEmpty()
        val age = b.regAge.text?.toString()?.trim()?.toIntOrNull()
        if (email.isEmpty() || username.isEmpty() || pw.isEmpty() || age == null) return
        val gender = b.regGender.tagOfChecked()
        if (gender == null) {
            toastRes(R.string.pick_gender)
            return
        }
        if (age < 18) {
            toastRes(R.string.invalid_age)
            return
        }
        val body = JSONObject()
            .put("email", email)
            .put("username", username)
            .put("display_name", display.ifEmpty { username })
            .put("gender", gender)
            .put("age", age)
            .put("password", pw)
        lifecycleScope.launch {
            try {
                afterAuth(Api.post("/register", body) as JSONObject)
            } catch (e: Exception) {
                toastError(e)
            }
        }
    }

    private fun forgot() {
        val email = b.forgotEmail.text?.toString()?.trim().orEmpty()
        if (email.isEmpty()) return
        val body = JSONObject().put("email", email)
        lifecycleScope.launch {
            try {
                Api.post("/password/forgot", body)
                toastRes(R.string.forgot_sent)
                b.paneForgot.visibility = View.GONE
            } catch (e: Exception) {
                toastError(e)
            }
        }
    }

    private fun toastRes(res: Int) =
        Toast.makeText(this, res, Toast.LENGTH_SHORT).show()

    private fun legalLinks(): CharSequence {
        // opened in a browser: keep them on the plain HTTP origin so no
        // self-signed warning page; the API itself is pinned HTTPS.
        val base = Api.base().replaceFirst("https://", "http://")
        val text = getString(R.string.legal_links)
        val span = SpannableStringBuilder(text)
        fun link(label: String, path: String) {
            val start = text.indexOf(label)
            if (start < 0) return
            span.setSpan(object : ClickableSpan() {
                override fun onClick(widget: View) {
                    runCatching {
                        startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(base + path)))
                    }
                }
            }, start, start + label.length, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
        link("Privacy", "/legal-privacy.html")
        link("Terms", "/legal-terms.html")
        return span
    }
}
