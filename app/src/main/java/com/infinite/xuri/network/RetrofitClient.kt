package com.infinite.xuri.network

import com.infinite.xuri.BuildConfig
import com.infinite.xuri.network.api.XuriApi
import com.google.gson.GsonBuilder
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit

/**
 * Retrofit 单例。Base URL 来自 BuildConfig.API_BASE_URL（debug 指向 10.0.2.2:8000，
 * release 指向线上部署地址）；仅 debug 打开 OkHttp 日志拦截器便于联调排查。
 */
object RetrofitClient {
    val api: XuriApi by lazy {
        val client = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(120, TimeUnit.SECONDS)
            .writeTimeout(60, TimeUnit.SECONDS)
            .apply {
                if (BuildConfig.DEBUG) {
                    addInterceptor(HttpLoggingInterceptor().apply {
                        level = HttpLoggingInterceptor.Level.BODY
                    })
                }
            }
            .build()

        Retrofit.Builder()
            .baseUrl(BuildConfig.API_BASE_URL)
            .client(client)
            .addConverterFactory(GsonConverterFactory.create(GsonBuilder().create()))
            .build()
            .create(XuriApi::class.java)
    }
}
