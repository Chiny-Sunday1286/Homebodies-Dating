package app.homebodies

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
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

        if (savedInstanceState == null) show(DeckFragment())
        b.nav.setOnItemSelectedListener { item ->
            val current = supportFragmentManager.findFragmentById(R.id.container)
            val target: Fragment? = when (item.itemId) {
                R.id.tabDeck -> current as? DeckFragment ?: DeckFragment()
                R.id.tabMatches -> current as? MatchesFragment ?: MatchesFragment()
                R.id.tabAccount -> current as? AccountFragment ?: AccountFragment()
                else -> null
            }
            if (target != null && target !== current) show(target)
            true
        }
        refreshBadge()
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
