package app.homebodies

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.fragment.app.Fragment
import app.homebodies.databinding.FragmentDiscoverBinding
import app.homebodies.databinding.ItemDiscoverBinding

/**
 * Discover (v0.7.0): the quiz-built daily list. Sections and reasons come from
 * [Discover]; this fragment only paints them, opens the same profile sheet as
 * the deck, and sends Like through [Decisions] so matches still fire.
 */
class DiscoverFragment : Fragment() {
    private var _b: FragmentDiscoverBinding? = null
    private val b get() = _b!!

    /** Liked/blocked this session — they drop out without refetching anything. */
    private val decided = mutableSetOf<Int>()

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?,
    ): View {
        _b = FragmentDiscoverBinding.inflate(inflater, container, false)
        return b.root
    }

    override fun onResume() {
        super.onResume()
        render()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _b = null
    }

    private fun render() {
        b.discoverSections.removeAllViews()
        b.discoverStatus.text = ""
        b.discoverEmpty.visibility = View.GONE

        // Spec 5.3: pausing discovery hides the list, never deletes anything.
        if (Session.paused()) {
            b.discoverStatus.text = getString(R.string.paused_status)
            showEmpty(R.string.paused_deck)
            return
        }

        val me = Session.ensureMe() ?: Demo.me()
        if (!Discover.answered(me)) {
            showEmpty(R.string.discover_empty_quiz)
            return
        }

        // One shared deck: likes from Discover and the deck stay in step.
        if (DemoState.deck == null) DemoState.deck = Demo.cards().toMutableList()
        val blocked = Demo.cards().map { it.id }.filter { DemoState.isBlocked(it) }.toSet()
        val people = (DemoState.deck ?: Demo.cards())
            .filter { !decided.contains(it.id) && !DemoState.isBlocked(it.id) }

        val sections = Discover.sections(me, people, blocked)
        if (sections.isEmpty()) {
            // An empty list with filters on is the filters' doing, not an empty town.
            showEmpty(if (Discover.Filters.of(me).active > 0) R.string.filters_empty
                      else R.string.discover_empty_none)
            return
        }

        val shown = sections.sumOf { it.items.size }
        val filters = Discover.Filters.of(me).active
        b.discoverStatus.text = if (filters > 0) resources.getQuantityString(
                R.plurals.discover_count_filters, shown, shown, filters,
            ) else resources.getQuantityString(R.plurals.discover_count, shown, shown)
        sections.forEach { section ->
            b.discoverSections.addView(sectionHeader(section.titleRes))
            section.items.forEach { addRow(it) }
        }
    }

    private fun sectionHeader(titleRes: Int): TextView =
        TextView(requireContext()).apply {
            setText(titleRes)
            setTextAppearance(R.style.SectionTitle)
            layoutParams = ViewGroup.MarginLayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT,
            ).apply {
                val d = resources.displayMetrics.density
                topMargin = (18 * d).toInt()
                bottomMargin = (2 * d).toInt()
            }
            setPadding(0, 0, 0, 0)
        }

    private fun addRow(item: Discover.Item) {
        val card = item.card
        val ctx = requireContext()
        val row = ItemDiscoverBinding.inflate(layoutInflater, b.discoverSections, false)

        if (card.photos.isEmpty()) {
            row.discoverPhoto.visibility = View.GONE
            row.discoverEmoji.visibility = View.VISIBLE
            row.discoverEmoji.text = cozyEmoji(card.username + card.name)
        } else {
            row.discoverPhoto.visibility = View.VISIBLE
            row.discoverPhoto.setImageResource(Photos.resOf(card.photos[0]))
            row.discoverPhoto.contentDescription =
                Photos.label(ctx, card.name, 0, card.photos.size)
        }
        row.discoverName.text = getString(R.string.discover_name_age, card.name, card.age)
        row.discoverReason.text = reasonText(item)

        row.btnDiscoverLike.contentDescription =
            getString(R.string.discover_like_cd, card.name)
        row.btnDiscoverLike.setOnClickListener { like(card) }

        row.root.setOnClickListener {
            ProfileSheet.show(
                this, card,
                onLike = { like(card) },
                onPass = null,
                onBlocked = {
                    decided.add(card.id)
                    render()
                },
            )
        }
        b.discoverSections.addView(row.root)
    }

    /** A row's "why you two" line, with its single optional format argument. */
    private fun reasonText(item: Discover.Item): String {
        if (item.reasonArg.isEmpty()) return getString(item.reasonRes)
        val arg: Any = item.reasonArg.toIntOrNull() ?: item.reasonArg
        return getString(item.reasonRes, arg)
    }

    private fun like(card: Card) {
        decided.add(card.id)
        Decisions.like(this, card) { render() }
    }

    private fun showEmpty(res: Int) {
        b.discoverEmpty.visibility = View.VISIBLE
        b.discoverEmpty.setText(res)
    }
}
