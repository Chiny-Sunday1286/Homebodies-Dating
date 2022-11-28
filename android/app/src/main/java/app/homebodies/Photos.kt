package app.homebodies

import android.content.Context
import android.view.LayoutInflater
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import androidx.fragment.app.FragmentActivity
import app.homebodies.databinding.DialogPhotoBinding
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.imageview.ShapeableImageView
import com.google.android.material.shape.ShapeAppearanceModel
import org.json.JSONArray
import org.json.JSONObject

/**
 * Sample photos (spec 5.2). The offline build ships a small pool of soft,
 * out-of-focus frames and every bundled profile references them by index; a
 * live server sends URLs instead. Both resolve through [resOf], so no screen
 * has to care which build it is in — and a profile with no photo reference
 * still renders, on the emoji fallback.
 */
object Photos {
    private val POOL = listOf(
        R.drawable.photo_01, R.drawable.photo_02, R.drawable.photo_03,
        R.drawable.photo_04, R.drawable.photo_05, R.drawable.photo_06,
        R.drawable.photo_07, R.drawable.photo_08, R.drawable.photo_09,
        R.drawable.photo_10, R.drawable.photo_11, R.drawable.photo_12,
    )

    /** The welcome/auth artwork: two people, not one. */
    val COUPLE = R.drawable.photo_couple

    /**
     * A photo reference becomes a drawable. Integers index the pool, numeric
     * strings are treated the same, anything else (a URL a server would send)
     * hashes into the pool so the frame is never empty.
     */
    fun resOf(ref: String?): Int {
        val idx = ref?.trim()?.toIntOrNull()
            ?: ref?.trim()?.hashCode()?.mod(POOL.size)
            ?: 0
        return POOL[((idx % POOL.size) + POOL.size) % POOL.size]
    }

    fun resOf(index: Int): Int =
        POOL[((index % POOL.size) + POOL.size) % POOL.size]

    /** Photo references off a profile payload (server or bundled). */
    fun refsOf(o: JSONObject): List<String> {
        val arr = o.optJSONArray("photos") ?: return emptyList()
        return (0 until arr.length()).mapNotNull { raw(arr, it) }
    }

    private fun raw(arr: JSONArray, i: Int): String? = when (val v = arr.opt(i)) {
        is Number -> v.toInt().toString()
        is String -> v
        is JSONObject -> v.optString("url").ifEmpty { null }
        else -> null
    }

    fun speakOf(o: JSONObject): List<String> {
        val arr = o.optJSONArray("languages") ?: return emptyList()
        return (0 until arr.length()).map { arr.getString(it) }.filter { it.isNotBlank() }
    }

    /** Screen-reader label: never just "image". */
    fun label(c: Context, who: String, i: Int, n: Int): String =
        c.getString(R.string.photo_cd, who, i + 1, n)

    /** A rounded sample-photo thumbnail built in code, for photo strips. */
    fun thumb(c: Context, ref: String, desc: String, sizeDp: Int, marginEndDp: Int = 8): ImageView {
        val iv = ShapeableImageView(c)
        iv.shapeAppearanceModel = ShapeAppearanceModel.builder()
            .setAllCornerSizes(dp(c, 10f).toFloat()).build()
        iv.scaleType = ImageView.ScaleType.CENTER_CROP
        iv.layoutParams = LinearLayout.LayoutParams(dp(c, sizeDp.toFloat()), dp(c, sizeDp.toFloat())).apply {
            marginEnd = dp(c, marginEndDp.toFloat())
        }
        iv.setImageResource(resOf(ref))
        iv.contentDescription = desc
        return iv
    }

    private fun dp(c: Context, v: Float): Int =
        (v * c.resources.displayMetrics.density).toInt()

    /**
     * Full-size photo view with plain prev/next and a report action on the
     * photo itself (spec 5.2: photo reporting controls).
     */
    fun browse(activity: FragmentActivity, who: String, refs: List<String>, start: Int,
               reportTarget: Pair<String, Int>? = null) {
        if (activity.isFinishing || activity.isDestroyed || refs.isEmpty()) return
        val v = DialogPhotoBinding.inflate(LayoutInflater.from(activity))
        var i = start.coerceIn(0, refs.size - 1)

        val dlg = MaterialAlertDialogBuilder(activity).setView(v.root).create()

        fun paint() {
            v.viewerPhoto.setImageResource(resOf(refs[i]))
            v.viewerPhoto.contentDescription = label(activity, who, i, refs.size)
            v.viewerCount.text = activity.getString(R.string.photo_index, i + 1, refs.size)
            v.btnPrev.isEnabled = i > 0
            v.btnNext.isEnabled = i < refs.size - 1
            // Edge photos still need a tap target, so dim rather than hide.
            v.btnPrev.alpha = if (v.btnPrev.isEnabled) 1f else 0.4f
            v.btnNext.alpha = if (v.btnNext.isEnabled) 1f else 0.4f
        }

        v.btnPrev.setOnClickListener { if (i > 0) { i--; paint() } }
        v.btnNext.setOnClickListener { if (i < refs.size - 1) { i++; paint() } }
        v.viewerPhoto.setOnClickListener { if (i < refs.size - 1) { i++; paint() } }
        v.btnClose.setOnClickListener { dlg.dismiss() }
        if (reportTarget == null) {
            v.btnReportPhoto.visibility = View.GONE
        } else {
            v.btnReportPhoto.setOnClickListener {
                dlg.dismiss()
                ReportUi.show(activity, reportTarget.first, reportTarget.second)
            }
        }

        paint()
        dlg.show()
    }
}
