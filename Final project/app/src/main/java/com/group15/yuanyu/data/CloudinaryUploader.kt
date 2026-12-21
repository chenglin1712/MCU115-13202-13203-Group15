package com.group15.yuanyu.data

import android.content.Context
import android.net.Uri
import com.google.gson.JsonParser
import com.group15.yuanyu.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException

/** 頭像上傳：與網站相同，走 Cloudinary unsigned upload（cloud name / preset 在 local.properties） */
object CloudinaryUploader {
    val configured get() = BuildConfig.CLOUDINARY_CLOUD_NAME.isNotBlank() && BuildConfig.CLOUDINARY_UPLOAD_PRESET.isNotBlank()
    private val client = OkHttpClient()

    suspend fun upload(context: Context, uri: Uri): String = withContext(Dispatchers.IO) {
        val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            ?: throw IOException("讀不到圖片")
        if (bytes.size > 5 * 1024 * 1024) throw IOException("圖片太大（上限 5 MB）")
        val mime = (context.contentResolver.getType(uri) ?: "image/jpeg").toMediaType()
        val body = MultipartBody.Builder().setType(MultipartBody.FORM)
            .addFormDataPart("upload_preset", BuildConfig.CLOUDINARY_UPLOAD_PRESET)
            .addFormDataPart("file", "avatar", bytes.toRequestBody(mime))
            .build()
        val req = Request.Builder()
            .url("https://api.cloudinary.com/v1_1/${BuildConfig.CLOUDINARY_CLOUD_NAME}/image/upload")
            .post(body).build()
        client.newCall(req).execute().use { resp ->
            val text = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) throw IOException("上傳失敗（${resp.code}）")
            JsonParser.parseString(text).asJsonObject.get("secure_url")?.asString
                ?: throw IOException("上傳回應異常")
        }
    }
}
