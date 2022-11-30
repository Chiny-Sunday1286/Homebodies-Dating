package app.homebodies

import androidx.fragment.app.Fragment
import android.view.View
import androidx.lifecycle.lifecycleScope
import app.homebodies.databinding.DialogMatchBinding
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.launch
import org.json.JSONObject

/**
 * The one Like path (v0.7.0): the deck and Discover both go through here so a
 * like always removes the person from the shared demo deck, sparks a match
 * when they already liked you, and fires the same celebration + badge.
 */
object Decisions {

    fun like(fragment: Fragment, card: Card, onDone: () -> Unit = {}) {
        if (!fragment.isAdded) return
        val activity = fragment.requireActivity()

        if (Session.isDemo()) {
            DemoState.deck?.removeAll { it.id == card.id }
            if (card.likedYou) celebrate(fragment, card, DemoState.spark(card))
            (activity as? MainActivity)?.refreshBadge()
            onDone()
            return
        }

        fragment.viewLifecycleOwner.lifecycleScope.launch {
            try {
                val body = JSONObject().put("target_id", card.id).put("value", 1)
                val res = Api.post("/like", body) as? JSONObject
                if (res?.optBoolean("matched") == true) {
                    celebrate(fragment, card, res.optInt("conversation_id"))
                }
                onDone()
            } catch (e: Exception) {
                activity.toastError(e)
            }
        }
    }

    /** Someone liked you back: celebrate, then offer the conversation. */
    fun celebrate(fragment: Fragment, card: Card, convId: Int) {
        if (!fragment.isAdded) return
        val ctx = fragment.requireContext()
        Notifier.match(ctx, card.name)
        val d = DialogMatchBinding.inflate(fragment.layoutInflater)
        d.matchName.text = fragment.getString(R.string.match_sub, card.name)
        // Their photo, and mine if I added one — my initial until then.
        val mineRefs = Photos.refsOf(Session.ensureMe() ?: Demo.me())
        val mine = mineRefs.firstOrNull { Photos.localFile(it) != null }
        if (mine != null) {
            d.matchMeTile.visibility = View.GONE
            d.matchPhotoMe.visibility = View.VISIBLE
            Photos.into(d.matchPhotoMe, mine)
        } else {
            d.matchMeTile.text = card.name.take(1).uppercase()
        }
        val refs = card.photos
        Photos.into(d.matchPhotoThem, refs.firstOrNull())
        d.matchPhotoThem.contentDescription =
            Photos.label(ctx, card.name, 0, maxOf(1, refs.size))
        MaterialAlertDialogBuilder(ctx)
            .setView(d.root)
            .setPositiveButton(R.string.match_view) { _, _ ->
                fragment.startActivity(
                    ChatActivity.intent(ctx, convId, card.name, card.id)
                )
            }
            .setNegativeButton(R.string.match_keep, null)
            .show()
    }
}
