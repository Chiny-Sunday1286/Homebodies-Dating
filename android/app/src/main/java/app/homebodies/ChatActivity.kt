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

    companion object {
        private const val EXTRA_CONV = "conv_id"
        private const val EXTRA_NAME = "peer_name"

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
    }

    override fun onResume() {
        super.onResume()
        load(quiet = false)
        ticker.postDelayed(tick, 8_000)
    }

    override fun onPause() {
        super.onPause()
        ticker.removeCallbacks(tick)
    }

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
                adapter.notifyDataSetChanged()
                b.chatEmpty.visibility = if (msgs.isEmpty()) View.VISIBLE else View.GONE
                if (grew || firstPaint) {
                    b.messages.scrollToPosition(msgs.size - 1)
                    firstPaint = false
                }
                val inputVisible = canMessage
                b.chatInput.visibility = if (inputVisible) View.VISIBLE else View.GONE
                b.btnSend.visibility = if (inputVisible) View.VISIBLE else View.GONE
                b.chatLocked.visibility = if (canMessage) View.GONE else View.VISIBLE
            } catch (e: Exception) {
                if (!quiet) toastError(e)
            }
        }
    }

    /** Offline test build: the thread renders from bundled samples, on-device. */
    private var demoPainted = false
    private fun paintDemo() {
        val nora = convId == 9101
        if (!demoPainted) {
            demoPainted = true
            b.peerName.text = if (nora) "Nora, 27" else "Wren, 26"
            b.peerStatus.text = if (nora) "woman · 3 km away" else "nonbinary · 12 km away"
            msgs.clear()
            msgs.addAll(Demo.messages(convId))
            adapter.notifyDataSetChanged()
            b.chatEmpty.visibility = if (msgs.isEmpty()) View.VISIBLE else View.GONE
            if (msgs.isNotEmpty()) b.messages.scrollToPosition(msgs.size - 1)
            firstPaint = false
        }
        b.chatInput.visibility = if (nora) View.VISIBLE else View.GONE
        b.btnSend.visibility = if (nora) View.VISIBLE else View.GONE
        b.chatLocked.visibility = if (nora) View.GONE else View.VISIBLE
    }

    private fun send() {
        val text = b.chatInput.text?.toString()?.trim().orEmpty()
        if (text.isEmpty()) return
        b.chatInput.setText("")
        if (Session.isDemo()) {
            msgs.add(Msg(9_000 + msgs.size, true, text, System.currentTimeMillis() / 1000))
            adapter.notifyDataSetChanged()
            b.messages.scrollToPosition(msgs.size - 1)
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
        }
    }
}
