package dev.bagja.alisagit.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.bagja.alisagit.ui.theme.LocalKruzenPalette
import dev.bagja.alisagit.util.CommitMessageAndBadgeHelper

/**
 * Compact badge rendered in front of a file name whenever the file name ends
 * with a number (e.g. `app_2.kt` -> `2️⃣`, `backup-10.zip` -> `🔟`, `modul-14.kt` -> `🔢#14`).
 */
@Composable
fun TrailingNumberFileBadge(
    fileNameOrPath: String,
    modifier: Modifier = Modifier
) {
    val badge = remember(fileNameOrPath) {
        CommitMessageAndBadgeHelper.detectTrailingNumberBadge(fileNameOrPath)
    } ?: return

    val palette = LocalKruzenPalette.current

    if (badge.isEmoji) {
        Text(
            text = badge.symbol,
            fontSize = 13.sp,
            modifier = modifier.testTag("trailing_number_badge_${badge.number}")
        )
    } else {
        Surface(
            shape = RoundedCornerShape(6.dp),
            color = palette.accent.copy(alpha = 0.16f),
            border = BorderStroke(0.75.dp, palette.accent.copy(alpha = 0.5f)),
            modifier = modifier.testTag("trailing_number_badge_${badge.number}")
        ) {
            Text(
                text = "🔢${badge.symbol}",
                fontSize = 9.5.sp,
                fontWeight = FontWeight.Bold,
                color = palette.dark,
                maxLines = 1,
                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
            )
        }
    }
}
