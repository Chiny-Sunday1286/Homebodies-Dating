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
        if (!Session.hasToken() && !Session.isDemo()) {
            goAuth()
            return
        }
        b = ActivityMainBinding.inflate(layoutInflater)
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
    }

    private fun show(fragment: Fragment) {
        supportFragmentManager.beginTransaction()
            .replace(R.id.container, fragment)
            .commit()
    }
}
