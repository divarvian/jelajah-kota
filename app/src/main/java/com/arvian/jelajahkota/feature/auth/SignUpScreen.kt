package com.arvian.jelajahkota.feature.auth

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.MarkEmailRead
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.arvian.jelajahkota.R
import com.arvian.jelajahkota.core.designsystem.component.BrandAuthHeader
import com.arvian.jelajahkota.core.designsystem.component.JelajahKotaPasswordTextField
import com.arvian.jelajahkota.core.designsystem.component.JelajahKotaPrimaryButton
import com.arvian.jelajahkota.core.designsystem.component.JelajahKotaTextField
import com.arvian.jelajahkota.core.designsystem.component.JelajahKotaTopAppBar
import com.arvian.jelajahkota.core.designsystem.component.LegalDocumentTab
import com.arvian.jelajahkota.core.designsystem.component.LegalInfoDialog
import com.arvian.jelajahkota.core.designsystem.component.PasswordStrengthChecklist
import com.arvian.jelajahkota.core.designsystem.theme.JelajahKotaTheme
import com.arvian.jelajahkota.core.designsystem.theme.JosefinSans
import com.arvian.jelajahkota.core.designsystem.theme.Lato

@Composable
fun SignUpRoute(
    viewModel: SignUpViewModel,
    canNavigateBack: Boolean,
    onNavigateBack: () -> Unit,
    onNavigateToSignIn: (String) -> Unit,
    onSignUpSuccess: () -> Unit,
    modifier: Modifier = Modifier,
    onContinueAsGuest: (() -> Unit)? = null
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(uiState.isSuccess) {
        if (uiState.isSuccess) {
            viewModel.consumeSuccess()
            onSignUpSuccess()
        }
    }

    SignUpScreen(
        uiState = uiState,
        canNavigateBack = canNavigateBack,
        onFullNameChange = viewModel::onFullNameChange,
        onEmailChange = viewModel::onEmailChange,
        onPasswordChange = viewModel::onPasswordChange,
        onConfirmPasswordChange = viewModel::onConfirmPasswordChange,
        onAgreeToTermsChange = viewModel::onAgreeToTermsChange,
        onSignUpClick = viewModel::signUp,
        onResendVerification = viewModel::resendVerificationEmail,
        onDismissVerification = viewModel::dismissVerificationDialog,
        onNavigateBack = onNavigateBack,
        onNavigateToSignIn = onNavigateToSignIn,
        onContinueAsGuest = onContinueAsGuest,
        modifier = modifier
    )
}

@Composable
fun SignUpScreen(
    uiState: SignUpUiState,
    onFullNameChange: (String) -> Unit,
    onEmailChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    onConfirmPasswordChange: (String) -> Unit,
    onAgreeToTermsChange: (Boolean) -> Unit,
    onSignUpClick: () -> Unit,
    onNavigateBack: () -> Unit,
    onNavigateToSignIn: (String) -> Unit,
    modifier: Modifier = Modifier,
    canNavigateBack: Boolean = false,
    onContinueAsGuest: (() -> Unit)? = null,
    onResendVerification: () -> Unit = {},
    onDismissVerification: () -> Unit = {}
) {
    val colorScheme = MaterialTheme.colorScheme
    var legalDialogSectionName by rememberSaveable { mutableStateOf<String?>(null) }

    val emailFocusRequester = remember { FocusRequester() }
    val passwordFocusRequester = remember { FocusRequester() }
    val confirmPasswordFocusRequester = remember { FocusRequester() }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colorScheme.background)
    ) {
        JelajahKotaTopAppBar(
            onNavigateBack = if (canNavigateBack) onNavigateBack else null
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .imePadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 8.dp)
        ) {
            Spacer(modifier = Modifier.height(8.dp))

            BrandAuthHeader()

            Spacer(modifier = Modifier.height(24.dp))

            Text(
                text = "Buat Akun Baru",
                fontFamily = Lato,
                fontWeight = FontWeight.Bold,
                fontSize = 24.sp,
                color = colorScheme.onBackground
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Daftar untuk mulai merencanakan petualangan di Kota Malang",
                fontFamily = Lato,
                fontWeight = FontWeight.Normal,
                fontSize = 14.sp,
                color = colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(20.dp))

            JelajahKotaTextField(
                value = uiState.fullName,
                onValueChange = onFullNameChange,
                label = "Nama Lengkap",
                placeholder = "Masukkan nama lengkap",
                enabled = !uiState.isLoading,
                isError = uiState.fullNameError != null,
                errorMessage = uiState.fullNameError,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                keyboardActions = KeyboardActions(
                    onNext = { emailFocusRequester.requestFocus() }
                ),
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.Person,
                        contentDescription = null
                    )
                }
            )

            Spacer(modifier = Modifier.height(14.dp))

            JelajahKotaTextField(
                value = uiState.email,
                onValueChange = onEmailChange,
                label = "Email",
                placeholder = "nama@email.com",
                enabled = !uiState.isLoading,
                isError = uiState.emailError != null,
                errorMessage = uiState.emailError,
                modifier = Modifier.focusRequester(emailFocusRequester),
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Email,
                    imeAction = ImeAction.Next
                ),
                keyboardActions = KeyboardActions(
                    onNext = { passwordFocusRequester.requestFocus() }
                ),
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.Email,
                        contentDescription = null
                    )
                }
            )

            Spacer(modifier = Modifier.height(14.dp))

            JelajahKotaPasswordTextField(
                value = uiState.password,
                onValueChange = onPasswordChange,
                label = "Kata Sandi",
                placeholder = "Minimal 8 karakter",
                enabled = !uiState.isLoading,
                isError = uiState.passwordError != null,
                errorMessage = uiState.passwordError,
                modifier = Modifier.focusRequester(passwordFocusRequester),
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Password,
                    imeAction = ImeAction.Next
                ),
                keyboardActions = KeyboardActions(
                    onNext = { confirmPasswordFocusRequester.requestFocus() }
                )
            )

            Spacer(modifier = Modifier.height(8.dp))
            PasswordStrengthChecklist(
                validation = uiState.passwordValidation,
                modifier = Modifier.padding(horizontal = 4.dp)
            )

            Spacer(modifier = Modifier.height(14.dp))

            JelajahKotaPasswordTextField(
                value = uiState.confirmPassword,
                onValueChange = onConfirmPasswordChange,
                label = "Konfirmasi Kata Sandi",
                placeholder = "Ulangi kata sandi",
                enabled = !uiState.isLoading,
                isError = uiState.confirmPasswordError != null,
                errorMessage = uiState.confirmPasswordError,
                modifier = Modifier.focusRequester(confirmPasswordFocusRequester),
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Password,
                    imeAction = ImeAction.Done
                ),
                keyboardActions = KeyboardActions(
                    onDone = { if (!uiState.isLoading) onSignUpClick() }
                )
            )

            if (uiState.errorMessage != null) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = uiState.errorMessage,
                    fontFamily = Lato,
                    fontWeight = FontWeight.Normal,
                    fontSize = 13.sp,
                    color = colorScheme.error,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(enabled = !uiState.isLoading) {
                        onAgreeToTermsChange(!uiState.agreeToTerms)
                    }
                    .padding(end = 6.dp, top = 4.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Checkbox(
                    checked = uiState.agreeToTerms,
                    onCheckedChange = onAgreeToTermsChange,
                    enabled = !uiState.isLoading,
                    colors = CheckboxDefaults.colors(
                        checkedColor = colorScheme.primary,
                        uncheckedColor = colorScheme.onSurfaceVariant
                    )
                )
                val linkStyle = TextLinkStyles(
                    style = SpanStyle(
                        color = colorScheme.primary,
                        fontWeight = FontWeight.Bold,
                        textDecoration = TextDecoration.Underline
                    )
                )
                val termsText = buildAnnotatedString {
                    append("Saya menyetujui ")
                    withLink(
                        LinkAnnotation.Clickable(
                            tag = "terms",
                            styles = linkStyle,
                            linkInteractionListener = {
                                legalDialogSectionName = LegalDocumentTab.TERMS.name
                            }
                        )
                    ) {
                        append("Syarat Layanan")
                    }
                    append(" dan ")
                    withLink(
                        LinkAnnotation.Clickable(
                            tag = "privacy",
                            styles = linkStyle,
                            linkInteractionListener = {
                                legalDialogSectionName = LegalDocumentTab.PRIVACY.name
                            }
                        )
                    ) {
                        append("Kebijakan Privasi.")
                    }
                }
                Text(
                    text = termsText,
                    fontFamily = Lato,
                    fontWeight = FontWeight.Normal,
                    fontSize = 12.sp,
                    lineHeight = 18.sp,
                    color = colorScheme.onBackground,
                    modifier = Modifier.padding(start = 4.dp)
                )
            }

            Spacer(modifier = Modifier.height(20.dp))

            if (uiState.isLoading) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = colorScheme.primary)
                }
            } else {
                JelajahKotaPrimaryButton(
                    text = "Daftar",
                    onClick = onSignUpClick
                )
            }

            Spacer(modifier = Modifier.height(18.dp))

            val annotatedString = buildAnnotatedString {
                append("Sudah punya akun? ")
                withStyle(style = SpanStyle(color = colorScheme.primary, fontWeight = FontWeight.Bold)) {
                    append("Masuk.")
                }
            }

            TextButton(
                onClick = { onNavigateToSignIn("") },
                enabled = !uiState.isLoading,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
            ) {
                Text(
                    text = annotatedString,
                    fontFamily = Lato,
                    fontWeight = FontWeight.Normal,
                    fontSize = 14.sp,
                    color = colorScheme.onBackground
                )
            }

            if (!canNavigateBack && onContinueAsGuest != null) {
                Spacer(modifier = Modifier.height(4.dp))
                TextButton(
                    onClick = onContinueAsGuest,
                    enabled = !uiState.isLoading,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                ) {
                    Text(
                        text = stringResource(R.string.auth_continue_as_guest),
                        fontFamily = Lato,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }

    val verifyEmail = uiState.pendingVerificationEmail
    if (verifyEmail != null) {
        AlertDialog(
            onDismissRequest = onDismissVerification,
            containerColor = colorScheme.surface,
            icon = {
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .clip(CircleShape)
                        .background(colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.MarkEmailRead,
                        contentDescription = null,
                        tint = colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(28.dp)
                    )
                }
            },
            title = {
                Text(
                    text = "Cek Email Anda",
                    fontFamily = JosefinSans,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Pendaftaran berhasil! Kami telah mengirim tautan verifikasi ke $verifyEmail. Buka email tersebut lalu masuk ke akun Anda.",
                        fontFamily = Lato,
                        fontWeight = FontWeight.Normal,
                        fontSize = 13.sp,
                        lineHeight = 19.sp,
                        color = colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                    if (!uiState.verificationResentMessage.isNullOrBlank()) {
                        Text(
                            text = uiState.verificationResentMessage,
                            fontFamily = Lato,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = colorScheme.tertiary,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .semantics { liveRegion = LiveRegionMode.Polite }
                        )
                    }
                    if (!uiState.verificationResentError.isNullOrBlank()) {
                        Text(
                            text = uiState.verificationResentError,
                            fontFamily = Lato,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Normal,
                            color = colorScheme.error,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .semantics { liveRegion = LiveRegionMode.Polite }
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDismissVerification()
                        onNavigateToSignIn(verifyEmail)
                    }
                ) {
                    Text(
                        text = "Ke Halaman Masuk",
                        fontFamily = Lato,
                        fontWeight = FontWeight.Bold,
                        color = colorScheme.primary
                    )
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !uiState.isResendingVerification && uiState.resendCooldownSeconds == 0,
                    onClick = onResendVerification
                ) {
                    val label = when {
                        uiState.isResendingVerification -> "Mengirim..."
                        uiState.resendCooldownSeconds > 0 -> "Kirim Ulang (${uiState.resendCooldownSeconds} dtk)"
                        else -> "Kirim Ulang Email"
                    }
                    Text(
                        text = label,
                        fontFamily = Lato,
                        fontWeight = FontWeight.Normal,
                        color = colorScheme.onSurfaceVariant
                    )
                }
            }
        )
    }

    legalDialogSectionName?.let { tabName ->
        val tab = runCatching { LegalDocumentTab.valueOf(tabName) }.getOrDefault(LegalDocumentTab.BOTH)
        LegalInfoDialog(
            section = tab,
            onDismiss = { legalDialogSectionName = null }
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun SignUpScreenPreview() {
    JelajahKotaTheme {
        SignUpScreen(
            uiState = SignUpUiState(
                fullName = "Habib Ahmad",
                email = "habib@jelajahkota.id"
            ),
            onFullNameChange = {},
            onEmailChange = {},
            onPasswordChange = {},
            onConfirmPasswordChange = {},
            onAgreeToTermsChange = {},
            onSignUpClick = {},
            onNavigateBack = {},
            onNavigateToSignIn = {},
            onContinueAsGuest = {}
        )
    }
}
