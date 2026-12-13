package com.finsync.mobile.data.remote

import android.content.Context
import com.finsync.mobile.data.auth.SecureTokenStore
import com.finsync.mobile.BuildConfig
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

object ApiClient {
    private var tokenStore: SecureTokenStore? = null
    private val mutableSessionExpired = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val sessionExpired = mutableSessionExpired.asSharedFlow()

    fun initialize(context: Context) {
        tokenStore = SecureTokenStore(context.applicationContext)
    }

    val api: FinSyncApi by lazy {
        val secureTokenStore = checkNotNull(tokenStore) {
            "ApiClient must be initialized before creating the API."
        }
        val httpClient = OkHttpClient.Builder()
            .addInterceptor { chain ->
                val token = secureTokenStore.readAccessToken()
                val request = chain.request().newBuilder().apply {
                    if (!token.isNullOrBlank()) {
                        header("Authorization", "Bearer $token")
                    }
                }.build()
                val response = chain.proceed(request)
                if (response.code() == 401 && !request.url().encodedPath().contains("/v1/auth/")) {
                    secureTokenStore.clearAccessToken()
                    mutableSessionExpired.tryEmit(Unit)
                }
                response
            }
            .build()
        Retrofit.Builder()
            .baseUrl(BuildConfig.API_BASE_URL)
            .client(httpClient)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(FinSyncApi::class.java)
    }
}
