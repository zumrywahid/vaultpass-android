package com.vaultpass.android.data.remote

import com.vaultpass.android.data.remote.dto.AuthResponse
import com.vaultpass.android.data.remote.dto.LoginRequest
import com.vaultpass.android.data.remote.dto.RegisterRequest
import com.vaultpass.android.data.remote.dto.SyncRequest
import com.vaultpass.android.data.remote.dto.SyncResponse
import com.vaultpass.android.data.remote.dto.UserResponse
import com.vaultpass.android.data.remote.dto.VaultEntryRequest
import com.vaultpass.android.data.remote.dto.VaultEntryResponse
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path

interface VaultPassApiService {

    // Auth endpoints

    @POST("api/v1/auth/register")
    suspend fun register(@Body request: RegisterRequest): Response<AuthResponse>

    @POST("api/v1/auth/login")
    suspend fun login(@Body request: LoginRequest): Response<AuthResponse>

    @GET("api/v1/auth/me")
    suspend fun getMe(): Response<UserResponse>

    // Vault CRUD endpoints

    @GET("api/v1/vault")
    suspend fun listEntries(): Response<List<VaultEntryResponse>>

    @POST("api/v1/vault")
    suspend fun createEntry(@Body request: VaultEntryRequest): Response<VaultEntryResponse>

    @PUT("api/v1/vault/{entry_id}")
    suspend fun updateEntry(
        @Path("entry_id") entryId: String,
        @Body request: VaultEntryRequest,
    ): Response<VaultEntryResponse>

    @DELETE("api/v1/vault/{entry_id}")
    suspend fun deleteEntry(@Path("entry_id") entryId: String): Response<Unit>

    // Sync endpoint

    @POST("api/v1/vault/sync")
    suspend fun sync(@Body request: SyncRequest): Response<SyncResponse>
}
