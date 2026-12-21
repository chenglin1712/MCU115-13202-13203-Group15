package com.group15.yuanyu.data.api

import com.google.android.gms.tasks.Tasks
import com.google.firebase.auth.FirebaseAuth
import com.group15.yuanyu.data.model.AllWordsRequest
import com.group15.yuanyu.data.model.AllWordsResponse
import com.group15.yuanyu.data.model.KeyResponse
import com.group15.yuanyu.data.model.KeywordRequest
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.Body
import retrofit2.http.POST
import java.util.concurrent.TimeUnit

interface DictionaryApi {
    @POST("api/v1/dictionary/key/")
    suspend fun search(@Body body: KeywordRequest): KeyResponse

    @POST("api/v1/dictionary/all/")
    suspend fun all(@Body body: AllWordsRequest): AllWordsResponse
}

object ApiClient {
    const val BASE_URL = "https://35.221.174.29/"

    /** 登入後替每個請求加上 Firebase ID token；取不到就當訪客呼叫（後端辭典查詢允許訪客） */
    private val authInterceptor = Interceptor { chain ->
        val token = try {
            FirebaseAuth.getInstance().currentUser?.let { Tasks.await(it.getIdToken(false), 10, TimeUnit.SECONDS).token }
        } catch (_: Exception) {
            null
        }
        val req = chain.request().newBuilder().apply {
            if (token != null) header("Authorization", "Bearer $token")
        }.build()
        chain.proceed(req)
    }

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .addInterceptor(authInterceptor)
        .addInterceptor(HttpLoggingInterceptor().apply { level = HttpLoggingInterceptor.Level.BASIC })
        .build()

    val dictionary: DictionaryApi by lazy {
        Retrofit.Builder()
            .baseUrl(BASE_URL)
            .client(client)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(DictionaryApi::class.java)
    }
}
