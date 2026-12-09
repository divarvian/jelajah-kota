package com.arvian.jelajahkota.core.designsystem.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arvian.jelajahkota.core.designsystem.theme.Lato
import com.arvian.jelajahkota.core.domain.validation.PasswordValidation

/**
 * Unified 3-rule password strength checklist shared across SignUp, ResetPassword,
 * and Settings Change Password. Uses theme-aware [MaterialTheme.colorScheme.tertiary]
 * for accessible green in both Light and Dark themes.
 */
@Composable
fun PasswordStrengthChecklist(
    validation: PasswordValidation,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        PasswordRuleRow(
            text = "Minimal 8 karakter.",
            isSatisfied = validation.hasMinLength
        )
        PasswordRuleRow(
            text = "Mengandung huruf besar dan huruf kecil.",
            isSatisfied = validation.hasUpperAndLowerCase
        )
        PasswordRuleRow(
            text = "Mengandung angka atau simbol khusus (!@#\$%).",
            isSatisfied = validation.hasNumberOrSymbol
        )
    }
}

@Composable
private fun PasswordRuleRow(
    text: String,
    isSatisfied: Boolean
) {
    val colorScheme = MaterialTheme.colorScheme
    val satisfiedColor = colorScheme.tertiary

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {
                stateDescription = if (isSatisfied) "Terpenuhi" else "Belum terpenuhi"
            },
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = if (isSatisfied) Icons.Default.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
            contentDescription = null,
            tint = if (isSatisfied) satisfiedColor else colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
            modifier = Modifier.size(17.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = text,
            fontFamily = Lato,
            fontSize = 12.sp,
            color = if (isSatisfied) satisfiedColor else colorScheme.onSurfaceVariant
        )
    }
}
