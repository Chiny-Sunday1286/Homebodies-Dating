package app.homebodies

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import app.homebodies.databinding.FragmentDeckBinding
import app.homebodies.databinding.ItemCardBinding
import com.google.android.material.snackbar.Snackbar
import kotlinx.coroutines.launch
import org.json.JSONObject
import kotlin.math.abs

class DeckFragment : Fragment() {
    private var _b: FragmentDeckBinding? = null
    private val b get() = _b!!

    private val cards = ArrayDeque<Card>()
    private var lastPassed: Card? = null
    private var showingDemo = false

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?,
    ): View {
        _b = FragmentDeckBinding.inflate(inflater, container, false)
        return b.root
    }

    override fun onResume() {
        super.onResume()
        load()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _b = null
    }

    private fun load() {
        b.deckEmpty.visibility = View.VISIBLE
        b.deckEmpty.setText(R.string.deck_loading)
        b.deckStatus.text = ""
        viewLifecycleOwner.lifecycleScope.launch {
            try {
                val res = Api.get("/deck") as? JSONObject
                val arr = res?.optJSONArray("cards")
                showingDemo = false
                cards.clear()
                lastPassed = null
                if (arr != null) {
                    for (i in 0 until arr.length()) cards.add(Card.from(arr.getJSONObject(i)))
                }
                render()
            } catch (e: Exception) {
                // No network? The deck still renders — offline preview
                // on bundled samples keeps the whole GUI reachable.
                if (Session.isDemo() || (e is ApiError && e.code == 0)) {
                    showingDemo = true
                    cards.clear()
                    cards.addAll(Demo.cards())
                    render()
                } else {
                    b.deckEmpty.setText(R.string.offline_error)
                    requireActivity().toastError(e)
                }
            }
        }
    }

    private fun render() {
        b.deckFrame.removeAllViews()
        b.deckFrame.addView(b.deckEmpty)
        if (cards.isEmpty()) {
            b.deckEmpty.visibility = View.VISIBLE
            b.deckEmpty.setText(R.string.deck_empty)
            b.deckStatus.text = ""
        } else {
            b.deckEmpty.visibility = View.GONE
            b.deckStatus.text = if (showingDemo) getString(R.string.offline_mode)
                                else getString(R.string.deck_count, cards.size)
            // Depth stack: neighbours behind, top card last (front-most).
            for (offset in 2 downTo 1) {
                val peek = cards.getOrNull(cards.size - 1 - offset) ?: continue
                addCardView(peek, offset)
            }
            addCardView(cards.first(), 0)
        }
        setButtonsEnabled(cards.isNotEmpty())
    }

    private fun addCardView(card: Card, offset: Int) {
        val item = ItemCardBinding.inflate(layoutInflater, b.deckFrame, false)
        item.cardEmoji.text = cozyEmoji(card.username + card.name)
        item.cardNameAge.text = "${card.name}, ${card.age}"
        val meta = buildString {
            append(genderLabel(card.asJson()))
            if (isNotEmpty()) append(" · ")
            append("${card.distanceKm} km away")
        }
        item.cardMeta.text = meta
        item.cardBio.text = card.bio
        val lp = android.widget.FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT,
        )
        val inset = (14 * dp * offset).toInt()
        lp.setMargins(inset, inset / 2, inset, 0)
        item.root.layoutParams = lp
        item.root.alpha = if (offset == 0) 1f else 0.55f
        if (offset == 0) item.root.setBackgroundResource(R.drawable.bg_card_solid)
        item.root.translationZ = dp * (10 - offset * 3)
        b.deckFrame.addView(item.root)
    }

    private fun Card.asJson() = JSONObject()
        .put("gender", gender)

    private val dp get() = resources.displayMetrics.density

    private fun setButtonsEnabled(on: Boolean) {
        b.btnLike.isEnabled = on
        b.btnPass.isEnabled = on
        b.btnUndo.isEnabled = lastPassed != null
    }

    private fun swipe(value: Int) {
        val card = cards.removeFirstOrNull() ?: return
        setButtonsEnabled(cards.isNotEmpty() || value == 0)
        b.deckFrame.removeViewAt(b.deckFrame.childCount - 1)
        if (Session.isDemo()) { // offline sandbox: passes stay on the phone
            if (value == 0) lastPassed = card
            render()
            return
        }
        val body = JSONObject().put("target_id", card.id).put("value", value)
        viewLifecycleOwner.lifecycleScope.launch {
            try {
                val res = Api.post("/like", body) as? JSONObject
                if (value == 0) {
                    lastPassed = card
                    b.btnUndo.isEnabled = true
                }
                if (res?.optBoolean("matched") == true) {
                    val convId = res.optInt("conversation_id")
                    Snackbar.make(b.root, R.string.matched_toast, Snackbar.LENGTH_LONG)
                        .setAction(R.string.view_match) {
                            startActivity(ChatActivity.intent(requireContext(), convId, card.name))
                        }
                        .show()
                }
                render()
            } catch (e: Exception) {
                cards.addFirst(card) // put them back, try again with connection
                render()
                requireActivity().toastError(e)
            } finally {
                b.btnUndo.isEnabled = lastPassed != null
            }
        }
    }

    private fun undo() {
        val card = lastPassed ?: return
        lastPassed = null
        if (Session.isDemo()) { cards.addFirst(card); render(); return }
        val body = JSONObject().put("target_id", card.id).put("value", 1)
        viewLifecycleOwner.lifecycleScope.launch {
            try {
                Api.post("/rematch", body)
                cards.addFirst(card)
                render()
            } catch (e: Exception) {
                lastPassed = card
                requireActivity().toastError(e)
            }
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        b.btnLike.setOnClickListener { swipe(1) }
        b.btnPass.setOnClickListener { swipe(0) }
        b.btnUndo.setOnClickListener { undo() }
    }
}
