package com.group15.yuanyu.ui.record

import android.app.Dialog
import android.os.Bundle
import android.widget.ArrayAdapter
import android.widget.Toast
import androidx.fragment.app.DialogFragment
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.group15.yuanyu.R
import com.group15.yuanyu.data.db.FeedbackDao
import com.group15.yuanyu.databinding.DialogFeedbackBinding

/** 意見回饋視窗：回饋類型（Spinner）、星等、文字，送出後寫入 feedback 資料表 */
class FeedbackDialogFragment : DialogFragment() {

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val b = DialogFeedbackBinding.inflate(layoutInflater)
        val ctx = requireContext()
        b.spinnerType.adapter = ArrayAdapter.createFromResource(ctx, R.array.feedback_types, R.layout.item_spinner)
            .also { it.setDropDownViewResource(R.layout.item_spinner_dropdown) }

        b.btnCancel.setOnClickListener { dismiss() }
        b.btnSubmit.setOnClickListener {
            val content = b.content.text?.toString()?.trim().orEmpty()
            b.contentLayout.error = null
            when {
                b.rating.rating < 1f -> Toast.makeText(ctx, R.string.feedback_no_rating, Toast.LENGTH_SHORT).show()
                content.isEmpty() -> b.contentLayout.error = getString(R.string.feedback_empty)
                else -> {
                    val uid = if (FirebaseApp.getApps(ctx).isNotEmpty()) FirebaseAuth.getInstance().currentUser?.uid else null
                    FeedbackDao(ctx.applicationContext).insert(uid, b.spinnerType.selectedItem.toString(), b.rating.rating.toInt(), content)
                    Toast.makeText(ctx, R.string.feedback_thanks, Toast.LENGTH_SHORT).show()
                    dismiss()
                }
            }
        }
        return MaterialAlertDialogBuilder(ctx).setView(b.root).create()
    }
}
