package com.ecochallenge.app.api
import com.ecochallenge.app.BuildConfig
import com.ecochallenge.app.util.TokenStore
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

object ApiClient {
    @Volatile private var instance: EcoApi? = null
    fun api(tokenStore: TokenStore): EcoApi {
        return instance ?: synchronized(this) {
            val authInterceptor = Interceptor { chain ->
                val token = tokenStore.token()
                val req = if (token != null) chain.request().newBuilder().addHeader("Authorization", "Bearer $token").build() else chain.request()
                chain.proceed(req)
            }
            val logging = HttpLoggingInterceptor().apply { level = HttpLoggingInterceptor.Level.BODY }
            val client = OkHttpClient.Builder().addInterceptor(authInterceptor).addInterceptor(logging).build()
            val retrofit = Retrofit.Builder().baseUrl(BuildConfig.API_BASE_URL).client(client).addConverterFactory(GsonConverterFactory.create()).build()
            val api = retrofit.create(EcoApi::class.java)
            instance = api
            api
        }
    }
}
