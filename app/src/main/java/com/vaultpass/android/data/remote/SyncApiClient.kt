package com.vaultpass.android.data.remote

import com.vaultpass.android.data.remote.dto.AuthResponse
import com.vaultpass.android.data.remote.dto.ErrorResponse
import com.vaultpass.android.data.remote.dto.LoginRequest
import com.vaultpass.android.data.remote.dto.RegisterRequest
import com.vaultpass.android.data.remote.dto.SyncRequest
import com.vaultpass.android.data.remote.dto.SyncResponse
import com.vaultpass.android.data.remote.dto.UserResponse
import com.vaultpass.android.data.remote.dto.VaultEntryRequest
import com.vaultpass.android.data.remote.dto.VaultEntryResponse
import kotlinx.coroutines.delay
import kotlinx.serialization.json.Json
import retrofit2.Response
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

/**
 * High-level API client wrapping [VaultPassApiService] with error handling,
 * retry logic for transient failures, and token management.
 */
@Singleton
class SyncApiClient @Inject constructor(
    private val api: VaultPassApiService,
    private val authInterceptor: AuthInterceptor,
    private val json: Json,
) {

    // -- Auth --

    suspend fun register(email: String, password: String): ApiResult<AuthResponse> {
        return safeApiCall { api.register(RegisterRequest(email, password)) }
    }

    suspend fun login(email: String, password: String): ApiResult<AuthResponse> {
        val result = safeApiCall { api.login(LoginRequest(email, password)) }
        if (result is ApiResult.Success) {
            authInterceptor.setToken(result.data.token)
        }
        return result
    }

    suspend fun getMe(): ApiResult<UserResponse> {
        return safeApiCall { api.getMe() }
    }

    fun setAuthToken(token: String) {
        authInterceptor.setToken(token)
    }

    fun clearAuthToken() {
        authInterceptor.clearToken()
    }

    // -- Vault CRUD --

    suspend fun listEntries(): ApiResult<List<VaultEntryResponse>> {
        return safeApiCallWithRetry { api.listEntries() }
    }

    suspend fun createEntry(request: VaultEntryRequest): ApiResult<VaultEntryResponse> {
        return safeApiCall { api.createEntry(request) }
    }

    suspend fun updateEntry(
        entryId: String,
        request: VaultEntryRequest,
    ): ApiResult<VaultEntryResponse> {
        return safeApiCall { api.updateEntry(entryId, request) }
    }

    suspend fun deleteEntry(entryId: String): ApiResult<Unit> {
        return safeApiCall { api.deleteEntry(entryId) }
    }

    // -- Sync --

    suspend fun sync(request: SyncRequest): ApiResult<SyncResponse> {
        return safeApiCallWithRetry { api.sync(request) }
    }

    // -- Internal helpers --

    /**
     * Wraps a Retrofit call with error handling.
     * Converts HTTP errors and IO exceptions into [ApiResult] types.
     */
    private suspend fun <T> safeApiCall(
        call: suspend () -> Response<T>,
    ): ApiResult<T> {
        return try {
            val response = call()
            if (response.isSuccessful) {
                val body = response.body()
                if (body != null) {
                    ApiResult.Success(body)
                } else {
                    // 204 No Content (e.g., delete) — return Unit cast
                    @Suppress("UNCHECKED_CAST")
                    ApiResult.Success(Unit as T)
                }
            } else {
                val errorMsg = parseErrorMessage(response)
                ApiResult.HttpError(response.code(), errorMsg)
            }
        } catch (e: IOException) {
            ApiResult.NetworkError(e)
        }
    }

    /**
     * Wraps a Retrofit call with retry logic for transient network failures.
     * Retries up to [maxRetries] times with exponential backoff.
     */
    private suspend fun <T> safeApiCallWithRetry(
        maxRetries: Int = MAX_RETRIES,
        call: suspend () -> Response<T>,
    ): ApiResult<T> {
        var lastError: ApiResult<T>? = null
        repeat(maxRetries + 1) { attempt ->
            val result = safeApiCall(call)
            when (result) {
                is ApiResult.Success -> return result
                is ApiResult.NetworkError -> {
                    lastError = result
                    if (attempt < maxRetries) {
                        delay(RETRY_BASE_DELAY_MS * (1L shl attempt))
                    }
                }
                is ApiResult.HttpError -> {
                    // Only retry on server errors (5xx)
                    if (result.code in 500..599 && attempt < maxRetries) {
                        lastError = result
                        delay(RETRY_BASE_DELAY_MS * (1L shl attempt))
                    } else {
                        return result
                    }
                }
            }
        }
        return lastError ?: ApiResult.NetworkError(IOException("Unexpected retry failure"))
    }

    private fun <T> parseErrorMessage(response: Response<T>): String {
        return try {
            val errorBody = response.errorBody()?.string() ?: return "Unknown error"
            val errorResponse = json.decodeFromString<ErrorResponse>(errorBody)
            errorResponse.error
        } catch (_: Exception) {
            "Unknown error"
        }
    }

    companion object {
        private const val MAX_RETRIES = 2
        private const val RETRY_BASE_DELAY_MS = 1000L
    }
}
