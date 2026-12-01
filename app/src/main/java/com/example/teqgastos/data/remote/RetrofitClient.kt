package com.example.teqgastos.data.remote

import com.example.teqgastos.data.datastore.UserPreferences
import com.example.teqgastos.data.remote.api.AuthApiService
import com.example.teqgastos.data.remote.api.TeqGastosApiService
import com.example.teqgastos.data.remote.interceptor.AuthInterceptor
import com.example.teqgastos.data.remote.interceptor.TokenAuthenticator
import com.example.teqgastos.data.security.TokenManager
import com.google.gson.Gson
import com.google.gson.GsonBuilder
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit

/**
 * Cliente de red centralizado para TEQMED SpA.
 * Proporciona instancias seguras de Retrofit y OkHttpClient con interceptores de autenticación JWT,
 * renovación automática de tokens, conmutación dinámica de URL de servidor (Emulador / LAN / Producción)
 * y logging estructurado.
 */
object RetrofitClient {

    /**
     * Por defecto apunta al bridge oficial del Emulador Android hacia el servidor local Node.js (puerto 3000).
     * Puede cambiarse en caliente desde Configuración (ej. http://192.168.1.X:3000/ o https://api.teqmed.cl/).
     */
    const val BASE_URL = UserPreferences.DEFAULT_API_BASE_URL

    @Volatile
    private var dynamicBaseUrl: String = BASE_URL

    fun getCurrentBaseUrl(): String = dynamicBaseUrl

    fun setBaseUrl(newUrl: String) {
        val normalized = UserPreferences.normalizeBaseUrl(newUrl)
        if (normalized.toHttpUrlOrNull() != null) {
            dynamicBaseUrl = normalized
        }
    }

    /**
     * Interceptor que redirige en tiempo real el esquema, host y puerto según `dynamicBaseUrl`,
     * permitiendo cambiar de servidor sin reiniciar la aplicación.
     */
    private val dynamicHostInterceptor = Interceptor { chain ->
        val originalRequest = chain.request()
        val targetBase = dynamicBaseUrl.toHttpUrlOrNull()
        val defaultBase = BASE_URL.toHttpUrlOrNull()

        if (targetBase != null && defaultBase != null &&
            originalRequest.url.host == defaultBase.host &&
            originalRequest.url.port == defaultBase.port
        ) {
            val newUrl = originalRequest.url.newBuilder()
                .scheme(targetBase.scheme)
                .host(targetBase.host)
                .port(targetBase.port)
                .build()
            chain.proceed(originalRequest.newBuilder().url(newUrl).build())
        } else {
            chain.proceed(originalRequest)
        }
    }

    private val gson: Gson by lazy {
        GsonBuilder()
            .setLenient()
            .create()
    }

    private val loggingInterceptor: HttpLoggingInterceptor by lazy {
        HttpLoggingInterceptor().apply {
            level = HttpLoggingInterceptor.Level.BASIC
        }
    }

    // Cliente base para endpoints de autenticación y healthcheck rápido (sin Authenticator para evitar recursión)
    private val authOkHttpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .addInterceptor(dynamicHostInterceptor)
            .addInterceptor(loggingInterceptor)
            .connectTimeout(6, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .writeTimeout(10, TimeUnit.SECONDS)
            .build()
    }

    /**
     * Servicio de autenticación Retrofit para login, logout y refresh tokens.
     */
    val authApiService: AuthApiService by lazy {
        Retrofit.Builder()
            .baseUrl(BASE_URL)
            .client(authOkHttpClient)
            .addConverterFactory(GsonConverterFactory.create(gson))
            .build()
            .create(AuthApiService::class.java)
    }

    /**
     * Servicio sin autenticación para verificación rápida de conectividad (/api/v1/health).
     */
    val publicApiService: TeqGastosApiService by lazy {
        Retrofit.Builder()
            .baseUrl(BASE_URL)
            .client(authOkHttpClient)
            .addConverterFactory(GsonConverterFactory.create(gson))
            .build()
            .create(TeqGastosApiService::class.java)
    }

    @Volatile
    private var cachedApiService: TeqGastosApiService? = null

    /**
     * Crea un cliente OkHttpClient con autenticación Bearer y TokenAuthenticator para peticiones protegidas.
     */
    fun createAuthenticatedOkHttpClient(tokenManager: TokenManager): OkHttpClient {
        return OkHttpClient.Builder()
            .addInterceptor(dynamicHostInterceptor)
            .addInterceptor(AuthInterceptor(tokenManager))
            .authenticator(TokenAuthenticator(tokenManager, authApiService))
            .addInterceptor(loggingInterceptor)
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .writeTimeout(20, TimeUnit.SECONDS)
            .build()
    }

    /**
     * Crea una instancia de Retrofit configurada para invocar los endpoints protegidos de TEQMED SpA.
     */
    fun createAuthenticatedRetrofit(tokenManager: TokenManager): Retrofit {
        return Retrofit.Builder()
            .baseUrl(BASE_URL)
            .client(createAuthenticatedOkHttpClient(tokenManager))
            .addConverterFactory(GsonConverterFactory.create(gson))
            .build()
    }

    /**
     * Obtiene la instancia compartida del servicio principal TeqGastosApiService.
     */
    fun getTeqGastosApiService(tokenManager: TokenManager): TeqGastosApiService {
        return cachedApiService ?: synchronized(this) {
            cachedApiService ?: createAuthenticatedRetrofit(tokenManager)
                .create(TeqGastosApiService::class.java)
                .also { cachedApiService = it }
        }
    }
}
