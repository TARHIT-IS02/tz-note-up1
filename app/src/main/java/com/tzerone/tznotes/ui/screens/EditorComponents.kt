package com.tzerone.tznotes.ui.screens

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tzerone.tznotes.ui.icons.TzIcons
import com.tzerone.tznotes.ui.theme.TzColors
import com.tzerone.tznotes.ui.theme.TzTypography

@Composable
internal fun FloatingEditPill(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    UniformSingleActionFab(
        onClick = onClick,
        animationLabel = "editPillScale",
        modifier = modifier
    ) {
        TzIcons.EditPencil(
            modifier = Modifier.size(19.dp),
            tint = TzColors.OnAccent
        )
    }
}

@Composable
internal fun FloatingPastePill(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    UniformSingleActionFab(
        onClick = onClick,
        animationLabel = "pastePillScale",
        modifier = modifier
    ) {
        TzIcons.PasteClipboard(
            modifier = Modifier.size(19.dp),
            tint = TzColors.OnAccent
        )
    }
}

@Composable
private fun UniformSingleActionFab(
    onClick: () -> Unit,
    animationLabel: String,
    modifier: Modifier = Modifier,
    icon: @Composable () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.93f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessHigh),
        label = animationLabel
    )
    val outerShape = RoundedCornerShape(999.dp)

    // Matches the Copy action container size (46.dp inner + 6.dp outer padding = 58.dp),
    // rounded capsule/circle shape, elevated border & shadow.
    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .shadow(16.dp, outerShape)
            .clip(outerShape)
            .background(TzColors.BgElevated)
            .border(1.dp, TzColors.CardBorder, outerShape)
            .padding(6.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(46.dp)
                .clip(CircleShape)
                .background(if (pressed) TzColors.AccentStrong else TzColors.Accent)
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    onClick = onClick
                ),
            contentAlignment = Alignment.Center
        ) {
            icon()
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun CodeZoneField(
    value: TextFieldValue,
    onValueChange: (TextFieldValue) -> Unit,
    onSelectionOnlyChange: (TextFieldValue) -> Unit,
    placeholder: String,
    readOnly: Boolean,
    minHeightDp: Int,
    focusRequester: FocusRequester,
    imeVisible: Boolean,
    scrollState: ScrollState,
    viewportTopInRoot: Float,
    viewportHeightPx: Float,
    guard: DoubleTapSelectionGuard = remember { DoubleTapSelectionGuard() },
    onClearPreviewSelection: (() -> Unit)? = null,
    onFocused: () -> Unit,
    onCopiedToast: (() -> Unit)? = null
) {
    val bringIntoViewRequester = remember { BringIntoViewRequester() }
    var textLayout by remember { mutableStateOf<TextLayoutResult?>(null) }
    var isFocused by remember { mutableStateOf(false) }
    var fieldPosInRoot by remember { mutableStateOf(Offset.Zero) }
    val latestValue by rememberUpdatedState(value)

    CursorAutoScrollEffect(
        bringIntoViewRequester = bringIntoViewRequester,
        layoutResult = textLayout,
        fieldValue = value,
        isFocused = isFocused,
        readOnly = readOnly,
        imeVisible = imeVisible
    )

    SelectableTextContainer(
        fieldValue = value,
        layoutResult = textLayout,
        isFocused = isFocused,
        readOnly = readOnly,
        focusRequester = focusRequester,
        scrollState = scrollState,
        fieldPosInRoot = fieldPosInRoot,
        viewportTopInRoot = viewportTopInRoot,
        viewportHeightPx = viewportHeightPx,
        guard = guard,
        onApplyValue = onSelectionOnlyChange,
        onTextEdited = onValueChange,
        onClearPreviewSelection = onClearPreviewSelection,
        onCopiedToast = onCopiedToast,
        modifier = Modifier.padding(vertical = 6.dp)
    ) { touchModifier ->
        if (value.text.isEmpty()) {
            Text(
                text = placeholder,
                style = TzTypography.CodeZoneBody,
                color = TzColors.TextFaint
            )
        }
        BasicTextField(
            value = value,
            onValueChange = { nextVal ->
                onValueChange(guard.filter(latestValue, nextVal))
            },
            readOnly = readOnly,
            textStyle = TzTypography.CodeZoneBody.copy(color = TzColors.Text),
            cursorBrush = SolidColor(if (readOnly) Color.Transparent else TzColors.AccentStrong),
            onTextLayout = { textLayout = it },
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = minHeightDp.dp)
                .onGloballyPositioned { fieldPosInRoot = it.positionInRoot() }
                .then(touchModifier)
                .bringIntoViewRequester(bringIntoViewRequester)
                .focusRequester(focusRequester)
                .onFocusChanged {
                    isFocused = it.isFocused
                    if (it.isFocused) onFocused()
                }
        )
    }
}

@Composable
internal fun EditorMenuItem(
    label: String,
    isDanger: Boolean = false,
    onClick: () -> Unit,
    icon: @Composable (Color) -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val tint = if (isDanger) TzColors.Danger else if (pressed) TzColors.NavActiveTint else TzColors.Text

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(if (pressed) TzColors.NavHighlight else Color.Transparent)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        icon(tint)
        Text(
            text = label,
            color = tint,
            fontSize = 14.sp,
            fontWeight = if (isDanger) FontWeight.ExtraBold else FontWeight.Medium
        )
    }
}
