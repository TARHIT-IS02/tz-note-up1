package com.tzerone.tznotes.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.os.SystemClock
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.magnifier
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalTextToolbar
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.tzerone.tznotes.domain.TextMatchRange
import com.tzerone.tznotes.ui.theme.TzColors
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.roundToInt

internal enum class DragHandleType {
    START,
    END
}

internal class DoubleTapSelectionGuard {
    private var guardedRange: TextRange? = null
    private var guardUntilUptimeMs: Long = 0L

    fun arm(range: TextRange) {
        guardedRange = range
        guardUntilUptimeMs = SystemClock.uptimeMillis() + 90L
    }

    fun clear() {
        guardedRange = null
        guardUntilUptimeMs = 0L
    }

    fun filter(current: TextFieldValue, incoming: TextFieldValue): TextFieldValue {
        val target = guardedRange ?: return incoming
        if (SystemClock.uptimeMillis() > guardUntilUptimeMs || incoming.text != current.text) {
            guardedRange = null
            return incoming
        }
        return if (incoming.selection != target && incoming.selection.collapsed) {
            incoming.copy(selection = target)
        } else {
            if (incoming.selection != target) {
                guardedRange = null
            }
            incoming
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun CursorAutoScrollEffect(
    bringIntoViewRequester: BringIntoViewRequester,
    layoutResult: TextLayoutResult?,
    fieldValue: TextFieldValue,
    isFocused: Boolean,
    readOnly: Boolean,
    imeVisible: Boolean
) {
    val density = LocalDensity.current
    val topClearancePx = remember(density) { with(density) { 24.dp.toPx() } }
    val bottomClearancePx = remember(density) { with(density) { 108.dp.toPx() } }
    var prevText by remember { mutableStateOf(fieldValue.text) }
    var prevSelection by remember { mutableStateOf(fieldValue.selection) }
    var prevImeVisible by remember { mutableStateOf(imeVisible) }

    LaunchedEffect(fieldValue.selection, fieldValue.text, layoutResult, isFocused, readOnly, imeVisible) {
        val textChanged = fieldValue.text != prevText
        val selectionChanged = fieldValue.selection != prevSelection
        val imeJustOpened = imeVisible && !prevImeVisible
        prevText = fieldValue.text
        prevSelection = fieldValue.selection
        prevImeVisible = imeVisible

        // Never jump while selecting a non-collapsed range
        if (!isFocused || readOnly || !fieldValue.selection.collapsed) return@LaunchedEffect
        if (!textChanged && !imeJustOpened && !(imeVisible && selectionChanged)) return@LaunchedEffect

        val layout = layoutResult ?: return@LaunchedEffect
        delay(when {
            imeJustOpened -> 140L
            imeVisible -> 36L
            else -> 16L
        })
        val maxLen = layout.layoutInput.text.length
        val offset = fieldValue.selection.end.coerceIn(0, maxLen)
        val cursorRect = layout.getCursorRect(offset)
        val targetRect = Rect(
            left = cursorRect.left,
            top = (cursorRect.top - topClearancePx).coerceAtLeast(0f),
            right = cursorRect.right,
            bottom = cursorRect.bottom + bottomClearancePx
        )
        runCatching { bringIntoViewRequester.bringIntoView(targetRect) }
    }
}

@Composable
internal fun SelectableTextContainer(
    fieldValue: TextFieldValue,
    layoutResult: TextLayoutResult?,
    isFocused: Boolean,
    readOnly: Boolean,
    focusRequester: FocusRequester,
    scrollState: ScrollState,
    fieldPosInRoot: Offset,
    viewportTopInRoot: Float,
    viewportHeightPx: Float,
    guard: DoubleTapSelectionGuard,
    maxLength: Int = Int.MAX_VALUE,
    onApplyValue: (TextFieldValue) -> Unit,
    onTextEdited: ((TextFieldValue) -> Unit)? = null,
    onClearPreviewSelection: (() -> Unit)? = null,
    onCopiedToast: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.(Modifier) -> Unit
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val focusManager = LocalFocusManager.current
    val haptic = LocalHapticFeedback.current
    val textToolbar = LocalTextToolbar.current
    val viewConfig = LocalViewConfiguration.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val imeVisible = WindowInsets.ime.getBottom(density) > 0

    val latestValue by rememberUpdatedState(fieldValue)
    val latestLayout by rememberUpdatedState(layoutResult)
    val latestFocused by rememberUpdatedState(isFocused)
    val latestReadOnly by rememberUpdatedState(readOnly)
    val latestFieldPos by rememberUpdatedState(fieldPosInRoot)
    val latestViewportTop by rememberUpdatedState(viewportTopInRoot)
    val latestViewportHeight by rememberUpdatedState(viewportHeightPx)
    val latestMaxLen by rememberUpdatedState(maxLength)
    val latestOnApply by rememberUpdatedState(onApplyValue)
    val latestOnTextEdited by rememberUpdatedState(onTextEdited)
    val latestOnClearPreviewSelection by rememberUpdatedState(onClearPreviewSelection)
    val latestOnCopiedToast by rememberUpdatedState(onCopiedToast)

    var containerPosInRoot by remember { mutableStateOf(Offset.Zero) }
    var activeDragHandle by remember { mutableStateOf<DragHandleType?>(null) }
    var longPressAnchorRange by remember { mutableStateOf<TextRange?>(null) }
    var dragPointerRootPos by remember { mutableStateOf(Offset.Zero) }
    var dragFingerRootPos by remember { mutableStateOf(Offset.Zero) }
    var dragStartFieldPos by remember { mutableStateOf(Offset.Zero) }
    var dragStartScrollValue by remember { mutableIntStateOf(0) }
    var dragVelocityY by remember { mutableFloatStateOf(0f) }
    var lastDragEventNanos by remember { mutableLongStateOf(0L) }
    var pendingMenuToken by remember { mutableIntStateOf(0) }

    val latestDragPointerRootPos by rememberUpdatedState(dragPointerRootPos)
    val latestDragFingerRootPos by rememberUpdatedState(dragFingerRootPos)

    val topZoneMinPx = remember(density) { with(density) { 44.dp.toPx() } }
    val topZoneMaxPx = remember(density) { with(density) { 88.dp.toPx() } }
    val bottomZoneMinPx = remember(density) { with(density) { 52.dp.toPx() } }
    val bottomZoneMaxPx = remember(density) { with(density) { 104.dp.toPx() } }
    val gentleCrawlPxPerSec = remember(density) { with(density) { 28.dp.toPx() } }
    val maxSpeedFloorPxPerSec = remember(density) { with(density) { 520.dp.toPx() } }
    val dragVelRefPxPerSec = remember(density) { with(density) { 1200.dp.toPx() } }

    fun currentExactFieldPos(): Offset =
        if (activeDragHandle != null) {
            dragStartFieldPos.copy(
                y = dragStartFieldPos.y - (scrollState.value - dragStartScrollValue).toFloat()
            )
        } else {
            latestFieldPos
        }

    fun updateSelectionFromRootPoint(
        rootPoint: Offset,
        effectiveFieldPos: Offset,
        handle: DragHandleType
    ) {
        val layout = latestLayout ?: return
        val cur = latestValue
        val textLen = cur.text.length
        if (textLen <= 0 || cur.selection.collapsed) return

        val layoutLen = layout.layoutInput.text.length.coerceAtMost(textLen)
        if (layoutLen <= 0) return

        val localX = (rootPoint.x - effectiveFieldPos.x).coerceIn(0f, layout.size.width.toFloat().coerceAtLeast(1f))
        val localY = (rootPoint.y - effectiveFieldPos.y).coerceIn(0f, layout.size.height.toFloat().coerceAtLeast(1f))
        val rawOffset = layout.getOffsetForPosition(Offset(localX, localY)).coerceIn(0, layoutLen)

        val anchor = longPressAnchorRange
        val nextSel = if (anchor != null) {
            val anchorStart = anchor.min.coerceIn(0, layoutLen)
            val anchorEnd = anchor.max.coerceIn(anchorStart, layoutLen)
            if (rawOffset < anchorStart) {
                TextRange(rawOffset, anchorEnd)
            } else if (rawOffset > anchorEnd) {
                TextRange(anchorStart, rawOffset)
            } else {
                TextRange(anchorStart, anchorEnd)
            }
        } else {
            val curMin = cur.selection.min.coerceIn(0, layoutLen)
            val curMax = cur.selection.max.coerceIn(curMin, layoutLen)
            when (handle) {
                DragHandleType.START -> {
                    val maxAllowed = (curMax - 1).coerceAtLeast(0)
                    val newStart = rawOffset.coerceIn(0, maxAllowed)
                    TextRange(newStart, curMax.coerceAtLeast(newStart + 1).coerceAtMost(layoutLen))
                }
                DragHandleType.END -> {
                    val minAllowed = (curMin + 1).coerceAtMost(layoutLen)
                    val newEnd = rawOffset.coerceIn(minAllowed, layoutLen)
                    TextRange(curMin.coerceAtMost(newEnd - 1).coerceAtLeast(0), newEnd)
                }
            }
        }

        if (nextSel != cur.selection) {
            guard.arm(nextSel)
            latestOnApply(cur.copy(selection = nextSel))
        }
    }

    // Frame-driven Google Keep-style smooth auto-scroll with exact scroll-delta tracking
    LaunchedEffect(activeDragHandle) {
        val handle = activeDragHandle ?: return@LaunchedEffect
        var lastNanos = withFrameNanos { it }
        var smoothedSpeed = 0f
        var subPixelResidual = 0f

        while (true) {
            val nowNanos = withFrameNanos { it }
            val dt = ((nowNanos - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
            lastNanos = nowNanos

            if (nowNanos - lastDragEventNanos > 75_000_000L) {
                dragVelocityY *= 0.85f
            }

            val vpHeight = latestViewportHeight
            val vpTop = latestViewportTop
            if (vpHeight > 0f && dt > 0f) {
                val pointerRoot = latestDragPointerRootPos
                val fingerRoot = latestDragFingerRootPos

                val effectiveTopZone = (vpHeight * 0.12f).coerceIn(topZoneMinPx, topZoneMaxPx)
                    .coerceAtMost(vpHeight * 0.30f)
                val effectiveBottomZone = (vpHeight * 0.14f).coerceIn(bottomZoneMinPx, bottomZoneMaxPx)
                    .coerceAtMost(vpHeight * 0.34f)

                val yTopInVp = minOf(pointerRoot.y, fingerRoot.y) - vpTop
                val yBottomInVp = maxOf(pointerRoot.y, fingerRoot.y) - vpTop
                val bottomTriggerY = (vpHeight - effectiveBottomZone).coerceAtLeast(vpHeight * 0.60f)

                val baseMaxSpeed = maxOf(maxSpeedFloorPxPerSec, vpHeight * 0.95f)
                val targetSpeed: Float = when {
                    yBottomInVp > bottomTriggerY && scrollState.value < scrollState.maxValue -> {
                        val depth = ((yBottomInVp - bottomTriggerY) / effectiveBottomZone.coerceAtLeast(1f))
                            .coerceIn(0f, 1.2f)
                        val rampFloor = (depth / 0.15f).coerceIn(0f, 1f) * gentleCrawlPxPerSec
                        val easeCurve = depth * depth * (0.35f + 0.45f * depth)
                        val velBoost = if (dragVelocityY > 0f) {
                            1f + (dragVelocityY / dragVelRefPxPerSec).coerceIn(0f, 0.35f)
                        } else {
                            1f
                        }
                        (rampFloor + baseMaxSpeed * easeCurve) * velBoost
                    }
                    yTopInVp < effectiveTopZone && scrollState.value > 0 -> {
                        val depth = ((effectiveTopZone - yTopInVp) / effectiveTopZone.coerceAtLeast(1f))
                            .coerceIn(0f, 1.2f)
                        val rampFloor = (depth / 0.15f).coerceIn(0f, 1f) * gentleCrawlPxPerSec
                        val easeCurve = depth * depth * (0.35f + 0.45f * depth)
                        val velBoost = if (dragVelocityY < 0f) {
                            1f + (abs(dragVelocityY) / dragVelRefPxPerSec).coerceIn(0f, 0.35f)
                        } else {
                            1f
                        }
                        -((rampFloor + baseMaxSpeed * easeCurve) * velBoost)
                    }
                    else -> 0f
                }

                val blendAlpha = if (targetSpeed == 0f) {
                    (18f * dt).coerceIn(0f, 1f)
                } else {
                    (10f * dt).coerceIn(0f, 1f)
                }
                smoothedSpeed += (targetSpeed - smoothedSpeed) * blendAlpha
                if (targetSpeed == 0f && abs(smoothedSpeed) < 8f) {
                    smoothedSpeed = 0f
                    subPixelResidual = 0f
                }

                if (abs(smoothedSpeed) > 0.5f) {
                    subPixelResidual += smoothedSpeed * dt
                    val maxDown = (scrollState.maxValue - scrollState.value).toFloat().coerceAtLeast(0f)
                    val maxUp = scrollState.value.toFloat().coerceAtLeast(0f)
                    val clampedDelta = if (subPixelResidual > 0f) {
                        subPixelResidual.coerceAtMost(maxDown)
                    } else {
                        (-subPixelResidual).coerceAtMost(maxUp) * -1f
                    }
                    if (abs(clampedDelta) >= 0.25f) {
                        val consumed = scrollState.scrollBy(clampedDelta)
                        subPixelResidual -= consumed
                        updateSelectionFromRootPoint(
                            rootPoint = pointerRoot,
                            effectiveFieldPos = currentExactFieldPos(),
                            handle = handle
                        )
                    } else if (maxDown == 0f || maxUp == 0f) {
                        subPixelResidual = 0f
                    }
                }
            }
        }
    }

    // Hide stale floating toolbar while scrolling and reposition once scroll settles
    LaunchedEffect(scrollState.isScrollInProgress, imeVisible) {
        if (scrollState.isScrollInProgress) {
            textToolbar.hide()
        } else if (activeDragHandle == null && !latestValue.selection.collapsed && (latestFocused || latestReadOnly)) {
            pendingMenuToken++
        }
    }

    // Standard selection context menu (Copy / Cut / Paste / Select all) without stray magnifier
    LaunchedEffect(pendingMenuToken) {
        if (pendingMenuToken == 0) return@LaunchedEffect
        withFrameNanos { }
        delay(32L)
        if (activeDragHandle != null) return@LaunchedEffect

        val currentVal = latestValue
        val layout = latestLayout ?: return@LaunchedEffect
        val sel = currentVal.selection
        if (sel.collapsed || currentVal.text.isEmpty()) return@LaunchedEffect

        val layoutLen = layout.layoutInput.text.length
        if (layoutLen <= 0) return@LaunchedEffect

        val minOff = sel.min.coerceIn(0, layoutLen - 1)
        val maxOff = (sel.max - 1).coerceIn(minOff, layoutLen - 1)
        val startBox = layout.getBoundingBox(minOff)
        val endBox = layout.getBoundingBox(maxOff)

        val localRect = Rect(
            left = minOf(startBox.left, endBox.left),
            top = minOf(startBox.top, endBox.top),
            right = maxOf(startBox.right, endBox.right),
            bottom = maxOf(startBox.bottom, endBox.bottom)
        )
        val translated = localRect.translate(latestFieldPos)
        val vpTop = latestViewportTop
        val vpBottom = if (latestViewportHeight > 0f) vpTop + latestViewportHeight else translated.bottom
        val clampedTop = translated.top.coerceIn(vpTop, vpBottom)
        val clampedBottom = translated.bottom.coerceIn(vpTop, vpBottom).coerceAtLeast(clampedTop + 1f)
        val clampedRect = Rect(
            left = translated.left,
            top = clampedTop,
            right = translated.right.coerceAtLeast(translated.left + 1f),
            bottom = clampedBottom
        )

        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        val canPaste = !latestReadOnly && run {
            val clip = cm?.primaryClip
            clip != null && clip.itemCount > 0 &&
                !clip.getItemAt(0).coerceToText(context).isNullOrEmpty()
        }

        val canCut = !latestReadOnly
        val canSelectAll = sel.min > 0 || sel.max < currentVal.text.length

        textToolbar.showMenu(
            rect = clampedRect,
            onCopyRequested = {
                val cur = latestValue
                val s = cur.selection
                if (!s.collapsed) {
                    val minIdx = s.min.coerceIn(0, cur.text.length)
                    val maxIdx = s.max.coerceIn(minIdx, cur.text.length)
                    val selectedText = cur.text.substring(minIdx, maxIdx)
                    cm?.setPrimaryClip(ClipData.newPlainText("TZ Notes", selectedText))
                    latestOnApply(cur.copy(selection = TextRange(maxIdx)))
                    latestOnCopiedToast?.invoke()
                }
                textToolbar.hide()
            },
            onPasteRequested = if (canPaste) {
                {
                    val clip = cm?.primaryClip
                    val clipText = if (clip != null && clip.itemCount > 0) {
                        clip.getItemAt(0).coerceToText(context)?.toString().orEmpty()
                    } else ""
                    if (clipText.isNotEmpty()) {
                        val cur = latestValue
                        val s = cur.selection.min.coerceIn(0, cur.text.length)
                        val e = cur.selection.max.coerceIn(s, cur.text.length)
                        val rawNext = cur.text.substring(0, s) + clipText + cur.text.substring(e)
                        val clamped = if (rawNext.length > latestMaxLen) rawNext.take(latestMaxLen) else rawNext
                        val nextCursor = (s + clipText.length).coerceIn(0, clamped.length)
                        val nextVal = TextFieldValue(clamped, TextRange(nextCursor))
                        latestOnTextEdited?.invoke(nextVal) ?: latestOnApply(nextVal)
                    }
                    textToolbar.hide()
                }
            } else null,
            onCutRequested = if (canCut) {
                {
                    val cur = latestValue
                    val s = cur.selection
                    if (!s.collapsed) {
                        val minIdx = s.min.coerceIn(0, cur.text.length)
                        val maxIdx = s.max.coerceIn(minIdx, cur.text.length)
                        val cutText = cur.text.substring(minIdx, maxIdx)
                        cm?.setPrimaryClip(ClipData.newPlainText("TZ Notes", cutText))
                        val nextText = cur.text.removeRange(minIdx, maxIdx)
                        val nextVal = TextFieldValue(nextText, TextRange(minIdx.coerceIn(0, nextText.length)))
                        latestOnTextEdited?.invoke(nextVal) ?: latestOnApply(nextVal)
                    }
                    textToolbar.hide()
                }
            } else null,
            onSelectAllRequested = if (canSelectAll) {
                {
                    val cur = latestValue
                    val allRange = TextRange(0, cur.text.length)
                    guard.arm(allRange)
                    latestOnApply(cur.copy(selection = allRange))
                    pendingMenuToken++
                }
            } else null
        )
    }

    val fieldTouchModifier = Modifier.pointerInput(focusRequester) {
        awaitPointerEventScope {
            var lastTapUpTimeMs = 0L
            var lastTapUpPos = Offset.Zero

            while (true) {
                val downEvent = awaitPointerEvent(PointerEventPass.Initial)
                val downChanges = downEvent.changes
                if (downEvent.type != PointerEventType.Press || downChanges.size != 1) continue
                val downChange = downChanges[0]
                if (!downChange.pressed || downChange.isConsumed) continue

                val downPos = downChange.position
                val downTimeMs = SystemClock.uptimeMillis()
                val isDoubleTapPress =
                    (downTimeMs - lastTapUpTimeMs) <= viewConfig.doubleTapTimeoutMillis &&
                        (downPos - lastTapUpPos).getDistance() <= viewConfig.touchSlop * 2.5f

                if (isDoubleTapPress) {
                    // Consume Tap 2 Press immediately so Compose SelectionGestures never triggers stray magnifier
                    downChange.consume()
                    var movedBeyondSlop = false
                    while (true) {
                        val nextEvent = awaitPointerEvent(PointerEventPass.Initial)
                        val changes = nextEvent.changes
                        if (changes.isEmpty()) break
                        val primary = changes[0]
                        if (changes.size > 1) {
                            lastTapUpTimeMs = 0L
                            break
                        }
                        if (nextEvent.type == PointerEventType.Move) {
                            if ((primary.position - downPos).getDistance() > viewConfig.touchSlop) {
                                movedBeyondSlop = true
                            }
                            primary.consume()
                        } else if (nextEvent.type == PointerEventType.Release || primary.changedToUpIgnoreConsumed()) {
                            primary.consume()
                            lastTapUpTimeMs = 0L
                            if (!movedBeyondSlop) {
                                val layout = latestLayout
                                val currentVal = latestValue
                                if (layout != null && currentVal.text.isNotEmpty()) {
                                    val tapOffset = layout.getOffsetForPosition(primary.position)
                                        .coerceIn(0, currentVal.text.length)
                                    val smartRange = SmartTextSelector.findDoubleTapSelection(
                                        text = currentVal.text,
                                        rawOffset = tapOffset
                                    )
                                    guard.arm(smartRange)
                                    latestOnApply(currentVal.copy(selection = smartRange))
                                    if (!latestFocused) {
                                        runCatching { focusRequester.requestFocus() }
                                    }
                                    pendingMenuToken++
                                }
                            }
                            break
                        }
                    }
                    continue
                }

                // Single Tap / Long Press / Scroll branch
                var movedBeyondSlop = false
                var longPressFired = false
                val deadlineMs = downTimeMs + viewConfig.longPressTimeoutMillis

                while (true) {
                    val remainingMs = (deadlineMs - SystemClock.uptimeMillis()).coerceAtLeast(1L)
                    val nextEvent = withTimeoutOrNull(remainingMs) {
                        awaitPointerEvent(PointerEventPass.Initial)
                    }

                    if (nextEvent == null) {
                        // Long-press fired cleanly without stray magnifier
                        longPressFired = true
                        lastTapUpTimeMs = 0L
                        val layout = latestLayout
                        val currentVal = latestValue
                        if (layout != null && currentVal.text.isNotEmpty()) {
                            val tapOffset = layout.getOffsetForPosition(downPos)
                                .coerceIn(0, currentVal.text.length)
                            val smartRange = SmartTextSelector.findDoubleTapSelection(
                                text = currentVal.text,
                                rawOffset = tapOffset
                            )
                            guard.arm(smartRange)
                            longPressAnchorRange = smartRange
                            latestOnApply(currentVal.copy(selection = smartRange))
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            if (!latestFocused) {
                                runCatching { focusRequester.requestFocus() }
                            }
                            val downRoot = latestFieldPos + downPos
                            dragStartFieldPos = latestFieldPos
                            dragStartScrollValue = scrollState.value
                            activeDragHandle = DragHandleType.END
                            dragPointerRootPos = downRoot
                            dragFingerRootPos = downRoot
                            dragVelocityY = 0f
                            lastDragEventNanos = System.nanoTime()
                            textToolbar.hide()
                        }
                        break
                    }

                    val changes = nextEvent.changes
                    if (changes.isEmpty()) continue
                    val primary = changes[0]
                    if (changes.size > 1) {
                        lastTapUpTimeMs = 0L
                        break
                    }

                    when (nextEvent.type) {
                        PointerEventType.Move -> {
                            if ((primary.position - downPos).getDistance() > viewConfig.touchSlop) {
                                movedBeyondSlop = true
                                lastTapUpTimeMs = 0L
                                if (!latestValue.selection.collapsed) {
                                    textToolbar.hide()
                                }
                                break
                            }
                        }

                        PointerEventType.Release -> {
                            if (primary.changedToUpIgnoreConsumed() && !movedBeyondSlop) {
                                val now = SystemClock.uptimeMillis()
                                val currentVal = latestValue
                                val hadSelection = !currentVal.selection.collapsed

                                if (latestReadOnly) {
                                    // Preview mode: single tap anywhere clears any active selection & focus cleanly with zero stray cursor
                                    primary.consume()
                                    lastTapUpTimeMs = if (hadSelection) 0L else now
                                    lastTapUpPos = primary.position
                                    guard.clear()
                                    textToolbar.hide()
                                    val clearAll = latestOnClearPreviewSelection
                                    if (clearAll != null) {
                                        clearAll.invoke()
                                    } else if (hadSelection) {
                                        latestOnApply(currentVal.copy(selection = TextRange.Zero, composition = null))
                                    }
                                    focusManager.clearFocus(force = true)
                                } else {
                                    // In edit mode, only consume if collapsing an active selection; otherwise let BasicTextField place cursor natively
                                    if (hadSelection) {
                                        primary.consume()
                                    }
                                    lastTapUpTimeMs = now
                                    lastTapUpPos = primary.position
                                    val layout = latestLayout
                                    val tapOffset = if (layout != null) {
                                        layout.getOffsetForPosition(primary.position)
                                            .coerceIn(0, currentVal.text.length)
                                    } else {
                                        currentVal.selection.end.coerceIn(0, currentVal.text.length)
                                    }
                                    guard.clear()
                                    if (hadSelection && currentVal.selection != TextRange(tapOffset)) {
                                        latestOnApply(currentVal.copy(selection = TextRange(tapOffset)))
                                    }
                                    textToolbar.hide()
                                    if (!latestFocused) {
                                        runCatching { focusRequester.requestFocus() }
                                    }
                                    keyboardController?.show()
                                }
                            }
                            break
                        }

                        else -> Unit
                    }
                }

                // After long-press fires, track continuous drag-to-extend + auto-scroll cleanly
                if (longPressFired) {
                    val startFieldPos = dragStartFieldPos
                    val startScroll = dragStartScrollValue
                    while (true) {
                        val afterEvent = awaitPointerEvent(PointerEventPass.Initial)
                        val changes = afterEvent.changes
                        val primary = changes.firstOrNull()
                        changes.forEach { it.consume() }
                        if (afterEvent.type == PointerEventType.Release || changes.all { !it.pressed } || primary == null) {
                            longPressAnchorRange = null
                            activeDragHandle = null
                            dragVelocityY = 0f
                            pendingMenuToken++
                            break
                        }
                        if (afterEvent.type == PointerEventType.Move) {
                            // Convert current local pointer inside BasicTextField back to root coordinates using current scroll delta
                            val scrollDelta = (scrollState.value - startScroll).toFloat()
                            val currentFieldRoot = startFieldPos.copy(y = startFieldPos.y - scrollDelta)
                            val rootPos = currentFieldRoot + primary.position

                            val nowNanos = System.nanoTime()
                            val dtSec = ((nowNanos - lastDragEventNanos) / 1_000_000_000f).coerceIn(0.001f, 0.1f)
                            val instantVelY = (rootPos.y - dragFingerRootPos.y) / dtSec
                            dragVelocityY = dragVelocityY * 0.65f + instantVelY * 0.35f
                            lastDragEventNanos = nowNanos

                            dragPointerRootPos = rootPos
                            dragFingerRootPos = rootPos
                            updateSelectionFromRootPoint(
                                rootPoint = rootPos,
                                effectiveFieldPos = currentFieldRoot,
                                handle = DragHandleType.END
                            )
                        }
                    }
                }
            }
        }
    }

    val magnifierSourceCenter: Offset = run {
        val handle = activeDragHandle
        val layout = layoutResult
        if (handle == null || layout == null || fieldValue.selection.collapsed) {
            Offset.Unspecified
        } else {
            val maxLen = layout.layoutInput.text.length
            val offset = (if (handle == DragHandleType.START) fieldValue.selection.min else fieldValue.selection.max)
                .coerceIn(0, maxLen)
            val cursorRect = layout.getCursorRect(offset)
            val fieldOffsetInContainer = fieldPosInRoot - containerPosInRoot
            val targetX = (fieldOffsetInContainer.x + cursorRect.left)
                .coerceIn(fieldOffsetInContainer.x, fieldOffsetInContainer.x + layout.size.width.toFloat().coerceAtLeast(1f))
            val rawTargetY = (fieldOffsetInContainer.y + (cursorRect.top + cursorRect.bottom) * 0.5f)
                .coerceIn(fieldOffsetInContainer.y, fieldOffsetInContainer.y + layout.size.height.toFloat().coerceAtLeast(1f))
            val targetY = if (viewportHeightPx > 0f) {
                val minInContainer = viewportTopInRoot - containerPosInRoot.y
                val maxInContainer = (minInContainer + viewportHeightPx).coerceAtLeast(minInContainer)
                rawTargetY.coerceIn(minInContainer, maxInContainer)
            } else {
                rawTargetY
            }
            Offset(targetX, targetY)
        }
    }

    val magnifierModifier = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        Modifier.magnifier(
            sourceCenter = { magnifierSourceCenter },
            zoom = 1.25f,
            size = DpSize(104.dp, 48.dp),
            cornerRadius = 12.dp,
            elevation = 6.dp,
            clip = true
        )
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .onGloballyPositioned { containerPosInRoot = it.positionInRoot() }
            .then(magnifierModifier)
    ) {
        content(fieldTouchModifier)

        val currentLayout = layoutResult
        if (!fieldValue.selection.collapsed && currentLayout != null && (isFocused || activeDragHandle != null)) {
            val layoutLen = currentLayout.layoutInput.text.length.coerceAtMost(fieldValue.text.length)
            if (layoutLen > 0) {
                val selMin = fieldValue.selection.min.coerceIn(0, layoutLen)
                val selMax = fieldValue.selection.max.coerceIn(selMin, layoutLen)
                val startRect = currentLayout.getCursorRect(selMin)
                val endRect = currentLayout.getCursorRect(selMax)
                val fieldOffsetInContainer = fieldPosInRoot - containerPosInRoot

                fun handleMoveDrag(handle: DragHandleType, textRoot: Offset, rawFingerRoot: Offset) {
                    val nowNanos = System.nanoTime()
                    val dtSec = ((nowNanos - lastDragEventNanos) / 1_000_000_000f).coerceIn(0.001f, 0.1f)
                    val instantVelY = (rawFingerRoot.y - dragFingerRootPos.y) / dtSec
                    dragVelocityY = dragVelocityY * 0.65f + instantVelY * 0.35f
                    lastDragEventNanos = nowNanos
                    dragPointerRootPos = textRoot
                    dragFingerRootPos = rawFingerRoot
                    updateSelectionFromRootPoint(
                        rootPoint = textRoot,
                        effectiveFieldPos = currentExactFieldPos(),
                        handle = handle
                    )
                }

                SelectionTeardropHandle(
                    handleType = DragHandleType.START,
                    anchorInContainer = Offset(
                        x = fieldOffsetInContainer.x + startRect.left,
                        y = fieldOffsetInContainer.y + startRect.bottom
                    ),
                    anchorHeightPx = (startRect.bottom - startRect.top).coerceAtLeast(16f),
                    containerPosInRoot = containerPosInRoot,
                    onDragStart = { startTextRoot, rawFingerRoot ->
                        longPressAnchorRange = null
                        dragStartFieldPos = latestFieldPos
                        dragStartScrollValue = scrollState.value
                        activeDragHandle = DragHandleType.START
                        dragPointerRootPos = startTextRoot
                        dragFingerRootPos = rawFingerRoot
                        dragVelocityY = 0f
                        lastDragEventNanos = System.nanoTime()
                        textToolbar.hide()
                    },
                    onDragMove = { moveTextRoot, rawFingerRoot ->
                        handleMoveDrag(DragHandleType.START, moveTextRoot, rawFingerRoot)
                    },
                    onDragEnd = {
                        activeDragHandle = null
                        dragVelocityY = 0f
                        pendingMenuToken++
                    }
                )

                SelectionTeardropHandle(
                    handleType = DragHandleType.END,
                    anchorInContainer = Offset(
                        x = fieldOffsetInContainer.x + endRect.left,
                        y = fieldOffsetInContainer.y + endRect.bottom
                    ),
                    anchorHeightPx = (endRect.bottom - endRect.top).coerceAtLeast(16f),
                    containerPosInRoot = containerPosInRoot,
                    onDragStart = { startTextRoot, rawFingerRoot ->
                        longPressAnchorRange = null
                        dragStartFieldPos = latestFieldPos
                        dragStartScrollValue = scrollState.value
                        activeDragHandle = DragHandleType.END
                        dragPointerRootPos = startTextRoot
                        dragFingerRootPos = rawFingerRoot
                        dragVelocityY = 0f
                        lastDragEventNanos = System.nanoTime()
                        textToolbar.hide()
                    },
                    onDragMove = { moveTextRoot, rawFingerRoot ->
                        handleMoveDrag(DragHandleType.END, moveTextRoot, rawFingerRoot)
                    },
                    onDragEnd = {
                        activeDragHandle = null
                        dragVelocityY = 0f
                        pendingMenuToken++
                    }
                )
            }
        }
    }
}

@Composable
private fun SelectionTeardropHandle(
    handleType: DragHandleType,
    anchorInContainer: Offset,
    anchorHeightPx: Float,
    containerPosInRoot: Offset,
    onDragStart: (textRoot: Offset, rawFingerRoot: Offset) -> Unit,
    onDragMove: (textRoot: Offset, rawFingerRoot: Offset) -> Unit,
    onDragEnd: () -> Unit
) {
    val density = LocalDensity.current
    val hitboxWidthDp = 42.dp
    val hitboxHeightDp = 44.dp
    val dropletSizeDp = 20.dp

    val hitboxWidthPx = with(density) { hitboxWidthDp.toPx() }
    val dropletSizePx = with(density) { dropletSizeDp.toPx() }
    val centerOffsetX = (hitboxWidthPx - dropletSizePx) * 0.5f

    // Place Start teardrop pointing up-right to anchor; End teardrop pointing up-left to anchor
    val boxLeftPx = when (handleType) {
        DragHandleType.START -> anchorInContainer.x - (centerOffsetX + dropletSizePx)
        DragHandleType.END -> anchorInContainer.x - centerOffsetX
    }
    val boxTopPx = anchorInContainer.y

    val latestAnchorInContainer by rememberUpdatedState(anchorInContainer)
    val latestContainerPosInRoot by rememberUpdatedState(containerPosInRoot)
    val latestAnchorHeightPx by rememberUpdatedState(anchorHeightPx)
    val latestBoxLeftPx by rememberUpdatedState(boxLeftPx)
    val latestBoxTopPx by rememberUpdatedState(boxTopPx)

    val handleColor = TzColors.AccentStrong
    val handleOutline = TzColors.OnAccent.copy(alpha = 0.28f)

    Box(
        modifier = Modifier
            .zIndex(20f)
            .offset { IntOffset(boxLeftPx.roundToInt(), boxTopPx.roundToInt()) }
            .size(width = hitboxWidthDp, height = hitboxHeightDp)
            .pointerInput(handleType) {
                awaitPointerEventScope {
                    while (true) {
                        val downEvent = awaitPointerEvent(PointerEventPass.Main)
                        val downChange = downEvent.changes.firstOrNull() ?: continue
                        if (downEvent.type != PointerEventType.Press || !downChange.pressed) continue
                        downChange.consume()

                        val pressRoot = latestContainerPosInRoot +
                            Offset(latestBoxLeftPx, latestBoxTopPx) +
                            downChange.position
                        val anchorRoot = latestContainerPosInRoot + Offset(
                            x = latestAnchorInContainer.x,
                            y = latestAnchorInContainer.y - latestAnchorHeightPx * 0.45f
                        )
                        val fingerToTextLineOffset = anchorRoot - pressRoot
                        onDragStart(pressRoot + fingerToTextLineOffset, pressRoot)

                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Main)
                            val change = event.changes.firstOrNull { it.id == downChange.id }
                                ?: event.changes.firstOrNull()
                                ?: break
                            change.consume()

                            if (event.type == PointerEventType.Release || !change.pressed) {
                                onDragEnd()
                                break
                            }

                            val fingerRoot = latestContainerPosInRoot +
                                Offset(latestBoxLeftPx, latestBoxTopPx) +
                                change.position
                            val moveRoot = fingerRoot + fingerToTextLineOffset
                            onDragMove(moveRoot, fingerRoot)
                        }
                    }
                }
            }
    ) {
        val handlePath = remember { Path() }
        Canvas(
            modifier = Modifier
                .offset { IntOffset(centerOffsetX.roundToInt(), 0) }
                .size(dropletSizeDp)
        ) {
            val w = size.width
            val h = size.height
            if (w <= 0f || h <= 0f) return@Canvas
            val r = w * 0.5f
            handlePath.reset()
            when (handleType) {
                DragHandleType.START -> {
                    // Sharp point at top-right (w, 0), rounded circular droplet below
                    handlePath.moveTo(w, 0f)
                    handlePath.lineTo(w, r)
                    handlePath.arcTo(
                        rect = Rect(0f, 0f, w, h),
                        startAngleDegrees = 0f,
                        sweepAngleDegrees = 270f,
                        forceMoveTo = false
                    )
                    handlePath.lineTo(w, 0f)
                    handlePath.close()
                }
                DragHandleType.END -> {
                    // Sharp point at top-left (0, 0), rounded circular droplet below
                    handlePath.moveTo(0f, 0f)
                    handlePath.lineTo(r, 0f)
                    handlePath.arcTo(
                        rect = Rect(0f, 0f, w, h),
                        startAngleDegrees = -90f,
                        sweepAngleDegrees = 270f,
                        forceMoveTo = false
                    )
                    handlePath.lineTo(0f, 0f)
                    handlePath.close()
                }
            }
            drawPath(path = handlePath, color = handleColor)
            drawPath(path = handlePath, color = handleOutline, style = Stroke(width = 1.dp.toPx()))
        }
    }
}

internal object SmartTextSelector {
    private val MATCHING_DELIMITERS = mapOf(
        '"' to '"',
        '\'' to '\'',
        '`' to '`',
        '“' to '”',
        '‘' to '’',
        '(' to ')',
        '[' to ']',
        '{' to '}',
        '<' to '>'
    )

    private fun isCombiningMark(c: Char): Boolean {
        val t = Character.getType(c)
        return t == Character.NON_SPACING_MARK.toInt() ||
            t == Character.COMBINING_SPACING_MARK.toInt() ||
            t == Character.ENCLOSING_MARK.toInt()
    }

    private fun isWordChar(c: Char): Boolean =
        c.isLetterOrDigit() || c == '_' || isCombiningMark(c)

    fun findDoubleTapSelection(text: String, rawOffset: Int): TextRange {
        if (text.isEmpty()) return TextRange.Zero
        var target = rawOffset.coerceIn(0, text.lastIndex)

        if (text[target].isWhitespace() && target > 0 && !text[target - 1].isWhitespace()) {
            target -= 1
        }

        if (text[target].isWhitespace()) {
            if (text[target] == '\n' || text[target] == '\r') {
                return TextRange(target, target)
            }
            var start = target
            while (start > 0 && text[start - 1].isWhitespace() &&
                text[start - 1] != '\n' && text[start - 1] != '\r'
            ) {
                start--
            }
            var end = target + 1
            while (end < text.length && text[end].isWhitespace() &&
                text[end] != '\n' && text[end] != '\r'
            ) {
                end++
            }
            return TextRange(start, end)
        }

        val ch = text[target]
        if (ch !in MATCHING_DELIMITERS.keys && ch !in MATCHING_DELIMITERS.values) {
            var l = target - 1
            while (l >= 0 && !text[l].isWhitespace()) {
                val expectedClose = MATCHING_DELIMITERS[text[l]]
                if (expectedClose != null) {
                    var r = target + 1
                    while (r < text.length && !text[r].isWhitespace()) {
                        if (text[r] == expectedClose) {
                            if (r > l + 1) {
                                return TextRange(l + 1, r)
                            }
                            break
                        }
                        r++
                    }
                    break
                }
                l--
            }
        }

        if (isWordChar(ch)) {
            var start = target
            while (start > 0) {
                val prev = text[start - 1]
                if (isWordChar(prev)) {
                    start--
                } else if ((prev == '\'' || prev == '’') && start >= 2 && isWordChar(text[start - 2])) {
                    start--
                } else {
                    break
                }
            }
            var end = target + 1
            while (end < text.length) {
                val next = text[end]
                if (isWordChar(next)) {
                    end++
                } else if ((next == '\'' || next == '’') && end + 1 < text.length && isWordChar(text[end + 1])) {
                    end++
                } else {
                    break
                }
            }
            return TextRange(start, end)
        }

        if (ch.isLowSurrogate() && target > 0 && text[target - 1].isHighSurrogate()) {
            return TextRange(target - 1, target + 1)
        }
        if (ch.isHighSurrogate() && target + 1 < text.length && text[target + 1].isLowSurrogate()) {
            return TextRange(target, target + 2)
        }

        return TextRange(target, target + 1)
    }
}

internal class SearchHighlightTransformation(
    private val ranges: List<TextMatchRange>,
    private val highlightBg: Color,
    private val highlightText: Color
) : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        if (ranges.isEmpty()) {
            return TransformedText(text, OffsetMapping.Identity)
        }
        val annotated = buildAnnotatedString {
            append(text.text)
            for (r in ranges) {
                val s = r.start.coerceIn(0, text.text.length)
                val e = r.end.coerceIn(0, text.text.length)
                if (e > s) {
                    addStyle(
                        style = SpanStyle(
                            background = highlightBg,
                            color = highlightText
                        ),
                        start = s,
                        end = e
                    )
                }
            }
        }
        return TransformedText(annotated, OffsetMapping.Identity)
    }
}

internal class MarkdownPreviewTransformation(
    private val enabled: Boolean,
    private val normalTextColor: Color,
    private val mutedTextColor: Color,
    private val listNumberColor: Color,
    private val codeSurfaceColor: Color,
    private val searchRanges: List<TextMatchRange>,
    private val highlightBg: Color,
    private val highlightText: Color
) : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val raw = text.text
        if (!enabled && searchRanges.isEmpty()) {
            return TransformedText(text, OffsetMapping.Identity)
        }
        val annotated = buildAnnotatedString {
            append(raw)
            if (enabled && raw.isNotEmpty()) {
                var offset = 0
                val rawLen = raw.length
                while (offset <= rawLen) {
                    val nextBreak = raw.indexOf('\n', offset)
                    val lineEnd = if (nextBreak < 0) rawLen else nextBreak
                    val lineLen = lineEnd - offset
                    if (lineLen > 0) {
                        val line = raw.subSequence(offset, lineEnd)
                        val headingMatch = HEADING_REGEX.matchEntire(line)
                        if (headingMatch != null) {
                            val hashes = headingMatch.groupValues[1]
                            val sizeSp = when (hashes.length) {
                                1 -> 20f
                                2 -> 18f
                                else -> 16.5f
                            }
                            addStyle(
                                SpanStyle(fontWeight = FontWeight.Bold, fontSize = sizeSp.sp, color = normalTextColor),
                                start = offset,
                                end = offset + lineLen
                            )
                            addStyle(
                                SpanStyle(color = mutedTextColor, fontWeight = FontWeight.Medium),
                                start = offset,
                                end = (offset + hashes.length).coerceAtMost(offset + lineLen)
                            )
                        } else {
                            val orderedMatch = ORDERED_LIST_REGEX.matchEntire(line)
                            if (orderedMatch != null) {
                                val indentLen = orderedMatch.groupValues[1].length
                                val numLen = orderedMatch.groupValues[2].length
                                val numStart = offset + indentLen
                                val numEnd = (numStart + numLen).coerceAtMost(offset + lineLen)
                                if (numEnd > numStart) {
                                    addStyle(
                                        SpanStyle(
                                            color = listNumberColor,
                                            fontWeight = FontWeight.SemiBold
                                        ),
                                        start = numStart,
                                        end = numEnd
                                    )
                                }
                            } else {
                                val bulletMatch = BULLET_LIST_REGEX.matchEntire(line)
                                if (bulletMatch != null) {
                                    val indentLen = bulletMatch.groupValues[1].length
                                    val markerLen = bulletMatch.groupValues[2].length
                                    val mStart = offset + indentLen
                                    val mEnd = (mStart + markerLen).coerceAtMost(offset + lineLen)
                                    if (mEnd > mStart) {
                                        addStyle(
                                            SpanStyle(
                                                color = listNumberColor,
                                                fontWeight = FontWeight.Bold
                                            ),
                                            start = mStart,
                                            end = mEnd
                                        )
                                    }
                                } else if (line.trimStart().startsWith("> ")) {
                                    addStyle(
                                        SpanStyle(color = mutedTextColor, fontStyle = FontStyle.Italic),
                                        start = offset,
                                        end = offset + lineLen
                                    )
                                }
                            }
                        }

                        for (m in BOLD_REGEX.findAll(line)) {
                            addStyle(
                                SpanStyle(fontWeight = FontWeight.Bold),
                                start = offset + m.range.first,
                                end = offset + m.range.last + 1
                            )
                        }
                        for (m in ITALIC_REGEX.findAll(line)) {
                            addStyle(
                                SpanStyle(fontStyle = FontStyle.Italic),
                                start = offset + m.range.first,
                                end = offset + m.range.last + 1
                            )
                        }
                        for (m in INLINE_CODE_REGEX.findAll(line)) {
                            addStyle(
                                SpanStyle(
                                    fontFamily = FontFamily.Monospace,
                                    background = codeSurfaceColor
                                ),
                                start = offset + m.range.first,
                                end = offset + m.range.last + 1
                            )
                        }
                    }
                    if (nextBreak < 0) break
                    offset = nextBreak + 1
                }
            }

            for (r in searchRanges) {
                val s = r.start.coerceIn(0, raw.length)
                val e = r.end.coerceIn(0, raw.length)
                if (e > s) {
                    addStyle(
                        style = SpanStyle(
                            background = highlightBg,
                            color = highlightText
                        ),
                        start = s,
                        end = e
                    )
                }
            }
        }
        return TransformedText(annotated, OffsetMapping.Identity)
    }

    companion object {
        private val HEADING_REGEX = Regex("""^(#{1,3})\s+(.+)$""")
        private val ORDERED_LIST_REGEX = Regex("""^(\s*)(\d+[.)])(\s+)(.*)$""")
        private val BULLET_LIST_REGEX = Regex("""^(\s*)([-*•])(\s+)(.*)$""")
        private val BOLD_REGEX = Regex("""\*\*[^*\n]+\*\*""")
        private val ITALIC_REGEX = Regex("""(?<!\*)\*[^*\n]+\*(?!\*)""")
        private val INLINE_CODE_REGEX = Regex("""`[^`\n]+`""")
    }
}

internal object SmartListContinuation {
    private val NUMBERED_ITEM_REGEX = Regex("""^([ \t]*)(\d+)\.(?:[\s\u00A0]+(.*)|)$""")

    fun applyIfEnterInserted(previous: TextFieldValue, incoming: TextFieldValue): TextFieldValue {
        if (!incoming.selection.collapsed) return incoming

        val cursor = incoming.selection.start
        if (cursor <= 0 || cursor > incoming.text.length) return incoming
        if (incoming.text[cursor - 1] != '\n') return incoming

        val selStart = previous.selection.min.coerceIn(0, previous.text.length)
        val selEnd = previous.selection.max.coerceIn(selStart, previous.text.length)
        val afterSlice = previous.text.substring(selEnd)
        val incomingAfter = incoming.text.substring(cursor)

        // Verify this edit actually represents inserting a newline before `cursor`:
        // either an exact single-newline edit, or an IME composing-word commit + newline where trailing text is unchanged
        val expectedLength = previous.text.length - (selEnd - selStart) + 1
        val isExactEnter = incoming.text.length == expectedLength &&
            incoming.selection.start == selStart + 1 &&
            incoming.text.startsWith(previous.text.substring(0, selStart)) &&
            incomingAfter == afterSlice
        val isImeCommitEnter = incoming.text.count { it == '\n' } > previous.text.count { it == '\n' } &&
            incomingAfter == afterSlice

        if (!isExactEnter && !isImeCommitEnter) return incoming

        val newlineIdx = cursor - 1
        val lineStart = if (newlineIdx == 0) {
            0
        } else {
            val prevNewline = incoming.text.lastIndexOf('\n', startIndex = newlineIdx - 1)
            if (prevNewline == -1) 0 else prevNewline + 1
        }
        val completedLine = incoming.text.substring(lineStart, newlineIdx)

        val itemMatch = NUMBERED_ITEM_REGEX.matchEntire(completedLine) ?: return incoming
        val indent = itemMatch.groupValues[1]
        val currentNumber = itemMatch.groupValues[2].toLongOrNull() ?: return incoming
        if (currentNumber < 0L || currentNumber > 99999L) return incoming

        val nextPrefix = "$indent${currentNumber + 1L}. "
        val beforeNewlineInclusive = incoming.text.substring(0, cursor)
        val continuedText = beforeNewlineInclusive + nextPrefix + incomingAfter
        val nextCursor = (beforeNewlineInclusive.length + nextPrefix.length).coerceIn(0, continuedText.length)
        return TextFieldValue(
            text = continuedText,
            selection = TextRange(nextCursor),
            composition = null
        )
    }
}
