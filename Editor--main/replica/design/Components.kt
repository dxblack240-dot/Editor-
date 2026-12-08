package com.contoh.editor.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.contoh.editor.ui.theme.AppTheme
import com.contoh.editor.ui.theme.Corners
import com.contoh.editor.ui.theme.Sizes
import com.contoh.editor.ui.theme.Spacing
import com.contoh.editor.ui.theme.Tokens

enum class ButtonVariant { Primary, Secondary, Ghost, Danger }

// Tinggi visual. Area sentuh tetap minimal 48dp (Button Material 3 menjaganya).
enum class ButtonSize(val height: Dp) { Sm(40.dp), Md(48.dp), Lg(56.dp) }

@Composable
fun AppButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    variant: ButtonVariant = ButtonVariant.Primary,
    size: ButtonSize = ButtonSize.Md,
    enabled: Boolean = true,
    loading: Boolean = false,
    icon: ImageVector? = null,
) {
    val shape = RoundedCornerShape(Corners.md)
    val m = modifier
        .heightIn(min = size.height)
        .semantics { if (loading) stateDescription = "Sedang diproses" }
    val active = enabled && !loading
    val content: @Composable RowScope.() -> Unit = {
        if (loading) {
            CircularProgressIndicator(
                modifier = Modifier.size(16.dp),
                strokeWidth = 2.dp,
                color = LocalContentColor.current,
            )
            Spacer(Modifier.width(Spacing.s8))
        } else if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(Spacing.s8))
        }
        Text(text) // label tetap tampil saat loading
    }
    when (variant) {
        ButtonVariant.Primary -> Button(onClick = onClick, modifier = m, enabled = active, shape = shape, content = content)
        ButtonVariant.Secondary -> OutlinedButton(
            onClick = onClick, modifier = m, enabled = active, shape = shape,
            border = BorderStroke(1.dp, Tokens.borderInput), content = content,
        )
        ButtonVariant.Ghost -> TextButton(onClick = onClick, modifier = m, enabled = active, shape = shape, content = content)
        ButtonVariant.Danger -> Button(
            onClick = onClick, modifier = m, enabled = active, shape = shape,
            colors = ButtonDefaults.buttonColors(containerColor = Tokens.danger, contentColor = Tokens.onDanger),
            content = content,
        )
    }
}

@Composable
fun ProBadge(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(Corners.pill))
            .background(AppTheme.colors.premium)
            .padding(horizontal = 6.dp, vertical = 1.dp),
    ) {
        Text(
            "PRO",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = AppTheme.colors.onPremium,
        )
    }
}

// Tombol di toolbar bawah editor: ikon 24dp + label. Minimal 64 x 72dp.
@Composable
fun ToolButton(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    locked: Boolean = false,
    enabled: Boolean = true,
) {
    val tint: Color = when {
        !enabled -> Tokens.textMuted.copy(alpha = 0.5f)
        selected -> Tokens.accent
        else -> Tokens.text
    }
    Box(
        modifier = modifier
            .sizeIn(minWidth = Sizes.touchMin + 16.dp, minHeight = Sizes.toolbarBottom)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics(mergeDescendants = true) {
                this.selected = selected
                if (locked) stateDescription = "Fitur Pro"
            }
            .padding(horizontal = Spacing.s8, vertical = Spacing.s8),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(Spacing.s4),
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(24.dp))
            Text(label, style = MaterialTheme.typography.labelSmall, color = tint, maxLines = 1)
        }
        if (locked) ProBadge(Modifier.align(Alignment.TopEnd))
    }
}

// Tab pilihan (mis. Teks / Template / Teks otomatis). Terpilih ditandai warna + latar + tebal, bukan warna saja.
@Composable
fun SegmentedTabs(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(Spacing.s4)) {
        options.forEachIndexed { index, label ->
            val isSelected = index == selectedIndex
            Box(
                modifier = Modifier
                    .heightIn(min = Sizes.touchMin)
                    .clip(RoundedCornerShape(Corners.pill))
                    .background(if (isSelected) Tokens.surfaceRaised else Color.Transparent)
                    .selectable(selected = isSelected, role = Role.Tab, onClick = { onSelect(index) })
                    .padding(horizontal = Spacing.s16),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    label,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                    color = if (isSelected) Tokens.accent else Tokens.textMuted,
                )
            }
        }
    }
}
