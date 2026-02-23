package com.vaultpass.android.data.autofill

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.service.autofill.Dataset
import android.service.autofill.FillResponse
import android.view.autofill.AutofillValue
import android.widget.RemoteViews
import com.vaultpass.android.R
import com.vaultpass.android.domain.model.VaultEntry

/**
 * Builds autofill [Dataset] and [FillResponse] objects from vault entries.
 */
class AutofillDatasetBuilder(
    private val context: Context,
) {

    /**
     * Builds a [FillResponse] containing datasets for each matching vault entry.
     * If no entries match, returns null (no autofill suggestion).
     */
    fun buildResponse(
        entries: List<VaultEntry>,
        parsedStructure: ParsedStructure,
    ): FillResponse? {
        if (entries.isEmpty() || !parsedStructure.hasAutofillableFields) return null

        val responseBuilder = FillResponse.Builder()

        for (entry in entries.take(MAX_DATASETS)) {
            val dataset = buildDataset(entry, parsedStructure) ?: continue
            responseBuilder.addDataset(dataset)
        }

        return try {
            responseBuilder.build()
        } catch (e: Exception) {
            // FillResponse.build() throws if no datasets were added
            null
        }
    }

    /**
     * Builds a single [Dataset] for a vault entry.
     */
    private fun buildDataset(
        entry: VaultEntry,
        parsedStructure: ParsedStructure,
    ): Dataset? {
        val presentation = buildPresentation(entry)
        val datasetBuilder = Dataset.Builder(presentation)

        var hasValues = false

        parsedStructure.usernameField?.let { field ->
            datasetBuilder.setValue(
                field.autofillId,
                AutofillValue.forText(entry.username),
            )
            hasValues = true
        }

        parsedStructure.passwordField?.let { field ->
            datasetBuilder.setValue(
                field.autofillId,
                AutofillValue.forText(entry.password),
            )
            hasValues = true
        }

        return if (hasValues) datasetBuilder.build() else null
    }

    /**
     * Builds a RemoteViews presentation for the autofill dropdown.
     */
    private fun buildPresentation(entry: VaultEntry): RemoteViews {
        return RemoteViews(context.packageName, android.R.layout.simple_list_item_2).apply {
            setTextViewText(android.R.id.text1, entry.title)
            setTextViewText(android.R.id.text2, entry.username)
        }
    }

    companion object {
        private const val MAX_DATASETS = 10
    }
}
