package app.homebodies

import android.content.DialogInterface
import android.widget.Toast
import androidx.fragment.app.FragmentActivity
import app.homebodies.databinding.DialogReportBinding
import com.google.android.material.dialog.MaterialAlertDialogBuilder

/** Report flow shared by the deck profile sheet and chat menu (spec 5.6). */
object ReportUi {
    fun show(activity: FragmentActivity, targetName: String, targetId: Int) {
        if (activity.isFinishing || activity.isDestroyed) return
        val v = DialogReportBinding.inflate(activity.layoutInflater)
        v.reportTitle.text = activity.getString(R.string.report_title, targetName)

        val dlg = MaterialAlertDialogBuilder(activity)
            .setView(v.root)
            .setNegativeButton(android.R.string.cancel, null)
            .setPositiveButton(R.string.report_send, null)
            .create()
        dlg.show()
        // Validate the category ourselves so an empty report can't be sent.
        dlg.getButton(DialogInterface.BUTTON_POSITIVE).setOnClickListener {
            val cat = when (v.reportCategories.checkedRadioButtonId) {
                R.id.catImpersonation -> R.string.report_cat_impersonation
                R.id.catHarassment -> R.string.report_cat_harassment
                R.id.catUnderage -> R.string.report_cat_underage
                R.id.catScam -> R.string.report_cat_scam
                R.id.catContent -> R.string.report_cat_content
                else -> 0
            }
            if (cat == 0) {
                Toast.makeText(activity, R.string.report_pick, Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            DemoState.report(targetId, activity.getString(cat))
            Toast.makeText(activity, R.string.report_sent, Toast.LENGTH_LONG).show()
            dlg.dismiss()
        }
    }
}
