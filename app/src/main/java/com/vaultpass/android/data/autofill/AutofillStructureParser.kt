package com.vaultpass.android.data.autofill

import android.app.assist.AssistStructure
import android.os.Build
import android.text.InputType
import android.view.View
import android.view.autofill.AutofillId

/**
 * Parses [AssistStructure] from the client app to identify autofill-able fields.
 * Detects username, email, and password fields using autofill hints, input types,
 * and view ID heuristics.
 */
class AutofillStructureParser {

    fun parse(structure: AssistStructure): ParsedStructure {
        val fields = mutableListOf<AutofillField>()
        var packageName: String? = null

        for (i in 0 until structure.windowNodeCount) {
            val windowNode = structure.getWindowNodeAt(i)
            packageName = packageName ?: windowNode.title?.toString()?.substringBefore("/")
            traverseNode(windowNode.rootViewNode, fields)
        }

        return ParsedStructure(
            packageName = packageName ?: "",
            usernameField = fields.firstOrNull { it.type == FieldType.USERNAME || it.type == FieldType.EMAIL },
            passwordField = fields.firstOrNull { it.type == FieldType.PASSWORD },
            allFields = fields,
        )
    }

    private fun traverseNode(node: AssistStructure.ViewNode, fields: MutableList<AutofillField>) {
        val autofillId = node.autofillId
        if (autofillId != null && node.autofillType != View.AUTOFILL_TYPE_NONE) {
            val fieldType = identifyFieldType(node)
            if (fieldType != null) {
                fields.add(
                    AutofillField(
                        autofillId = autofillId,
                        type = fieldType,
                        hint = node.autofillHints?.firstOrNull(),
                    )
                )
            }
        }

        for (i in 0 until node.childCount) {
            traverseNode(node.getChildAt(i), fields)
        }
    }

    private fun identifyFieldType(node: AssistStructure.ViewNode): FieldType? {
        // Check autofill hints first (most reliable)
        val hints = node.autofillHints
        if (hints != null) {
            for (hint in hints) {
                when {
                    hint.equals(View.AUTOFILL_HINT_USERNAME, ignoreCase = true) -> return FieldType.USERNAME
                    hint.equals(View.AUTOFILL_HINT_EMAIL_ADDRESS, ignoreCase = true) -> return FieldType.EMAIL
                    hint.equals(View.AUTOFILL_HINT_PASSWORD, ignoreCase = true) -> return FieldType.PASSWORD
                    hint.contains("password", ignoreCase = true) -> return FieldType.PASSWORD
                    hint.contains("username", ignoreCase = true) -> return FieldType.USERNAME
                    hint.contains("email", ignoreCase = true) -> return FieldType.EMAIL
                }
            }
        }

        // Fallback: check input type
        val inputType = node.inputType
        if (inputType and InputType.TYPE_TEXT_VARIATION_PASSWORD != 0 ||
            inputType and InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD != 0 ||
            inputType and InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD != 0
        ) {
            return FieldType.PASSWORD
        }
        if (inputType and InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS != 0 ||
            inputType and InputType.TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS != 0
        ) {
            return FieldType.EMAIL
        }

        // Fallback: check view ID resource name
        val idEntry = node.idEntry?.lowercase()
        if (idEntry != null) {
            return when {
                idEntry.contains("password") || idEntry.contains("passwd") -> FieldType.PASSWORD
                idEntry.contains("username") || idEntry.contains("user_name") -> FieldType.USERNAME
                idEntry.contains("email") -> FieldType.EMAIL
                idEntry.contains("login") -> FieldType.USERNAME
                else -> null
            }
        }

        return null
    }
}

data class ParsedStructure(
    val packageName: String,
    val usernameField: AutofillField?,
    val passwordField: AutofillField?,
    val allFields: List<AutofillField>,
) {
    val hasAutofillableFields: Boolean
        get() = usernameField != null || passwordField != null
}

data class AutofillField(
    val autofillId: AutofillId,
    val type: FieldType,
    val hint: String?,
)

enum class FieldType {
    USERNAME,
    EMAIL,
    PASSWORD,
}
