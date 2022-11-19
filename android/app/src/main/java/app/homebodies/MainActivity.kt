package app.homebodies

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import app.homebodies.databinding.ActivityMainBinding

class MainActivity : AppCompatActivity() {
    private lateinit var b: ActivityMainBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Session.init(this)

        // Offline test build: a token means nothing without a server —
        // run the whole GUI on bundled data instead of dialing a placeholder.
        if (BuildConfig.API_BASE.contains(".invalid") && !Session.isDemo()) Session.setDemo(true)

        if (!Session.hasToken() && !Session.isDemo()) {
            goAuth()
            return
        }
        b = ActivityMainBinding.inflate(layoutInflater)
        androidx.core.view.WindowCompat.setDecorFitsSystemWindows(window, false)
        setContentView(b.root)

        if (savedInstanceState == null) show(DiscoverFragment())
        b.nav.setOnItemSelectedListener { item ->
            val current = supportFragmentManager.findFragmentById(R.id.container)
            val target: Fragment? = when (item.itemId) {
                R.id.tabDiscover -> current as? DiscoverFragment ?: DiscoverFragment()
                R.id.tabDeck -> current as? DeckFragment ?: DeckFragment()
                R.id.tabMatches -> current as? MatchesFragment ?: MatchesFragment()
                R.id.tabAccount -> current as? AccountFragment ?: AccountFragment()
                else -> null
            }
            if (target != null && target !== current) show(target)
            true
        }
        refreshBadge()
        // One quiet channel; the OS permission is asked once, politely.
        Notifier.ensureChannel(this)
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            ActivityCompat.requestPermissions(
                this, arrayOf(Manifest.permission.POST_NOTIFICATIONS), 91,
            )
        }
    }

    override fun onResume() {
        super.onResume()
        if (::b.isInitialized) refreshBadge()
    }

    /** Unread new-match pips on the Matches tab (offline sandbox count). */
    fun refreshBadge() {
        if (!::b.isInitialized) return
        if (DemoState.newMatches > 0) {
            val badge = b.nav.getOrCreateBadge(R.id.tabMatches)
            badge.number = DemoState.newMatches
            badge.isVisible = true
        } else {
            b.nav.removeBadge(R.id.tabMatches)
        }
    }

    private fun show(fragment: Fragment) {
        supportFragmentManager.beginTransaction()
            .replace(R.id.container, fragment)
            .commit()
    }
}
