package com.group15.yuanyu.ui.login

import android.app.Dialog
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.fragment.app.DialogFragment
import androidx.lifecycle.lifecycleScope
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.group15.yuanyu.R
import com.group15.yuanyu.databinding.DialogForgotPasswordBinding
import com.group15.yuanyu.util.awaitResult
import com.group15.yuanyu.util.toMessageRes
import kotlinx.coroutines.launch

/** 忘記密碼（同網站 /forgot）：寄 Firebase 重設密碼信 */
class ForgotPasswordDialogFragment : DialogFragment() {

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val b = DialogForgotPasswordBinding.inflate(layoutInflater)
        b.email.setText(arguments?.getString(ARG_EMAIL).orEmpty())
        b.btnCancel.setOnClickListener { dismiss() }
        b.btnSubmit.setOnClickListener {
            b.emailLayout.error = null
            b.error.visibility = View.GONE
            val email = b.email.text?.toString()?.trim().orEmpty()
            if (email.isEmpty()) { b.emailLayout.error = getString(R.string.err_email_empty); return@setOnClickListener }
            b.btnSubmit.isEnabled = false
            lifecycleScope.launch {
                try {
                    FirebaseAuth.getInstance().sendPasswordResetEmail(email).awaitResult()
                    done()
                } catch (e: Exception) {
                    // 不透露這個 Email 有沒有註冊（避免被拿來猜帳號），與網站行為一致
                    if (e is FirebaseAuthException && e.errorCode == "ERROR_USER_NOT_FOUND") {
                        done()
                    } else {
                        b.error.setText(e.toMessageRes()); b.error.visibility = View.VISIBLE
                        b.btnSubmit.isEnabled = true
                    }
                }
            }
        }
        return MaterialAlertDialogBuilder(requireContext()).setView(b.root).create()
    }

    private fun done() {
        context?.let { Toast.makeText(it, R.string.reset_sent, Toast.LENGTH_LONG).show() }
        dismiss()
    }

    companion object {
        private const val ARG_EMAIL = "email"
        fun newInstance(email: String) = ForgotPasswordDialogFragment().apply {
            arguments = Bundle().apply { putString(ARG_EMAIL, email) }
        }
    }
}
