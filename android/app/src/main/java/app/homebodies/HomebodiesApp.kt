package app.homebodies

import android.app.Application
import androidx.appcompat.app.AppCompatDelegate
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class HomebodiesApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Session.init(this)
        AppCompatDelegate.setDefaultNightMode(Session.nightMode())
        // Cold-start tax: first TLS from a fresh process pays DNS +
        // conscrypt init + full handshake (~5s on public Wi-Fi). Pay it
        // here so the first button tap lands on a warm connection.
        // The .invalid placeholder means offline test build — don't
        // touch the network at all in that case.
        if (!BuildConfig.API_BASE.contains(".invalid")) {
            CoroutineScope(Dispatchers.IO).launch {
                runCatching { Api.get("/healthz") }
            }
        }
    }
}
