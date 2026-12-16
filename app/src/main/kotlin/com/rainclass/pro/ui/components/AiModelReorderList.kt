package com.rainclass.pro.ui.components

import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.animation.core.animateFloatAsState
import com.rainclass.pro.core.designsystem.motion.RainMotion
import com.rainclass.pro.core.designsystem.foundation.LocalRainPerformanceProfile
import com.rainclass.pro.core.designsystem.components.RainIcons
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DragIndicator
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.ui.graphics.Color
import com.rainclass.pro.core.designsystem.motion.RainPressStyle
import com.rainclass.pro.core.designsystem.motion.elasticClickable
import com.rainclass.pro.core.designsystem.shape.ContinuousRoundedCornerShape
import com.rainclass.pro.core.designsystem.shape.continuousSoftShadow
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.rainclass.pro.core.designsystem.components.RainStatusPill
import com.rainclass.pro.core.designsystem.components.safeSurfaceShadowElevation
import com.rainclass.pro.core.designsystem.foundation.RainAccessibility
import com.rainclass.pro.core.designsystem.foundation.RainHapticLevel
import com.rainclass.pro.core.designsystem.foundation.performRainHaptic
import com.rainclass.pro.core.designsystem.theme.LocalRainTokens
import com.rainclass.pro.core.designsystem.theme.TabularMonoTextStyle
import com.rainclass.pro.core.model.AiProfile
import kotlinx.coroutines.isActive

private sealed interface ReorderDragTarget {
    data class Provider(val profileId: String) : ReorderDragTarget
    data class Model(val profileId: String, val modelId: String) : ReorderDragTarget
}

/**
 * Shared provider-and-model list with smooth long-press drag reordering used in both
 * Settings -> AI Models and the AI Companion model selector sheet:
 * - Long-press provider header -> moves entire provider group (keyed by `profile.id`).
 * - Long-press model row -> reorders strictly within its owning provider (keyed by `(profile.id, modelId)`),
 *   never changing API ownership.
 * - Short tap preserves selection / edit; accessibility custom actions expose 上移 / 下移;
 *   display-name collisions disambiguate via provider + raw ID and allow copying raw `modelId`.
 */
@Suppress("DEPRECATION")
@Composable
fun ReorderableAiProviderModelList(
    profiles: List<AiProfile>,
    activeProfileId: String?,
    activeModelId: String?,
    onSelectModel: (profileId: String, modelId: String) -> Unit,
    onReorderProfiles: (List<String>) -> Unit,
    onReorderModels: (profileId: String, orderedModels: List<String>) -> Unit,
    onEditProfile: ((AiProfile) -> Unit)? = null,
    onCopiedModelId: (String) -> Unit = {},
    showEmptyModelProviders: Boolean = false,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    footerContent: (@Composable () -> Unit)? = null,
    listState: LazyListState = rememberLazyListState(),
    modifier: Modifier = Modifier,
) {
    val tokens = LocalRainTokens.current
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val clipboard = LocalClipboardManager.current

    val currentTokens by rememberUpdatedState(tokens)
    val currentHaptic by rememberUpdatedState(haptic)
    val currentOnReorderProfiles by rememberUpdatedState(onReorderProfiles)
    val currentOnReorderModels by rememberUpdatedState(onReorderModels)

    val reduced = LocalRainPerformanceProfile.current.isReducedMotion
    var collapsed by remember { mutableStateOf(emptySet<String>()) }
    var dragTarget by remember { mutableStateOf<ReorderDragTarget?>(null) }
    // A provider's list offset changes when rows above it fold. Anchor the drag to the viewport.
    var providerTop by remember { mutableFloatStateOf(0f) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }
    var workingProfiles by remember { mutableStateOf(profiles) }
    var rollbackSnapshot by remember { mutableStateOf<List<AiProfile>>(profiles) }
    var autoScrollVelocityPxPerSec by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(profiles, dragTarget) {
        if (dragTarget == null) {
            workingProfiles = profiles
        }
    }

    val displayedProfiles = remember(workingProfiles, showEmptyModelProviders) {
        if (showEmptyModelProviders) workingProfiles
        else workingProfiles.filter { it.configuredModels.isNotEmpty() }
    }

    // Detect display-name collisions across all configured (profile, modelId) entries
    val displayNameCounts = remember(displayedProfiles) {
        val counts = HashMap<String, Int>()
        displayedProfiles.forEach { p ->
            p.configuredModels.forEach { mId ->
                val label = p.displayNameForModel(mId)
                counts[label] = (counts[label] ?: 0) + 1
            }
        }
        counts
    }

    val edgeZonePx = with(density) { 54.dp.toPx() }
    val maxAutoScrollPxPerSec = with(density) { 420.dp.toPx() }

    fun updateAutoScrollForItemKey(itemKey: Any) {
        val info = listState.layoutInfo
        val item = info.visibleItemsInfo.firstOrNull { it.key == itemKey }
        if (item == null) {
            autoScrollVelocityPxPerSec = 0f
            return
        }
        val top = if (dragTarget is ReorderDragTarget.Provider) providerTop else item.offset + dragOffsetY
        val draggedCenterY = top + item.size / 2f
        val topDist = draggedCenterY - info.viewportStartOffset
        val bottomDist = info.viewportEndOffset - draggedCenterY
        autoScrollVelocityPxPerSec = when {
            topDist < edgeZonePx && listState.canScrollBackward -> {
                val factor = ((edgeZonePx - topDist) / edgeZonePx).coerceIn(0f, 1f)
                -maxAutoScrollPxPerSec * factor
            }
            bottomDist < edgeZonePx && listState.canScrollForward -> {
                val factor = ((edgeZonePx - bottomDist) / edgeZonePx).coerceIn(0f, 1f)
                maxAutoScrollPxPerSec * factor
            }
            else -> 0f
        }
    }

    fun trySwapModelDuringDrag(profileId: String, modelId: String) {
        val profIdx = workingProfiles.indexOfFirst { it.id == profileId }
        if (profIdx < 0) return
        val prof = workingProfiles[profIdx]
        val models = prof.configuredModels
        val modelIdx = models.indexOf(modelId)
        if (modelIdx < 0 || models.size <= 1) return

        val key = "model_${profileId}::$modelId"
        val visible = listState.layoutInfo.visibleItemsInfo
        val currentInfo = visible.firstOrNull { it.key == key } ?: return
        val draggedCenterY = currentInfo.offset + dragOffsetY + currentInfo.size / 2f

        if (dragOffsetY > 0f && modelIdx < models.lastIndex) {
            val nextId = models[modelIdx + 1]
            val nextInfo = visible.firstOrNull { it.key == "model_${profileId}::$nextId" }
            if (nextInfo != null) {
                val nextMidY = nextInfo.offset + nextInfo.size / 2f
                if (draggedCenterY > nextMidY) {
                    val swapped = models.toMutableList().apply {
                        set(modelIdx, nextId)
                        set(modelIdx + 1, modelId)
                    }
                    workingProfiles = workingProfiles.toMutableList().apply {
                        set(profIdx, prof.copy(models = swapped))
                    }
                    dragOffsetY -= (nextInfo.offset - currentInfo.offset).toFloat()
                    performRainHaptic(currentHaptic, currentTokens, RainHapticLevel.LIGHT)
                }
            }
        } else if (dragOffsetY < 0f && modelIdx > 0) {
            val prevId = models[modelIdx - 1]
            val prevInfo = visible.firstOrNull { it.key == "model_${profileId}::$prevId" }
            if (prevInfo != null) {
                val prevMidY = prevInfo.offset + prevInfo.size / 2f
                if (draggedCenterY < prevMidY) {
                    val swapped = models.toMutableList().apply {
                        set(modelIdx, prevId)
                        set(modelIdx - 1, modelId)
                    }
                    workingProfiles = workingProfiles.toMutableList().apply {
                        set(profIdx, prof.copy(models = swapped))
                    }
                    dragOffsetY += (currentInfo.offset - prevInfo.offset).toFloat()
                    performRainHaptic(currentHaptic, currentTokens, RainHapticLevel.LIGHT)
                }
            }
        }
    }

    fun trySwapProviderDuringDrag(profileId: String) {
        val visibleProfs = workingProfiles.filter { showEmptyModelProviders || it.configuredModels.isNotEmpty() }
        val visIdx = visibleProfs.indexOfFirst { it.id == profileId }
        if (visIdx < 0 || visibleProfs.size <= 1) return

        val visible = listState.layoutInfo.visibleItemsInfo
        val headerInfo = visible.firstOrNull { it.key == "header_$profileId" } ?: return
        val draggedHeaderCenterY = providerTop + headerInfo.size / 2f

        if (providerTop > headerInfo.offset && visIdx < visibleProfs.lastIndex) {
            val nextProf = visibleProfs[visIdx + 1]
            val nextHeaderInfo = visible.firstOrNull { it.key == "header_${nextProf.id}" }
            if (nextHeaderInfo != null) {
                val nextMidY = nextHeaderInfo.offset + nextHeaderInfo.size / 2f
                if (draggedHeaderCenterY > nextMidY) {
                    val fullA = workingProfiles.indexOfFirst { it.id == profileId }
                    val fullB = workingProfiles.indexOfFirst { it.id == nextProf.id }
                    if (fullA >= 0 && fullB >= 0) {
                        workingProfiles = workingProfiles.toMutableList().apply {
                            val moving = removeAt(fullA)
                            val targetIdx = indexOfFirst { it.id == nextProf.id }
                            add(targetIdx + 1, moving)
                        }
                        performRainHaptic(currentHaptic, currentTokens, RainHapticLevel.LIGHT)
                    }
                }
            }
        } else if (providerTop < headerInfo.offset && visIdx > 0) {
            val prevProf = visibleProfs[visIdx - 1]
            val prevHeaderInfo = visible.firstOrNull { it.key == "header_${prevProf.id}" }
            if (prevHeaderInfo != null) {
                val prevMidY = prevHeaderInfo.offset + prevHeaderInfo.size / 2f
                if (draggedHeaderCenterY < prevMidY) {
                    val fullA = workingProfiles.indexOfFirst { it.id == profileId }
                    val fullB = workingProfiles.indexOfFirst { it.id == prevProf.id }
                    if (fullA >= 0 && fullB >= 0) {
                        workingProfiles = workingProfiles.toMutableList().apply {
                            val moving = removeAt(fullA)
                            val targetIdx = indexOfFirst { it.id == prevProf.id }
                            add(targetIdx, moving)
                        }
                        performRainHaptic(currentHaptic, currentTokens, RainHapticLevel.LIGHT)
                    }
                }
            }
        }
    }

    // Smooth edge auto-scroll while dragging near viewport top/bottom
    val needsAutoScroll = kotlin.math.abs(autoScrollVelocityPxPerSec) > 1f
    LaunchedEffect(dragTarget, needsAutoScroll) {
        if (dragTarget == null || !needsAutoScroll) {
            autoScrollVelocityPxPerSec = 0f
            return@LaunchedEffect
        }
        var lastNanos = 0L
        while (isActive && dragTarget != null) {
            val now = withFrameNanos { it }
            val dtSec = if (lastNanos == 0L) 0.016f
            else ((now - lastNanos) / 1_000_000_000f).coerceIn(0.004f, 0.05f)
            lastNanos = now

            val vel = autoScrollVelocityPxPerSec
            if (kotlin.math.abs(vel) > 1f) {
                val scrolled = runCatching { listState.scrollBy(vel * dtSec) }.getOrDefault(0f)
                if (scrolled == 0f) {
                    autoScrollVelocityPxPerSec = 0f
                    break
                } else {
                    when (val active = dragTarget) {
                        is ReorderDragTarget.Model -> trySwapModelDuringDrag(active.profileId, active.modelId)
                        is ReorderDragTarget.Provider -> trySwapProviderDuringDrag(active.profileId)
                        null -> Unit
                    }
                }
            }
        }
    }

    fun moveProviderByOffset(profileId: String, delta: Int): Boolean {
        val idx = workingProfiles.indexOfFirst { it.id == profileId }
        val target = idx + delta
        if (idx < 0 || target !in workingProfiles.indices) return false
        val reordered = workingProfiles.toMutableList().apply {
            val item = removeAt(idx)
            add(target, item)
        }
        workingProfiles = reordered
        currentOnReorderProfiles(reordered.map { it.id })
        return true
    }

    fun moveModelByOffset(profileId: String, modelId: String, delta: Int): Boolean {
        val prof = workingProfiles.firstOrNull { it.id == profileId } ?: return false
        val models = prof.configuredModels
        val idx = models.indexOf(modelId)
        val target = idx + delta
        if (idx < 0 || target !in models.indices) return false
        val reordered = models.toMutableList().apply {
            val item = removeAt(idx)
            add(target, item)
        }
        workingProfiles = workingProfiles.map { if (it.id == profileId) it.copy(models = reordered) else it }
        currentOnReorderModels(profileId, reordered)
        return true
    }

    val dividerColor = tokens.border.dividerColor.takeIf { it != Color.Transparent }
        ?: MaterialTheme.colorScheme.outlineVariant
    val dividerThickness = tokens.border.dividerThickness

    LazyColumn(
        state = listState,
        modifier = modifier.fillMaxWidth(),
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.Top,
    ) {
        displayedProfiles.forEachIndexed { profIndex, profile ->
            val modelList = profile.configuredModels
            val isDraggingThisProvider = (dragTarget as? ReorderDragTarget.Provider)?.profileId == profile.id

            val folded = profile.id in collapsed || dragTarget is ReorderDragTarget.Provider
            item(key = "header_${profile.id}") {
                val providerActions = buildList {
                    if (profIndex > 0) {
                        add(CustomAccessibilityAction("上移供应商 ${profile.name}") { moveProviderByOffset(profile.id, -1) })
                    }
                    if (profIndex < displayedProfiles.lastIndex) {
                        add(CustomAccessibilityAction("下移供应商 ${profile.name}") { moveProviderByOffset(profile.id, +1) })
                    }
                }
                val headerShape = ContinuousRoundedCornerShape(14.dp)
                Surface(
                    shape = headerShape,
                    color = if (isDraggingThisProvider) tokens.cardSurface else Color.Transparent,
                    shadowElevation = 0.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = if (profIndex > 0) 14.dp else 0.dp, bottom = 6.dp)
                        .then(
                            if (isDraggingThisProvider) {
                                Modifier.continuousSoftShadow(shape = headerShape, elevation = 8.dp)
                            } else {
                                if (reduced) Modifier else Modifier.animateItem()
                            },
                        )
                        .zIndex(if (isDraggingThisProvider) 10f else 0f)
                        .graphicsLayer {
                            if (isDraggingThisProvider) {
                                val slot = listState.layoutInfo.visibleItemsInfo
                                    .firstOrNull { it.key == "header_${profile.id}" }
                                translationY = if (slot == null) 0f else providerTop - slot.offset
                            }
                        }
                        .semantics {
                            if (providerActions.isNotEmpty()) {
                                customActions = providerActions
                            }
                        }
                        .pointerInput(profile.id, displayedProfiles.size) {
                            if (displayedProfiles.size <= 1) return@pointerInput
                            detectDragGesturesAfterLongPress(
                                onDragStart = {
                                    rollbackSnapshot = workingProfiles
                                    dragOffsetY = 0f
                                    providerTop = listState.layoutInfo.visibleItemsInfo
                                        .firstOrNull { it.key == "header_${profile.id}" }?.offset?.toFloat() ?: 0f
                                    dragTarget = ReorderDragTarget.Provider(profile.id)
                                    performRainHaptic(currentHaptic, currentTokens, RainHapticLevel.CONFIRM)
                                },
                                onDrag = { change, dragAmount ->
                                    change.consume()
                                    providerTop += dragAmount.y
                                    trySwapProviderDuringDrag(profile.id)
                                    updateAutoScrollForItemKey("header_${profile.id}")
                                },
                                onDragEnd = {
                                    autoScrollVelocityPxPerSec = 0f
                                    dragTarget = null
                                    dragOffsetY = 0f
                                    val finalIds = workingProfiles.map { it.id }
                                    val origIds = rollbackSnapshot.map { it.id }
                                    if (finalIds != origIds) {
                                        currentOnReorderProfiles(finalIds)
                                    }
                                },
                                onDragCancel = {
                                    autoScrollVelocityPxPerSec = 0f
                                    dragTarget = null
                                    dragOffsetY = 0f
                                    workingProfiles = rollbackSnapshot
                                },
                            )
                        },
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 40.dp)
                            .padding(horizontal = 4.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (displayedProfiles.size > 1) {
                            Icon(
                                imageVector = Icons.Rounded.DragIndicator,
                                contentDescription = "长按拖动排序供应商",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                                modifier = Modifier.size(18.dp),
                            )
                        }
                        Text(
                            text = profile.name,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        if (modelList.isNotEmpty()) {
                            val angle by animateFloatAsState(
                                if (folded) -90f else 0f,
                                RainMotion.chevronRotateSpec(reduced),
                                label = "providerChevron",
                            )
                            IconButton(
                                enabled = dragTarget == null,
                                onClick = {
                                    collapsed = if (folded) collapsed - profile.id else collapsed + profile.id
                                },
                                modifier = Modifier.size(RainAccessibility.MinTouchTarget),
                            ) {
                                Icon(
                                    imageVector = RainIcons.Down,
                                    contentDescription = if (folded) "展开 ${profile.name}" else "折叠 ${profile.name}",
                                    modifier = Modifier.size(18.dp).graphicsLayer { rotationZ = angle },
                                )
                            }
                        }
                        if (onEditProfile != null) {
                            RainStatusPill(
                                text = if (profile.hasApiKey) "已配 Key" else "未配 Key",
                                containerColor = if (profile.hasApiKey) tokens.successContainer else tokens.warningContainer,
                                contentColor = if (profile.hasApiKey) tokens.successContent else tokens.warningContent,
                            )
                            IconButton(
                                onClick = { onEditProfile(profile) },
                                modifier = Modifier.size(RainAccessibility.MinTouchTarget),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Edit,
                                    contentDescription = "编辑 ${profile.name}",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        } else {
                            Text(
                                text = if (profile.hasApiKey) "${modelList.size} 个模型" else "未配 Key",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (profile.hasApiKey) tokens.successContent else tokens.warningContent,
                            )
                        }
                    }
                }
            }

            itemsIndexed(
                items = if (folded) emptyList() else modelList,
                key = { _, mId -> "model_${profile.id}::$mId" },
            ) { modelIdx, mId ->
                val isSelected = activeProfileId == profile.id && activeModelId == mId
                val isDraggingThisModel = (dragTarget as? ReorderDragTarget.Model)?.let {
                    it.profileId == profile.id && it.modelId == mId
                } == true

                val displayLabel = profile.displayNameForModel(mId)
                val hasNameCollision = (displayNameCounts[displayLabel] ?: 0) > 1
                val showSubtitle = hasNameCollision || displayLabel != mId
                val subtitleText = if (hasNameCollision) "${profile.name} · $mId" else mId

                val modelActions = buildList {
                    if (modelIdx > 0) {
                        add(CustomAccessibilityAction("上移模型 $displayLabel") { moveModelByOffset(profile.id, mId, -1) })
                    }
                    if (modelIdx < modelList.lastIndex) {
                        add(CustomAccessibilityAction("下移模型 $displayLabel") { moveModelByOffset(profile.id, mId, +1) })
                    }
                }

                val selectedModelColor = lerp(
                    start = tokens.cardSurface,
                    stop = MaterialTheme.colorScheme.primaryContainer.copy(alpha = tokens.cardSurface.alpha),
                    fraction = if (tokens.isDark) 0.42f else 0.52f,
                )
                val rowBg = if (isSelected) selectedModelColor else tokens.cardSurface
                val topRadius = if (modelIdx == 0) tokens.cardRadius else 0.dp
                val bottomRadius = if (modelIdx == modelList.lastIndex) tokens.cardRadius else 0.dp
                val rowShape = ContinuousRoundedCornerShape(
                    topStart = topRadius,
                    topEnd = topRadius,
                    bottomEnd = bottomRadius,
                    bottomStart = bottomRadius,
                )

                Surface(
                    shape = rowShape,
                    color = if (isDraggingThisModel) MaterialTheme.colorScheme.primaryContainer else rowBg,
                    shadowElevation = 0.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(if (isDraggingThisModel || reduced) Modifier else Modifier.animateItem())
                        .zIndex(if (isDraggingThisModel) 10f else 0f)
                        .graphicsLayer {
                            translationY = if (isDraggingThisModel) dragOffsetY else 0f
                        }
                        .semantics {
                            if (modelActions.isNotEmpty()) {
                                customActions = modelActions
                            }
                        }
                        .pointerInput(profile.id, mId, modelList.size) {
                            if (modelList.size <= 1) return@pointerInput
                            detectDragGesturesAfterLongPress(
                                onDragStart = {
                                    rollbackSnapshot = workingProfiles
                                    dragOffsetY = 0f
                                    dragTarget = ReorderDragTarget.Model(profile.id, mId)
                                    performRainHaptic(currentHaptic, currentTokens, RainHapticLevel.CONFIRM)
                                },
                                onDrag = { change, dragAmount ->
                                    change.consume()
                                    dragOffsetY += dragAmount.y
                                    trySwapModelDuringDrag(profile.id, mId)
                                    updateAutoScrollForItemKey("model_${profile.id}::$mId")
                                },
                                onDragEnd = {
                                    autoScrollVelocityPxPerSec = 0f
                                    dragTarget = null
                                    dragOffsetY = 0f
                                    val updatedList = workingProfiles
                                        .firstOrNull { it.id == profile.id }
                                        ?.configuredModels
                                        .orEmpty()
                                    val origList = rollbackSnapshot
                                        .firstOrNull { it.id == profile.id }
                                        ?.configuredModels
                                        .orEmpty()
                                    if (updatedList != origList && updatedList.isNotEmpty()) {
                                        currentOnReorderModels(profile.id, updatedList)
                                    }
                                },
                                onDragCancel = {
                                    autoScrollVelocityPxPerSec = 0f
                                    dragTarget = null
                                    dragOffsetY = 0f
                                    workingProfiles = rollbackSnapshot
                                },
                            )
                        },
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        if (modelIdx > 0) {
                            HorizontalDivider(thickness = dividerThickness, color = dividerColor)
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 54.dp)
                                .elasticClickable(
                                    pressStyle = RainPressStyle.SUBTLE_TINT,
                                    onClick = { onSelectModel(profile.id, mId) },
                                )
                                .padding(start = 14.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                        AiVendorIcon(
                            model = mId,
                            baseUrl = profile.baseUrl,
                            providerId = profile.providerId,
                            size = 22.dp,
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = displayLabel,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (showSubtitle) {
                                Text(
                                    text = subtitleText,
                                    style = MaterialTheme.typography.labelSmall.merge(TabularMonoTextStyle),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        IconButton(
                            onClick = {
                                clipboard.setText(AnnotatedString(mId))
                                onCopiedModelId("已复制模型 ID：$mId")
                            },
                            modifier = Modifier.size(40.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ContentCopy,
                                contentDescription = "复制模型 ID $mId",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                                modifier = Modifier.size(16.dp),
                            )
                        }
                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = "当前选中",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                        }
                    }
                }
            }
        }

        if (footerContent != null) {
            item(key = "reorder_footer") {
                footerContent()
            }
        }
    }
}
