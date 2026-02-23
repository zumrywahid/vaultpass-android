package com.vaultpass.android.ui.navigation

import kotlinx.serialization.Serializable

// Auth graph
@Serializable object AuthGraph
@Serializable object UnlockRoute
@Serializable object SetupRoute

// Main graph
@Serializable object MainGraph
@Serializable object VaultListRoute
@Serializable data class VaultDetailRoute(val entryId: String)
@Serializable object VaultAddRoute
@Serializable data class VaultEditRoute(val entryId: String)
@Serializable object GeneratorRoute
@Serializable object SettingsRoute
