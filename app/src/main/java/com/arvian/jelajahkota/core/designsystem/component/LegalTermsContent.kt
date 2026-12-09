package com.arvian.jelajahkota.core.designsystem.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arvian.jelajahkota.core.designsystem.theme.JosefinSans
import com.arvian.jelajahkota.core.designsystem.theme.Lato

enum class LegalDocumentTab {
    TERMS,
    PRIVACY,
    BOTH
}

/**
 * Single source of truth for JelajahKota Terms of Service & Privacy Policy dialog,
 * shared between SignUpScreen and SettingsScreen (zero duplicated copy).
 */
@Composable
fun LegalInfoDialog(
    section: LegalDocumentTab = LegalDocumentTab.BOTH,
    onDismiss: () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    val title = when (section) {
        LegalDocumentTab.TERMS -> "Syarat Layanan"
        LegalDocumentTab.PRIVACY -> "Kebijakan Privasi"
        LegalDocumentTab.BOTH -> "Syarat Layanan & Kebijakan Privasi"
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colorScheme.surface,
        titleContentColor = colorScheme.onSurface,
        textContentColor = colorScheme.onSurfaceVariant,
        title = {
            Text(
                text = title,
                fontFamily = JosefinSans,
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (section == LegalDocumentTab.TERMS || section == LegalDocumentTab.BOTH) {
                    LegalSectionBlock(
                        heading = "1. Penggunaan Akun & Etika Konten",
                        body = "JelajahKota membantu Anda menemukan destinasi wisata, merencanakan kunjungan, serta berbagi ulasan dan foto secara bertanggung jawab. Ulasan dan foto pengunjung harus relevan, sopan, dan tidak melanggar hak cipta atau privasi pihak lain."
                    )
                    LegalSectionBlock(
                        heading = "2. Kepemilikan & Moderasi",
                        body = "Anda hanya dapat mengubah atau menghapus ulasan, favorit, rencana kunjungan, serta foto yang Anda unggah sendiri. Konten yang dilaporkan karena spam, pelecehan, atau informasi menyesatkan dapat ditinjau oleh tim moderasi."
                    )
                }
                if (section == LegalDocumentTab.PRIVACY || section == LegalDocumentTab.BOTH) {
                    LegalSectionBlock(
                        heading = if (section == LegalDocumentTab.BOTH) "3. Privasi Data & Keamanan" else "1. Privasi Data Pribadi",
                        body = "Data pribadi sensitif (email, nomor HP, tanggal lahir, jenis kelamin) disimpan privat dengan perlindungan Row Level Security (RLS) dan hanya dapat diakses oleh akun Anda sendiri. Hanya nama tampilan dan foto profil yang muncul pada ulasan atau foto publik Anda."
                    )
                    LegalSectionBlock(
                        heading = if (section == LegalDocumentTab.BOTH) "4. Lokasi, Notifikasi & Penghapusan Akun" else "2. Izin & Kontrol Penghapusan Akun",
                        body = "Akses lokasi (opsional) hanya digunakan saat Anda mengaktifkannya untuk menghitung jarak destinasi terdekat. Anda dapat menonaktifkan izin lokasi/pengingat atau menghapus akun beserta seluruh data & foto secara permanen kapan saja melalui menu Pengaturan."
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(
                    text = "Mengerti",
                    fontFamily = Lato,
                    fontWeight = FontWeight.Bold,
                    color = colorScheme.primary
                )
            }
        }
    )
}

@Composable
private fun LegalSectionBlock(heading: String, body: String) {
    val colorScheme = MaterialTheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = heading,
            fontFamily = Lato,
            fontWeight = FontWeight.Bold,
            fontSize = 14.sp,
            color = colorScheme.onSurface
        )
        Text(
            text = body,
            fontFamily = Lato,
            fontSize = 13.sp,
            lineHeight = 19.sp,
            color = colorScheme.onSurfaceVariant
        )
    }
}
