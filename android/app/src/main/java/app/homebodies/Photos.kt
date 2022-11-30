package app.homebodies

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.view.LayoutInflater
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import java.io.File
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

    /** How many photos a profile may carry (the standard-app ceiling). */
    const val MAX = 6

    /** Stored images never keep more than this many pixels on an edge. */
    private const val MAX_EDGE = 1080

    // ---- photos the member added themselves --------------------------------
    //
    // A real photo is stored as a plain JPEG inside the app's own storage and
    // the profile carries a "file:<name>" reference. A pool index or a URL
    // resolves through the same [into], so no screen knows which kind it is
    // looking at — and when a server exists it sends URLs instead.

    private const val LOCAL = "file:"

    fun isLocal(ref: String?): Boolean = ref?.startsWith(LOCAL) == true

    private fun photosDir(): File =
        File(Session.app.filesDir, "hb_photos").apply { mkdirs() }

    /** The stored image behind a "file:" reference; null for anything else. */
    fun localFile(ref: String?): File? {
        val name = ref?.takeIf { it.startsWith(LOCAL) }?.removePrefix(LOCAL) ?: return null
        return File(photosDir(), name).takeIf { it.isFile }
    }

    /**
     * Copy a picked image into app storage, downscaled to [MAX_EDGE] and
     * re-encoded — which also drops EXIF, so a photo never leaks the phone
     * or the day it was taken. Returns the reference to store on the profile.
     */
    fun import(context: Context, uri: Uri): String? = try {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, bounds)
        }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) null
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / sample > MAX_EDGE) sample *= 2
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        val bmp = context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, opts)
        }
        if (bmp == null) null
        else {
            val out = File(photosDir(), "p${System.currentTimeMillis()}.jpg")
            out.outputStream().use { bmp.compress(Bitmap.CompressFormat.JPEG, 82, it) }
            bmp.recycle()
            if (out.isFile) LOCAL + out.name else null
        }
    } catch (e: Exception) {
        null
    }

    fun deleteLocal(ref: String?) {
        localFile(ref)?.delete()
    }

    /** Sign out or delete the account: every stored image goes with the session. */
    fun clearLocal() {
        photosDir().listFiles()?.forEach { it.delete() }
    }

    /** The one way any screen puts a photo on an ImageView. */
    fun into(iv: ImageView, ref: String?) {
        val f = localFile(ref)
        if (f != null) iv.setImageURI(Uri.fromFile(f))
        else iv.setImageResource(resOf(ref))
    }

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

    /** Same, for the member's own photos — they are not samples. */
    fun mineLabel(c: Context, who: String, i: Int, n: Int): String =
        c.getString(R.string.photo_cd_mine, who, i + 1, n)

    private fun pickLabel(c: Context, mine: Boolean, who: String, i: Int, n: Int): String =
        if (mine) mineLabel(c, who, i, n) else label(c, who, i, n)

    /** A rounded photo thumbnail built in code, for photo strips. */
    fun thumb(c: Context, ref: String, desc: String, sizeDp: Int, marginEndDp: Int = 8): ImageView {
        val iv = ShapeableImageView(c)
        iv.shapeAppearanceModel = ShapeAppearanceModel.builder()
            .setAllCornerSizes(dp(c, 10f).toFloat()).build()
        iv.scaleType = ImageView.ScaleType.CENTER_CROP
        iv.layoutParams = LinearLayout.LayoutParams(dp(c, sizeDp.toFloat()), dp(c, sizeDp.toFloat())).apply {
            marginEnd = dp(c, marginEndDp.toFloat())
        }
        into(iv, ref)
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
               reportTarget: Pair<String, Int>? = null, mine: Boolean = false) {
        if (activity.isFinishing || activity.isDestroyed || refs.isEmpty()) return
        val v = DialogPhotoBinding.inflate(LayoutInflater.from(activity))
        var i = start.coerceIn(0, refs.size - 1)

        val dlg = MaterialAlertDialogBuilder(activity).setView(v.root).create()

        fun paint() {
            into(v.viewerPhoto, refs[i])
            v.viewerPhoto.contentDescription = pickLabel(activity, mine, who, i, refs.size)
            v.viewerCount.text = activity.getString(R.string.photo_index, i + 1, refs.size)
            // The sample-frame note would lie about the member's own pictures.
            v.viewerNote.text = activity.getString(
                if (mine) R.string.photo_note_mine else R.string.photo_note)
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
