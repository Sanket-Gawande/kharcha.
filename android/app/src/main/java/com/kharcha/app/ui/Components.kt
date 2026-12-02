package com.kharcha.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** White card with hairline border and 28dp corners, as in the design. */
fun Modifier.kCard(colors: KColors, radius: Dp = 28.dp): Modifier =
    this.clip(RoundedCornerShape(radius))
        .background(colors.card)
        .border(1.dp, colors.line, RoundedCornerShape(radius))

@Composable
fun Dot(color: Color, size: Dp = 8.dp) {
    Box(Modifier.size(size).clip(CircleShape).background(color))
}

/** Rounded pill button (chips in the composer, Insights button). */
@Composable
fun PillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leading: (@Composable () -> Unit)? = null,
    trailing: ImageVector? = null,
    height: Dp = 40.dp,
    background: Color = K.field,
) {
    val k = K
    Row(
        modifier
            .height(height)
            .clip(RoundedCornerShape(height / 2))
            .background(background)
            .border(1.dp, k.line, RoundedCornerShape(height / 2))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(start = 14.dp, end = if (trailing != null) 12.dp else 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        leading?.invoke()
        Text(text, style = jakarta(14.sp, FontWeight.Bold, k.ink), maxLines = 1)
        if (trailing != null) Icon(trailing, null, Modifier.size(14.dp), tint = k.sub)
    }
}

@Composable
fun IconCircle(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    background: Color,
    tint: Color,
    size: Dp = 44.dp,
    iconSize: Dp = 20.dp,
    border: Color? = null,
) {
    Box(
        Modifier
            .size(size)
            .clip(CircleShape)
            .background(background)
            .then(if (border != null) Modifier.border(1.dp, border, CircleShape) else Modifier)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, contentDescription, Modifier.size(iconSize), tint = tint) }
}

/** Large rounded text field used on setup and in sheets. */
@Composable
fun KField(
    value: String,
    onChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    keyboard: KeyboardOptions = KeyboardOptions.Default,
    visual: VisualTransformation = VisualTransformation.None,
    prefix: String? = null,
) {
    val k = K
    androidx.compose.foundation.layout.Column(modifier) {
        Text(label, style = jakarta(13.sp, FontWeight.SemiBold, k.sub))
        Spacer(Modifier.height(6.dp))
        Row(
            Modifier
                .height(52.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(k.field)
                .border(1.dp, k.line, RoundedCornerShape(18.dp))
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (prefix != null) {
                Text(prefix, style = jakarta(18.sp, FontWeight.ExtraBold, k.violetText))
                Spacer(Modifier.width(6.dp))
            }
            BasicTextField(
                value = value,
                onValueChange = onChange,
                singleLine = true,
                textStyle = jakarta(16.sp, FontWeight.SemiBold, k.ink),
                cursorBrush = SolidColor(k.violetText),
                keyboardOptions = keyboard,
                visualTransformation = visual,
                modifier = Modifier.weight(1f),
                decorationBox = { inner ->
                    Box {
                        if (value.isEmpty()) Text(placeholder, style = jakarta(16.sp, FontWeight.SemiBold, k.sub))
                        inner()
                    }
                },
            )
        }
    }
}

/** Solid violet button. */
@Composable
fun PrimaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    val k = K
    Box(
        modifier
            .height(52.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(if (enabled) k.violet else k.violet.copy(alpha = 0.5f))
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Text(text, style = jakarta(16.sp, FontWeight.ExtraBold, Color.White)) }
}

@Composable
fun Wordmark(size: Int = 24) {
    val k = K
    Row {
        Text("kharcha", style = jakarta(size.sp, FontWeight.ExtraBold, k.ink, -0.03f))
        Text(".", style = jakarta(size.sp, FontWeight.ExtraBold, k.violetText))
    }
}
