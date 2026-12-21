package com.group15.yuanyu.data

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.UserProfileChangeRequest
import com.google.firebase.firestore.FirebaseFirestore
import com.group15.yuanyu.util.awaitResult
import java.time.Instant

/** 個人資料，欄位與網站 Firestore users/{uid} 相同 */
data class UserProfile(
    val name: String,
    val email: String,
    val identity: String,
    val joinDate: String,
    val avatarUrl: String?,
)

/** 讀寫網站同一份 Firestore users/{uid}：App 與網站的個人資料互通 */
class UserRepository {
    private val auth get() = FirebaseAuth.getInstance()
    private val db get() = FirebaseFirestore.getInstance()

    private fun user(): FirebaseUser = auth.currentUser ?: error("尚未登入")

    /** 讀取個人資料；文件不存在時比照網站 initUserFields 補建預設資料 */
    suspend fun load(): UserProfile {
        val u = user()
        val ref = db.collection("users").document(u.uid)
        val data = db.runTransaction { tx ->
            val snap = tx.get(ref)
            if (snap.exists()) {
                snap.data.orEmpty()
            } else {
                newProfileData(u, u.displayName).also { tx.set(ref, it) }
            }
        }.awaitResult()
        return toProfile(data, u)
    }

    /** 註冊成功後建立個人資料文件（欄位需符合 firestore.rules 的 create 規則） */
    suspend fun createOnRegister(name: String) {
        val u = user()
        db.collection("users").document(u.uid).set(newProfileData(u, name)).awaitResult()
    }

    /** 只送有變動的欄位（規則只允許更新 name / identity / avatarUrl），並同步 Auth 的 displayName */
    suspend fun update(old: UserProfile, name: String, identity: String, avatarUrl: String?): UserProfile {
        val u = user()
        val updates = HashMap<String, Any?>()
        if (name != old.name) updates["name"] = name
        if (identity != old.identity) updates["identity"] = identity
        if (avatarUrl != old.avatarUrl) updates["avatarUrl"] = avatarUrl
        if (updates.isEmpty()) return old
        db.collection("users").document(u.uid).update(updates).awaitResult()
        if (name != old.name) {
            u.updateProfile(UserProfileChangeRequest.Builder().setDisplayName(name).build()).awaitResult()
        }
        return old.copy(name = name, identity = identity, avatarUrl = avatarUrl)
    }

    private fun newProfileData(u: FirebaseUser, name: String?): Map<String, Any?> = mapOf(
        "name" to (name?.trim()?.take(100)?.takeIf { it.isNotEmpty() } ?: "使用者"),
        "email" to (u.email ?: ""),
        "identity" to "學生",
        "favorites" to listOf(
            mapOf("id" to 1, "title" to "基礎詞彙", "content" to emptyList<Any>()),
            mapOf("id" to 2, "title" to "日常對話", "content" to emptyList<Any>()),
            mapOf("id" to 3, "title" to "旅遊用語", "content" to emptyList<Any>()),
        ),
        "user_errors" to emptyMap<String, Any>(),
        "joinDate" to Instant.now().toString(),
        "avatarUrl" to u.photoUrl?.toString(),
    )

    private fun toProfile(d: Map<String, Any?>, u: FirebaseUser) = UserProfile(
        name = (d["name"] as? String)?.takeIf { it.isNotBlank() } ?: u.displayName ?: "使用者",
        email = (d["email"] as? String)?.takeIf { it.isNotBlank() } ?: u.email.orEmpty(),
        identity = (d["identity"] as? String)?.takeIf { it.isNotBlank() } ?: "學生",
        joinDate = d["joinDate"] as? String ?: "",
        avatarUrl = (d["avatarUrl"] as? String)?.takeIf { it.isNotBlank() },
    )
}
