package com.prismshield.adblocker.ui.components

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import com.prismshield.adblocker.ui.MainViewModel.YtPinDialogMode
import com.prismshield.adblocker.ui.theme.PrismColors

@Composable
fun YtFocusPinDialog(
    mode: YtPinDialogMode,
    onDismiss: () -> Unit,
    onSetupPin: (pin: String, confirm: String, enableYtVideos: Boolean) -> String?,
    onVerifyPin: (pin: String, mode: YtPinDialogMode, extraBypassMinutes: Int) -> String?,
    onChangePin: (currentPin: String, newPin: String) -> String?,
    onCheckPinMatch: (pin: String) -> Boolean = { true }
) {
    var pin1 by remember(mode) { mutableStateOf("") }
    var pin2 by remember(mode) { mutableStateOf("") }
    var showDigits by remember(mode) { mutableStateOf(false) }
    var errorMsg by remember(mode) { mutableStateOf<String?>(null) }
    var selectedBypassMin by remember(mode) { mutableIntStateOf(15) }
    var verifyStep by remember(mode) { mutableIntStateOf(1) }
    var firstVerifiedPin by remember(mode) { mutableStateOf("") }

    val isSetup = mode == YtPinDialogMode.SETUP_TO_ENABLE_YT || mode == YtPinDialogMode.SETUP_SHIELD_PIN
    val is3xAppUnlock = mode == YtPinDialogMode.VERIFY_3X_TO_UNLOCK_APP
    val isVerify = mode == YtPinDialogMode.VERIFY_TO_DISABLE_YT ||
        mode == YtPinDialogMode.VERIFY_TO_DISABLE_SHORTS ||
        mode == YtPinDialogMode.VERIFY_TO_DEACTIVATE_SHIELD ||
        mode == YtPinDialogMode.VERIFY_TO_PAUSE_SHIELD ||
        mode == YtPinDialogMode.VERIFY_TO_UNLOCK_SCREEN_TIME ||
        is3xAppUnlock

    val title = when (mode) {
        YtPinDialogMode.SETUP_TO_ENABLE_YT -> "Set 10-Digit Security PIN"
        YtPinDialogMode.SETUP_SHIELD_PIN -> "Set 10-Digit Shield PIN"
        YtPinDialogMode.VERIFY_TO_DISABLE_YT -> "Unlock YouTube"
        YtPinDialogMode.VERIFY_TO_DISABLE_SHORTS -> "Disable Shorts Blocker"
        YtPinDialogMode.VERIFY_TO_DEACTIVATE_SHIELD -> "Deactivate Shield"
        YtPinDialogMode.VERIFY_TO_PAUSE_SHIELD -> "Pause Shield"
        YtPinDialogMode.VERIFY_TO_UNLOCK_SCREEN_TIME -> "Extend Screen Time"
        YtPinDialogMode.VERIFY_3X_TO_UNLOCK_APP -> "3x PIN Verification ($verifyStep/3)"
        YtPinDialogMode.CHANGE_PIN -> "Change 10-Digit PIN"
    }

    val subtitle = when (mode) {
        YtPinDialogMode.SETUP_TO_ENABLE_YT ->
            "This 10-digit PIN locks both the main Shield deactivation/pause and YouTube Blocker."
        YtPinDialogMode.SETUP_SHIELD_PIN ->
            "Create a 10-digit PIN required whenever anyone tries to deactivate Shield or unlock apps."
        YtPinDialogMode.VERIFY_TO_DISABLE_YT ->
            "Enter your 10-digit Security PIN to disable YouTube Blocker."
        YtPinDialogMode.VERIFY_TO_DISABLE_SHORTS ->
            "Enter your 10-digit Security PIN to turn off YouTube Shorts Blocker."
        YtPinDialogMode.VERIFY_TO_DEACTIVATE_SHIELD ->
            "Shield Lock is active. Enter your 10-digit Security PIN to deactivate background protection."
        YtPinDialogMode.VERIFY_TO_PAUSE_SHIELD ->
            "Shield Lock is active. Enter your 10-digit Security PIN to pause background protection."
        YtPinDialogMode.VERIFY_TO_UNLOCK_SCREEN_TIME ->
            "Enter your 10-digit Security PIN to add extra phone access without resetting today's device timer."
        YtPinDialogMode.VERIFY_3X_TO_UNLOCK_APP -> when (verifyStep) {
            1 -> "App limit reached. Enter your 10-digit PIN (Attempt 1 of 3)."
            2 -> "Confirmed 1/3. Re-enter the exact same 10-digit PIN (Attempt 2 of 3)."
            else -> "Confirmed 2/3. Enter the same 10-digit PIN one final time (Attempt 3 of 3) to unlock."
        }
        YtPinDialogMode.CHANGE_PIN ->
            "Enter your current 10-digit PIN and confirm a new 10-digit PIN."
    }

    fun filterDigits(input: String): String = input.filter { it in '0'..'9' }.take(10)

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PrismColors.ElevatedSurface,
        titleContentColor = PrismColors.TextPrimary,
        textContentColor = PrismColors.TextSecondary,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Lock, contentDescription = null, tint = PrismColors.AccentBlue)
                Spacer(modifier = Modifier.width(8.dp))
                Text(title, fontWeight = FontWeight.SemiBold, fontSize = 18.sp)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (is3xAppUnlock) {
                    PrismBadge(
                        text = "ATTEMPT $verifyStep OF 3 REQUIRED",
                        accent = if (verifyStep == 3) PrismColors.SuccessGreen else PrismColors.WarningAmber
                    )
                }
                Text(subtitle, fontSize = 13.sp, color = PrismColors.TextSecondary, lineHeight = 18.sp)

                OutlinedTextField(
                    value = pin1,
                    onValueChange = {
                        pin1 = filterDigits(it)
                        errorMsg = null
                    },
                    label = {
                        Text(
                            if (mode == YtPinDialogMode.CHANGE_PIN) "Current 10-digit PIN (${pin1.length}/10)"
                            else if (is3xAppUnlock) "Pass $verifyStep/3 • 10-digit PIN (${pin1.length}/10)"
                            else "10-digit PIN (${pin1.length}/10)"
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

                if (!isVerify) {
                    OutlinedTextField(
                        value = pin2,
                        onValueChange = {
                            pin2 = filterDigits(it)
                            errorMsg = null
                        },
                        label = {
                            Text(
                                if (mode == YtPinDialogMode.CHANGE_PIN)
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

                if (mode == YtPinDialogMode.VERIFY_TO_UNLOCK_SCREEN_TIME || is3xAppUnlock) {
                    Text(
                        text = if (is3xAppUnlock) "Extra App Time After 3/3 Unlock:" else "Extend Phone Access After Unlock:",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = PrismColors.TextPrimary
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(
                            5 to "+5m",
                            15 to "+15m",
                            30 to "+30m",
                            60 to "+60m",
                            0 to if (is3xAppUnlock) "Unlock Today" else "Disable"
                        ).forEach { (mins, lbl) ->
                            FilterChip(
                                selected = selectedBypassMin == mins,
                                onClick = { selectedBypassMin = mins },
                                label = { Text(lbl, fontSize = 11.sp) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = PrismColors.AccentBlue.copy(alpha = 0.24f),
                                    selectedLabelColor = PrismColors.AccentBlue
                                )
                            )
                        }
                    }
                }

                errorMsg?.let { err ->
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = err,
                        color = PrismColors.DangerRed,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (is3xAppUnlock) {
                        if (pin1.length != 10 || !onCheckPinMatch(pin1)) {
                            verifyStep = 1
                            firstVerifiedPin = ""
                            pin1 = ""
                            errorMsg = "Incorrect 10-digit PIN — reset to Attempt 1/3"
                        } else if (verifyStep == 1) {
                            firstVerifiedPin = pin1
                            pin1 = ""
                            verifyStep = 2
                            errorMsg = null
                        } else if (verifyStep == 2) {
                            if (pin1 != firstVerifiedPin) {
                                verifyStep = 1
                                firstVerifiedPin = ""
                                pin1 = ""
                                errorMsg = "PIN did not match previous entry — reset to 1/3"
                            } else {
                                pin1 = ""
                                verifyStep = 3
                                errorMsg = null
                            }
                        } else {
                            if (pin1 != firstVerifiedPin) {
                                verifyStep = 1
                                firstVerifiedPin = ""
                                pin1 = ""
                                errorMsg = "PIN did not match — reset to Attempt 1/3"
                            } else {
                                errorMsg = onVerifyPin(pin1, mode, selectedBypassMin)
                            }
                        }
                    } else {
                        errorMsg = when {
                            isSetup -> onSetupPin(pin1, pin2, mode == YtPinDialogMode.SETUP_TO_ENABLE_YT)
                            isVerify -> onVerifyPin(pin1, mode, selectedBypassMin)
                            else -> onChangePin(pin1, pin2)
                        }
                    }
                },
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = PrismColors.AccentBlue,
                    contentColor = Color.White
                )
            ) {
                Text(
                    text = when (mode) {
                        YtPinDialogMode.SETUP_TO_ENABLE_YT -> "Save & Lock"
                        YtPinDialogMode.SETUP_SHIELD_PIN -> "Save PIN"
                        YtPinDialogMode.VERIFY_TO_DISABLE_YT -> "Unlock"
                        YtPinDialogMode.VERIFY_TO_DISABLE_SHORTS -> "Disable"
                        YtPinDialogMode.VERIFY_TO_DEACTIVATE_SHIELD -> "Deactivate"
                        YtPinDialogMode.VERIFY_TO_PAUSE_SHIELD -> "Pause"
                        YtPinDialogMode.VERIFY_TO_UNLOCK_SCREEN_TIME -> "Extend"
                        YtPinDialogMode.VERIFY_3X_TO_UNLOCK_APP -> if (verifyStep < 3) "Verify ($verifyStep/3)" else "Unlock App"
                        YtPinDialogMode.CHANGE_PIN -> "Update PIN"
                    },
                    fontWeight = FontWeight.SemiBold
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
