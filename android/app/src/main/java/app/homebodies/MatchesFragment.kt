package app.homebodies

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import app.homebodies.databinding.FragmentMatchesBinding
import app.homebodies.databinding.ItemMatchBinding
import kotlinx.coroutines.launch

class MatchesFragment : Fragment() {
    private var _b: FragmentMatchesBinding? = null
    private val b get() = _b!!

    private val items = mutableListOf<MatchItem>()
    private lateinit var adapter: Adapter

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?,
    ): View {
        _b = FragmentMatchesBinding.inflate(inflater, container, false)
        return b.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        adapter = Adapter()
        b.matchesList.layoutManager = LinearLayoutManager(requireContext())
        b.matchesList.adapter = adapter
        b.refresh.setOnRefreshListener { load() }
    }

    override fun onResume() {
        super.onResume()
        // Opening Matches spends the "new match" badge.
        if (DemoState.newMatches > 0) {
            DemoState.newMatches = 0
            (requireActivity() as? MainActivity)?.refreshBadge()
        }
        load()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _b = null
    }

    private fun load() {
        b.refresh.isRefreshing = true
        viewLifecycleOwner.lifecycleScope.launch {
            try {
                val res = Api.get("/matches") as? org.json.JSONObject
                val arr = res?.optJSONArray("matches")
                items.clear()
                if (arr != null) {
                    for (i in 0 until arr.length()) items.add(MatchItem.from(arr.getJSONObject(i)))
                }
                adapter.notifyDataSetChanged()
                b.matchesEmpty.visibility = if (items.isEmpty()) View.VISIBLE else View.GONE
            } catch (e: Exception) {
                if (Session.isDemo() || (e is ApiError && e.code == 0)) {
                    items.clear()
                    items.addAll(0, DemoState.visibleMatches()) // matches you sparked on the deck
                    items.addAll(Demo.matches().filter {
                        !DemoState.isBlocked(it.card.id) && !DemoState.isUnmatched(it.convId)
                    })
                    adapter.notifyDataSetChanged()
                    b.matchesEmpty.visibility = if (items.isEmpty()) View.VISIBLE else View.GONE
                } else {
                    requireActivity().toastError(e)
                }
            } finally {
                b.refresh.isRefreshing = false
            }
        }
    }

    private inner class Adapter : RecyclerView.Adapter<Adapter.Holder>() {
        inner class Holder(val item: ItemMatchBinding) : RecyclerView.ViewHolder(item.root)

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
            Holder(ItemMatchBinding.inflate(layoutInflater, parent, false))

        override fun getItemCount() = items.size

        override fun onBindViewHolder(holder: Holder, position: Int) {
            val m = items[position]
            val refs = m.card.photos
            if (refs.isEmpty()) {
                holder.item.matchPhoto.visibility = View.GONE
                holder.item.matchEmoji.visibility = View.VISIBLE
                holder.item.matchEmoji.text = cozyEmoji(m.card.username + m.card.name)
            } else {
                holder.item.matchEmoji.visibility = View.GONE
                holder.item.matchPhoto.visibility = View.VISIBLE
                holder.item.matchPhoto.setImageResource(Photos.resOf(refs[0]))
                holder.item.matchPhoto.contentDescription =
                    Photos.label(requireContext(), m.card.name, 0, refs.size)
            }
            holder.item.matchName.text = "${m.card.name}, ${m.card.age}"
            holder.item.matchStatus.text = when {
                m.expired -> getString(R.string.match_expired)
                !m.canMessage -> getString(R.string.match_waiting)
                m.lastBody == null -> getString(R.string.match_say_hi)
                else -> ""
            }
            holder.item.matchPreview.text = if (DemoState.isCleared(m.convId)) "" else m.lastBody?.let {
                if (m.lastMine) "You: $it" else it
            } ?: ""
            holder.item.root.setOnClickListener {
                startActivity(ChatActivity.intent(requireContext(), m.convId, m.card.name, m.card.id))
            }
        }
    }
}
