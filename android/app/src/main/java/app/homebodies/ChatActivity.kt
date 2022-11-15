package app.homebodies

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import app.homebodies.databinding.ActivityChatBinding
import app.homebodies.databinding.ItemMessageBinding
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class ChatActivity : AppCompatActivity() {
    private lateinit var b: ActivityChatBinding

    private var convId = 0
    private val msgs = mutableListOf<Msg>()
    private lateinit var adapter: Adapter
    private var canMessage = true
    private var firstPaint = true

    private val ticker = Handler(Looper.getMainLooper())
    private val tick = object : Runnable {
        override fun run() {
            load(quiet = true)
            ticker.postDelayed(this, 8_000)
        }
    }

    // Offline sandbox: her typing bubble and reply land on this clock.
    private val demoClock = Handler(Looper.getMainLooper())

    companion object {
        private const val EXTRA_CONV = "conv_id"
        private const val EXTRA_NAME = "peer_name"

        private const val TYPING_ID = -2

        fun intent(context: Context, convId: Int, name: String) =
            Intent(context, ChatActivity::class.java)
                .putExtra(EXTRA_CONV, convId)
                .putExtra(EXTRA_NAME, name)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Session.init(this)
        if (!Session.hasToken() && !Session.isDemo()) {
            goAuth()
            return
        }
        b = ActivityChatBinding.inflate(layoutInflater)
        androidx.core.view.WindowCompat.setDecorFitsSystemWindows(window, false)
        setContentView(b.root)

        convId = intent.getIntExtra(EXTRA_CONV, 0)
        b.peerName.text = intent.getStringExtra(EXTRA_NAME).orEmpty()
        b.btnBack.setOnClickListener { finish() }

        adapter = Adapter()
        b.messages.layoutManager = LinearLayoutManager(this).apply { stackFromEnd = true }
        b.messages.adapter = adapter

        b.btnSend.setOnClickListener { send() }
        // The mock's suggestion chips: tap one, it becomes your message.
        listOf(b.iceChip1, b.iceChip2, b.iceChip3, b.iceChip4).forEach { chip ->
            chip.setOnClickListener {
                b.chatInput.setText(chip.text)
                send()
            }
        }
    }

    override fun onResume() {
        super.onResume()
        load(quiet = false)
        if (!Session.isDemo()) ticker.postDelayed(tick, 8_000)
    }

    override fun onPause() {
        super.onPause()
        ticker.removeCallbacks(tick)
        demoClock.removeCallbacksAndMessages(null)
    }

    /** Wren hasn't made her move; every other demo thread is open. */
    private fun demoOpen() = convId != 9102

    private fun load(quiet: Boolean) {
        if (Session.isDemo()) { paintDemo(); return }
        lifecycleScope.launch {
            try {
                val res = Api.get("/matches/$convId/messages") as? JSONObject ?: return@launch
                canMessage = res.optBoolean("can_message")
                val peer = res.optJSONObject("peer")
                if (peer != null) {
                    b.peerName.text = "${peer.optString("display_name")}, ${peer.optInt("age")}"
                    b.peerStatus.text = "${genderLabel(peer)} · ${peer.optInt("distance_km")} km away"
                }
                val arr = res.optJSONArray("messages")
                val grew = arr != null && arr.length() != msgs.size
                msgs.clear()
                if (arr != null) {
                    for (i in 0 until arr.length()) msgs.add(Msg.from(arr.getJSONObject(i)))
                }
                paintThread(canMessage)
                if (grew || firstPaint) {
                    b.messages.scrollToPosition(msgs.size - 1)
                    firstPaint = false
                }
            } catch (e: Exception) {
                if (!quiet) toastError(e)
            }
        }
    }

    private fun paintThread(open: Boolean) {
        adapter.notifyDataSetChanged()
        // Empty + open: "Break the ice" with the gradient-dot chips.
        b.chatEmpty.visibility = if (msgs.isEmpty() && open) View.VISIBLE else View.GONE
        b.chatInput.visibility = if (open) View.VISIBLE else View.GONE
        b.btnSend.visibility = if (open) View.VISIBLE else View.GONE
        b.chatLocked.visibility = if (open) View.GONE else View.VISIBLE
    }

    /** Offline test build: the thread renders from bundled samples, on-device. */
    private var demoPainted = false
    private fun paintDemo() {
        if (!demoPainted) {
            demoPainted = true
            val nora = convId == 9101
            val fresh = DemoState.cardFor(convId)
            b.peerName.text = when {
                nora -> "Nora, 27"
                convId == 9102 -> "Wren, 26"
                fresh != null -> "${fresh.name}, ${fresh.age}"
                else -> intent.getStringExtra(EXTRA_NAME).orEmpty()
            }
            b.peerStatus.text = when {
                nora -> "woman · 3 km away"
                convId == 9102 -> "nonbinary · 12 km away"
                fresh != null -> "${genderLabel(JSONObject().put("gender", fresh.gender))} · ${fresh.distanceKm} km away"
                else -> ""
            }
            firstPaint = false
        }
        msgs.clear()
        refreshDemoMsgs()
        paintThread(demoOpen())
        if (msgs.isNotEmpty()) b.messages.scrollToPosition(msgs.size - 1)
    }

    private fun send() {
        val text = b.chatInput.text?.toString()?.trim().orEmpty()
        if (text.isEmpty()) return
        b.chatInput.setText("")
        if (Session.isDemo()) {
            val thread = DemoState.thread(convId)
            thread.add(Msg(9_000 + thread.size, true, text, System.currentTimeMillis() / 1000))
            val replyIndex = thread.count { !it.mine }
            refreshDemoMsgs()
            paintThread(demoOpen())
            b.messages.scrollToPosition(msgs.size - 1)
            scheduleReply(replyIndex)
            return
        }
        val body = JSONObject().put("body", text)
        lifecycleScope.launch {
            try {
                Api.post("/matches/$convId/messages", body)
                load(quiet = true)
            } catch (e: Exception) {
                b.chatInput.setText(text) // keep their words if it bounced
                toastError(e)
            }
        }
    }

    /** Offline charm: a typing bubble appears, then she answers. */
    private fun scheduleReply(replyIndex: Int) {
        demoClock.postDelayed({
            if (isFinishing || isDestroyed) return@postDelayed
            msgs.add(Msg(TYPING_ID, false, getString(R.string.typing),
                         System.currentTimeMillis() / 1000))
            adapter.notifyItemInserted(msgs.size - 1)
            b.messages.scrollToPosition(msgs.size - 1)
            demoClock.postDelayed({
                if (isFinishing || isDestroyed) return@postDelayed
                if (msgs.lastOrNull()?.id == TYPING_ID) {
                    msgs.removeAt(msgs.size - 1)
                    adapter.notifyItemRemoved(msgs.size)
                }
                val thread = DemoState.thread(convId)
                thread.add(Msg(9_500 + thread.size, false,
                               DemoState.replyFor(convId, replyIndex),
                               System.currentTimeMillis() / 1000))
                refreshDemoMsgs()
                paintThread(demoOpen())
                b.messages.scrollToPosition(msgs.size - 1)
            }, 1_500)
        }, 800)
    }

    /** The offline thread lives in DemoState; mirror it into the visible list. */
    private fun refreshDemoMsgs() {
        msgs.clear()
        msgs.addAll(Demo.messages(convId))
        msgs.addAll(DemoState.thread(convId))
    }

    private fun goAuth() {
        startActivity(Intent(this, AuthActivity::class.java))
        finish()
    }

    private inner class Adapter : RecyclerView.Adapter<Adapter.Holder>() {
        inner class Holder(val item: ItemMessageBinding) : RecyclerView.ViewHolder(item.root)

        private val timeFormat = SimpleDateFormat("HH:mm", Locale.getDefault())

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
            Holder(ItemMessageBinding.inflate(layoutInflater, parent, false))

        override fun getItemCount() = msgs.size

        override fun onBindViewHolder(holder: Holder, position: Int) {
            val m = msgs[position]
            holder.item.bubble.text = m.body
            holder.item.bubble.setBackgroundResource(
                if (m.mine) R.drawable.bg_bubble_mine else R.drawable.bg_bubble_theirs
            )
            holder.item.bubble.setTextColor(
                getColor(if (m.mine) R.color.bubble_mine_ink else R.color.ink)
            )
            holder.item.bubbleRow.gravity =
                if (m.mine) android.view.Gravity.END else android.view.Gravity.START
            holder.item.bubbleTime.text = timeFormat.format(Date(m.at * 1000))
            if (m.id == TYPING_ID) holder.item.bubbleTime.text = ""
        }
    }
}
