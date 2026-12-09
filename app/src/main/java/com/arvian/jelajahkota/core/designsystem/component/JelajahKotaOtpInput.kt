package com.arvian.jelajahkota.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arvian.jelajahkota.core.designsystem.theme.JosefinSans

/**
 * Industry-standard single-field OTP input rendering [length] visual boxes.
 * Eliminates soft-keyboard (Gboard) backspace skipping, supports full clipboard paste,
 * shows active-cell focus highlight, and provides clean TalkBack semantics.
 */
@Composable
fun JelajahKotaOtpInput(
    otpValues: List<String>,
    onOtpChange: (Int, String) -> Unit,
    modifier: Modifier = Modifier,
    length: Int = 6,
    enabled: Boolean = true,
    onDone: (() -> Unit)? = null
) {
    val colorScheme = MaterialTheme.colorScheme
    val focusRequester = remember { FocusRequester() }
    var isFocused by remember { mutableStateOf(false) }

    val combinedDigits = remember(otpValues, length) {
        otpValues.take(length).joinToString("") { it.take(1) }
    }

    LaunchedEffect(Unit) {
        runCatching { focusRequester.requestFocus() }
    }

    BasicTextField(
        value = TextFieldValue(
            text = combinedDigits,
            selection = TextRange(combinedDigits.length)
        ),
        onValueChange = { incoming ->
            val sanitized = incoming.text.filter { it.isDigit() }.take(length)
            for (index in 0 until length) {
                val desired = sanitized.getOrNull(index)?.toString().orEmpty()
                val current = otpValues.getOrElse(index) { "" }
                if (desired != current) {
                    onOtpChange(index, desired)
                }
            }
        },
        enabled = enabled,
        singleLine = true,
        cursorBrush = SolidColor(Color.Transparent),
        textStyle = TextStyle(color = Color.Transparent, fontSize = 1.sp),
        keyboardOptions = KeyboardOptions(
            keyboardType = KeyboardType.NumberPassword,
            imeAction = ImeAction.Done
        ),
        keyboardActions = KeyboardActions(
            onDone = { onDone?.invoke() }
        ),
        modifier = modifier
            .fillMaxWidth()
            .focusRequester(focusRequester)
            .onFocusChanged { isFocused = it.isFocused }
            .semantics {
                contentDescription = "Kode OTP $length digit, terisi ${combinedDigits.length} dari $length digit"
            },
        decorationBox = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(if (length >= 6) 6.dp else 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val activeIndex = combinedDigits.length.coerceAtMost(length - 1)
                for (i in 0 until length) {
                    val char = combinedDigits.getOrNull(i)?.toString().orEmpty()
                    val isFilled = char.isNotEmpty()
                    val isActiveBox = isFocused && i == activeIndex && enabled

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(54.dp)
                            .background(
                                color = when {
                                    isFilled || isActiveBox -> colorScheme.surface
                                    else -> colorScheme.surfaceVariant
                                },
                                shape = RoundedCornerShape(14.dp)
                            )
                            .border(
                                width = if (isFilled || isActiveBox) 2.dp else 1.dp,
                                color = when {
                                    isActiveBox -> colorScheme.primary
                                    isFilled -> colorScheme.primary.copy(alpha = 0.78f)
                                    else -> colorScheme.outlineVariant
                                },
                                shape = RoundedCornerShape(14.dp)
                            )
                            .clearAndSetSemantics {},
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (isFilled) char else "•",
                            fontFamily = JosefinSans,
                            fontWeight = FontWeight.Bold,
                            fontSize = if (isFilled) 22.sp else 18.sp,
                            color = when {
                                isFilled -> colorScheme.onSurface
                                isActiveBox -> colorScheme.primary.copy(alpha = 0.55f)
                                else -> colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                            }
                        )
                    }
                }
            }
        }
    )
}
