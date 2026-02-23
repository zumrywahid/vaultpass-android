package com.vaultpass.android.data.autofill

import android.os.CancellationSignal
import android.service.autofill.AutofillService
import android.service.autofill.FillCallback
import android.service.autofill.FillRequest
import android.service.autofill.SaveCallback
import android.service.autofill.SaveRequest
import com.vaultpass.android.domain.repository.EntryRepository
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Android Autofill Service that provides password autofill for other apps.
 *
 * When a user focuses on a login form in another app, Android invokes this service
 * to provide autofill suggestions from the vault. The user must have selected
 * VaultPass as their autofill provider in system settings.
 *
 * Security: passwords are only provided after the user has unlocked the vault.
 * The service does not decrypt passwords — it relies on the in-memory session
 * key being available (set during unlock).
 */
@AndroidEntryPoint
class VaultPassAutofillService : AutofillService() {

    @Inject lateinit var entryRepository: EntryRepository

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val structureParser = AutofillStructureParser()

    override fun onFillRequest(
        request: FillRequest,
        cancellationSignal: CancellationSignal,
        callback: FillCallback,
    ) {
        val structure = request.fillContexts.lastOrNull()?.structure
        if (structure == null) {
            callback.onSuccess(null)
            return
        }

        val parsedStructure = structureParser.parse(structure)
        if (!parsedStructure.hasAutofillableFields) {
            callback.onSuccess(null)
            return
        }

        serviceScope.launch {
            try {
                // Search for entries matching the requesting app's package name or URL
                val entries = entryRepository.getAll()
                    .filter { entry ->
                        matchesApp(entry.url, parsedStructure.packageName) ||
                            matchesApp(entry.title, parsedStructure.packageName)
                    }

                val datasetBuilder = AutofillDatasetBuilder(this@VaultPassAutofillService)
                val response = datasetBuilder.buildResponse(entries, parsedStructure)

                callback.onSuccess(response)
            } catch (e: Exception) {
                callback.onSuccess(null)
            }
        }
    }

    override fun onSaveRequest(request: SaveRequest, callback: SaveCallback) {
        // Save requests allow capturing new credentials entered by the user.
        // For now, we acknowledge but don't auto-save — the user should add entries
        // manually for security.
        callback.onSuccess()
    }

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }

    /**
     * Checks if a vault entry URL or title matches the requesting app.
     */
    private fun matchesApp(entryField: String, packageName: String): Boolean {
        if (entryField.isBlank() || packageName.isBlank()) return false
        val normalizedField = entryField.lowercase()
        val normalizedPackage = packageName.lowercase()

        // Direct package name match
        if (normalizedField.contains(normalizedPackage)) return true

        // Extract domain from URL and compare with package segments
        val domain = extractDomain(normalizedField)
        if (domain != null) {
            val packageSegments = normalizedPackage.split(".")
            return packageSegments.any { segment ->
                segment.length > 2 && domain.contains(segment)
            }
        }

        return false
    }

    private fun extractDomain(url: String): String? {
        return try {
            val cleaned = url
                .removePrefix("https://")
                .removePrefix("http://")
                .removePrefix("www.")
                .substringBefore("/")
                .substringBefore(":")
            if (cleaned.contains(".")) cleaned else null
        } catch (e: Exception) {
            null
        }
    }
}
