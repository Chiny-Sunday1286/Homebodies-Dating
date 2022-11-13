package app.homebodies

import android.app.Activity
import android.util.Log
import android.widget.Toast

/** One error voice for the whole app: server detail, else offline line. */
fun Activity.toastError(e: Exception) {
    val msg = when {
        e is ApiError && e.code == 401 -> getString(R.string.signed_out_toast)
        e is ApiError && !e.detail.isNullOrEmpty() -> e.detail!!
        else -> getString(R.string.offline_error)
    }
    Log.w("HB", "toast: $msg", e)
    Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
}

fun Activity.goAuth() {
    startActivity(
        android.content.Intent(this, AuthActivity::class.java)
            .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK or
                    android.content.Intent.FLAG_ACTIVITY_CLEAR_TASK)
    )
    finish()
}
