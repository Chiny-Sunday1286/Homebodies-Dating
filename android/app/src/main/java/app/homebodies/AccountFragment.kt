package app.homebodies

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.appcompat.app.AppCompatDelegate
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import app.homebodies.databinding.FragmentAccountBinding
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.launch
import org.json.JSONObject

class AccountFragment : Fragment() {
    private var _b: FragmentAccountBinding? = null
    private val b get() = _b!!

    private lateinit var form: SettingsForm
    private lateinit var profile: ProfileForm
    private var bound = false

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?,
    ): View {
        _b = FragmentAccountBinding.inflate(inflater, container, false)
        return b.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        form = SettingsForm(b.form)
        profile = ProfileForm(b.profileForm)
        bind(Session.ensureMe() ?: Demo.me())
        b.groupTheme.checkTag(Session.themeTag())

        b.groupTheme.setOnCheckedStateChangeListener { _, ids ->
            val id = ids.firstOrNull() ?: return@setOnCheckedStateChangeListener
            when (id) {
                b.themeSystem.id -> Session.setThemeTag("system")
                b.themeLight.id -> Session.setThemeTag("light")
                b.themeDark.id -> Session.setThemeTag("dark")
            }
            AppCompatDelegate.setDefaultNightMode(Session.nightMode())
        }

        // Offline test build: no server configured, so no server card.
        if (BuildConfig.API_BASE.contains(".invalid")) {
            b.serverSection.visibility = View.GONE
        }

        b.btnSaveProfile.setOnClickListener { saveProfile() }
        b.btnSavePrefs.setOnClickListener { savePrefs() }
        // Spec: optional filters must be easy to clear — so clearing saves too.
        b.form.btnClearFilters.setOnClickListener {
            b.form.groupHeight.checkTag("any")
            b.form.groupEducation.checkTags(emptyList())
            savePrefs()
            Toast.makeText(requireContext(), R.string.filters_cleared, Toast.LENGTH_SHORT).show()
        }
        b.btnSaveServer.setOnClickListener {
            Api.setServer(b.inputServer.text?.toString())
            Toast.makeText(requireContext(), R.string.saved_toast, Toast.LENGTH_SHORT).show()
            b.currentServer.text = Api.base()
        }
        b.btnSignOut.setOnClickListener { signOut() }
        b.btnDeleteAccount.setOnClickListener { confirmDelete() }
        b.btnSafetyCenter.setOnClickListener { startActivity(SafetyActivity.intent(requireContext())) }

        // Discovery pause + notification categories persist locally.
        b.switchPause.isChecked = Session.paused()
        b.switchPause.setOnCheckedChangeListener { _, on ->
            Session.setPaused(on)
            Toast.makeText(
                requireContext(),
                if (on) R.string.paused_status else R.string.saved_toast,
                Toast.LENGTH_SHORT,
            ).show()
        }
        b.switchNotifMatches.isChecked = Session.notifMatches()
        b.switchNotifMatches.setOnCheckedChangeListener { _, on -> Session.setNotifMatches(on) }
        b.switchNotifMessages.isChecked = Session.notifMessages()
        b.switchNotifMessages.setOnCheckedChangeListener { _, on -> Session.setNotifMessages(on) }
        b.switchNotifSafety.isChecked = Session.notifSafety()
        b.switchNotifSafety.setOnCheckedChangeListener { _, on -> Session.setNotifSafety(on) }
        b.switchNotifAccount.isChecked = Session.notifAccount()
        b.switchNotifAccount.setOnCheckedChangeListener { _, on -> Session.setNotifAccount(on) }
    }

    override fun onResume() {
        super.onResume()
        refreshMe()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _b = null
        bound = false
    }

    private fun bind(me: JSONObject?) {
        if (me == null || bound) return
        bound = true
        b.inputDisplayName.setText(me.optString("display_name"))
        b.inputBio.setText(me.optString("bio"))
        profile.fill(me)
        bindMyPhotos(me)
        renderStrength(me)
        form.fill(me.optJSONObject("settings"))
        b.currentServer.text = Api.base()
        val override = Session.prefsStore().getString("server_override", null)
        if (!override.isNullOrBlank()) b.inputServer.setText(override)
    }

    /** Sample photos standing in for the ones you would add yourself. */
    private fun bindMyPhotos(me: JSONObject) {
        val refs = Photos.refsOf(me)
        b.myPhotos.removeAllViews()
        if (refs.isEmpty()) {
            b.myPhotos.visibility = View.GONE
            b.myPhotosNote.visibility = View.GONE
            return
        }
        b.myPhotos.visibility = View.VISIBLE
        b.myPhotosNote.visibility = View.VISIBLE
        val who = me.optString("display_name")
        refs.take(4).forEachIndexed { i, ref ->
            b.myPhotos.addView(Photos.thumb(
                requireContext(), ref, Photos.label(requireContext(), who, i, refs.size), 72))
        }
    }

    private fun refreshMe() {
        viewLifecycleOwner.lifecycleScope.launch {
            try {
                val me = Api.get("/me") as? JSONObject ?: return@launch
                Session.setMe(me)
                bind(me)
            } catch (e: Exception) {
                if (!bound) bind(Demo.me())
                if (!Session.isDemo()) requireActivity().toastError(e)
            }
        }
    }

    /**
     * How filled-in the profile looks, with one suggestion next to it. Never
     * gates anything: a thin profile still swipes like a full one.
     */
    private fun renderStrength(me: JSONObject) {
        val (score, hint) = profileStrength(me)
        b.strengthLabel.text = getString(R.string.strength_pct, score)
        b.strengthMeter.setProgressCompat(score, true)
        if (hint == null) {
            b.strengthHint.text = getString(R.string.strength_full)
            b.strengthHint.visibility = View.GONE
        } else {
            b.strengthHint.text = getString(hint)
            b.strengthHint.visibility = View.VISIBLE
        }
    }

    private fun saveProfile() {
        val body = profile.collect()
            .put("display_name", b.inputDisplayName.text?.toString()?.trim().orEmpty())
            .put("bio", b.inputBio.text?.toString()?.trim().orEmpty())
        if (Session.isDemo()) {
            // Offline build: keep the edits locally so the profile acts saved.
            Session.setProfilePatch(body)
            renderStrength(Session.ensureMe() ?: Demo.me())
            Toast.makeText(requireContext(), R.string.saved_toast, Toast.LENGTH_SHORT).show()
            return
        }
        viewLifecycleOwner.lifecycleScope.launch {
            try {
                Api.put("/profile", body)
                Toast.makeText(requireContext(), R.string.saved_toast, Toast.LENGTH_SHORT).show()
            } catch (e: Exception) {
                requireActivity().toastError(e)
            }
        }
    }

    private fun savePrefs() {
        val settings = form.collect()
        if (settings == null) {
            Toast.makeText(requireContext(), R.string.age_range_bad, Toast.LENGTH_SHORT).show()
            return
        }
        if (Session.isDemo()) {
            // Offline build: answers live in the local profile, which is also
            // where the strength meter reads interests from.
            Session.setProfilePatch(JSONObject().put("settings", settings))
            renderStrength(Session.ensureMe() ?: Demo.me())
            Toast.makeText(requireContext(), R.string.saved_toast, Toast.LENGTH_SHORT).show()
            return
        }
        viewLifecycleOwner.lifecycleScope.launch {
            try {
                Api.put("/settings", JSONObject().put("settings", settings))
                Toast.makeText(requireContext(), R.string.saved_toast, Toast.LENGTH_SHORT).show()
            } catch (e: Exception) {
                requireActivity().toastError(e)
            }
        }
    }

    private fun signOut() {
        viewLifecycleOwner.lifecycleScope.launch {
            runCatching { Api.post("/logout") }
            Session.logout()
            requireActivity().goAuth()
        }
    }

    private fun confirmDelete() {
        MaterialAlertDialogBuilder(requireContext())
            .setMessage(R.string.delete_confirm)
            .setNegativeButton(android.R.string.cancel, null)
            .setPositiveButton(R.string.delete_account) { _, _ ->
                viewLifecycleOwner.lifecycleScope.launch {
                    try {
                        Api.delete("/account")
                        Toast.makeText(requireContext(), R.string.delete_done, Toast.LENGTH_LONG).show()
                    } catch (e: Exception) {
                        requireActivity().toastError(e)
                    } finally {
                        Session.logout()
                        requireActivity().goAuth()
                    }
                }
            }
            .show()
    }
}
