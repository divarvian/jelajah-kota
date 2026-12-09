package com.arvian.jelajahkota.core.data.supabase

import kotlinx.coroutines.CancellationException

/**
 * Translates low-level Supabase / Ktor / PostgreSQL errors into user-safe Bahasa Indonesia messages
 * without leaking tokens, stack traces, or internal SQL schemas.
 */
object SupabaseErrorMapper {
    fun toUserMessage(
        error: Throwable,
        fallback: String = "Terjadi kesalahan. Silakan coba lagi.",
        duplicateMessage: String? = null
    ): String {
        if (error is CancellationException) throw error
        val raw = error.message.orEmpty().lowercase()
        return when {
            raw.contains("invalid login credentials") || raw.contains("invalid_credentials") ->
                "Email atau kata sandi salah. Silakan periksa kembali."
            raw.contains("email not confirmed") ->
                "Email Anda belum dikonfirmasi. Silakan cek kotak masuk email Anda."
            raw.contains("user already registered") || raw.contains("already been registered") ->
                "Alamat email ini sudah terdaftar. Silakan masuk dengan akun Anda."
            raw.contains("23505") || raw.contains("duplicate key") || raw.contains("unique constraint") ->
                duplicateMessage ?: "Data yang sama sudah tercatat sebelumnya."
            raw.contains("23514") || raw.contains("check constraint") ->
                "Format atau rentang data tidak valid. Periksa kembali isian Anda."
            raw.contains("23503") || raw.contains("foreign key") ->
                "Data tujuan tidak ditemukan atau sudah tidak tersedia."
            raw.contains("rate limit") || raw.contains("too many requests") || raw.contains("429") ->
                "Terlalu banyak percobaan. Silakan tunggu beberapa saat lalu coba lagi."
            raw.contains("otp") || (raw.contains("token") && raw.contains("verify")) ->
                "Kode verifikasi tidak valid atau sudah kedaluwarsa."
            raw.contains("jwt") ||
                raw.contains("session expired") ||
                raw.contains("invalid refresh token") ||
                raw.contains("refresh_token") ||
                raw.contains("401") ||
                (raw.contains("expired") && !raw.contains("otp")) ->
                "Sesi login Anda telah berakhir. Silakan masuk kembali."
            raw.contains("row-level security") || raw.contains("permission denied") || raw.contains("42501") ->
                "Anda tidak memiliki izin untuk melakukan tindakan ini. Pastikan sudah masuk akun."
            raw.contains("unable to resolve host") ||
                raw.contains("timeout") ||
                raw.contains("connect") ||
                raw.contains("network") ||
                raw.contains("failed to connect") ->
                "Koneksi internet tidak stabil atau server tidak dapat dijangkau."
            raw.contains("password") && (raw.contains("short") || raw.contains("at least")) ->
                "Kata sandi terlalu pendek. Gunakan minimal 8 karakter."
            raw.contains("same_password") || raw.contains("different from the old password") ->
                "Kata sandi baru harus berbeda dari kata sandi sebelumnya."
            error is IllegalArgumentException || error is IllegalStateException ->
                error.message ?: fallback
            else -> fallback
        }
    }
}
