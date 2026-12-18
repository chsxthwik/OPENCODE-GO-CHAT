package com.github.chsxthwik.gochat.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.BasicAlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.github.chsxthwik.gochat.ui.theme.GoColors
import com.github.chsxthwik.gochat.ui.theme.GoShape
import com.github.chsxthwik.gochat.ui.theme.GoSpace
import com.github.chsxthwik.gochat.ui.theme.GoType

/** Small header above a group of rows ("Pinned", "Model"). */
@Composable
fun GoSectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        style = GoType.Overline,
        modifier = modifier.padding(start = GoSpace.L, top = GoSpace.L, bottom = GoSpace.S),
    )
}

/**
 * The one text field used across the app: filled, no outline, no underline.
 * Errors tint the container instead of drawing a red border.
 */
@Composable
fun GoField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String? = null,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
    singleLine: Boolean = false,
    minLines: Int = 1,
    maxLines: Int = if (singleLine) 1 else Int.MAX_VALUE,
    textStyle: TextStyle = GoType.Body,
    isError: Boolean = false,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    container: Color = GoColors.SurfaceHigh,
) {
    TextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier,
        placeholder = placeholder?.let { { Text(it, style = textStyle.copy(color = GoColors.TextFaint), maxLines = 1, overflow = TextOverflow.Ellipsis) } },
        leadingIcon = leading,
        trailingIcon = trailing,
        singleLine = singleLine,
        minLines = minLines,
        maxLines = maxLines,
        textStyle = textStyle,
        isError = isError,
        visualTransformation = visualTransformation,
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions,
        shape = RoundedCornerShape(GoShape.M),
        colors = TextFieldDefaults.colors(
            focusedContainerColor = container,
            unfocusedContainerColor = container,
            disabledContainerColor = container,
            errorContainerColor = GoColors.ErrorSoft,
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
            disabledIndicatorColor = Color.Transparent,
            errorIndicatorColor = Color.Transparent,
            cursorColor = GoColors.Accent,
            errorCursorColor = GoColors.Error,
            focusedLeadingIconColor = GoColors.TextDim,
            unfocusedLeadingIconColor = GoColors.TextFaint,
            focusedTrailingIconColor = GoColors.TextDim,
            unfocusedTrailingIconColor = GoColors.TextFaint,
        ),
    )
}

/** Compact icon button with a full 48dp touch target. */
@Composable
fun GoIconButton(
    icon: ImageVector,
    contentDescription: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = GoColors.TextDim,
    size: Int = 18,
) {
    IconButton(onClick = onClick, modifier = modifier.minimumInteractiveComponentSize()) {
        Icon(icon, contentDescription, tint = tint, modifier = Modifier.size(size.dp))
    }
}

/** A row in an action sheet: icon, label, optional trailing hint. */
@Composable
fun GoSheetAction(
    icon: ImageVector,
    label: String,
    tint: Color = GoColors.Text,
    hint: String? = null,
    onClick: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 24.dp, vertical = 15.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = if (tint == GoColors.Text) GoColors.TextDim else tint, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(18.dp))
        Text(label, style = GoType.Body.copy(color = tint), modifier = Modifier.weight(1f))
        if (hint != null) Text(hint, style = GoType.Caption)
    }
}

/** Header of an action sheet: what the actions apply to. */
@Composable
fun GoSheetHeader(title: String, subtitle: String? = null) {
    Column(Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, bottom = 8.dp)) {
        Text(title, style = GoType.Title, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (subtitle != null) {
            Spacer(Modifier.height(2.dp))
            Text(subtitle, style = GoType.BodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** Dialog shell shared by every input dialog, so spacing and actions match. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GoDialog(
    title: String,
    onDismiss: () -> Unit,
    message: String? = null,
    actions: @Composable () -> Unit,
    content: @Composable ColumnScope.() -> Unit = {},
) {
    BasicAlertDialog(onDismissRequest = onDismiss) {
        Surface(shape = RoundedCornerShape(GoShape.L), color = GoColors.Surface) {
            Column(Modifier.padding(start = 24.dp, end = 16.dp, top = 22.dp, bottom = 12.dp)) {
                Column(Modifier.padding(end = 8.dp)) {
                    Text(title, style = GoType.Headline)
                    if (message != null) {
                        Spacer(Modifier.height(8.dp))
                        Text(message, style = GoType.BodyDim)
                    }
                    Spacer(Modifier.height(16.dp))
                    content()
                }
                Row(
                    Modifier.fillMaxWidth().padding(top = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.End),
                ) { actions() }
            }
        }
    }
}

/** App mark: amber tile with the prompt glyph. */
@Composable
fun GoBrandMark(size: Dp = 56.dp) {
    Box(
        Modifier
            .size(size)
            .clip(RoundedCornerShape(size * 0.28f))
            .background(GoColors.Accent),
        contentAlignment = Alignment.Center,
    ) {
        Text(">_", style = GoType.Mark.copy(color = GoColors.OnAccent, fontSize = (size.value * 0.36f).sp))
    }
}
