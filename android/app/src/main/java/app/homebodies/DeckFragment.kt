package app.homebodies

import android.annotation.SuppressLint
import android.graphics.Color
import android.os.Bundle
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import app.homebodies.databinding.DialogMatchBinding
import app.homebodies.databinding.FragmentDeckBinding
import app.homebodies.databinding.ItemCardBinding
import app.homebodies.databinding.SheetProfileBinding
import com.google.android.material.chip.Chip
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.launch
import org.json.JSONObject
import kotlin.math.abs
import kotlin.math.min

class DeckFragment : Fragment() {
    private var _b: FragmentDeckBinding? = null
    private val b get() = _b!!

    private val cards = ArrayDeque<Card>()
    private var lastPassed: Card? = null
    private var showingDemo = false
    private var animating = false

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
                    // Keep the deck the user has been swiping; only seed it once.
                    if (DemoState.deck == null) DemoState.deck = Demo.cards().toMutableList()
                    cards.clear()
                    cards.addAll(DemoState.deck!!.filterNot { DemoState.isBlocked(it.id) })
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
        // Spec 5.3: pausing discovery hides the deck without deleting anything.
        if (Session.paused()) {
            b.deckEmpty.visibility = View.VISIBLE
            b.deckEmpty.setText(R.string.paused_deck)
            b.deckStatus.text = getString(R.string.paused_status)
            setButtonsEnabled(false)
            return
        }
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
        bindCardPhoto(item, card)
        item.cardNameAge.text = "${card.name}, ${card.age}"
        val meta = buildString {
            append(genderLabel(card.asJson()))
            if (isNotEmpty()) append(" · ")
            append(card.areaLabel())
            if (card.likedYou) {
                if (isNotEmpty()) append(" · ")
                append(getString(R.string.liked_you))
            }
        }
        item.cardMeta.text = meta
        item.cardLangs.text = if (card.languages.isEmpty()) ""
            else getString(R.string.languages_label, card.languages.joinToString(", "))
        item.cardLangs.visibility =
            if (card.languages.isEmpty()) View.GONE else View.VISIBLE
        item.cardBio.text = card.bio
        if (offset == 0 && card.promptQ.isNotEmpty()) {
            item.cardPromptQ.visibility = View.VISIBLE
            item.cardPromptA.visibility = View.VISIBLE
            item.cardPromptQ.text = card.promptQ
            item.cardPromptA.text = card.promptA
        }
        item.cardHint.visibility = if (offset == 0) View.VISIBLE else View.GONE
        val lp = android.widget.FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT,
        )
        val inset = (14 * dp * offset).toInt()
        lp.setMargins(inset, inset / 2, inset, 0)
        item.root.layoutParams = lp
        item.root.alpha = if (offset == 0) 1f else 0.55f
        if (offset == 0) item.root.setBackgroundResource(R.drawable.bg_card_solid)
        item.root.translationZ = dp * (10 - offset * 3)
        if (offset == 0) attachSwipe(item, card)
        b.deckFrame.addView(item.root)
    }

    /** Her lead photo, or the emoji tile if she has none yet. */
    private fun bindCardPhoto(item: ItemCardBinding, card: Card) {
        val refs = card.photos
        if (refs.isEmpty()) {
            item.cardPhoto.visibility = View.GONE
            item.cardPhotoCount.visibility = View.GONE
            item.cardEmoji.visibility = View.VISIBLE
            item.cardEmoji.text = cozyEmoji(card.username + card.name)
            return
        }
        item.cardEmoji.visibility = View.GONE
        item.cardPhoto.visibility = View.VISIBLE
        item.cardPhoto.setImageResource(Photos.resOf(refs[0]))
        item.cardPhoto.contentDescription = Photos.label(requireContext(), card.name, 0, refs.size)
        item.cardPhotoCount.visibility = if (refs.size > 1) View.VISIBLE else View.GONE
        item.cardPhotoCount.text = getString(R.string.photo_more, refs.size - 1)
    }

    /** Drag the top card: stamps fade in, past 30% of the width it flies away. */
    @SuppressLint("ClickTouchListener")
    private fun attachSwipe(item: ItemCardBinding, card: Card) {
        val root = item.root
        var downX = 0f
        var moved = false
        root.setOnTouchListener { v, e ->
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downX = e.rawX
                    moved = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    if (animating) return@setOnTouchListener true
                    val dx = e.rawX - downX
                    if (abs(dx) > 10 * dp) moved = true
                    v.translationX = dx
                    v.rotation = dx / 60f
                    paintStamp(item, dx)
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    if (animating) return@setOnTouchListener true
                    val dx = v.translationX
                    val w = b.deckFrame.width.toFloat()
                    when {
                        e.actionMasked == MotionEvent.ACTION_CANCEL -> snapBack(v, item)
                        abs(dx) > w * 0.30f -> {
                            animating = true
                            flyOut(v, dx > 0) { animating = false; swipe(if (dx > 0) 1 else 0) }
                        }
                        !moved && e.actionMasked == MotionEvent.ACTION_UP -> {
                            snapBack(v, item)
                            openProfile(card)
                        }
                        else -> snapBack(v, item)
                    }
                    true
                }
                else -> false
            }
        }
    }

    private fun paintStamp(item: ItemCardBinding, dx: Float) {
        val threshold = b.deckFrame.width * 0.30f
        if (abs(dx) < 12 * dp) {
            item.cardStamp.visibility = View.GONE
            return
        }
        val like = dx > 0
        item.cardStamp.visibility = View.VISIBLE
        item.cardStamp.alpha = min(1f, abs(dx) / threshold)
        item.cardStamp.setText(if (like) R.string.stamp_like else R.string.stamp_pass)
        item.cardStamp.setBackgroundResource(
            if (like) R.drawable.bg_stamp_like else R.drawable.bg_stamp_pass
        )
        item.cardStamp.setTextColor(
            Color.parseColor(if (like) "#16A34A" else "#E11D48")
        )
    }

    private fun snapBack(v: View, item: ItemCardBinding) {
        item.cardStamp.visibility = View.GONE
        v.animate().translationX(0f).rotation(0f).alpha(1f).setDuration(180).start()
    }

    private fun flyOut(v: View, like: Boolean, then: () -> Unit) {
        v.animate()
            .translationX(if (like) b.deckFrame.width * 1.4f else -b.deckFrame.width * 1.4f)
            .rotation(if (like) 14f else -14f)
            .alpha(0f)
            .setDuration(220)
            .withEndAction(then)
            .start()
    }

    /** Pass/Like buttons do the same fling the drag does. */
    private fun flyTop(like: Boolean) {
        val top = b.deckFrame.takeIf { it.childCount > 1 }?.let { it.getChildAt(it.childCount - 1) }
            ?: return
        if (animating) return
        animating = true
        setButtonsEnabled(false)
        flyOut(top, like) { animating = false; swipe(if (like) 1 else 0) }
    }

    /** Sheet photos: the lead frame plus a strip of the rest, tappable. */
    private fun bindSheetPhotos(s: SheetProfileBinding, card: Card) {
        val refs = card.photos
        if (refs.isEmpty()) {
            s.sheetPhoto.visibility = View.GONE
            s.sheetPhotoCount.visibility = View.GONE
            s.sheetThumbs.visibility = View.GONE
            s.sheetPhotoNote.visibility = View.GONE
            s.sheetEmoji.visibility = View.VISIBLE
            s.sheetEmoji.text = cozyEmoji(card.username + card.name)
            return
        }
        s.sheetEmoji.visibility = View.GONE
        var shown = 0
        fun paint(i: Int) {
            shown = i
            s.sheetPhoto.setImageResource(Photos.resOf(refs[i]))
            s.sheetPhoto.contentDescription = Photos.label(requireContext(), card.name, i, refs.size)
            s.sheetPhotoCount.text = getString(R.string.photo_index, i + 1, refs.size)
        }
        paint(0)
        s.sheetPhoto.setOnClickListener {
            Photos.browse(requireActivity(), card.name, refs, shown, card.name to card.id)
        }
        s.sheetThumbs.removeAllViews()
        if (refs.size > 1) {
            refs.forEachIndexed { i, ref ->
                s.sheetThumbs.addView(
                    Photos.thumb(requireContext(), ref,
                        Photos.label(requireContext(), card.name, i, refs.size), 56).apply {
                        setOnClickListener { paint(i) }
                    })
            }
        } else {
            s.sheetThumbs.visibility = View.GONE
        }
    }

    /** Tap the card: her whole profile — interests, prompt, decision buttons. */
    private fun openProfile(card: Card) {
        val s = SheetProfileBinding.inflate(layoutInflater)
        bindSheetPhotos(s, card)
        s.sheetName.text = "${card.name}, ${card.age}"
        s.sheetMeta.text = buildString {
            append(genderLabel(card.asJson()))
            if (isNotEmpty()) append(" · ")
            append(card.areaLabel())
        }
        if (card.languages.isEmpty()) {
            s.sheetLanguages.visibility = View.GONE
        } else {
            s.sheetLanguages.visibility = View.VISIBLE
            s.sheetLanguages.text =
                getString(R.string.languages_label, card.languages.joinToString(", "))
        }
        s.sheetBio.text = card.bio
        if (card.promptQ.isEmpty()) {
            s.sheetPromptQ.visibility = View.GONE
            s.sheetPromptA.visibility = View.GONE
        } else {
            s.sheetPromptQ.text = card.promptQ
            s.sheetPromptA.text = card.promptA
        }
        card.interests.forEach { tag ->
            s.sheetInterests.addView(Chip(requireContext()).apply {
                text = tag
                isClickable = false
                isCheckable = false
            })
        }
        val dlg = MaterialAlertDialogBuilder(requireContext()).setView(s.root).create()
        s.btnSheetPass.setOnClickListener { dlg.dismiss(); flyTop(false) }
        s.btnSheetLike.setOnClickListener { dlg.dismiss(); flyTop(true) }
        s.btnSheetReport.setOnClickListener {
            dlg.dismiss()
            ReportUi.show(requireActivity() as androidx.fragment.app.FragmentActivity, card.name, card.id)
        }
        s.btnSheetBlock.setOnClickListener {
            dlg.dismiss()
            MaterialAlertDialogBuilder(requireContext())
                .setMessage(getString(R.string.block_confirm, card.name))
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.sheet_block) { _, _ ->
                    DemoState.block(card.id)
                    cards.removeAll { it.id == card.id }
                    cards.removeFirstOrNull()
                    render()
                    Toast.makeText(requireContext(), R.string.block_done, Toast.LENGTH_LONG).show()
                }
                .show()
        }
        dlg.show()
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
        b.deckFrame.removeViewAt(b.deckFrame.childCount - 1)
        if (Session.isDemo()) { // offline sandbox: decisions stay on the phone
            if (value == 0) lastPassed = card
            DemoState.deck?.remove(card)
            if (value == 1 && card.likedYou) {
                matchMade(card, DemoState.spark(card))
            }
            render()
            (requireActivity() as? MainActivity)?.refreshBadge()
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
                    matchMade(card, res.optInt("conversation_id"))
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

    /** Someone liked you back: celebrate, then offer the conversation. */
    private fun matchMade(card: Card, convId: Int) {
        if (!isAdded) return
        Notifier.match(requireContext(), card.name)
        val d = DialogMatchBinding.inflate(layoutInflater)
        d.matchName.text = getString(R.string.match_sub, card.name)
        MaterialAlertDialogBuilder(requireContext())
            .setView(d.root)
            .setPositiveButton(R.string.match_view) { _, _ ->
                startActivity(ChatActivity.intent(requireContext(), convId, card.name, card.id))
            }
            .setNegativeButton(R.string.match_keep, null)
            .show()
    }

    private fun undo() {
        val card = lastPassed ?: return
        lastPassed = null
        if (Session.isDemo()) {
            cards.addFirst(card)
            DemoState.deck?.add(0, card)
            render()
            return
        }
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
        b.btnLike.setOnClickListener { flyTop(true) }
        b.btnPass.setOnClickListener { flyTop(false) }
        b.btnUndo.setOnClickListener { undo() }
    }
}
