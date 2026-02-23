package com.vaultpass.android.ui.auth

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vaultpass.android.data.auth.MasterPasswordValidator
import com.vaultpass.android.data.auth.PasswordViolation
import com.vaultpass.android.data.auth.StrengthLevel
import com.vaultpass.android.data.auth.ValidationResult

@Composable
fun SetupScreen(
    onSetupComplete: () -> Unit,
    viewModel: SetupViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(uiState.setupComplete) {
        if (uiState.setupComplete) {
            onSetupComplete()
        }
    }

    Scaffold { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(horizontal = 24.dp)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(modifier = Modifier.height(48.dp))

            Icon(
                imageVector = Icons.Default.Lock,
                contentDescription = null,
                modifier = Modifier.size(64.dp),
                tint = MaterialTheme.colorScheme.primary,
            )

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = "Create Master Password",
                style = MaterialTheme.typography.headlineMedium,
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = "This password protects your entire vault. Make it strong and memorable.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Spacer(modifier = Modifier.height(32.dp))

            // Password field
            OutlinedTextField(
                value = uiState.password,
                onValueChange = viewModel::onPasswordChanged,
                label = { Text("Master Password") },
                singleLine = true,
                visualTransformation = if (uiState.passwordVisible) {
                    VisualTransformation.None
                } else {
                    PasswordVisualTransformation()
                },
                trailingIcon = {
                    IconButton(onClick = viewModel::togglePasswordVisibility) {
                        Icon(
                            imageVector = if (uiState.passwordVisible) {
                                Icons.Default.VisibilityOff
                            } else {
                                Icons.Default.Visibility
                            },
                            contentDescription = if (uiState.passwordVisible) "Hide password" else "Show password",
                        )
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                enabled = !uiState.isLoading,
            )

            Spacer(modifier = Modifier.height(8.dp))

            // Strength indicator
            if (uiState.password.isNotEmpty()) {
                PasswordStrengthIndicator(
                    strength = uiState.strength,
                    modifier = Modifier.fillMaxWidth(),
                )

                Spacer(modifier = Modifier.height(12.dp))

                // Requirements checklist
                PasswordRequirements(
                    password = uiState.password,
                    validationResult = uiState.validationResult,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Confirm password field
            OutlinedTextField(
                value = uiState.confirmPassword,
                onValueChange = viewModel::onConfirmPasswordChanged,
                label = { Text("Confirm Password") },
                singleLine = true,
                visualTransformation = if (uiState.confirmPasswordVisible) {
                    VisualTransformation.None
                } else {
                    PasswordVisualTransformation()
                },
                trailingIcon = {
                    IconButton(onClick = viewModel::toggleConfirmPasswordVisibility) {
                        Icon(
                            imageVector = if (uiState.confirmPasswordVisible) {
                                Icons.Default.VisibilityOff
                            } else {
                                Icons.Default.Visibility
                            },
                            contentDescription = if (uiState.confirmPasswordVisible) "Hide password" else "Show password",
                        )
                    }
                },
                isError = uiState.confirmError != null,
                supportingText = uiState.confirmError?.let { { Text(it) } },
                modifier = Modifier.fillMaxWidth(),
                enabled = !uiState.isLoading,
            )

            Spacer(modifier = Modifier.height(8.dp))

            // Error message
            uiState.error?.let { error ->
                Text(
                    text = error,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall,
                )
                Spacer(modifier = Modifier.height(8.dp))
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Create button
            Button(
                onClick = viewModel::setupMasterPassword,
                modifier = Modifier.fillMaxWidth(),
                enabled = !uiState.isLoading &&
                    uiState.password.isNotEmpty() &&
                    uiState.confirmPassword.isNotEmpty() &&
                    uiState.confirmError == null,
            ) {
                if (uiState.isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp,
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Setting up...")
                } else {
                    Text("Create Master Password")
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            Text(
                text = "Warning: There is no way to recover a forgotten master password. " +
                    "All vault data will be lost if you forget it.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )

            Spacer(modifier = Modifier.height(32.dp))
        }
    }
}

@Composable
private fun PasswordStrengthIndicator(
    strength: com.vaultpass.android.data.auth.PasswordStrength,
    modifier: Modifier = Modifier,
) {
    val color by animateColorAsState(
        targetValue = when (strength.level) {
            StrengthLevel.Weak -> MaterialTheme.colorScheme.error
            StrengthLevel.Fair -> MaterialTheme.colorScheme.tertiary
            StrengthLevel.Good -> MaterialTheme.colorScheme.primary
            StrengthLevel.Strong -> MaterialTheme.colorScheme.primary
            StrengthLevel.VeryStrong -> MaterialTheme.colorScheme.primary
        },
        label = "strength_color",
    )

    val label = when (strength.level) {
        StrengthLevel.Weak -> "Weak"
        StrengthLevel.Fair -> "Fair"
        StrengthLevel.Good -> "Good"
        StrengthLevel.Strong -> "Strong"
        StrengthLevel.VeryStrong -> "Very Strong"
    }

    Column(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "Password Strength",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = color,
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        LinearProgressIndicator(
            progress = { strength.normalizedScore },
            modifier = Modifier.fillMaxWidth(),
            color = color,
            trackColor = MaterialTheme.colorScheme.surfaceVariant,
        )
    }
}

@Composable
private fun PasswordRequirements(
    password: String,
    validationResult: ValidationResult?,
    modifier: Modifier = Modifier,
) {
    val violations = when (validationResult) {
        is ValidationResult.Invalid -> validationResult.violations
        else -> emptyList()
    }

    Column(modifier = modifier) {
        RequirementRow(
            text = "At least ${MasterPasswordValidator.MIN_LENGTH} characters",
            met = PasswordViolation.TooShort !in violations && password.length >= MasterPasswordValidator.MIN_LENGTH,
        )
        if (password.length > MasterPasswordValidator.MAX_LENGTH) {
            RequirementRow(
                text = "Maximum ${MasterPasswordValidator.MAX_LENGTH} characters",
                met = false,
            )
        }
        RequirementRow(
            text = "Contains uppercase letter",
            met = PasswordViolation.MissingUppercase !in violations,
        )
        RequirementRow(
            text = "Contains lowercase letter",
            met = PasswordViolation.MissingLowercase !in violations,
        )
        RequirementRow(
            text = "Contains digit",
            met = PasswordViolation.MissingDigit !in violations,
        )
        RequirementRow(
            text = "Contains special character",
            met = PasswordViolation.MissingSpecial !in violations,
        )
        if (PasswordViolation.CommonPattern in violations) {
            RequirementRow(
                text = "Must not contain common passwords",
                met = false,
            )
        }
    }
}

@Composable
private fun RequirementRow(
    text: String,
    met: Boolean,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.padding(vertical = 2.dp),
    ) {
        Icon(
            imageVector = if (met) Icons.Default.Check else Icons.Default.Close,
            contentDescription = null,
            modifier = Modifier.size(16.dp),
            tint = if (met) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = if (met) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outline,
        )
    }
}
