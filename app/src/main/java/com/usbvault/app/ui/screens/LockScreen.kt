package com.usbvault.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.usbvault.app.core.crypto.PasswordStrengthAnalyzer
import com.usbvault.app.core.util.Formatters
import com.usbvault.app.ui.components.ElectricPrimaryButton
import com.usbvault.app.ui.components.GlassCard
import com.usbvault.app.ui.components.PasswordStrengthMeter
import com.usbvault.app.ui.components.StatusPill
import com.usbvault.app.ui.components.VaultBackdrop
import com.usbvault.app.ui.state.LockScreenState
import com.usbvault.app.ui.theme.AmberWarn
import com.usbvault.app.ui.theme.CrispWhite
import com.usbvault.app.ui.theme.CrimsonDanger
import com.usbvault.app.ui.theme.ElectricBlue
import com.usbvault.app.ui.theme.ElectricCyan
import com.usbvault.app.ui.theme.EmeraldSafe
import com.usbvault.app.ui.theme.NavyGlassBorder
import com.usbvault.app.ui.theme.SlateMuted
import com.usbvault.app.ui.theme.SlateSecondary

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
                .padding(horizontal = 22.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(84.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            listOf(ElectricBlue.copy(alpha = 0.32f), Color(0xFF0A142B))
                        )
                    )
                    .border(1.5.dp, ElectricBlue.copy(alpha = 0.7f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Shield,
                    contentDescription = null,
                    tint = ElectricCyan,
                    modifier = Modifier.size(42.dp)
                )
            }

            Spacer(Modifier.height(18.dp))

            Text(
                text = "USB VAULT",
                style = MaterialTheme.typography.displaySmall,
                color = CrispWhite
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = if (state.isConfigured) {
                    "Offline AES-256 7-Zip Hardware Storage Protection"
                } else {
                    "Create your Master Vault Passphrase to protect app access"
                },
                style = MaterialTheme.typography.bodyMedium,
                color = SlateSecondary,
                textAlign = TextAlign.Center
            )

            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatusPill("100% Offline", EmeraldSafe)
                StatusPill("PBKDF2 210k", ElectricCyan)
                StatusPill("No Cloud", ElectricBlue)
            }

            Spacer(Modifier.height(24.dp))

            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                highlightBorder = true,
                cornerRadius = 24.dp
            ) {
                Text(
                    text = if (state.isConfigured) "Unlock Workspace" else "Initialize Master Lock",
                    style = MaterialTheme.typography.titleLarge,
                    color = CrispWhite
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = if (state.isConfigured) {
                        "Verified locally via Android Keystore hardware-wrapped verifier."
                    } else {
                        "Never stored in plaintext. Protects app entry, logs, and USB workspace."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = SlateSecondary
                )

                Spacer(Modifier.height(16.dp))

                OutlinedTextField(
                    value = passphrase,
                    onValueChange = { passphrase = it },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !lockedOut,
                    label = { Text(if (state.isConfigured) "Master Passphrase" else "New Master Passphrase") },
                    singleLine = true,
                    visualTransformation = if (showSecret) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { showSecret = !showSecret }) {
                            Icon(
                                imageVector = if (showSecret) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = "Toggle visibility",
                                tint = SlateSecondary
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
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = ElectricBlue,
                        unfocusedBorderColor = NavyGlassBorder,
                        focusedTextColor = CrispWhite,
                        unfocusedTextColor = CrispWhite,
                        focusedLabelColor = ElectricCyan,
                        unfocusedLabelColor = SlateSecondary
                    ),
                    shape = RoundedCornerShape(14.dp)
                )

                if (!state.isConfigured) {
                    Spacer(Modifier.height(10.dp))
                    PasswordStrengthMeter(assessment = assessment)
                    Spacer(Modifier.height(12.dp))
                    OutlinedTextField(
                        value = confirmPassphrase,
                        onValueChange = { confirmPassphrase = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Confirm Master Passphrase") },
                        singleLine = true,
                        visualTransformation = if (showSecret) VisualTransformation.None else PasswordVisualTransformation(),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = ElectricBlue,
                            unfocusedBorderColor = NavyGlassBorder,
                            focusedTextColor = CrispWhite,
                            unfocusedTextColor = CrispWhite,
                            focusedLabelColor = ElectricCyan,
                            unfocusedLabelColor = SlateSecondary
                        ),
                        shape = RoundedCornerShape(14.dp)
                    )
                }

                if (lockedOut) {
                    Spacer(Modifier.height(12.dp))
                    StatusPill(
                        label = "Brute-force cooldown: ${Formatters.formatDuration(state.lockoutRemainingMs)}",
                        color = AmberWarn
                    )
                }

                state.errorMessage?.let { err ->
                    Spacer(Modifier.height(10.dp))
                    Text(text = err, style = MaterialTheme.typography.bodyMedium, color = CrimsonDanger)
                }

                Spacer(Modifier.height(18.dp))

                ElectricPrimaryButton(
                    text = if (state.isConfigured) "Unlock USB Vault" else "Create Master Lock",
                    icon = Icons.Rounded.Lock,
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
                    OutlinedButton(
                        onClick = onBiometricUnlock,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Fingerprint,
                            contentDescription = null,
                            tint = ElectricCyan,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.size(8.dp))
                        Text("Unlock with Biometrics", color = CrispWhite)
                    }
                }
            }

            Spacer(Modifier.height(18.dp))
            Text(
                text = "Standard .7z AES-256 archives remain independently decryptable on Windows, Linux, and macOS with 7-Zip.",
                style = MaterialTheme.typography.labelMedium,
                color = SlateMuted,
                textAlign = TextAlign.Center
            )
        }
    }
}
