package app.homebodies

import android.app.Application
import androidx.appcompat.app.AppCompatDelegate

class HomebodiesApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Session.init(this)
        AppCompatDelegate.setDefaultNightMode(Session.nightMode())
    }
}
