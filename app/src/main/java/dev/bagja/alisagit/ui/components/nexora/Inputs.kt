package dev.bagja.alisagit.ui.components.nexora

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.bagja.alisagit.ui.theme.nexora.Nx

@Composable
fun GlassField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    keyboardType: KeyboardType = KeyboardType.Text,
    password: Boolean = false,
    enabled: Boolean = true,
) {
    val t = Nx.tokens
    GlassSurface(modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), strong = true) {
        TextField(
            value = value,
            onValueChange = onValueChange,
            enabled = enabled,
            singleLine = true,
            label = { Text(label, color = t.palette.muted) },
            visualTransformation = if (password) PasswordVisualTransformation() else VisualTransformation.None,
            keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
            colors = TextFieldDefaults.colors(
                focusedTextColor = t.palette.text,
                unfocusedTextColor = t.palette.text,
                disabledTextColor = t.palette.muted,
                focusedContainerColor = Color.Transparent,
                unfocusedContainerColor = Color.Transparent,
                disabledContainerColor = Color.Transparent,
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent,
                disabledIndicatorColor = Color.Transparent,
                cursorColor = t.accent,
            ),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
fun PrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loading: Boolean = false,
    tonal: Boolean = false,
) {
    val t = Nx.tokens
    val active = enabled && !loading
    val baseBg = if (tonal) t.accent.copy(alpha = 0.22f) else t.accent
    val bg = if (active) {
        baseBg
    } else {
        dev.bagja.alisagit.ui.theme.KruzenContrast.disabledContainerColor(baseBg, t.palette.surface)
    }
    val fg = if (active) {
        if (tonal) {
            dev.bagja.alisagit.ui.theme.KruzenContrast.readableAccentInk(t.accent, t.palette.surface)
        } else {
            dev.bagja.alisagit.ui.theme.KruzenContrast.bestForeground(t.accent, backingSurface = t.palette.surface)
        }
    } else {
        val enabledFg = if (tonal) {
            dev.bagja.alisagit.ui.theme.KruzenContrast.readableAccentInk(t.accent, t.palette.surface)
        } else {
            dev.bagja.alisagit.ui.theme.KruzenContrast.bestForeground(t.accent, backingSurface = t.palette.surface)
        }
        dev.bagja.alisagit.ui.theme.KruzenContrast.disabledContentColor(bg, enabledFg, t.palette.surface)
    }
    Box(
        modifier
            .fillMaxWidth()
            .height(52.dp)
            .clip(CircleShape)
            .background(bg)
            .pressable(enabled = active, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        if (loading) {
            CircularProgressIndicator(modifier = Modifier.size(22.dp), color = fg, strokeWidth = 2.5.dp)
        } else {
            Text(text, color = fg, fontWeight = FontWeight.Bold, fontSize = 15.sp, modifier = Modifier.padding(horizontal = 16.dp))
        }
    }
}
