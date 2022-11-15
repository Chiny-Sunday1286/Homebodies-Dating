package app.homebodies

import android.content.Intent
import android.os.Bundle
import android.view.MotionEvent
import androidx.appcompat.app.AppCompatActivity
import app.homebodies.databinding.ActivityWelcomeBinding

/** First-run intro in the mock's cadence: blob, promise, Get Started. */
class WelcomeActivity : AppCompatActivity() {
    private lateinit var b: ActivityWelcomeBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Session.init(this)
        b = ActivityWelcomeBinding.inflate(layoutInflater)
        androidx.core.view.WindowCompat.setDecorFitsSystemWindows(window, false)
        setContentView(b.root)

        paint(0)
        b.skip.setOnClickListener { enter() }
        b.btnGetStarted.setOnClickListener {
            if (b.pages.displayedChild < b.pages.childCount - 1) {
                b.pages.displayedChild += 1
                paint(b.pages.displayedChild)
            } else enter()
        }

        var x0 = 0f
        b.pages.setOnTouchListener { _, e ->
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> { x0 = e.rawX; true }
                MotionEvent.ACTION_UP -> {
                    val dx = e.rawX - x0
                    when {
                        dx < -60 -> step(1)
                        dx > 60 -> step(-1)
                    }
                    true
                }
                else -> false
            }
        }
    }

    private fun step(delta: Int) {
        val next = (b.pages.displayedChild + delta).coerceIn(0, b.pages.childCount - 1)
        if (next != b.pages.displayedChild) {
            b.pages.displayedChild = next
            paint(next)
        }
    }

    private fun paint(page: Int) {
        val last = b.pages.childCount - 1
        b.welDots.text = (0 until b.pages.childCount)
            .joinToString(" ") { if (it == page) "●" else "○" }
        b.btnGetStarted.setText(
            if (page == last) R.string.welcome_get else R.string.next
        )
    }

    private fun enter() {
        startActivity(Intent(this, AuthActivity::class.java))
        finish()
    }
}
