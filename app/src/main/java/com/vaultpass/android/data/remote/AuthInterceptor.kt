package com.vaultpass.android.data.remote

import okhttp3.Interceptor
import okhttp3.Response
import javax.inject.Inject
import javax.inject.Singleton

/**
 * OkHttp interceptor that attaches the JWT bearer token to authenticated requests.
 * The token is managed externally via [setToken] / [clearToken].
 */
@Singleton
class AuthInterceptor @Inject constructor() : Interceptor {

    @Volatile
    private var token: String? = null

    fun setToken(jwt: String) {
        token = jwt
    }

    fun clearToken() {
        token = null
    }

    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val currentToken = token

        // Skip auth header for registration and login endpoints
        val path = request.url.encodedPath
        if (currentToken == null || path.endsWith("/auth/register") || path.endsWith("/auth/login")) {
            return chain.proceed(request)
        }

        val authenticatedRequest = request.newBuilder()
            .header("Authorization", "Bearer $currentToken")
            .build()
        return chain.proceed(authenticatedRequest)
    }
}
