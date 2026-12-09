package com.arvian.jelajahkota.core.domain.validation

/**
 * Unified password strength check shared across SignUp, ResetPassword, and ChangePassword.
 * Three honest, unambiguous rules — never merges or fakes separate checkmarks.
 */
data class PasswordValidation(
    val hasMinLength: Boolean = false,
    val hasUpperAndLowerCase: Boolean = false,
    val hasNumberOrSymbol: Boolean = false
) {
    val isValid: Boolean
        get() = hasMinLength && hasUpperAndLowerCase && hasNumberOrSymbol

    val firstErrorMessage: String?
        get() = when {
            !hasMinLength -> "Kata sandi minimal ${AuthValidator.MIN_PASSWORD_LENGTH} karakter."
            !hasUpperAndLowerCase -> "Kata sandi harus mengandung huruf besar dan huruf kecil."
            !hasNumberOrSymbol -> "Kata sandi harus mengandung angka atau simbol khusus."
            else -> null
        }
}

object AuthValidator {
    const val MIN_PASSWORD_LENGTH = 8
    const val MAX_EMAIL_LENGTH = 254

    private val emailRegex = Regex("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")

    fun isValidEmail(email: String): Boolean {
        val trimmed = email.trim()
        return trimmed.isNotEmpty() &&
            trimmed.length <= MAX_EMAIL_LENGTH &&
            emailRegex.matches(trimmed)
    }

    fun evaluatePassword(password: String): PasswordValidation {
        val hasMinLength = password.length >= MIN_PASSWORD_LENGTH
        val hasUpperAndLower = password.any { it.isUpperCase() } && password.any { it.isLowerCase() }
        val hasNumberOrSymbol = password.any { it.isDigit() || !it.isLetterOrDigit() }
        return PasswordValidation(
            hasMinLength = hasMinLength,
            hasUpperAndLowerCase = hasUpperAndLower,
            hasNumberOrSymbol = hasNumberOrSymbol
        )
    }
}
