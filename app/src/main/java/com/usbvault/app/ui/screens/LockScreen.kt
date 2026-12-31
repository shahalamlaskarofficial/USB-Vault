package com.usbvault.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.usbvault.app.core.crypto.PasswordStrengthAnalyzer
import com.usbvault.app.core.util.Formatters
import com.usbvault.app.ui.components.PasswordStrengthMeter
import com.usbvault.app.ui.components.PrimaryActionButton
import com.usbvault.app.ui.components.SecondaryActionButton
import com.usbvault.app.ui.components.UtilitySurface
import com.usbvault.app.ui.components.VaultBackdrop
import com.usbvault.app.ui.components.utilityTextFieldColors
import com.usbvault.app.ui.state.LockScreenState
import com.usbvault.app.ui.theme.CarbonSurface
import com.usbvault.app.ui.theme.HairlineBorder
import com.usbvault.app.ui.theme.InkPrimary
import com.usbvault.app.ui.theme.InkSecondary
import com.usbvault.app.ui.theme.StatusAmber
import com.usbvault.app.ui.theme.StatusRed

@Composable
fun LockScreen(
    state: LockScreenState,
    biometricAllowed: Boolean,
    onSetupMaster: (CharArray, CharArray) -> Unit,
    onUnlock: (CharArray) -> Unit,
    onBiometricUnlock: () -> Unit
) {
    var passphrase by remember { mutableStateOf("") }
    var confirmPassphrase by remember { mutableStateOf("") }
    var showSecret by remember { mutableStateOf(false) }

    val assessment = remember(passphrase) {
        PasswordStrengthAnalyzer.analyze(passphrase.toCharArray())
    }
    val lockedOut = state.lockoutRemainingMs > 0L

    VaultBackdrop {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(CarbonSurface)
                    .border(1.dp, HairlineBorder, RoundedCornerShape(16.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Lock,
                    contentDescription = null,
                    tint = InkPrimary,
                    modifier = Modifier.size(26.dp)
                )
            }

            Spacer(Modifier.height(16.dp))

            Text(
                text = "USB Vault",
                style = MaterialTheme.typography.displaySmall,
                color = InkPrimary
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = if (state.isConfigured) "Enter master password" else "Create a master password",
                style = MaterialTheme.typography.bodyMedium,
                color = InkSecondary
            )

            Spacer(Modifier.height(28.dp))

            UtilitySurface(modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = passphrase,
                    onValueChange = { passphrase = it },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !lockedOut,
                    label = { Text(if (state.isConfigured) "Password" else "Master password") },
                    singleLine = true,
                    visualTransformation = if (showSecret) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { showSecret = !showSecret }) {
                            Icon(
                                imageVector = if (showSecret) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = "Toggle visibility",
                                tint = InkSecondary
                            )
                        }
                    },
                    keyboardOptions = KeyboardOptions(
                        imeAction = if (state.isConfigured) ImeAction.Done else ImeAction.Next
                    ),
                    keyboardActions = KeyboardActions(
                        onDone = {
                            if (state.isConfigured && passphrase.isNotEmpty() && !lockedOut) {
                                val chars = passphrase.toCharArray()
                                passphrase = ""
                                onUnlock(chars)
                            }
                        }
                    ),
                    colors = utilityTextFieldColors(),
                    shape = RoundedCornerShape(12.dp)
                )

                if (!state.isConfigured) {
                    Spacer(Modifier.height(10.dp))
                    PasswordStrengthMeter(assessment = assessment)
                    Spacer(Modifier.height(12.dp))
                    OutlinedTextField(
                        value = confirmPassphrase,
                        onValueChange = { confirmPassphrase = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Confirm password") },
                        singleLine = true,
                        visualTransformation = if (showSecret) VisualTransformation.None else PasswordVisualTransformation(),
                        colors = utilityTextFieldColors(),
                        shape = RoundedCornerShape(12.dp)
                    )
                }

                if (lockedOut) {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "Try again in ${Formatters.formatDuration(state.lockoutRemainingMs)}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = StatusAmber
                    )
                }

                state.errorMessage?.let { err ->
                    Spacer(Modifier.height(10.dp))
                    Text(text = err, style = MaterialTheme.typography.bodyMedium, color = StatusRed)
                }

                Spacer(Modifier.height(16.dp))

                PrimaryActionButton(
                    text = if (state.isConfigured) "Unlock" else "Continue",
                    enabled = !lockedOut && passphrase.isNotEmpty() && (state.isConfigured || confirmPassphrase.isNotEmpty()),
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        if (state.isConfigured) {
                            val chars = passphrase.toCharArray()
                            passphrase = ""
                            onUnlock(chars)
                        } else {
                            val p1 = passphrase.toCharArray()
                            val p2 = confirmPassphrase.toCharArray()
                            passphrase = ""
                            confirmPassphrase = ""
                            onSetupMaster(p1, p2)
                        }
                    }
                )

                if (state.isConfigured && biometricAllowed && !lockedOut) {
                    Spacer(Modifier.height(10.dp))
                    SecondaryActionButton(
                        text = "Unlock with Biometrics",
                        icon = Icons.Rounded.Fingerprint,
                        onClick = onBiometricUnlock,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}
