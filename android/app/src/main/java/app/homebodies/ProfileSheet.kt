package app.homebodies

import android.content.Context
import android.graphics.Typeface
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.fragment.app.Fragment
import app.homebodies.databinding.SheetProfileBinding
import com.google.android.material.chip.Chip
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import org.json.JSONObject

/**
 * The full-profile bottom sheet, shared by the deck and Discover so a tap
 * behaves identically in both: photos, interests, the same Like/Pass, and the
 * same Report/Block safety actions (spec 5.2, 5.6).
 */
object ProfileSheet {

    fun show(
        fragment: Fragment,
        card: Card,
        onLike: () -> Unit,
        onPass: (() -> Unit)?,
        onBlocked: () -> Unit,
    ) {
        if (!fragment.isAdded) return
        val ctx = fragment.requireContext()
        val s = SheetProfileBinding.inflate(fragment.layoutInflater)

        bindPhotos(fragment, s, card)
        s.sheetName.text = "${card.name}, ${card.age}"
        s.sheetMeta.text = buildString {
            append(genderLabel(JSONObject().put("gender", card.gender)))
            if (card.pronouns.isNotEmpty()) {
                if (isNotEmpty()) append(" · ")
                append(card.pronouns)
            }
            for (part in listOfNotNull(card.heightLabel(), educationLabel(ctx, card.education))) {
                if (isNotEmpty()) append(" · ")
                append(part)
            }
            if (isNotEmpty()) append(" · ")
            append(card.areaLabel())
        }
        if (card.languages.isEmpty()) {
            s.sheetLanguages.visibility = View.GONE
        } else {
            s.sheetLanguages.visibility = View.VISIBLE
            s.sheetLanguages.text =
                fragment.getString(R.string.languages_label, card.languages.joinToString(", "))
        }
        s.sheetBio.text = card.bio
        // First prompt gets the big treatment, the rest stack underneath.
        val first = card.prompts.firstOrNull()
        if (first == null) {
            s.sheetPromptQ.visibility = View.GONE
            s.sheetPromptA.visibility = View.GONE
        } else {
            s.sheetPromptQ.visibility = View.VISIBLE
            s.sheetPromptA.visibility = View.VISIBLE
            s.sheetPromptQ.text = first.q
            s.sheetPromptA.text = first.a
        }
        s.sheetPromptsExtra.removeAllViews()
        card.prompts.drop(1).forEach { prompt ->
            s.sheetPromptsExtra.addView(
                TextView(ctx).apply {
                    text = prompt.q
                    setTextAppearance(R.style.MutedText)
                    setTextColor(ctx.getColor(R.color.muted))
                    setTypeface(typeface, Typeface.ITALIC)
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                    ).apply { topMargin = dp(ctx, 10) }
                })
            s.sheetPromptsExtra.addView(
                TextView(ctx).apply {
                    text = prompt.a
                    textSize = 15f
                    setTypeface(typeface, Typeface.BOLD)
                    setTextColor(ctx.getColor(R.color.ink))
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                    ).apply { topMargin = dp(ctx, 3) }
                })
        }
        s.sheetLifestyle.removeAllViews()
        // Lifestyle answers join the "More info" tag cloud above them, so the
        // section needs no heading of its own.
        if (card.lifestyle.isEmpty()) {
            s.sheetLifestyle.visibility = View.GONE
        } else {
            s.sheetLifestyle.visibility = View.VISIBLE
            card.lifestyle.forEach { (label, value) ->
                s.sheetLifestyle.addView(Chip(ctx).apply {
                    text = "$label: $value"
                    isClickable = false
                    isCheckable = false
                })
            }
        }
        s.sheetInterests.removeAllViews()
        card.interests.forEach { tag ->
            s.sheetInterests.addView(Chip(ctx).apply {
                text = tag
                isClickable = false
                isCheckable = false
            })
        }

        val dlg = MaterialAlertDialogBuilder(ctx).setView(s.root).create()
        if (onPass == null) {
            s.btnSheetPass.visibility = View.GONE
        } else {
            s.btnSheetPass.visibility = View.VISIBLE
            s.btnSheetPass.setOnClickListener { dlg.dismiss(); onPass() }
        }
        s.btnSheetLike.setOnClickListener { dlg.dismiss(); onLike() }
        s.btnSheetReport.setOnClickListener {
            dlg.dismiss()
            ReportUi.show(fragment.requireActivity(), card.name, card.id)
        }
        s.btnSheetBlock.setOnClickListener {
            dlg.dismiss()
            MaterialAlertDialogBuilder(ctx)
                .setMessage(fragment.getString(R.string.block_confirm, card.name))
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.sheet_block) { _, _ ->
                    DemoState.block(card.id)
                    onBlocked()
                    Toast.makeText(ctx, R.string.block_done, Toast.LENGTH_LONG).show()
                }
                .show()
        }
        dlg.show()
    }

    private fun dp(ctx: Context, value: Int): Int =
        (value * ctx.resources.displayMetrics.density).toInt()

    /** Lead frame plus a tappable strip of the rest; emoji tile when empty. */
    private fun bindPhotos(fragment: Fragment, s: SheetProfileBinding, card: Card) {
        val refs = card.photos
        val ctx = fragment.requireContext()
        if (refs.isEmpty()) {
            s.sheetPhoto.visibility = View.GONE
            s.sheetPhotoCount.visibility = View.GONE
            s.sheetThumbs.visibility = View.GONE
            s.sheetPhotoNote.visibility = View.GONE
            s.sheetEmoji.visibility = View.VISIBLE
            s.sheetEmoji.text = cozyEmoji(card.username + card.name)
            return
        }
        s.sheetEmoji.visibility = View.GONE
        var shown = 0
        fun paint(i: Int) {
            shown = i
            s.sheetPhoto.setImageResource(Photos.resOf(refs[i]))
            s.sheetPhoto.contentDescription = Photos.label(ctx, card.name, i, refs.size)
            s.sheetPhotoCount.text = fragment.getString(R.string.photo_index, i + 1, refs.size)
        }
        paint(0)
        s.sheetPhoto.setOnClickListener {
            Photos.browse(fragment.requireActivity(), card.name, refs, shown, card.name to card.id)
        }
        s.sheetThumbs.removeAllViews()
        if (refs.size > 1) {
            refs.forEachIndexed { i, ref ->
                s.sheetThumbs.addView(
                    Photos.thumb(ctx, ref, Photos.label(ctx, card.name, i, refs.size), 56).apply {
                        setOnClickListener { paint(i) }
                    })
            }
        } else {
            s.sheetThumbs.visibility = View.GONE
        }
    }
}
