package dev.bagja.alisagit.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.bagja.alisagit.BuildConfig
import dev.bagja.alisagit.R
import dev.bagja.alisagit.data.database.AppConfigEntity
import dev.bagja.alisagit.ui.components.AboutFeaturesCatalogCard
import dev.bagja.alisagit.ui.components.AttributionFooter
import dev.bagja.alisagit.ui.components.LocalToastController
import dev.bagja.alisagit.ui.theme.*

@Composable
fun AboutScreen(
    appConfig: AppConfigEntity,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalKruzenPalette.current
    val tokens = LocalKruzenUiTokens.current
    val context = LocalContext.current
    val toastController = LocalToastController.current

    BackHandler(onBack = onBack)

    fun openExternalUrl(url: String, label: String) {
        runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }.onFailure {
            toastController.showError("Tidak ada browser untuk membuka $label")
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(if (tokens.isGlass) Color.Transparent else palette.cream)
            .testTag("about_screen")
    ) {
        // Dedicated Top Header: ← Tentang Aplikasi
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = palette.cream,
            tonalElevation = 0.dp
        ) {
            Column(modifier = Modifier.fillMaxWidth().statusBarsPadding()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("about_back_btn")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Kembali",
                            tint = palette.dark
                        )
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Tentang Aplikasi",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = palette.dark,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                HorizontalDivider(thickness = 1.dp, color = palette.border)
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = if (tokens.isCompact) 14.dp else 18.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // CARD 1 — Developer Hero Card (GANDZAR)
            Surface(
                shape = RoundedCornerShape(tokens.cardCornerRadius),
                color = palette.cardBg,
                border = BorderStroke(1.dp, palette.border),
                shadowElevation = 2.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("about_developer_hero_card")
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(144.dp)
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.img_about_tech_banner_1797184044984),
                            contentDescription = "Ilustrasi Sirkuit Teknologi Pengembang",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(
                                            Color.Transparent,
                                            palette.cardBg.copy(alpha = 0.85f)
                                        )
                                    )
                                )
                        )
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = palette.cardBg.copy(alpha = 0.88f),
                            border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.5f)),
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AutoAwesome,
                                    contentDescription = null,
                                    tint = palette.accent,
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = "Digital Tinkerer & Vibe Coder",
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = palette.dark
                                )
                            }
                        }
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(palette.rose)
                                    .border(2.dp, palette.accent.copy(alpha = 0.7f), RoundedCornerShape(16.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "G",
                                    fontSize = 26.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = palette.contrastOn(palette.rose)
                                )
                            }

                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = palette.palePink,
                                border = BorderStroke(1.dp, palette.border),
                                modifier = Modifier.testTag("about_version_badge")
                            ) {
                                Text(
                                    text = "v${BuildConfig.VERSION_NAME} • #${BuildConfig.VERSION_CODE}",
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = palette.dark,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "GANDZAR",
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = palette.dark
                                )
                                Icon(
                                    imageVector = Icons.Default.Verified,
                                    contentDescription = "Pengembang Terverifikasi",
                                    tint = palette.accent,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Text(
                                text = "Digital Tinkerer • Vibe Coder • APK Modder",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = palette.rose
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "Merancang & memodifikasi aplikasi Android unik berbasis AI.",
                                fontSize = 13.sp,
                                color = palette.textMuted,
                                lineHeight = 19.sp
                            )
                        }

                        AboutExternalLinkCard(
                            icon = Icons.Default.CameraAlt,
                            title = "Instagram",
                            subtitle = "@gandzar_dev",
                            onClick = { openExternalUrl("https://www.instagram.com/gandzar_dev", "Instagram") },
                            testTag = "about_instagram_link"
                        )

                        AboutExternalLinkCard(
                            icon = Icons.Default.Code,
                            title = "GitHub",
                            subtitle = "gandzar-build",
                            onClick = { openExternalUrl("https://github.com/gandzar-build", "GitHub") },
                            testTag = "about_github_link"
                        )
                    }
                }
            }

            // CARD 2 — AlisaGit Identity Card
            Surface(
                shape = RoundedCornerShape(tokens.cardCornerRadius),
                color = palette.cardBg,
                border = BorderStroke(1.dp, palette.border),
                shadowElevation = 2.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("about_alisagit_identity_card")
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(palette.palePink),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.AutoAwesome,
                                contentDescription = null,
                                tint = palette.rose,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Column {
                            Text(
                                text = "AlisaGit",
                                fontSize = 18.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = palette.dark
                            )
                            Text(
                                text = "BY KRUZENLAB • GANDZAR DEVELOPER",
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = palette.rose,
                                letterSpacing = 0.6.sp
                            )
                        }
                    }

                    Text(
                        text = "Manajer repositori GitHub, Quick Upload instan, serta batch uploader ZIP & folder via Git Data Trees API dengan pemantau CI/CD Actions berbasis Material Design 3.",
                        fontSize = 13.sp,
                        color = palette.dark,
                        lineHeight = 19.sp
                    )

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
                            Text(
                                text = "• Fitur Utama: Quick Upload via menu Share, ekstraksi ZIP langsung, pemrosesan batch berjenjang, & manajemen file lengkap.",
                                fontSize = 12.sp,
                                color = palette.textMuted,
                                lineHeight = 17.sp
                            )
                            Text(
                                text = "• Autentikasi: Mendukung GitHub OAuth & PAT.",
                                fontSize = 12.sp,
                                color = palette.textMuted,
                                lineHeight = 17.sp
                            )
                        }
                    }
                }
            }

            // CARD 2.5 — Fitur Aplikasi & Contoh Penggunaan
            AboutFeaturesCatalogCard()

            // CARD 3 — Base & Inspirasi Proyek Card (Customisable via Checkbox)
            if (appConfig.showAboutBaseInspirationCard) {
                Surface(
                    shape = RoundedCornerShape(tokens.cardCornerRadius),
                    color = palette.cardBg,
                    border = BorderStroke(1.dp, palette.border),
                    shadowElevation = 2.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("about_base_inspiration_card")
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Hub,
                                contentDescription = null,
                                tint = palette.accent,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = "Base & Inspirasi Proyek",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = palette.dark
                            )
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color(0xFF10B981).copy(alpha = 0.16f))
                                    .border(1.dp, Color(0xFF10B981).copy(alpha = 0.6f), RoundedCornerShape(12.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "AX",
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color(0xFF10B981)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "AiraeXiyu",
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = palette.dark
                                )
                                Text(
                                    text = "Original Creator • XIYU-GITHUB-UPLOADER",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = palette.rose
                                )
                            }
                        }

                        Text(
                            text = "Konsep dasar alur kerja unggah repositori GitHub pada aplikasi ini terinspirasi & diadaptasi dari proyek open-source milik AiraeXiyu.",
                            fontSize = 12.5.sp,
                            color = palette.textMuted,
                            lineHeight = 18.sp
                        )

                        AboutExternalLinkCard(
                            icon = Icons.Default.Code,
                            title = "Repositori Sumber (GitHub)",
                            subtitle = "github.com/AiraeXiyu/XIYU-GITHUB-UPLOADER",
                            onClick = {
                                openExternalUrl(
                                    "https://github.com/AiraeXiyu/XIYU-GITHUB-UPLOADER",
                                    "Repositori Sumber AiraeXiyu"
                                )
                            },
                            testTag = "about_source_repo_link"
                        )
                    }
                }
            }

            AttributionFooter()
        }
    }
}

@Composable
private fun AboutExternalLinkCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    testTag: String
) {
    val palette = LocalKruzenPalette.current
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = palette.cream.copy(alpha = 0.55f),
        border = BorderStroke(1.dp, palette.border),
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(palette.palePink),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = palette.rose,
                    modifier = Modifier.size(18.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = palette.dark,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.sp,
                    color = palette.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                imageVector = Icons.Default.ArrowOutward,
                contentDescription = "Buka $title",
                tint = palette.rose,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}
