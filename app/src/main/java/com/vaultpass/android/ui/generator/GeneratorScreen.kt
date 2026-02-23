package com.vaultpass.android.ui.generator

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vaultpass.android.domain.usecase.PasswordStrength

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GeneratorScreen(
    onNavigateBack: () -> Unit = {},
    onPasswordSelected: ((String) -> Unit)? = null,
    viewModel: GeneratorViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Password Generator") },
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
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
        ) {
            Spacer(modifier = Modifier.height(8.dp))

            PasswordDisplay(
                password = uiState.password,
                copied = uiState.copied,
                onCopy = viewModel::copyToClipboard,
                onRegenerate = viewModel::generatePassword,
            )

            Spacer(modifier = Modifier.height(16.dp))

            StrengthIndicator(strength = uiState.strength)

            Spacer(modifier = Modifier.height(24.dp))

            LengthSlider(
                length = uiState.length,
                onLengthChange = viewModel::setLength,
            )

            Spacer(modifier = Modifier.height(16.dp))

            ConfigurationSection(
                includeUppercase = uiState.includeUppercase,
                includeLowercase = uiState.includeLowercase,
                includeNumbers = uiState.includeNumbers,
                includeSymbols = uiState.includeSymbols,
                excludeAmbiguous = uiState.excludeAmbiguous,
                onToggleUppercase = viewModel::toggleUppercase,
                onToggleLowercase = viewModel::toggleLowercase,
                onToggleNumbers = viewModel::toggleNumbers,
                onToggleSymbols = viewModel::toggleSymbols,
                onToggleExcludeAmbiguous = viewModel::toggleExcludeAmbiguous,
            )

            if (onPasswordSelected != null) {
                Spacer(modifier = Modifier.height(24.dp))
                FilledTonalButton(
                    onClick = { onPasswordSelected(uiState.password) },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = uiState.password.isNotEmpty(),
                ) {
                    Text("Use This Password")
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun PasswordDisplay(
    password: String,
    copied: Boolean,
    onCopy: () -> Unit,
    onRegenerate: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant,
        ),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
        ) {
            Text(
                text = password.ifEmpty { "---" },
                style = MaterialTheme.typography.titleLarge.copy(
                    fontFamily = FontFamily.Monospace,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
            ) {
                FilledTonalButton(onClick = onCopy) {
                    Icon(
                        imageVector = if (copied) Icons.Filled.Check else Icons.Filled.ContentCopy,
                        contentDescription = if (copied) "Copied" else "Copy password",
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(if (copied) "Copied" else "Copy")
                }

                Spacer(modifier = Modifier.width(12.dp))

                FilledTonalButton(onClick = onRegenerate) {
                    Icon(
                        imageVector = Icons.Filled.Refresh,
                        contentDescription = "Regenerate password",
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Regenerate")
                }
            }
        }
    }
}

@Composable
private fun StrengthIndicator(strength: PasswordStrength) {
    val (progress, color) = when (strength) {
        PasswordStrength.WEAK -> 0.2f to MaterialTheme.colorScheme.error
        PasswordStrength.FAIR -> 0.4f to Color(0xFFFF9800)
        PasswordStrength.GOOD -> 0.6f to Color(0xFFFFC107)
        PasswordStrength.STRONG -> 0.8f to Color(0xFF8BC34A)
        PasswordStrength.VERY_STRONG -> 1.0f to Color(0xFF4CAF50)
    }

    val animatedColor by animateColorAsState(
        targetValue = color,
        label = "strength_color",
    )

    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Strength",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = strength.label,
                style = MaterialTheme.typography.labelLarge,
                color = animatedColor,
            )
        }

        Spacer(modifier = Modifier.height(4.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant),
        ) {
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(4.dp)),
                color = animatedColor,
                trackColor = MaterialTheme.colorScheme.surfaceVariant,
            )
        }
    }
}

@Composable
private fun LengthSlider(
    length: Int,
    onLengthChange: (Int) -> Unit,
) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Length",
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                text = "$length",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
            )
        }

        Slider(
            value = length.toFloat(),
            onValueChange = { onLengthChange(it.toInt()) },
            valueRange = 8f..64f,
            steps = 55,
            modifier = Modifier.semantics {
                contentDescription = "Password length: $length characters"
            },
            colors = SliderDefaults.colors(
                thumbColor = MaterialTheme.colorScheme.primary,
                activeTrackColor = MaterialTheme.colorScheme.primary,
            ),
        )
    }
}

@Composable
private fun ConfigurationSection(
    includeUppercase: Boolean,
    includeLowercase: Boolean,
    includeNumbers: Boolean,
    includeSymbols: Boolean,
    excludeAmbiguous: Boolean,
    onToggleUppercase: () -> Unit,
    onToggleLowercase: () -> Unit,
    onToggleNumbers: () -> Unit,
    onToggleSymbols: () -> Unit,
    onToggleExcludeAmbiguous: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface,
        ),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "Character Types",
                style = MaterialTheme.typography.titleMedium,
            )

            Spacer(modifier = Modifier.height(8.dp))

            ToggleRow(
                label = "Uppercase (A-Z)",
                checked = includeUppercase,
                onToggle = onToggleUppercase,
            )
            ToggleRow(
                label = "Lowercase (a-z)",
                checked = includeLowercase,
                onToggle = onToggleLowercase,
            )
            ToggleRow(
                label = "Numbers (0-9)",
                checked = includeNumbers,
                onToggle = onToggleNumbers,
            )
            ToggleRow(
                label = "Symbols (!@#\$%...)",
                checked = includeSymbols,
                onToggle = onToggleSymbols,
            )

            Spacer(modifier = Modifier.height(8.dp))

            ToggleRow(
                label = "Exclude ambiguous (0OIl1|)",
                checked = excludeAmbiguous,
                onToggle = onToggleExcludeAmbiguous,
            )
        }
    }
}

@Composable
private fun ToggleRow(
    label: String,
    checked: Boolean,
    onToggle: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
        )
        Switch(
            checked = checked,
            onCheckedChange = { onToggle() },
        )
    }
}
