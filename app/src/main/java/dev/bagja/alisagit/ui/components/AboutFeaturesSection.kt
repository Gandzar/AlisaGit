package dev.bagja.alisagit.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.bagja.alisagit.ui.theme.LocalKruzenPalette
import dev.bagja.alisagit.ui.theme.LocalKruzenUiTokens

private data class AppFeatureGuide(
    val icon: ImageVector,
    val tag: String,
    val title: String,
    val summary: String,
    val examples: List<String>
)

private val alisaGitFeatures = listOf(
    AppFeatureGuide(
        icon = Icons.Default.CloudUpload,
        tag = "Upload",
        title = "Quick Upload & Batch Git Trees",
        summary = "Kirim banyak file, folder, atau ZIP sekaligus dalam 1 commit atomik di background (WorkManager & WakeLock anti-putus), termasuk lewat menu Share Android.",
        examples = listOf(
            "Share file .zip dari File Manager → pilih 'Upload ZIP Utuh' atau 'Ekstrak Dulu Baru Upload'.",
            "Gunakan 'Bungkus ke Folder' untuk merapikan file root ke folder baru, atau bagi commit besar lewat 'Split Batch'."
        )
    ),
    AppFeatureGuide(
        icon = Icons.Default.FolderOpen,
        tag = "File & Editor",
        title = "Manajemen File Lengkap & Editor Kode",
        summary = "Kelola isi repositori GitHub maupun antrean staging secara konsisten: Pindah (Move), Salin (Copy), Rename, Duplikasi, Hapus atomik, & inspeksi arsip.",
        examples = listOf(
            "Edit langsung '.github/workflows/build.yml' atau '.env' di Universal File Editor.",
            "Pratinjau gambar (pinch-to-zoom), putar audio/video, atau ekspor folder staging ke arsip .zip."
        )
    ),
    AppFeatureGuide(
        icon = Icons.Default.Dashboard,
        tag = "Dasbor",
        title = "Dasbor, Gandakan Repo & Upstream Sync",
        summary = "Pantau repositori publik/privat dengan cache cerdas & batas muat 1–100%, salin repo otomatis ke repo baru, serta tarik pembaruan dari repo sumber.",
        examples = listOf(
            "Gandakan template repo menjadi 'app-v2' lengkap beserta cabang (branch) yang dipilih.",
            "Sinkronkan pembaruan upstream via 'Upstream Sync' atau batasi muat awal 35% agar daftar repo terbuka instan."
        )
    ),
    AppFeatureGuide(
        icon = Icons.Default.Terminal,
        tag = "CI/CD",
        title = "Actions Monitor, Log Virtual & Unduh .TXT",
        summary = "Pantau GitHub Actions real-time, Trigger/Cancel/Re-run workflow, buat file YAML lewat generator interaktif, dan baca log besar bebas lag.",
        examples = listOf(
            "Buka 'Error Logs' untuk ringkasan baris gagal di paling atas, lalu ketuk 'Unduh TXT' ('Error Saja' atau 'Full Log').",
            "Unduh & ekstrak file '.apk' dari artefak build langsung ke folder Download/ HP."
        )
    ),
    AppFeatureGuide(
        icon = Icons.Default.NewReleases,
        tag = "Rilis & Keamanan",
        title = "GitHub Release, Secrets & Vercel Deploy",
        summary = "Terbitkan rilis versi dengan lampiran aset APK/ZIP, simpan Actions Secrets terenkripsi (SealedBox), bandingkan/merge branch, & picu webhook deploy.",
        examples = listOf(
            "Jadikan hasil build CI/CD sukses menjadi GitHub Release 'v2.5.0' beserta file .apk otomatis.",
            "Tambahkan secret 'KEYSTORE_BASE64' dari file perangkat atau jalankan 'Vercel 1-Click Deploy'."
        )
    ),
    AppFeatureGuide(
        icon = Icons.Default.NotificationsActive,
        tag = "Notifikasi",
        title = "Floating Toast Engine Interaktif",
        summary = "4 gaya notifikasi melayang 60fps (Native, Dynamic Island, Liquid Bar, Classic Notif) di atas seluruh dialog, lengkap dengan aksi cepat & haptik opsional.",
        examples = listOf(
            "Saat muncul error 'HTTP 401', ketuk kapsul Dynamic Island → pilih 'Perbarui Token' atau 'Salin Error'.",
            "Gunakan mode 'Liquid Bar' lalu ketuk notifikasi untuk membuka detail endpoint & solusi."
        )
    ),
    AppFeatureGuide(
        icon = Icons.Default.Palette,
        tag = "Tema & Data",
        title = "Kustomisasi Tema, OAuth/PAT & Backup JSON",
        summary = "Atur tema (Tonal Dark, Light, AMOLED, Glassmorphism, Nexora, HEX kustom), skala font, akun GitHub OAuth/PAT, log HTTP, & ekspor konfigurasi.",
        examples = listOf(
            "Aktifkan tema 'Glass Aurora' + warna aksen kustom lalu uji preview toast di Pengaturan Notifikasi.",
            "Ekspor semua pengaturan, preferensi checkbox, & webhook ke file .json untuk dipulihkan kapan saja."
        )
    )
)

@Composable
fun AboutFeaturesCatalogCard(modifier: Modifier = Modifier) {
    val palette = LocalKruzenPalette.current
    val tokens = LocalKruzenUiTokens.current

    Surface(
        shape = RoundedCornerShape(tokens.cardCornerRadius),
        color = palette.cardBg,
        border = BorderStroke(1.dp, palette.border),
        shadowElevation = 2.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("about_features_catalog_card")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Default.Apps,
                        contentDescription = null,
                        tint = palette.accent,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "Daftar Fitur & Contoh",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = palette.dark
                    )
                }
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = palette.palePink,
                    border = BorderStroke(1.dp, palette.border)
                ) {
                    Text(
                        text = "${alisaGitFeatures.size} Modul",
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = palette.rose,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                    )
                }
            }

            Text(
                text = "Ringkasan fitur utama yang tersedia di AlisaGit beserta contoh penggunaan nyatanya:",
                fontSize = 12.sp,
                color = palette.textMuted,
                lineHeight = 17.sp
            )

            alisaGitFeatures.forEach { item ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = palette.cream.copy(alpha = 0.55f),
                    border = BorderStroke(1.dp, palette.border),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(palette.palePink)
                                    .border(1.dp, palette.border, RoundedCornerShape(8.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = item.icon,
                                    contentDescription = null,
                                    tint = palette.rose,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            Text(
                                text = item.title,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = palette.dark,
                                modifier = Modifier.weight(1f)
                            )
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = palette.accent.copy(alpha = 0.14f)
                            ) {
                                Text(
                                    text = item.tag,
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = palette.accent,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }

                        Text(
                            text = item.summary,
                            fontSize = 12.sp,
                            color = palette.dark.copy(alpha = 0.9f),
                            lineHeight = 17.sp
                        )

                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = palette.cardBg.copy(alpha = 0.72f),
                            border = BorderStroke(0.75.dp, palette.border.copy(alpha = 0.75f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "Contoh:",
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = palette.rose
                                )
                                item.examples.forEach { example ->
                                    Text(
                                        text = "• $example",
                                        fontSize = 11.sp,
                                        color = palette.textMuted,
                                        lineHeight = 16.sp
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
