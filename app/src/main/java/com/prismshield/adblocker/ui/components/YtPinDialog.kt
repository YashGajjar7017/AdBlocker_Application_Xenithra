package com.prismshield.adblocker.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.prismshield.adblocker.ui.MainViewModel
import com.prismshield.adblocker.ui.theme.PrismColors

@Composable
fun YtFocusPinDialog(
    mode: MainViewModel.YtPinDialogMode,
    onDismiss: () -> Unit,
    onSetupEnable: (pin: String, confirm: String) -> String?,
    onVerifyDisable: (pin: String) -> String?,
    onChangePin: (currentPin: String, newPin: String) -> String?
) {
    var pin1 by remember(mode) { mutableStateOf("") }
    var pin2 by remember(mode) { mutableStateOf("") }
    var showDigits by remember(mode) { mutableStateOf(false) }
    var errorMsg by remember(mode) { mutableStateOf<String?>(null) }

    val title = when (mode) {
        MainViewModel.YtPinDialogMode.SETUP_TO_ENABLE -> "Set 10-Digit Focus PIN"
        MainViewModel.YtPinDialogMode.VERIFY_TO_DISABLE -> "Enter 10-Digit PIN to Unlock"
        MainViewModel.YtPinDialogMode.CHANGE_PIN -> "Change 10-Digit Focus PIN"
    }

    val subtitle = when (mode) {
        MainViewModel.YtPinDialogMode.SETUP_TO_ENABLE ->
            "Lock YouTube Video Blocker with a 10-digit PIN. You will need this exact PIN whenever you want to turn YouTube videos back ON."
        MainViewModel.YtPinDialogMode.VERIFY_TO_DISABLE ->
            "YouTube Video Blocker is locked. Enter your 10-digit PIN to disable the blocker and allow YouTube videos."
        MainViewModel.YtPinDialogMode.CHANGE_PIN ->
            "Verify your current 10-digit PIN and choose a new 10-digit PIN."
    }

    fun filterDigits(input: String): String = input.filter { it in '0'..'9' }.take(10)

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF0E1328),
        titleContentColor = PrismColors.TextPrimary,
        textContentColor = PrismColors.TextSecondary,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Lock, contentDescription = null, tint = PrismColors.PrismMagenta)
                Spacer(modifier = Modifier.width(8.dp))
                Text(title, fontWeight = FontWeight.Bold, fontSize = 18.sp)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(subtitle, fontSize = 12.sp, color = PrismColors.TextSecondary)

                OutlinedTextField(
                    value = pin1,
                    onValueChange = {
                        pin1 = filterDigits(it)
                        errorMsg = null
                    },
                    label = {
                        Text(
                            when (mode) {
                                MainViewModel.YtPinDialogMode.CHANGE_PIN -> "Current 10-digit PIN (${pin1.length}/10)"
                                else -> "10-digit PIN (${pin1.length}/10)"
                            }
                        )
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    visualTransformation = if (showDigits) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { showDigits = !showDigits }) {
                            Icon(
                                if (showDigits) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = "Toggle visibility"
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )

                if (mode != MainViewModel.YtPinDialogMode.VERIFY_TO_DISABLE) {
                    OutlinedTextField(
                        value = pin2,
                        onValueChange = {
                            pin2 = filterDigits(it)
                            errorMsg = null
                        },
                        label = {
                            Text(
                                if (mode == MainViewModel.YtPinDialogMode.CHANGE_PIN)
                                    "New 10-digit PIN (${pin2.length}/10)"
                                else
                                    "Confirm 10-digit PIN (${pin2.length}/10)"
                            )
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        visualTransformation = if (showDigits) VisualTransformation.None else PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                errorMsg?.let { err ->
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = err,
                        color = PrismColors.PrismCoral,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    errorMsg = when (mode) {
                        MainViewModel.YtPinDialogMode.SETUP_TO_ENABLE -> onSetupEnable(pin1, pin2)
                        MainViewModel.YtPinDialogMode.VERIFY_TO_DISABLE -> onVerifyDisable(pin1)
                        MainViewModel.YtPinDialogMode.CHANGE_PIN -> onChangePin(pin1, pin2)
                    }
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = PrismColors.PrismMagenta,
                    contentColor = Color.White
                )
            ) {
                Text(
                    text = when (mode) {
                        MainViewModel.YtPinDialogMode.SETUP_TO_ENABLE -> "Lock & Enable"
                        MainViewModel.YtPinDialogMode.VERIFY_TO_DISABLE -> "Unlock & Turn OFF"
                        MainViewModel.YtPinDialogMode.CHANGE_PIN -> "Update PIN"
                    },
                    fontWeight = FontWeight.Bold
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = PrismColors.TextSecondary)
            }
        }
    )
}
