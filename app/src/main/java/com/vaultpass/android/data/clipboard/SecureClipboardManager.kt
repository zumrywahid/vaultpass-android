package com.vaultpass.android.data.clipboard

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.os.PersistableBundle
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SecureClipboardManager @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val clipboardManager = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    private val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    private var clearJob: Job? = null

    companion object {
        const val DEFAULT_CLEAR_DELAY_MS = 30_000L
    }

    fun copyToClipboard(
        label: String,
        text: String,
        clearDelayMs: Long = DEFAULT_CLEAR_DELAY_MS,
    ) {
        val clipData = ClipData.newPlainText(label, text)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            clipData.description.extras = PersistableBundle().apply {
                putBoolean("android.content.extra.IS_SENSITIVE", true)
            }
        }

        clipboardManager.setPrimaryClip(clipData)
        scheduleClear(clearDelayMs)
    }

    fun clearClipboard() {
        clearJob?.cancel()
        clearJob = null
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            clipboardManager.clearPrimaryClip()
        } else {
            clipboardManager.setPrimaryClip(ClipData.newPlainText("", ""))
        }
    }

    fun cancelPendingClear() {
        clearJob?.cancel()
        clearJob = null
    }

    private fun scheduleClear(delayMs: Long) {
        clearJob?.cancel()
        clearJob = scope.launch {
            delay(delayMs)
            clearClipboard()
        }
    }
}
