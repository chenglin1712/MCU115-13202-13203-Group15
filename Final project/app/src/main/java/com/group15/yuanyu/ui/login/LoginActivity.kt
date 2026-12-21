package com.group15.yuanyu.ui.login

import android.content.Intent
import android.os.Bundle
import android.view.animation.AnimationUtils
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.tabs.TabLayout
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.UserProfileChangeRequest
import androidx.lifecycle.lifecycleScope
import com.group15.yuanyu.data.UserRepository
import com.group15.yuanyu.util.awaitResult
import kotlinx.coroutines.launch
import com.group15.yuanyu.R
import com.group15.yuanyu.databinding.ActivityLoginBinding
import com.group15.yuanyu.ui.MainActivity
import com.group15.yuanyu.util.applySystemBarPadding

class LoginActivity : AppCompatActivity() {

    private lateinit var binding: ActivityLoginBinding
    private var registerMode = false

    private val firebaseReady get() = FirebaseApp.getApps(this).isNotEmpty()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // 已登入就直接進查詞頁
        if (firebaseReady && FirebaseAuth.getInstance().currentUser != null) {
            goMain()
            return
        }
        binding = ActivityLoginBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.root.applySystemBarPadding(bottom = true)

        binding.logo.startAnimation(AnimationUtils.loadAnimation(this, R.anim.fade_in))

        binding.tabs.addOnTabSelectedListener(object : TabLayout.OnTabSelectedListener {
            override fun onTabSelected(tab: TabLayout.Tab) = setMode(tab.position == 1)
            override fun onTabUnselected(tab: TabLayout.Tab) = Unit
            override fun onTabReselected(tab: TabLayout.Tab) = Unit
        })
        binding.submit.setOnClickListener { submit() }
        binding.btnForgot.setOnClickListener {
            val email = binding.email.text?.toString()?.trim().orEmpty()
            ForgotPasswordDialogFragment.newInstance(email).show(supportFragmentManager, "forgot")
        }

        if (!firebaseReady) showError(getString(R.string.firebase_missing))
    }

    private fun setMode(register: Boolean) {
        registerMode = register
        binding.nicknameLayout.visibility = if (register) android.view.View.VISIBLE else android.view.View.GONE
        binding.submit.setText(if (register) R.string.btn_register else R.string.btn_login)
        binding.btnForgot.visibility = if (register) android.view.View.GONE else android.view.View.VISIBLE
        clearErrors()
    }

    private fun clearErrors() {
        binding.error.visibility = android.view.View.GONE
        binding.emailLayout.error = null
        binding.passwordLayout.error = null
        binding.nicknameLayout.error = null
    }

    private fun showError(msg: String) {
        binding.error.text = msg
        binding.error.visibility = android.view.View.VISIBLE
    }

    private fun submit() {
        clearErrors()
        if (!firebaseReady) {
            showError(getString(R.string.firebase_missing))
            return
        }
        val email = binding.email.text?.toString()?.trim().orEmpty()
        val password = binding.password.text?.toString().orEmpty()
        val nickname = binding.nickname.text?.toString()?.trim().orEmpty()

        var ok = true
        if (registerMode && nickname.isEmpty()) { binding.nicknameLayout.error = getString(R.string.err_nickname_empty); ok = false }
        if (email.isEmpty()) { binding.emailLayout.error = getString(R.string.err_email_empty); ok = false }
        if (password.isEmpty()) { binding.passwordLayout.error = getString(R.string.err_password_empty); ok = false }
        else if (registerMode && password.length < 6) { binding.passwordLayout.error = getString(R.string.err_password_short); ok = false }
        if (!ok) return

        binding.submit.isEnabled = false
        val auth = FirebaseAuth.getInstance()
        if (registerMode) {
            auth.createUserWithEmailAndPassword(email, password).addOnCompleteListener { task ->
                if (task.isSuccessful) {
                    val user = task.result.user
                    lifecycleScope.launch {
                        // 以下任一步失敗都不擋註冊：個人資料之後在「我的」頁讀取時會自動補建
                        runCatching {
                            val profile = UserProfileChangeRequest.Builder().setDisplayName(nickname).build()
                            user?.updateProfile(profile)?.awaitResult()
                        }
                        runCatching { UserRepository().createOnRegister(nickname) }
                        runCatching { user?.sendEmailVerification()?.awaitResult() }
                        goMain()
                    }
                } else {
                    fail(task.exception)
                }
            }
        } else {
            auth.signInWithEmailAndPassword(email, password).addOnCompleteListener { task ->
                if (task.isSuccessful) goMain() else fail(task.exception)
            }
        }
    }

    private fun fail(e: Exception?) {
        binding.submit.isEnabled = true
        val msg = when (e) {
            is FirebaseNetworkException -> R.string.err_network
            is FirebaseTooManyRequestsException -> R.string.err_too_many
            is FirebaseAuthException -> when (e.errorCode) {
                "ERROR_INVALID_EMAIL" -> R.string.err_invalid_email
                "ERROR_WRONG_PASSWORD", "ERROR_USER_NOT_FOUND", "ERROR_INVALID_CREDENTIAL" -> R.string.err_wrong_credential
                "ERROR_EMAIL_ALREADY_IN_USE" -> R.string.err_email_in_use
                "ERROR_WEAK_PASSWORD" -> R.string.err_weak_password
                else -> R.string.err_unknown
            }
            else -> R.string.err_unknown
        }
        showError(getString(msg))
    }

    private fun goMain() {
        startActivity(Intent(this, MainActivity::class.java))
        finish()
    }
}
