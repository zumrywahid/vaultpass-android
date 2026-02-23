package com.vaultpass.android.data.remote

/**
 * Sealed class representing the outcome of an API call.
 * Provides type-safe error handling without exceptions leaking to callers.
 */
sealed class ApiResult<out T> {
    data class Success<T>(val data: T) : ApiResult<T>()
    data class HttpError(val code: Int, val message: String) : ApiResult<Nothing>()
    data class NetworkError(val exception: Throwable) : ApiResult<Nothing>()

    val isSuccess: Boolean get() = this is Success

    fun <R> map(transform: (T) -> R): ApiResult<R> = when (this) {
        is Success -> Success(transform(data))
        is HttpError -> this
        is NetworkError -> this
    }

    fun getOrNull(): T? = (this as? Success)?.data
}
