package app.homebodies

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.ImageButton
import androidx.appcompat.app.AppCompatActivity
import app.homebodies.databinding.ActivitySafetyBinding

/** Static safety guidance from the spec: meet in public, share nothing
 *  financial, reporting/appeal paths, emergency advice, no safety promises. */
class SafetyActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Session.init(this)
        val b = ActivitySafetyBinding.inflate(layoutInflater)
        androidx.core.view.WindowCompat.setDecorFitsSystemWindows(window, false)
        setContentView(b.root)
        b.btnSafetyBack.setOnClickListener { finish() }
    }

    companion object {
        fun intent(context: Context) = Intent(context, SafetyActivity::class.java)
    }
}
