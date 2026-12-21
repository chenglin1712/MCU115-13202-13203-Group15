package com.group15.yuanyu.ui.account

import android.app.Dialog
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.fragment.app.DialogFragment
import androidx.lifecycle.lifecycleScope
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.firebase.auth.EmailAuthProvider
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.group15.yuanyu.R
import com.group15.yuanyu.databinding.DialogChangePasswordBinding
import com.group15.yuanyu.util.awaitResult
import com.group15.yuanyu.util.toMessageRes
import kotlinx.coroutines.launch

/** 變更密碼（同網站 /reset）：先用目前密碼重新驗證，再 updatePassword */
class ChangePasswordDialogFragment : DialogFragment() {

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val b = DialogChangePasswordBinding.inflate(layoutInflater)
        b.btnCancel.setOnClickListener { dismiss() }
        b.btnSubmit.setOnClickListener {
            b.currentLayout.error = null; b.newLayout.error = null; b.confirmLayout.error = null
            b.error.visibility = View.GONE
            val current = b.currentPassword.text?.toString().orEmpty()
            val next = b.newPassword.text?.toString().orEmpty()
            val confirm = b.confirmPassword.text?.toString().orEmpty()
            var ok = true
            if (current.isEmpty()) { b.currentLayout.error = getString(R.string.err_current_empty); ok = false }
            if (next.length < 6) { b.newLayout.error = getString(R.string.err_password_short); ok = false }
            else if (next == current) { b.newLayout.error = getString(R.string.err_same_password); ok = false }
            if (confirm != next) { b.confirmLayout.error = getString(R.string.err_confirm_mismatch); ok = false }
            if (!ok) return@setOnClickListener

            val user = FirebaseAuth.getInstance().currentUser
            val email = user?.email
            if (user == null || email == null) { dismiss(); return@setOnClickListener }
            b.btnSubmit.isEnabled = false
            lifecycleScope.launch {
                try {
                    user.reauthenticate(EmailAuthProvider.getCredential(email, current)).awaitResult()
                    user.updatePassword(next).awaitResult()
                    context?.let { Toast.makeText(it, R.string.password_changed, Toast.LENGTH_LONG).show() }
                    dismiss()
                } catch (e: Exception) {
                    val wrongCurrent = e is FirebaseAuthException &&
                        (e.errorCode == "ERROR_WRONG_PASSWORD" || e.errorCode == "ERROR_INVALID_CREDENTIAL") ||
                        e is com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
                    if (wrongCurrent) b.currentLayout.error = getString(R.string.err_wrong_current)
                    else { b.error.setText(e.toMessageRes()); b.error.visibility = View.VISIBLE }
                    b.btnSubmit.isEnabled = true
                }
            }
        }
        return MaterialAlertDialogBuilder(requireContext()).setView(b.root).create()
    }
}
