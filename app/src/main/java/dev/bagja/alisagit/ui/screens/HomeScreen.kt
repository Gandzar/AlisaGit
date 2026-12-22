package dev.bagja.alisagit.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.bagja.alisagit.R
import dev.bagja.alisagit.data.model.UserProfile
import dev.bagja.alisagit.ui.components.AttributionFooter
import dev.bagja.alisagit.ui.components.ThinHighlightBadge
import dev.bagja.alisagit.ui.components.ThinHighlightText
import dev.bagja.alisagit.ui.navigation.Screen
import dev.bagja.alisagit.ui.theme.*

@Composable
fun HomeScreen(
    currentUser: UserProfile?,
    onNavigate: (Screen) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler { onNavigate(Screen.Dashboard) }

    val scrollState = rememberScrollState()
    val palette = LocalKruzenPalette.current
    val tokens = LocalKruzenUiTokens.current

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(if (tokens.isGlass) Color.Transparent else palette.cream)
            .verticalScroll(scrollState)
            .imePadding()
            .padding(bottom = 88.dp)
            .testTag("home_screen")
    ) {
        // Hero Section
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 16.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.dp, palette.border),
                color = palette.cardBg.copy(alpha = 0.9f),
                modifier = Modifier.padding(bottom = 16.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Bolt,
                        contentDescription = null,
                        tint = palette.accent,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "AlisaGit · BY KRUZENLAB - GANDZAR DEVELOPER ⚡",
                        fontSize = 11.sp,
                        color = palette.rose,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            Text(
                text = "Cloud Git Manager.",
                fontFamily = FontFamily.SansSerif,
                fontWeight = FontWeight.Bold,
                fontSize = 32.sp,
                lineHeight = 38.sp,
                color = palette.dark
            )
            Text(
                text = "Atomic Batch Uploader.",
                fontFamily = FontFamily.SansSerif,
                fontWeight = FontWeight.Bold,
                fontSize = 32.sp,
                lineHeight = 38.sp,
                color = palette.rose
            )

            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = "Kelola repositori GitHub, unggah ZIP/file batch dengan commit atomic tunggal, edit kode di cloud, dan monitor CI/CD workflows dalam satu genggaman.",
                fontSize = 13.sp,
                lineHeight = 20.sp,
                color = palette.textMuted
            )

            Spacer(modifier = Modifier.height(18.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = { onNavigate(Screen.Upload) },
                    colors = palette.primaryButtonColors(),
                    shape = RoundedCornerShape(24.dp),
                    contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("start_uploading_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.CloudUpload,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Batch Uploader",
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp)
                    )
                }

                OutlinedButton(
                    onClick = { onNavigate(Screen.RepoExplorer) },
                    border = palette.outlinedActionBorder(palette.border),
                    colors = palette.outlinedActionColors(
                        desiredContentColor = palette.dark,
                        containerColor = palette.palePink
                    ),
                    shape = RoundedCornerShape(24.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("explorer_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.Folder,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Files CRUD",
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp
                    )
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ThinHighlightBadge("OAuth & Session Fallback")
                ThinHighlightBadge("Git Data API v3")
                ThinHighlightBadge("SQLite Backend DB")
            }

            Spacer(modifier = Modifier.height(20.dp))

            Card(
                shape = RoundedCornerShape(24.dp),
                border = BorderStroke(2.dp, palette.cardBg),
                elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(280.dp)
                    .testTag("hero_photo_card")
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    Image(
                        painter = painterResource(id = R.drawable.alisa_hero),
                        contentDescription = "AlisaGit banner",
                        contentScale = ContentScale.Crop,
                        alignment = BiasAlignment(0f, -0.5f),
                        modifier = Modifier.fillMaxSize()
                    )

                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colorStops = arrayOf(
                                        0.0f to Color.Transparent,
                                        0.48f to Color.Transparent,
                                        0.78f to BrandDark.copy(alpha = 0.55f),
                                        1.0f to BrandDark.copy(alpha = 0.88f)
                                    )
                                )
                            )
                    )

                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = palette.cardBg.copy(alpha = 0.95f),
                        border = BorderStroke(1.dp, palette.border),
                        modifier = Modifier
                            .padding(14.dp)
                            .align(Alignment.TopStart)
                    ) {
                        Text(
                            text = "AlisaGit ⚡",
                            fontSize = 11.sp,
                            color = palette.dark,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }

                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(18.dp)
                    ) {
                        Text(
                            text = "Atomic Single-Tree Commit",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = BrandCream
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        ThinHighlightText(
                            text = "POST blob → POST tree → POST commit → PATCH ref (0-commit auto-init)",
                            color = BrandCream.copy(alpha = 0.85f)
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            FeatureCard(
                icon = Icons.Default.CloudUpload,
                title = "Atomic Batch & Quick Upload Receiver",
                description = "Ekstrak ZIP, impor folder, atau kirim file langsung dari aplikasi lain via Quick Upload AlisaGit dalam 1 commit tunggal.",
                testTag = "feature_card_zip",
                palette = palette
            )
            FeatureCard(
                icon = Icons.Default.Folder,
                title = "Cloud File Manager & Code Editor",
                description = "Buat file/folder (.gitkeep), rename secara rekursif, hapus file batch, dan edit kode langsung di remote GitHub.",
                testTag = "feature_card_repos",
                palette = palette
            )
            FeatureCard(
                icon = Icons.Default.PlayCircle,
                title = "Actions & Release Monitor",
                description = "Pantau status GitHub Actions workflow runs, trigger re-run, dan buat GitHub Release dengan tag.",
                testTag = "feature_card_actions",
                palette = palette
            )
            FeatureCard(
                icon = Icons.Default.Tune,
                title = "OAuth & Session Customizer",
                description = "Atur Client ID, Secret, dan Session Password secara mandiri dengan automatic fallback dan kontrol center modern.",
                testTag = "feature_card_auth",
                palette = palette
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        AttributionFooter()
    }
}

@Composable
private fun FeatureCard(
    icon: ImageVector,
    title: String,
    description: String,
    testTag: String,
    palette: KruzenPalette = LocalKruzenPalette.current
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = palette.cardBg,
        border = BorderStroke(1.dp, palette.border),
        shadowElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(palette.palePink),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = palette.rose,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(
                    text = title,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.dark
                )
                Spacer(modifier = Modifier.height(2.dp))
                ThinHighlightText(
                    text = description,
                    fontSize = 11.sp
                )
            }
        }
    }
}
