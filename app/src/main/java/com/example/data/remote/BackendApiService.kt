package com.example.data.remote

import android.util.Log
import com.example.BuildConfig
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.CancellationException
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query
import java.util.concurrent.TimeUnit

@JsonClass(generateAdapter = true)
data class HealthResponse(
    val status: String = "",
    val service: String = "",
    val version: String = "",
    val postgresConnected: Boolean = false
)

@JsonClass(generateAdapter = true)
data class OAuthUrlResponse(
    val authorizationUrl: String = "",
    val state: String = "",
    val platform: String = "",
    val requiredScopes: List<String> = emptyList()
)

@JsonClass(generateAdapter = true)
data class BackendPublishRequest(
    val postId: String,
    val platform: String,
    val contentType: String,
    val targetAccountId: String,
    val title: String,
    val caption: String,
    val hashtags: List<String>,
    val mediaUrl: String? = null,
    val scheduledForEpochMs: Long = 0L
)

@JsonClass(generateAdapter = true)
data class BackendPublishResponse(
    val accepted: Boolean = false,
    val externalPostId: String? = null,
    val status: String = "",
    val message: String = ""
)

@JsonClass(generateAdapter = true)
data class BackendAccountDto(
    val id: String = "",
    val platform: String = "",
    val accountHandle: String = "",
    val displayName: String = "",
    val externalAccountId: String = "",
    val status: String = "",
    val grantedScopes: List<String> = emptyList(),
    val apiAccessLevel: String = "",
    val followersCount: Long = 0L,
    val viewsCount: Long = 0L
)

interface SocialPilotBackendApi {
    @GET("api/v1/health")
    suspend fun getHealth(): Response<HealthResponse>

    @GET("api/v1/oauth/{platform}/authorize-url")
    suspend fun getOAuthAuthorizeUrl(
        @Header("Authorization") bearerToken: String,
        @Path("platform") platform: String,
        @Query("redirect_uri") redirectUri: String
    ): Response<OAuthUrlResponse>

    @GET("api/v1/accounts")
    suspend fun getConnectedAccounts(
        @Header("Authorization") bearerToken: String
    ): Response<List<BackendAccountDto>>

    @POST("api/v1/posts/publish")
    suspend fun dispatchPublish(
        @Header("Authorization") bearerToken: String,
        @Body request: BackendPublishRequest
    ): Response<BackendPublishResponse>
}

sealed interface BackendConnectionResult {
    data object NotConfigured : BackendConnectionResult
    data class Connected(val health: HealthResponse) : BackendConnectionResult
    data class Error(val message: String) : BackendConnectionResult
}

class BackendSyncClient {
    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private fun buildClient(): OkHttpClient {
        val logging = HttpLoggingInterceptor().apply {
            level = if (BuildConfig.DEBUG) HttpLoggingInterceptor.Level.BASIC
            else HttpLoggingInterceptor.Level.NONE
        }
        return OkHttpClient.Builder()
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .writeTimeout(20, TimeUnit.SECONDS)
            .addInterceptor(logging)
            .build()
    }

    fun isValidHttpsUrl(rawUrl: String): Boolean {
        val trimmed = rawUrl.trim()
        return trimmed.startsWith("https://", ignoreCase = true) && trimmed.length > 10
    }

    private fun createApi(baseUrl: String): SocialPilotBackendApi {
        val normalized = baseUrl.trim().trimEnd('/') + "/"
        return Retrofit.Builder()
            .baseUrl(normalized)
            .client(buildClient())
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(SocialPilotBackendApi::class.java)
    }

    suspend fun verifyHealth(baseUrl: String): BackendConnectionResult {
        if (baseUrl.isBlank()) return BackendConnectionResult.NotConfigured
        if (!isValidHttpsUrl(baseUrl)) {
            return BackendConnectionResult.Error("Backend URL must use HTTPS (e.g. https://api.yourdomain.com).")
        }
        return try {
            val response = createApi(baseUrl).getHealth()
            if (response.isSuccessful && response.body() != null) {
                BackendConnectionResult.Connected(response.body()!!)
            } else {
                BackendConnectionResult.Error("Backend returned HTTP ${response.code()}: ${response.message()}")
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("BackendSyncClient", "Health check failed", e)
            BackendConnectionResult.Error(e.localizedMessage ?: "Unable to reach backend server.")
        }
    }

    suspend fun fetchOAuthUrl(
        baseUrl: String,
        firebaseIdToken: String,
        platform: String,
        redirectUri: String
    ): Result<OAuthUrlResponse> {
        if (!isValidHttpsUrl(baseUrl)) {
            return Result.failure(IllegalStateException("Configure an HTTPS SocialPilot Backend URL in Settings first."))
        }
        return try {
            val response = createApi(baseUrl).getOAuthAuthorizeUrl(
                bearerToken = "Bearer $firebaseIdToken",
                platform = platform.lowercase(),
                redirectUri = redirectUri
            )
            val body = response.body()
            if (response.isSuccessful && body != null && body.authorizationUrl.isNotBlank()) {
                Result.success(body)
            } else {
                Result.failure(
                    IllegalStateException("Backend OAuth setup error (HTTP ${response.code()}). Ensure platform OAuth client IDs are configured on the server.")
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun dispatchPublish(
        baseUrl: String,
        firebaseIdToken: String,
        request: BackendPublishRequest
    ): Result<BackendPublishResponse> {
        if (!isValidHttpsUrl(baseUrl)) {
            return Result.failure(
                IllegalStateException("No HTTPS backend server configured. Real publishing requires the SocialPilot Node.js backend with valid platform OAuth tokens.")
            )
        }
        return try {
            val response = createApi(baseUrl).dispatchPublish("Bearer $firebaseIdToken", request)
            val body = response.body()
            if (response.isSuccessful && body != null) {
                Result.success(body)
            } else {
                Result.failure(
                    IllegalStateException("Publish rejected by backend (HTTP ${response.code()}): ${response.message()}")
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
