/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.music.ui.component

import android.os.Build
import android.view.WindowManager
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialogDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.window.DialogWindowProvider
import com.songfy.ui.LocalSongfyLiquidGlassEnabled
import com.songfy.ui.isSongfyDarkTheme
import com.songfy.ui.rememberIsLowTierDevice
import com.songfy.ui.rememberReducedTransparency
import com.songfy.ui.songfyGlassContainer
import com.metrolist.music.LocalNavController
import com.metrolist.music.R
import kotlinx.coroutines.delay

@Composable
private fun ApplyDialogLiquidGlassBlur() {
    val liquidGlassEnabled = LocalSongfyLiquidGlassEnabled.current
    val allowBlur = liquidGlassEnabled &&
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
        !rememberIsLowTierDevice() &&
        !rememberReducedTransparency()
    val dialogView = LocalView.current
    androidx.compose.runtime.SideEffect {
        val window = (dialogView.parent as? DialogWindowProvider)?.window ?: return@SideEffect
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            runCatching {
                if (allowBlur) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
                    window.attributes = window.attributes.apply { blurBehindRadius = 24 }
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
                    window.attributes = window.attributes.apply { blurBehindRadius = 0 }
                }
            }
        }
    }
}

@Composable
private fun Modifier.songfyDialogSurface(
    dark: Boolean,
    shape: Shape,
): Modifier {
    val liquidGlassEnabled = LocalSongfyLiquidGlassEnabled.current
    val bg = when {
        !liquidGlassEnabled && dark -> Color(0xFF18181D)
        !liquidGlassEnabled && !dark -> Color(0xFFF6F7FA)
        dark -> Color(0xC2121318)
        else -> Color(0xDCFAFBFD)
    }
    val borderColor = when {
        !liquidGlassEnabled && dark -> Color.White.copy(alpha = 0.12f)
        !liquidGlassEnabled && !dark -> Color.Black.copy(alpha = 0.08f)
        dark -> Color.White.copy(alpha = 0.22f)
        else -> Color.Black.copy(alpha = 0.10f)
    }
    return this
        .clip(shape)
        .background(bg)
        .border(if (liquidGlassEnabled) 0.85.dp else 0.75.dp, borderColor, shape)
}

@Composable
fun DefaultDialog(
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    icon: (@Composable () -> Unit)? = null,
    title: (@Composable () -> Unit)? = null,
    buttons: (@Composable RowScope.() -> Unit)? = null,
    horizontalAlignment: Alignment.Horizontal = Alignment.CenterHorizontally,
    content: @Composable ColumnScope.() -> Unit,
) {
    val isDark = isSongfyDarkTheme()
    val dialogShape = RoundedCornerShape(28.dp)
    val contentColor = if (isDark) Color.White else Color(0xFF111318)
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        ApplyDialogLiquidGlassBlur()
        CompositionLocalProvider(com.songfy.ui.LocalSongfyBackdrop provides null) {
            Box(
                modifier = Modifier
                    .padding(24.dp)
                    .widthIn(min = 280.dp, max = 520.dp)
                    .songfyDialogSurface(dark = isDark, shape = dialogShape),
            ) {
                CompositionLocalProvider(LocalContentColor provides contentColor) {
                Column(
                    horizontalAlignment = horizontalAlignment,
                    modifier = modifier.padding(24.dp),
                ) {
                    if (icon != null) {
                        CompositionLocalProvider(LocalContentColor provides contentColor.copy(alpha = 0.90f)) {
                            Box(
                                Modifier.align(Alignment.CenterHorizontally),
                            ) {
                                icon()
                            }
                        }

                        Spacer(Modifier.height(16.dp))
                    }
                    if (title != null) {
                        CompositionLocalProvider(LocalContentColor provides contentColor) {
                            ProvideTextStyle(MaterialTheme.typography.headlineSmall) {
                                Box(
                                    // Align the title to the center when an icon is present.
                                    Modifier.align(if (icon == null) Alignment.Start else Alignment.CenterHorizontally),
                                ) {
                                    title()
                                }
                            }
                        }

                        Spacer(Modifier.height(16.dp))
                    }

                    content()

                    if (buttons != null) {
                        Spacer(Modifier.height(24.dp))

                        FlowRow(
                            modifier = Modifier.align(Alignment.End),
                        ) {
                            CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.primary) {
                                ProvideTextStyle(
                                    value = MaterialTheme.typography.labelLarge,
                                ) {
                                    buttons()
                                }
                            }
                        }
                    }
                    }
                }
            }
        }
    }
}

@Composable
fun LiquidGlassAlertDialog(
    onDismissRequest: () -> Unit,
    confirmButton: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    dismissButton: (@Composable () -> Unit)? = null,
    icon: (@Composable () -> Unit)? = null,
    title: (@Composable () -> Unit)? = null,
    text: (@Composable () -> Unit)? = null,
    properties: DialogProperties = DialogProperties(usePlatformDefaultWidth = false),
) {
    DefaultDialog(
        onDismiss = onDismissRequest,
        modifier = modifier,
        icon = icon,
        title = title,
        horizontalAlignment = Alignment.Start,
        buttons = {
            if (dismissButton != null) {
                dismissButton()
            }
            confirmButton()
        },
    ) {
        if (text != null) {
            ProvideTextStyle(MaterialTheme.typography.bodyMedium) {
                text()
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ActionPromptDialog(
    title: String? = null,
    titleBar: @Composable (RowScope.() -> Unit)? = null,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
    onReset: (() -> Unit)? = null,
    onCancel: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit = {},
) {
    DefaultDialog(
        onDismiss = onDismiss,
        title =
            if (titleBar != null) {
                { Row { titleBar() } }
            } else if (title != null) {
                {
                    Text(
                        text = title,
                        overflow = TextOverflow.Ellipsis,
                        maxLines = 1,
                        style = MaterialTheme.typography.headlineSmall,
                    )
                }
            } else {
                null
            },
        buttons = {
            if (onReset != null) {
                Row(modifier = Modifier.weight(1f)) {
                    TextButton(
                        onClick = { onReset() },
                    ) {
                        Text(stringResource(R.string.reset))
                    }
                }
            }

            if (onCancel != null) {
                TextButton(
                    onClick = { onCancel() },
                ) {
                    Text(stringResource(android.R.string.cancel))
                }
            }

            TextButton(
                onClick = { onConfirm() },
            ) {
                Text(stringResource(android.R.string.ok))
            }
        },
    ) {
        content()
    }
}

@Composable
fun LiquidGlassDropdownMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    properties: androidx.compose.ui.window.PopupProperties = androidx.compose.ui.window.PopupProperties(focusable = true),
    content: @Composable ColumnScope.() -> Unit,
) {
    val isDark = isSongfyDarkTheme()
    val liquidGlassEnabled = com.songfy.ui.LocalSongfyLiquidGlassEnabled.current
    val containerColor = when {
        !liquidGlassEnabled && isDark -> Color(0xFF1C1C22)
        !liquidGlassEnabled && !isDark -> Color(0xFFF6F7FA)
        isDark -> Color(0xBD15171E)
        else -> Color(0xD8FAFBFD)
    }
    val borderColor = when {
        !liquidGlassEnabled && isDark -> Color.White.copy(alpha = 0.10f)
        !liquidGlassEnabled && !isDark -> Color.Black.copy(alpha = 0.08f)
        isDark -> Color.White.copy(alpha = 0.20f)
        else -> Color.Black.copy(alpha = 0.10f)
    }
    androidx.compose.material3.DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismissRequest,
        modifier = modifier,
        properties = properties,
        shape = RoundedCornerShape(24.dp),
        containerColor = containerColor,
        tonalElevation = 0.dp,
        shadowElevation = if (liquidGlassEnabled) 18.dp else 10.dp,
        border = androidx.compose.foundation.BorderStroke(
            width = if (liquidGlassEnabled) 0.9.dp else 0.75.dp,
            color = borderColor,
        ),
        content = content,
    )
}

@Composable
fun ListDialog(
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    content: LazyListScope.() -> Unit,
) {
    val isDark = isSongfyDarkTheme()
    val dialogShape = RoundedCornerShape(28.dp)
    val contentColor = if (isDark) Color.White else Color(0xFF111318)
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        ApplyDialogLiquidGlassBlur()
        CompositionLocalProvider(com.songfy.ui.LocalSongfyBackdrop provides null) {
            Box(
                modifier = Modifier
                    .padding(24.dp)
                    .widthIn(min = 280.dp, max = 520.dp)
                    .songfyDialogSurface(dark = isDark, shape = dialogShape),
            ) {
                CompositionLocalProvider(LocalContentColor provides contentColor) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier =
                            modifier
                                .padding(vertical = 24.dp)
                                .imePadding(),
                    ) {
                        LazyColumn(content = content)
                    }
                }
            }
        }
    }
}

@Composable
fun InfoLabel(text: String) =
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.padding(horizontal = 8.dp),
    ) {
        Icon(
            painter = painterResource(id = R.drawable.info),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.secondary,
            modifier = Modifier.padding(4.dp),
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.padding(horizontal = 4.dp),
        )
    }

@Composable
fun TextFieldDialog(
    modifier: Modifier = Modifier,
    icon: (@Composable () -> Unit)? = null,
    title: (@Composable () -> Unit)? = null,
    initialTextFieldValue: TextFieldValue = TextFieldValue(),
    placeholder: @Composable (() -> Unit)? = null,
    singleLine: Boolean = true,
    autoFocus: Boolean = true,
    maxLines: Int = if (singleLine) 1 else 10,
    isInputValid: (String) -> Boolean = { it.isNotEmpty() },
    keyboardType: KeyboardType = KeyboardType.Text,
    onDone: (String) -> Unit = {},
    // new multi-field support
    textFields: List<Pair<String, TextFieldValue>>? = null,
    onTextFieldsChange: ((Int, TextFieldValue) -> Unit)? = null,
    onDoneMultiple: ((List<String>) -> Unit)? = null,
    onDismiss: () -> Unit,
    autoDismiss: Boolean = true,
    extraContent: (@Composable () -> Unit)? = null,
) {
    val legacyFieldState = remember { mutableStateOf(initialTextFieldValue) }

    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        if (autoFocus) {
            delay(300)
            focusRequester.requestFocus()
        }
    }

    DefaultDialog(
        onDismiss = onDismiss,
        modifier = modifier,
        icon = icon,
        title = title,
        buttons = {
            TextButton(onClick = onDismiss) {
                Text(text = stringResource(android.R.string.cancel))
            }

            val isValid =
                textFields?.all { isInputValid(it.second.text) }
                    ?: isInputValid(legacyFieldState.value.text)

            TextButton(
                enabled = isValid,
                onClick = {
                    if (autoDismiss) onDismiss()
                    if (textFields != null && onDoneMultiple != null) {
                        onDoneMultiple(textFields.map { it.second.text })
                    } else {
                        onDone(legacyFieldState.value.text)
                    }
                },
            ) {
                Text(text = stringResource(android.R.string.ok))
            }
        },
    ) {
        Column(
            modifier = Modifier.weight(weight = 1f, fill = false),
        ) {
            if (textFields != null) {
                textFields.forEachIndexed { index, (label, value) ->
                    TextField(
                        value = value,
                        onValueChange = { onTextFieldsChange?.invoke(index, it) },
                        placeholder = { Text(label) },
                        singleLine = singleLine,
                        maxLines = maxLines,
                        colors = OutlinedTextFieldDefaults.colors(),
                        keyboardOptions =
                            KeyboardOptions(
                                imeAction = if (singleLine) ImeAction.Done else ImeAction.None,
                                keyboardType = keyboardType,
                            ),
                        keyboardActions =
                            KeyboardActions(
                                onDone = {
                                    if (onDoneMultiple != null) {
                                        onDoneMultiple(textFields.map { it.second.text })
                                        if (autoDismiss) onDismiss()
                                    }
                                },
                            ),
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .padding(bottom = if (index < textFields.size - 1) 12.dp else 0.dp)
                                .then(if (index == 0) Modifier.focusRequester(focusRequester) else Modifier),
                    )
                }
            } else {
                // Wrap in Box with pointerInput to prevent double-click crashes in TextClassifier
                Box(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .pointerInput(Unit) {
                                detectTapGestures(
                                    onDoubleTap = { /* Consume double-tap to prevent TextClassifier crash */ },
                                )
                            },
                ) {
                    TextField(
                        value = legacyFieldState.value,
                        onValueChange = { legacyFieldState.value = it },
                        placeholder = placeholder,
                        singleLine = singleLine,
                        maxLines = maxLines,
                        colors = OutlinedTextFieldDefaults.colors(),
                        keyboardOptions =
                            KeyboardOptions(
                                imeAction = if (singleLine) ImeAction.Done else ImeAction.None,
                                keyboardType = keyboardType,
                            ),
                        keyboardActions =
                            KeyboardActions(
                                onDone = {
                                    onDone(legacyFieldState.value.text)
                                    if (autoDismiss) onDismiss()
                                },
                            ),
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .focusRequester(focusRequester),
                    )
                }
            }

            extraContent?.invoke()
        }
    }
}
