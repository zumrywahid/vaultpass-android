package com.vaultpass.android.ui.navigation

import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import com.vaultpass.android.data.crypto.SessionKeyHolder
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Observes the app lifecycle to manage session locking.
 *
 * When the app moves to the background, the timestamp is recorded.
 * When the app returns to the foreground, if more than [LOCK_TIMEOUT_MS]
 * has elapsed, the session key is cleared, requiring re-authentication.
 */
@Singleton
class AppLifecycleObserver @Inject constructor(
    private val sessionKeyHolder: SessionKeyHolder,
) : DefaultLifecycleObserver {

    @Volatile
    private var backgroundTimestamp: Long = 0L

    override fun onStop(owner: LifecycleOwner) {
        backgroundTimestamp = System.currentTimeMillis()
    }

    override fun onStart(owner: LifecycleOwner) {
        if (backgroundTimestamp > 0L && sessionKeyHolder.isUnlocked()) {
            val elapsed = System.currentTimeMillis() - backgroundTimestamp
            if (elapsed > LOCK_TIMEOUT_MS) {
                sessionKeyHolder.clear()
            }
        }
        backgroundTimestamp = 0L
    }

    /**
     * Returns true if the session has been locked (key cleared)
     * and the user needs to re-authenticate.
     */
    fun isSessionLocked(): Boolean = !sessionKeyHolder.isUnlocked()

    companion object {
        /** Lock the session after 5 minutes in background. */
        const val LOCK_TIMEOUT_MS = 5 * 60 * 1000L
    }
}
