package com.group15.yuanyu.util

import com.google.firebase.FirebaseNetworkException
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.firestore.FirebaseFirestoreException
import com.group15.yuanyu.R
import java.io.IOException

/** 把 Firebase／網路例外轉成使用者看得懂的中文訊息資源 */
fun Throwable.toMessageRes(): Int = when (this) {
    is FirebaseNetworkException, is IOException -> R.string.err_network
    is FirebaseTooManyRequestsException -> R.string.err_too_many
    is FirebaseAuthException -> when (errorCode) {
        "ERROR_INVALID_EMAIL" -> R.string.err_invalid_email
        "ERROR_WRONG_PASSWORD", "ERROR_USER_NOT_FOUND", "ERROR_INVALID_CREDENTIAL" -> R.string.err_wrong_credential
        "ERROR_EMAIL_ALREADY_IN_USE" -> R.string.err_email_in_use
        "ERROR_WEAK_PASSWORD" -> R.string.err_weak_password
        "ERROR_REQUIRES_RECENT_LOGIN" -> R.string.err_recent_login
        else -> R.string.err_unknown
    }
    is FirebaseFirestoreException -> when (code) {
        FirebaseFirestoreException.Code.UNAVAILABLE, FirebaseFirestoreException.Code.DEADLINE_EXCEEDED -> R.string.err_network
        FirebaseFirestoreException.Code.PERMISSION_DENIED -> R.string.err_permission
        else -> R.string.err_unknown
    }
    else -> R.string.err_unknown
}
