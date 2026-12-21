package com.group15.yuanyu.ui.account

import android.content.Intent
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import coil.load
import com.google.firebase.auth.FirebaseAuth
import com.group15.yuanyu.R
import com.group15.yuanyu.data.CloudinaryUploader
import com.group15.yuanyu.data.UserProfile
import com.group15.yuanyu.data.UserRepository
import com.group15.yuanyu.databinding.FragmentAccountBinding
import com.group15.yuanyu.ui.login.LoginActivity
import com.group15.yuanyu.util.BaseFragment
import com.group15.yuanyu.util.awaitResult
import com.group15.yuanyu.util.toMessageRes
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** 「我的」頁：個人資料（與網站 users/{uid} 同步）、Email 驗證、變更密碼、登出 */
class AccountFragment : BaseFragment() {
    override val pageName = "我的"

    private var _b: FragmentAccountBinding? = null
    private val b get() = _b!!
    private val repo = UserRepository()
    private val auth get() = FirebaseAuth.getInstance()

    private var profile: UserProfile? = null
    private var formAvatar: String? = null
    private var saving = false
    private var uploading = false

    private val pickImage = registerForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) uploadAvatar(uri)
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _b = FragmentAccountBinding.inflate(inflater, container, false)
        return b.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val ctx = requireContext()
        b.spinnerIdentity.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(p: AdapterView<*>?, v: View?, pos: Int, id: Long) = updateSaveState()
            override fun onNothingSelected(p: AdapterView<*>?) = Unit
        }
        b.nameInput.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, st: Int, c: Int, a: Int) = Unit
            override fun onTextChanged(s: CharSequence?, st: Int, bf: Int, c: Int) = Unit
            override fun afterTextChanged(s: Editable?) { b.nameLayout.error = null; updateSaveState() }
        })
        b.btnSave.setOnClickListener { save() }
        b.btnRetry.setOnClickListener { load() }
        b.btnAvatar.visibility = if (CloudinaryUploader.configured) View.VISIBLE else View.GONE
        b.btnAvatar.setOnClickListener {
            pickImage.launch(androidx.activity.result.PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        }
        b.btnChangePassword.setOnClickListener { ChangePasswordDialogFragment().show(childFragmentManager, "pw") }
        b.btnResendVerify.setOnClickListener { resendVerification() }
        b.btnRefreshVerify.setOnClickListener { refreshVerification() }
        b.btnLogout.setOnClickListener {
            auth.signOut()
            startActivity(Intent(ctx, LoginActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK))
        }

        // 先用 Auth 已有的資訊畫出頭部，Firestore 讀完再補齊
        val u = auth.currentUser
        bindHeader(u?.displayName.orEmpty(), u?.email.orEmpty(), null)
        updateVerifyUi()
        load()
    }

    private fun load() {
        b.loading.visibility = View.VISIBLE
        b.errorBox.visibility = View.GONE
        b.profileBox.visibility = View.GONE
        viewLifecycleOwner.lifecycleScope.launch {
            try {
                val p = repo.load()
                if (_b == null) return@launch
                profile = p
                bindProfile(p)
                b.profileBox.visibility = View.VISIBLE
            } catch (e: Exception) {
                if (_b == null) return@launch
                // 讀不到就不顯示編輯表單，避免拿空資料覆蓋 Firestore 裡真正的資料
                b.errorText.text = getString(R.string.err_load_profile) + "：" + getString(e.toMessageRes())
                b.errorBox.visibility = View.VISIBLE
            } finally {
                _b?.loading?.visibility = View.GONE
            }
        }
    }

    private fun bindProfile(p: UserProfile) {
        formAvatar = p.avatarUrl
        bindHeader(p.name, p.email, p.avatarUrl)
        b.nameInput.setText(p.name)
        val options = resources.getStringArray(R.array.identity_options).toMutableList()
        if (p.identity !in options) options.add(p.identity)
        b.spinnerIdentity.adapter = ArrayAdapter(requireContext(), R.layout.item_spinner, options)
            .also { it.setDropDownViewResource(R.layout.item_spinner_dropdown) }
        b.spinnerIdentity.setSelection(options.indexOf(p.identity))
        b.emailValue.text = p.email
        b.joinDate.text = formatJoinDate(p.joinDate)
        updateSaveState()
    }

    private fun bindHeader(name: String, email: String, avatarUrl: String?) {
        b.headName.text = name.ifEmpty { getString(R.string.account_title) }
        b.headEmail.text = email
        b.avatarInitial.text = name.firstOrNull()?.toString().orEmpty()
        showAvatar(avatarUrl)
    }

    private fun showAvatar(url: String?) {
        if (url == null) {
            b.avatarImage.visibility = View.GONE
            b.avatarInitial.visibility = View.VISIBLE
            return
        }
        b.avatarImage.visibility = View.VISIBLE
        b.avatarInitial.visibility = View.GONE
        b.avatarImage.load(url) {
            listener(onError = { _, _ ->
                _b?.avatarImage?.visibility = View.GONE
                _b?.avatarInitial?.visibility = View.VISIBLE
            })
        }
    }

    /** joinDate 可能是完整 ISO 時間，也可能只有日期；都顯示成 yyyy/M/d，解析不了就原樣顯示 */
    private fun formatJoinDate(raw: String): String {
        val fmt = DateTimeFormatter.ofPattern("yyyy/M/d")
        return try {
            fmt.withZone(ZoneId.systemDefault()).format(Instant.parse(raw))
        } catch (e: Exception) {
            try { fmt.format(LocalDate.parse(raw.take(10))) } catch (e2: Exception) { raw }
        }
    }

    private fun currentIdentity() = b.spinnerIdentity.selectedItem?.toString().orEmpty()

    private fun updateSaveState() {
        val p = profile
        val dirty = p != null && (b.nameInput.text?.toString()?.trim() != p.name ||
            currentIdentity() != p.identity || formAvatar != p.avatarUrl)
        b.btnSave.isEnabled = dirty && !saving && !uploading
        b.btnSave.setText(if (saving) R.string.btn_saving else R.string.btn_save)
    }

    private fun save() {
        val old = profile ?: return
        val name = b.nameInput.text?.toString()?.trim().orEmpty()
        if (name.isEmpty()) {
            b.nameLayout.error = getString(R.string.err_name_empty)
            return
        }
        saving = true
        updateSaveState()
        val identity = currentIdentity()
        val avatar = formAvatar
        viewLifecycleOwner.lifecycleScope.launch {
            try {
                val p = repo.update(old, name, identity, avatar)
                if (_b == null) return@launch
                profile = p
                bindProfile(p)
                Toast.makeText(requireContext(), R.string.profile_saved, Toast.LENGTH_SHORT).show()
            } catch (e: Exception) {
                context?.let { Toast.makeText(it, e.toMessageRes(), Toast.LENGTH_LONG).show() }
            } finally {
                saving = false
                if (_b != null) updateSaveState()
            }
        }
    }

    private fun uploadAvatar(uri: android.net.Uri) {
        val ctx = requireContext().applicationContext
        uploading = true
        updateSaveState()
        Toast.makeText(ctx, R.string.avatar_uploading, Toast.LENGTH_SHORT).show()
        viewLifecycleOwner.lifecycleScope.launch {
            try {
                val url = CloudinaryUploader.upload(ctx, uri)
                if (_b == null) return@launch
                formAvatar = url
                showAvatar(url)
                Toast.makeText(ctx, R.string.avatar_uploaded, Toast.LENGTH_SHORT).show()
            } catch (e: Exception) {
                Toast.makeText(ctx, R.string.err_upload, Toast.LENGTH_LONG).show()
            } finally {
                uploading = false
                if (_b != null) updateSaveState()
            }
        }
    }

    // ---------- Email 驗證 ----------

    private fun updateVerifyUi() {
        val ok = auth.currentUser?.isEmailVerified == true
        val ctx = requireContext()
        b.verifyTag.setText(if (ok) R.string.verified_tag else R.string.unverified_tag)
        b.verifyTag.setTextColor(ContextCompat.getColor(ctx, if (ok) R.color.success_fg else R.color.warning_fg))
        b.verifyTag.backgroundTintList = android.content.res.ColorStateList.valueOf(
            ContextCompat.getColor(ctx, if (ok) R.color.success_bg else R.color.warning_bg),
        )
        val vis = if (ok) View.GONE else View.VISIBLE
        b.verifyHint.visibility = vis
        b.btnResendVerify.visibility = vis
        b.btnRefreshVerify.visibility = vis
    }

    private fun resendVerification() {
        val u = auth.currentUser ?: return
        b.btnResendVerify.isEnabled = false
        viewLifecycleOwner.lifecycleScope.launch {
            try {
                u.sendEmailVerification().awaitResult()
                context?.let { Toast.makeText(it, R.string.verify_sent, Toast.LENGTH_LONG).show() }
            } catch (e: Exception) {
                context?.let { Toast.makeText(it, e.toMessageRes(), Toast.LENGTH_LONG).show() }
            } finally {
                _b?.btnResendVerify?.isEnabled = true
            }
        }
    }

    private fun refreshVerification() {
        val u = auth.currentUser ?: return
        b.btnRefreshVerify.isEnabled = false
        viewLifecycleOwner.lifecycleScope.launch {
            try {
                u.reload().awaitResult()
                if (_b == null) return@launch
                updateVerifyUi()
                if (!u.isEmailVerified) Toast.makeText(requireContext(), R.string.verify_still_no, Toast.LENGTH_LONG).show()
            } catch (e: Exception) {
                context?.let { Toast.makeText(it, e.toMessageRes(), Toast.LENGTH_LONG).show() }
            } finally {
                _b?.btnRefreshVerify?.isEnabled = true
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _b = null
    }
}
