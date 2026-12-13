package io.github.samuolis.pill

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt

/** One reversible progress value keeps the surface, indicator, icons and labels in sync. */
internal class PillMinimizeMotion(progress: Float) {
    val scale = 1f - 0.2f * progress
    val inset = 4.dp * scale
    val itemHeight = 56.dp * scale
    val actionGap = lerp(12.dp, 4.dp, progress)
    val labelAlpha = (1f - progress / 0.4f).coerceIn(0f, 1f)
    val offsets = PillStackedOffsets(
        icon = lerp(7.dp, (56.dp * 0.8f - 24.dp) / 2, progress),
        label = 32.dp,
    )
}

class PillNavigationItem(
    val key: String,
    val label: String,
    val icon: @Composable (selected: Boolean) -> Unit,
    val enabled: Boolean = true,
    val badge: (@Composable () -> Unit)? = null,
    val contentDescription: String = label,
) {
    init {
        require(key.isNotBlank()) { "Destination keys cannot be blank" }
        require(label.isNotBlank()) { "Destination labels cannot be blank" }
        require(contentDescription.isNotBlank()) { "Destination descriptions cannot be blank" }
    }
}

internal fun validPillSelection(items: List<PillNavigationItem>, selectedKey: String?) {
    require(items.map { it.key }.distinct().size == items.size) { "Destination keys must be unique" }
    require(selectedKey == null || items.any { it.key == selectedKey }) { "Selected key is not a destination" }
}

@Composable
fun PillNavigationBar(
    items: List<PillNavigationItem>,
    selectedKey: String?,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
    backdrop: PillBackdrop? = null,
    expanded: Boolean = true,
    onExpandRequest: () -> Unit = {},
    scrubEnabled: Boolean = false,
    motionEnabled: Boolean = true,
    style: PillBarStyle = PillBarDefaults.frosted(),
    adjacentAction: (@Composable () -> Unit)? = null,
    itemLayout: PillItemLayout = PillItemLayout.Vertical,
    scrubHapticFeedback: HapticFeedbackType? = HapticFeedbackType.SegmentTick,
) {
    validPillSelection(items, selectedKey)
    if (items.isEmpty()) return
    val direction = LocalLayoutDirection.current
    val fontScale = LocalDensity.current.fontScale
    val rtl = direction == LayoutDirection.Rtl
    val scrub = remember { PillScrubState() }
    val currentOnSelect by rememberUpdatedState(onSelect)
    val currentExpanded by rememberUpdatedState(expanded)
    val currentOnExpandRequest by rememberUpdatedState(onExpandRequest)
    val itemKeys = items.map { it.key to it.enabled }
    LaunchedEffect(selectedKey, itemKeys) { scrub.cancel() }
    val stacked = itemLayout == PillItemLayout.Vertical && fontScale <= 1.3f
    val target = if (stacked && !expanded) 1f else 0f
    val animated by animateFloatAsState(
        targetValue = target,
        animationSpec = if (motionEnabled) spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow,
        ) else snap(),
        label = "pill-minimize",
    )
    val motion = PillMinimizeMotion(if (motionEnabled) animated.coerceIn(0f, 1f) else target)
    Row(
        modifier,
        horizontalArrangement = Arrangement.spacedBy(motion.actionGap, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Scale the measured allocation, including on phones narrower than the 400 dp cap.
        val surface = Modifier.weight(1f, fill = false).layout { measurable, constraints ->
            val expandedWidth = minOf(constraints.maxWidth, 400.dp.roundToPx())
            val width = (expandedWidth * motion.scale).roundToInt().coerceAtLeast(constraints.minWidth)
            val bar = measurable.measure(constraints.copy(minWidth = width, maxWidth = width))
            // Reserve the expanded footprint so scroll clearance stays constant at the list end.
            val height = maxOf(bar.height, minOf(64.dp.roundToPx(), constraints.maxHeight))
            layout(width, height) { bar.placeRelative(0, height - bar.height) }
        }
        PillSurface(surface, backdrop, style) {
            BoxWithConstraints(Modifier.fillMaxWidth().padding(motion.inset)) {
                val contentWidth = maxOf(maxWidth, 48.dp * items.size)
                val overflow = contentWidth > maxWidth
                val slotWidth = contentWidth / items.size
                val density = LocalDensity.current
                val slotPx = with(density) { slotWidth.toPx() }
                val selectedIndex = items.indexOfFirst { it.key == selectedKey }
                // Animate in tab units so resizing never starts a second spring behind the icon.
                val targetSlot = selectedIndex.coerceAtLeast(0).toFloat()
                val indicator = remember { Animatable(targetSlot) }
                fun logicalSlot(physicalX: Int): Float =
                    if (rtl) items.lastIndex - physicalX / slotPx else physicalX / slotPx
                LaunchedEffect(targetSlot, scrub.isScrubbing, motionEnabled, rtl) {
                    if (!scrub.isScrubbing) {
                        scrub.indicatorBounds?.let {
                            indicator.snapTo(logicalSlot(it.offset.x))
                            scrub.clearBounds()
                        }
                        if (motionEnabled) indicator.animateTo(targetSlot, spring())
                        else indicator.snapTo(targetSlot)
                    }
                }
                val indicatorSlot = if (motionEnabled) indicator.value else targetSlot
                val selectedOffsetPx = slotPx * indicatorSlot
                val physicalOffset = if (rtl) slotPx * (items.size - 1) - selectedOffsetPx else selectedOffsetPx
                val selectedBounds = PillIndicatorBounds(
                    IntOffset(physicalOffset.roundToInt(), 0),
                    IntSize(slotPx.roundToInt(), 1),
                )
                fun boundsAt(index: Int): PillIndicatorBounds {
                    val slot = if (rtl) items.lastIndex - index else index
                    return PillIndicatorBounds(IntOffset((slot * slotPx).roundToInt(), 0), selectedBounds.size)
                }
                val targets = remember(itemKeys, slotPx, rtl) {
                    items.mapIndexedNotNull { index, item ->
                        if (item.enabled) PillScrubTarget(item.key, boundsAt(index)) else null
                    }
                }
                val bounds = scrub.indicatorBounds ?: selectedBounds
                val displayedOffset = slotWidth * (scrub.indicatorBounds?.let { logicalSlot(it.offset.x) } ?: indicatorSlot)
                val barHeight = if (stacked) motion.itemHeight else 56.dp * fontScale.coerceAtLeast(1f)
                val canScrub = scrubEnabled && !overflow && targets.isNotEmpty()
                LaunchedEffect(canScrub) { if (!canScrub) scrub.cancel() }
                val gesture = if (canScrub) {
                    Modifier.pillNavigationScrub(
                        key = itemKeys,
                        hapticFeedback = scrubHapticFeedback,
                        onStart = { scrub.begin(bounds, targets) },
                        onMove = { scrub.update(it, targets) != null },
                        onEnd = {
                            val target = scrub.finish()
                            if (target != null) {
                                if (!currentExpanded) currentOnExpandRequest()
                                currentOnSelect(target)
                            }
                        },
                        onCancel = scrub::cancel,
                    )
                } else Modifier
                Box(Modifier.then(if (overflow) Modifier.horizontalScroll(rememberScrollState()) else Modifier)) {
                    Box(gesture.width(contentWidth).heightIn(min = barHeight).selectableGroup()) {
                        if (selectedIndex >= 0 || scrub.isScrubbing) {
                            Box(Modifier.matchParentSize()) {
                                Box(Modifier.offset(x = displayedOffset).width(slotWidth).fillMaxHeight().background(style.selectedColor, style.shape))
                            }
                        }
                        Row(Modifier.fillMaxWidth().then(if (stacked) Modifier.height(barHeight) else Modifier.height(IntrinsicSize.Min))) {
                            items.forEachIndexed { index, item ->
                                key(item.key) {
                                    val selected = item.key == selectedKey
                                    val requester = remember { BringIntoViewRequester() }
                                    LaunchedEffect(overflow, selected) {
                                        if (overflow && selected) {
                                            withFrameNanos { }
                                            requester.bringIntoView()
                                        }
                                    }
                                    val active = (scrub.isScrubbing || selectedIndex >= 0) &&
                                        pillIndicatorCoverage(boundsAt(index), bounds) > 0.5f
                                    PillNavigationItemContent(
                                        layout = itemLayout,
                                        modifier = Modifier.weight(1f).fillMaxHeight()
                                            .sizeIn(minWidth = 48.dp, minHeight = barHeight)
                                            .bringIntoViewRequester(requester)
                                            .clip(style.shape)
                                            .selectable(selected, enabled = item.enabled, role = Role.Tab) {
                                                if (!expanded) onExpandRequest()
                                                onSelect(item.key)
                                            }.clearAndSetSemantics { contentDescription = item.contentDescription }
                                            .alpha(if (item.enabled) 1f else 0.4f),
                                        gap = if (itemLayout == PillItemLayout.Horizontal) 4.dp else 0.dp,
                                        stackedOffsets = if (stacked) motion.offsets else null,
                                        icon = {
                                            Box(Modifier.size(24.dp), contentAlignment = Alignment.Center) {
                                                item.icon(active)
                                                item.badge?.invoke()
                                            }
                                        },
                                        label = {
                                            val placement = if (stacked) Modifier.fillMaxWidth().height(18.dp)
                                                .alpha(motion.labelAlpha) else Modifier
                                            Box(placement, contentAlignment = Alignment.Center) {
                                                androidx.compose.foundation.text.BasicText(
                                                    item.label,
                                                    modifier = if (stacked) Modifier.offset(y = (-1).dp) else Modifier,
                                                    maxLines = if (stacked) 1 else Int.MAX_VALUE,
                                                    style = androidx.compose.ui.text.TextStyle(
                                                        color = if (active) style.selectedContentColor else style.contentColor,
                                                        fontSize = if (stacked) 12.sp else TextUnit.Unspecified,
                                                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                                    ),
                                                )
                                            }
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        adjacentAction?.invoke()
    }
}

@Composable
fun PillToolbar(
    modifier: Modifier = Modifier,
    backdrop: PillBackdrop? = null,
    style: PillBarStyle = PillBarDefaults.frosted(),
    content: @Composable RowScope.() -> Unit,
) {
    PillSurface(modifier, backdrop, style) {
        Row(Modifier.padding(4.dp), verticalAlignment = Alignment.CenterVertically, content = content)
    }
}
