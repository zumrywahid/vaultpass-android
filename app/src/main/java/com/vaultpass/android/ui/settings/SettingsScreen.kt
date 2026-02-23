package com.vaultpass.android.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onLock: () -> Unit,
    onNavigateBack: () -> Unit = {},
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(uiState.message) {
        uiState.message?.let { msg ->
            snackbarHostState.showSnackbar(
                message = msg,
                duration = SnackbarDuration.Short,
            )
            viewModel.clearMessage()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Settings") },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Navigate back",
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                ),
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
        ) {
            Spacer(modifier = Modifier.height(8.dp))

            SecuritySection(
                biometricEnabled = uiState.biometricEnabled,
                onToggleBiometric = viewModel::toggleBiometric,
                onChangeMasterPassword = viewModel::showChangeMasterPasswordDialog,
            )

            Spacer(modifier = Modifier.height(16.dp))

            ClipboardSection(
                clipboardClearSeconds = uiState.clipboardClearSeconds,
                onSetClipboardClearSeconds = viewModel::setClipboardClearSeconds,
            )

            Spacer(modifier = Modifier.height(16.dp))

            AutoLockSection(
                autoLockSeconds = uiState.autoLockSeconds,
                onSetAutoLockSeconds = viewModel::setAutoLockSeconds,
            )

            Spacer(modifier = Modifier.height(16.dp))

            SyncSection(
                syncEnabled = uiState.syncEnabled,
                onToggleSync = viewModel::toggleSync,
            )

            Spacer(modifier = Modifier.height(16.dp))

            DataSection(
                onExport = viewModel::showExportDialog,
                onImport = viewModel::showImportDialog,
            )

            Spacer(modifier = Modifier.height(16.dp))

            SettingsCard {
                SettingsClickableRow(
                    icon = Icons.AutoMirrored.Filled.Logout,
                    title = "Lock Vault",
                    subtitle = "Lock and return to unlock screen",
                    onClick = onLock,
                    tint = MaterialTheme.colorScheme.error,
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = "VaultPass v${uiState.appVersion}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
            )

            Spacer(modifier = Modifier.height(16.dp))
        }

        if (uiState.showExportDialog) {
            AlertDialog(
                onDismissRequest = viewModel::hideExportDialog,
                title = { Text("Export Vault") },
                text = { Text("Export your vault entries to a CSV file. Passwords will be included in plaintext. Store the file securely.") },
                confirmButton = {
                    TextButton(onClick = viewModel::hideExportDialog) {
                        Text("Export")
                    }
                },
                dismissButton = {
                    TextButton(onClick = viewModel::hideExportDialog) {
                        Text("Cancel")
                    }
                },
            )
        }

        if (uiState.showImportDialog) {
            AlertDialog(
                onDismissRequest = viewModel::hideImportDialog,
                title = { Text("Import Vault") },
                text = { Text("Import entries from a CSV file. Existing entries will not be overwritten.") },
                confirmButton = {
                    TextButton(onClick = viewModel::hideImportDialog) {
                        Text("Import")
                    }
                },
                dismissButton = {
                    TextButton(onClick = viewModel::hideImportDialog) {
                        Text("Cancel")
                    }
                },
            )
        }

        if (uiState.showChangeMasterPasswordDialog) {
            AlertDialog(
                onDismissRequest = viewModel::hideChangeMasterPasswordDialog,
                title = { Text("Change Master Password") },
                text = { Text("You will need to enter your current password and choose a new one. All vault data will be re-encrypted.") },
                confirmButton = {
                    TextButton(onClick = viewModel::hideChangeMasterPasswordDialog) {
                        Text("Continue")
                    }
                },
                dismissButton = {
                    TextButton(onClick = viewModel::hideChangeMasterPasswordDialog) {
                        Text("Cancel")
                    }
                },
            )
        }
    }
}

@Composable
private fun SecuritySection(
    biometricEnabled: Boolean,
    onToggleBiometric: () -> Unit,
    onChangeMasterPassword: () -> Unit,
) {
    SettingsCard {
        SectionHeader("Security")
        SettingsToggleRow(
            icon = Icons.Filled.Fingerprint,
            title = "Biometric Unlock",
            subtitle = "Use fingerprint or face to unlock",
            checked = biometricEnabled,
            onToggle = onToggleBiometric,
        )
        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
        SettingsClickableRow(
            icon = Icons.Filled.Key,
            title = "Change Master Password",
            subtitle = "Update your vault encryption key",
            onClick = onChangeMasterPassword,
        )
    }
}

@Composable
private fun ClipboardSection(
    clipboardClearSeconds: Int,
    onSetClipboardClearSeconds: (Int) -> Unit,
) {
    SettingsCard {
        SectionHeader("Clipboard")
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Filled.ContentCopy,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
            Spacer(modifier = Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Auto-clear clipboard",
                    style = MaterialTheme.typography.bodyLarge,
                )
                Text(
                    text = "${clipboardClearSeconds}s after copying",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Slider(
                    value = clipboardClearSeconds.toFloat(),
                    onValueChange = { onSetClipboardClearSeconds(it.toInt()) },
                    valueRange = 10f..120f,
                    steps = 10,
                    modifier = Modifier.semantics {
                        contentDescription = "Clipboard clear delay: ${clipboardClearSeconds} seconds"
                    },
                )
            }
        }
    }
}

@Composable
private fun AutoLockSection(
    autoLockSeconds: Int,
    onSetAutoLockSeconds: (Int) -> Unit,
) {
    SettingsCard {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Filled.Lock,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
            Spacer(modifier = Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Auto-lock timeout",
                    style = MaterialTheme.typography.bodyLarge,
                )
                Text(
                    text = formatAutoLockLabel(autoLockSeconds),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Slider(
                    value = autoLockSeconds.toFloat(),
                    onValueChange = { onSetAutoLockSeconds(it.toInt()) },
                    valueRange = 30f..600f,
                    steps = 10,
                    modifier = Modifier.semantics {
                        contentDescription = "Auto-lock timeout: ${formatAutoLockLabel(autoLockSeconds)}"
                    },
                )
            }
        }
    }
}

@Composable
private fun SyncSection(
    syncEnabled: Boolean,
    onToggleSync: () -> Unit,
) {
    SettingsCard {
        SectionHeader("Cloud Sync")
        SettingsToggleRow(
            icon = Icons.Filled.CloudSync,
            title = "Enable Sync",
            subtitle = "End-to-end encrypted cloud backup",
            checked = syncEnabled,
            onToggle = onToggleSync,
        )
    }
}

@Composable
private fun DataSection(
    onExport: () -> Unit,
    onImport: () -> Unit,
) {
    SettingsCard {
        SectionHeader("Data")
        SettingsClickableRow(
            icon = Icons.Filled.FileUpload,
            title = "Export to CSV",
            subtitle = "Export vault entries for backup",
            onClick = onExport,
        )
        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
        SettingsClickableRow(
            icon = Icons.Filled.FileDownload,
            title = "Import from CSV",
            subtitle = "Import entries from a CSV file",
            onClick = onImport,
        )
    }
}

@Composable
private fun SettingsCard(content: @Composable () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
        ),
    ) {
        Column(modifier = Modifier.padding(vertical = 8.dp)) {
            content()
        }
    }
}

@Composable
private fun SectionHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
    )
}

@Composable
private fun SettingsToggleRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onToggle: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .semantics {
                contentDescription = "$title, ${if (checked) "enabled" else "disabled"}. $subtitle"
            }
            .clickable(onClick = onToggle, onClickLabel = if (checked) "Disable" else "Enable")
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
        )
        Spacer(modifier = Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.bodyLarge)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(checked = checked, onCheckedChange = { onToggle() })
    }
}

@Composable
private fun SettingsClickableRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    tint: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.primary,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .semantics { contentDescription = "$title. $subtitle" }
            .clickable(onClick = onClick, onClickLabel = title)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
        )
        Spacer(modifier = Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.bodyLarge)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

private fun formatAutoLockLabel(seconds: Int): String {
    return when {
        seconds < 60 -> "${seconds}s"
        seconds == 60 -> "1 minute"
        seconds < 3600 -> "${seconds / 60} minutes"
        else -> "${seconds / 3600} hours"
    }
}
