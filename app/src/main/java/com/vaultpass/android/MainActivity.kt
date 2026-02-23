package com.vaultpass.android

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.navigation.compose.rememberNavController
import com.vaultpass.android.ui.navigation.AppLifecycleObserver
import com.vaultpass.android.ui.navigation.VaultPassNavHost
import com.vaultpass.android.ui.theme.VaultPassTheme
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject
    lateinit var appLifecycleObserver: AppLifecycleObserver

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // SECURITY: Prevent screenshots and screen recording of the password manager.
        // This protects sensitive data (passwords, vault contents) from being captured.
        window.setFlags(
            WindowManager.LayoutParams.FLAG_SECURE,
            WindowManager.LayoutParams.FLAG_SECURE,
        )

        enableEdgeToEdge()
        setContent {
            VaultPassTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    VaultPassNavHost(
                        navController = rememberNavController(),
                        appLifecycleObserver = appLifecycleObserver,
                    )
                }
            }
        }
    }
}
