package com.rainclass.pro.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.NetworkCheck
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.rainclass.pro.core.ai.AvailableModelsResult
import com.rainclass.pro.core.ai.ConnectivityTestResult
import com.rainclass.pro.core.designsystem.components.RainActionIconButton
import com.rainclass.pro.core.designsystem.components.RainFilterChip
import com.rainclass.pro.core.designsystem.components.RainOutlinedButton
import com.rainclass.pro.core.designsystem.components.RainPrimaryButton
import com.rainclass.pro.core.designsystem.components.RainSurfaceCard
import com.rainclass.pro.core.designsystem.motion.RainPressStyle
import com.rainclass.pro.core.designsystem.shape.ContinuousRoundedCornerShape
import com.rainclass.pro.core.designsystem.components.RainTonalButton
import com.rainclass.pro.core.designsystem.components.safeSurfaceShadowElevation
import com.rainclass.pro.core.designsystem.foundation.RainAccessibility
import com.rainclass.pro.core.designsystem.motion.elasticClickable
import com.rainclass.pro.core.designsystem.theme.LocalRainTokens
import com.rainclass.pro.core.designsystem.theme.RainSystemBarsSync
import com.rainclass.pro.core.designsystem.theme.TabularMonoTextStyle
import com.rainclass.pro.core.model.AiProfile
import com.rainclass.pro.core.model.AiProviderPreset
import com.rainclass.pro.core.model.AiReasoningCapabilities
import com.rainclass.pro.core.model.AiReasoningEffort
import com.rainclass.pro.core.model.formatDefaultModelDisplayName
import kotlinx.coroutines.launch

private val StringMapSaver = listSaver<Map<String, String>, String>(
    save = { map -> map.entries.flatMap { listOf(it.key, it.value) } },
    restore = { flat ->
        val out = LinkedHashMap<String, String>()
        var i = 0
        while (i + 1 < flat.size) {
            out[flat[i]] = flat[i + 1]
            i += 2
        }
        out
    },
)

/**
 * Full-width AI API Profile Editor:
 * - Mounts [RainSystemBarsSync] & [com.rainclass.pro.core.designsystem.components.RainThemeBackdrop]
 *   so Light Mode status bar icons stay crisp and Aura/Paper backdrops remain faithful.
 * - Uses `rememberSaveable` for all fields so screen rotation never loses input.
 * - Progressive disclosure: new configs prioritize Preset -> API Key -> Models upfront while folding
 *   advanced tuning (Base URL, display aliases, vision/tool flags, reasoning effort) under an expandable toggle.
 * - Guards unsaved edits on dismiss and enforces 48dp touch targets on all model removal actions.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AiProfileEditorDialog(
    initialProfile: AiProfile?,
    initialApiKey: String,
    canDelete: Boolean,
    onTestConnection: suspend (AiProfile, String) -> ConnectivityTestResult,
    onFetchModels: suspend (String, String) -> AvailableModelsResult = { _, _ ->
        AvailableModelsResult(false, emptyList(), "当前环境不支持自动查询模型")
    },
    onSave: (AiProfile, String) -> Unit,
    onDelete: ((String) -> Unit)? = null,
    onDismiss: () -> Unit,
) {
    val tokens = LocalRainTokens.current
    val scope = rememberCoroutineScope()

    val isNew = initialProfile == null
    var selectedPresetId by rememberSaveable {
        mutableStateOf(
            if (initialProfile != null) AiProviderPreset.fromId(initialProfile.providerId).id
            else AiProviderPreset.DEEPSEEK.id,
        )
    }
    val selectedPreset = AiProviderPreset.fromId(selectedPresetId)

    val initialNameVal = remember(initialProfile) {
        initialProfile?.name?.replace("（本机直连）", "")?.trim() ?: selectedPreset.displayName
    }
    val initialBaseUrlVal = remember(initialProfile) {
        initialProfile?.baseUrl ?: selectedPreset.defaultBaseUrl
    }
    val initialModelsVal = remember(initialProfile) {
        initialProfile?.configuredModels ?: emptyList()
    }

    var name by rememberSaveable { mutableStateOf(initialNameVal) }
    var baseUrl by rememberSaveable { mutableStateOf(initialBaseUrlVal) }
    var configuredModels by rememberSaveable { mutableStateOf(initialModelsVal) }
    var activeModel by rememberSaveable { mutableStateOf(initialProfile?.effectiveModel ?: "") }
    var modelDisplayNames by rememberSaveable(stateSaver = StringMapSaver) {
        mutableStateOf(initialProfile?.modelDisplayNames ?: emptyMap())
    }
    var modelInput by rememberSaveable { mutableStateOf("") }
    var pendingDisplayName by rememberSaveable { mutableStateOf("") }

    var apiKey by rememberSaveable { mutableStateOf(initialApiKey) }
    var showApiKey by rememberSaveable { mutableStateOf(false) }
    var showApiKeyGuide by remember { mutableStateOf(false) }
    var supportsVision by rememberSaveable {
        mutableStateOf(initialProfile?.supportsVision ?: selectedPreset.defaultSupportsVision)
    }
    var useToolCalling by rememberSaveable {
        mutableStateOf(initialProfile?.useToolCalling ?: selectedPreset.defaultUseTools)
    }
    var reasoningEffortName by rememberSaveable {
        mutableStateOf((initialProfile?.reasoningEffort ?: AiReasoningEffort.AUTO).name)
    }
    val reasoningEffort = remember(reasoningEffortName) {
        runCatching { AiReasoningEffort.valueOf(reasoningEffortName) }.getOrDefault(AiReasoningEffort.AUTO)
    }
    var advancedExpanded by rememberSaveable { mutableStateOf(!isNew) }
    var showDiscardConfirm by remember { mutableStateOf(false) }
    var validationAttempted by remember { mutableStateOf(false) }

    var isFetchingModels by remember { mutableStateOf(false) }
    var fetchNotice by remember { mutableStateOf<Pair<Boolean, String>?>(null) }
    var fetchedPickerModels by remember { mutableStateOf<List<String>?>(null) }
    var modelCapabilities by remember(initialProfile?.id) {
        mutableStateOf(initialProfile?.modelCapabilities.orEmpty())
    }

    var isTesting by remember { mutableStateOf(false) }
    var testResult by remember { mutableStateOf<ConnectivityTestResult?>(null) }

    fun resolvedModelsList(): List<String> {
        val out = LinkedHashSet<String>()
        configuredModels.forEach { m -> m.trim().takeIf { it.isNotEmpty() }?.let { out += it } }
        modelInput.trim().takeIf { it.isNotEmpty() }?.let { out += it }
        return out.toList()
    }

    fun resolvedActiveModel(): String {
        val list = resolvedModelsList()
        return activeModel.trim().takeIf { it in list } ?: list.firstOrNull().orEmpty()
    }

    fun resolvedDisplayNamesMap(): Map<String, String> {
        val validModels = resolvedModelsList().toSet()
        val out = LinkedHashMap<String, String>()
        modelDisplayNames.forEach { (k, v) ->
            val ck = k.trim()
            val cv = v.trim()
            if (ck in validModels && cv.isNotEmpty() && cv != ck) {
                out[ck] = cv
            }
        }
        val typedModel = modelInput.trim()
        val typedAlias = pendingDisplayName.trim()
        if (typedModel.isNotEmpty() && typedAlias.isNotEmpty() && typedAlias != typedModel) {
            out[typedModel] = typedAlias
        }
        return out
    }

    fun addManualModel() {
        val cleaned = modelInput.trim()
        if (cleaned.isEmpty()) return
        val next = (configuredModels + cleaned).distinct()
        configuredModels = next
        activeModel = cleaned
        val alias = pendingDisplayName.trim()
        if (alias.isNotEmpty() && alias != cleaned) {
            modelDisplayNames = modelDisplayNames + (cleaned to alias)
        }
        modelInput = ""
        pendingDisplayName = ""
        testResult = null
    }

    val hasUnsavedChanges = name.trim() != initialNameVal.trim() ||
        baseUrl.trim() != initialBaseUrlVal.trim() ||
        apiKey.trim() != initialApiKey.trim() ||
        resolvedModelsList() != initialModelsVal

    fun requestDismiss() {
        if (hasUnsavedChanges) {
            showDiscardConfirm = true
        } else {
            onDismiss()
        }
    }

    val previewModelForSpec = resolvedActiveModel()
    val reasoningSpec = remember(baseUrl, previewModelForSpec, selectedPreset, modelCapabilities) {
        AiReasoningCapabilities.forChat(
            baseUrl = baseUrl,
            model = previewModelForSpec,
            providerId = selectedPreset.id,
            capabilityMeta = modelCapabilities[previewModelForSpec.trim()],
        )
    }
    val effectiveReasoningEffort = reasoningSpec.resolveEffort(reasoningEffort)

    fun buildCandidate(): AiProfile {
        val allModels = resolvedModelsList()
        val chosen = activeModel.trim().takeIf { it in allModels } ?: allModels.firstOrNull().orEmpty()
        val filteredCaps = modelCapabilities.filterKeys { it in allModels }
        return AiProfile(
            id = initialProfile?.id ?: "prof_${System.currentTimeMillis()}",
            name = name.trim().ifBlank { selectedPreset.displayName },
            baseUrl = baseUrl.trim(),
            model = chosen,
            models = allModels,
            modelDisplayNames = resolvedDisplayNamesMap(),
            modelCapabilities = filteredCaps,
            supportsVision = supportsVision,
            thinkingEnabled = reasoningSpec.isSupported && effectiveReasoningEffort != AiReasoningEffort.OFF,
            hasApiKey = apiKey.trim().isNotEmpty(),
            providerId = selectedPreset.id,
            useToolCalling = useToolCalling,
            reasoningEffort = effectiveReasoningEffort,
            maxTokens = 0,
        )
    }

    if (showApiKeyGuide) {
        ApiKeyGuideDialog(onDismiss = { showApiKeyGuide = false })
    }

    if (showDiscardConfirm) {
        AlertDialog(
            onDismissRequest = { showDiscardConfirm = false },
            shape = ContinuousRoundedCornerShape(tokens.components.dialogRadius),
            title = { Text("放弃未保存的修改？", fontWeight = FontWeight.Bold) },
            text = { Text("你已编辑了模型配置或 API Key，返回后这些更改将不会保存。") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDiscardConfirm = false
                        onDismiss()
                    },
                ) {
                    Text("放弃修改", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDiscardConfirm = false }) {
                    Text("继续编辑")
                }
            },
        )
    }

    fetchedPickerModels?.let { remoteList ->
        ModelMultiSelectDialog(
            availableModels = remoteList,
            initialSelected = configuredModels.toSet(),
            baseUrl = baseUrl,
            providerId = selectedPreset.id,
            onConfirm = { picked ->
                val merged = (configuredModels + picked).distinct()
                configuredModels = merged
                if (activeModel.isBlank() || activeModel !in merged) {
                    activeModel = merged.firstOrNull().orEmpty()
                }
                fetchNotice = true to "已填入 ${picked.size} 个模型（当前共 ${merged.size} 个）"
                fetchedPickerModels = null
            },
            onDismiss = { fetchedPickerModels = null },
        )
    }

    val baseUrlError = validationAttempted && baseUrl.isBlank()
    val apiKeyError = validationAttempted && apiKey.isBlank()
    val modelListError = validationAttempted && resolvedModelsList().isEmpty()

    Dialog(
        onDismissRequest = ::requestDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        RainSystemBarsSync(isDark = tokens.isDark)
        com.rainclass.pro.core.designsystem.components.RainThemeBackdrop(
            modifier = Modifier.fillMaxSize(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .imePadding(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                // 1. Spacious Top App Bar (48dp RainActionIconButton, centered up to 720dp on wide screens)
                Surface(
                    color = tokens.cardSurface,
                    shadowElevation = safeSurfaceShadowElevation(tokens.elevation.card, tokens.cardSurface),
                    border = if (tokens.border.cardWidth > 0.dp && tokens.border.cardColor != Color.Transparent) {
                        BorderStroke(tokens.border.cardWidth, tokens.border.cardColor)
                    } else {
                        null
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Row(
                        modifier = Modifier
                            .widthIn(max = 720.dp)
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        RainActionIconButton(
                            onClick = ::requestDismiss,
                            contentDescription = "返回",
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(tokens.icon.actionIconSize),
                            )
                        }

                        AiVendorIcon(
                            model = previewModelForSpec,
                            baseUrl = baseUrl,
                            providerId = selectedPreset.id,
                            size = 34.dp,
                            showSoftContainer = true,
                        )

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isNew) "新增 AI 模型配置" else "编辑 AI 模型配置",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "本机直连 · 密钥 AES-256 加密存储",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }

                        if (initialProfile != null && canDelete && onDelete != null) {
                            RainActionIconButton(
                                onClick = {
                                    onDelete(initialProfile.id)
                                    onDismiss()
                                },
                                contentDescription = "删除配置",
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(tokens.icon.actionIconSize),
                                )
                            }
                        }
                    }
                    }
                }

                // 2. Centered Scrollable Card Sections (max 720dp on wide screens)
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .widthIn(max = 720.dp)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = tokens.spacing.screenHorizontal, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(tokens.spacing.sectionGap - 2.dp),
                ) {
                    // Section 1: Provider Preset & API Key (Core required fields upfront)
                    RainSurfaceCard(
                        contentPadding = tokens.spacing.cardPadding,
                        tactileExtrusion = false,
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "1. 选择服务商并填入 API Key",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = "单 API Key 支持配置多个模型，选择预设将自动填写官方端点",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                val presetNames = remember { AiProviderPreset.entries.map { it.displayName }.toSet() }
                                AiProviderPreset.entries.forEach { preset ->
                                    RainFilterChip(
                                        selected = selectedPreset == preset,
                                        onClick = {
                                            val wasDefaultName = name.isBlank() || name in presetNames
                                            selectedPresetId = preset.id
                                            if (isNew || wasDefaultName) {
                                                name = preset.displayName
                                            }
                                            if (baseUrl != preset.defaultBaseUrl) modelCapabilities = emptyMap()
                                            baseUrl = preset.defaultBaseUrl
                                            supportsVision = preset.defaultSupportsVision
                                            useToolCalling = preset.defaultUseTools
                                            if (preset == AiProviderPreset.CUSTOM) {
                                                advancedExpanded = true
                                            }
                                            modelInput = ""
                                            pendingDisplayName = ""
                                            fetchNotice = null
                                            testResult = null
                                        },
                                        label = preset.chipLabel,
                                        stableLabelWidth = true,
                                    )
                                }
                            }

                            if (selectedPreset == AiProviderPreset.CUSTOM) {
                                OutlinedTextField(
                                    value = baseUrl,
                                    onValueChange = {
                                        baseUrl = it
                                        modelCapabilities = emptyMap()
                                        testResult = null
                                        fetchNotice = null
                                    },
                                    label = { Text("自定义 Base URL") },
                                    placeholder = { Text("https://api.example.com/v1") },
                                    isError = baseUrlError,
                                    supportingText = if (baseUrlError) {
                                        { Text("请填写兼容 OpenAI 格式的接口地址") }
                                    } else {
                                        null
                                    },
                                    singleLine = true,
                                    shape = ContinuousRoundedCornerShape(tokens.components.inputRadius),
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }

                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                OutlinedTextField(
                                    value = apiKey,
                                    onValueChange = {
                                        apiKey = it
                                        testResult = null
                                        fetchNotice = null
                                    },
                                    label = { Text("API Key") },
                                    placeholder = { Text("sk-...") },
                                    isError = apiKeyError,
                                    supportingText = if (apiKeyError) {
                                        { Text("请先填入该服务商的 API Key") }
                                    } else {
                                        null
                                    },
                                    singleLine = true,
                                    visualTransformation = if (showApiKey) VisualTransformation.None else PasswordVisualTransformation(),
                                    trailingIcon = {
                                        IconButton(
                                            onClick = { showApiKey = !showApiKey },
                                            modifier = Modifier.defaultMinSize(
                                                minWidth = RainAccessibility.MinTouchTarget,
                                                minHeight = RainAccessibility.MinTouchTarget,
                                            ),
                                        ) {
                                            Icon(
                                                imageVector = if (showApiKey) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                                contentDescription = if (showApiKey) "隐藏 Key" else "显示 Key",
                                            )
                                        }
                                    },
                                    shape = ContinuousRoundedCornerShape(tokens.components.inputRadius),
                                    modifier = Modifier.fillMaxWidth(),
                                )

                                Row(
                                    modifier = Modifier
                                        .defaultMinSize(minHeight = RainAccessibility.MinTouchTarget)
                                        .clip(ContinuousRoundedCornerShape(tokens.controlRadius))
                                        .elasticClickable(
                                            pressStyle = RainPressStyle.SCALE_ALPHA,
                                            pressedScale = 0.98f,
                                            onClick = { showApiKeyGuide = true },
                                        )
                                        .padding(horizontal = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.HelpOutline,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Text(
                                        text = "如何获取 API Keys？（附图文指引）",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            }
                        }
                    }

                    // Section 2: Models (Auto-fetch or Manual Entry + 48dp removal targets)
                    RainSurfaceCard(
                        contentPadding = tokens.spacing.cardPadding,
                        tactileExtrusion = false,
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "2. 获取或填写模型 ID",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        text = "填完 API Key 后推荐点「自动获取」一键拉取可用模型",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                RainTonalButton(
                                    text = if (isFetchingModels) "获取中…" else "自动获取",
                                    leadingIcon = Icons.Rounded.AutoAwesome,
                                    loading = isFetchingModels,
                                    enabled = baseUrl.isNotBlank() && apiKey.isNotBlank(),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                    onClick = {
                                        isFetchingModels = true
                                        fetchNotice = null
                                        scope.launch {
                                            val endpoint = baseUrl.trim()
                                            val key = apiKey.trim()
                                            val res = onFetchModels(endpoint, key)
                                            isFetchingModels = false
                                            if (endpoint != baseUrl.trim() || key != apiKey.trim()) return@launch
                                            if (res.ok) {
                                                modelCapabilities = (modelCapabilities - res.models.toSet()) + res.modelCapabilities
                                            }
                                            if (!res.ok || res.models.isEmpty()) {
                                                fetchNotice = false to res.message
                                            } else if (res.models.size <= 10) {
                                                val merged = (configuredModels + res.models).distinct()
                                                configuredModels = merged
                                                if (activeModel.isBlank() || activeModel !in merged) {
                                                    activeModel = merged.firstOrNull().orEmpty()
                                                }
                                                fetchNotice = true to "已自动获取并填入 ${res.models.size} 个可用模型"
                                            } else {
                                                fetchedPickerModels = res.models
                                            }
                                        }
                                    },
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                OutlinedTextField(
                                    value = modelInput,
                                    onValueChange = {
                                        modelInput = it
                                        testResult = null
                                    },
                                    label = { Text("模型 ID（如 deepseek-chat）") },
                                    isError = modelListError,
                                    supportingText = if (modelListError) {
                                        { Text("请至少添加或自动获取 1 个模型 ID") }
                                    } else {
                                        null
                                    },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                    keyboardActions = KeyboardActions(onDone = { addManualModel() }),
                                    shape = ContinuousRoundedCornerShape(tokens.components.inputRadius),
                                    modifier = Modifier.weight(1f),
                                )
                                FilledTonalIconButton(
                                    onClick = { addManualModel() },
                                    enabled = modelInput.isNotBlank(),
                                    modifier = Modifier
                                        .padding(top = 4.dp)
                                        .size(50.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Add,
                                        contentDescription = "添加模型",
                                    )
                                }
                            }

                            fetchNotice?.let { (ok, msg) ->
                                Surface(
                                    shape = ContinuousRoundedCornerShape(tokens.controlRadius),
                                    color = if (ok) tokens.successContainer else MaterialTheme.colorScheme.errorContainer,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text(
                                        text = msg,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (ok) tokens.successContent else MaterialTheme.colorScheme.onErrorContainer,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    )
                                }
                            }

                            // Unified grouped card with edge-to-edge hairline dividers matching Home style
                            if (configuredModels.isNotEmpty()) {
                                Text(
                                    text = "已配置 ${configuredModels.size} 个模型（点按设为默认，右侧移除）：",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                @Suppress("DEPRECATION")
                                val clipboard = LocalClipboardManager.current
                                val dividerColor = tokens.border.dividerColor.takeIf { it != Color.Transparent }
                                    ?: MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (tokens.isDark) 0.45f else 0.55f)
                                val borderColor = tokens.border.subtleColor.takeIf { it != Color.Transparent }
                                    ?: MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (tokens.isDark) 0.40f else 0.50f)
                                Surface(
                                    shape = ContinuousRoundedCornerShape(tokens.cardRadius),
                                    color = tokens.subtleSurface,
                                    border = BorderStroke(0.75.dp, borderColor),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Column(modifier = Modifier.fillMaxWidth()) {
                                        configuredModels.forEachIndexed { idx, mId ->
                                            val isActive = mId == resolvedActiveModel()
                                            val customLabel = modelDisplayNames[mId]?.trim().orEmpty()
                                            val effectiveDisplayLabel = customLabel.ifEmpty { formatDefaultModelDisplayName(mId) }
                                            if (idx > 0) {
                                                HorizontalDivider(
                                                    thickness = tokens.border.dividerThickness,
                                                    color = dividerColor,
                                                )
                                            }
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .background(
                                                        if (isActive) {
                                                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f)
                                                        } else {
                                                            Color.Transparent
                                                        },
                                                    )
                                                    .defaultMinSize(minHeight = RainAccessibility.MinTouchTarget)
                                                    .elasticClickable(
                                                        pressStyle = RainPressStyle.SUBTLE_TINT,
                                                        onClick = {
                                                            activeModel = mId
                                                            testResult = null
                                                        },
                                                    )
                                                    .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            ) {
                                                AiVendorIcon(
                                                    model = mId,
                                                    baseUrl = baseUrl,
                                                    providerId = selectedPreset.id,
                                                    size = 20.dp,
                                                )
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = effectiveDisplayLabel,
                                                        style = MaterialTheme.typography.bodyMedium,
                                                        fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                                                        color = MaterialTheme.colorScheme.onSurface,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                    )
                                                    if (effectiveDisplayLabel != mId) {
                                                        Text(
                                                            text = mId,
                                                            style = MaterialTheme.typography.labelSmall.merge(TabularMonoTextStyle),
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis,
                                                        )
                                                    }
                                                }
                                                if (isActive) {
                                                    Text(
                                                        text = "默认",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontWeight = FontWeight.Bold,
                                                        color = MaterialTheme.colorScheme.primary,
                                                    )
                                                }
                                                IconButton(
                                                    onClick = { clipboard.setText(AnnotatedString(mId)) },
                                                    modifier = Modifier.defaultMinSize(
                                                        minWidth = 40.dp,
                                                        minHeight = RainAccessibility.MinTouchTarget,
                                                    ),
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.ContentCopy,
                                                        contentDescription = "复制模型 ID $mId",
                                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        modifier = Modifier.size(16.dp),
                                                    )
                                                }
                                                IconButton(
                                                    onClick = {
                                                        val next = configuredModels.filterNot { it == mId }
                                                        configuredModels = next
                                                        modelDisplayNames = modelDisplayNames - mId
                                                        if (activeModel == mId) {
                                                            activeModel = next.firstOrNull().orEmpty()
                                                        }
                                                    },
                                                    modifier = Modifier.defaultMinSize(
                                                        minWidth = RainAccessibility.MinTouchTarget,
                                                        minHeight = RainAccessibility.MinTouchTarget,
                                                    ),
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.Close,
                                                        contentDescription = "移除模型 $mId",
                                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        modifier = Modifier.size(18.dp),
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Section 3: Collapsible Advanced Options (Progressive Disclosure for new profiles)
                    RainSurfaceCard(
                        contentPadding = tokens.spacing.cardPadding,
                        tactileExtrusion = false,
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = RainAccessibility.MinTouchTarget)
                                    .clip(ContinuousRoundedCornerShape(tokens.controlRadius))
                                    .elasticClickable(
                                        pressStyle = RainPressStyle.SUBTLE_TINT,
                                        onClick = { advancedExpanded = !advancedExpanded },
                                    ),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Tune,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp),
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "高级选项",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        text = if (advancedExpanded) "点击收起高级选项" else "默认值已适配 ${selectedPreset.displayName}，按需展开调整",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Icon(
                                    imageVector = if (advancedExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                    contentDescription = if (advancedExpanded) "收起高级选项" else "展开高级选项",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }

                            AnimatedVisibility(visible = advancedExpanded) {
                                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))

                                    OutlinedTextField(
                                        value = name,
                                        onValueChange = { name = it },
                                        label = { Text("配置名称") },
                                        placeholder = { Text(selectedPreset.displayName) },
                                        singleLine = true,
                                        shape = ContinuousRoundedCornerShape(tokens.components.inputRadius),
                                        modifier = Modifier.fillMaxWidth(),
                                    )

                                    if (selectedPreset != AiProviderPreset.CUSTOM) {
                                        OutlinedTextField(
                                            value = baseUrl,
                                            onValueChange = {
                                                baseUrl = it
                                                modelCapabilities = emptyMap()
                                                testResult = null
                                                fetchNotice = null
                                            },
                                            label = { Text("Base URL") },
                                            placeholder = { Text("https://api.deepseek.com/v1") },
                                            isError = baseUrlError,
                                            singleLine = true,
                                            shape = ContinuousRoundedCornerShape(tokens.components.inputRadius),
                                            modifier = Modifier.fillMaxWidth(),
                                        )
                                    }

                                    // Dedicated Model Display Name editor
                                    val editingCommittedModel = configuredModels.firstOrNull { it == resolvedActiveModel() }
                                    val displayTargetModel = editingCommittedModel ?: modelInput.trim()
                                    val currentDisplayNameValue = if (editingCommittedModel != null) {
                                        modelDisplayNames[editingCommittedModel].orEmpty()
                                    } else {
                                        pendingDisplayName
                                    }
                                    OutlinedTextField(
                                        value = currentDisplayNameValue,
                                        onValueChange = { nextVal ->
                                            if (editingCommittedModel != null) {
                                                modelDisplayNames = if (nextVal.isBlank()) {
                                                    modelDisplayNames - editingCommittedModel
                                                } else {
                                                    modelDisplayNames + (editingCommittedModel to nextVal)
                                                }
                                            } else {
                                                pendingDisplayName = nextVal
                                            }
                                        },
                                        label = {
                                            Text(
                                                text = if (displayTargetModel.isNotBlank()) {
                                                    "模型显示别名（$displayTargetModel）"
                                                } else {
                                                    "模型显示别名（可选）"
                                                },
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        },
                                        placeholder = {
                                            val autoFormatted = if (displayTargetModel.isNotBlank()) {
                                                formatDefaultModelDisplayName(displayTargetModel)
                                            } else {
                                                ""
                                            }
                                            Text(
                                                text = if (autoFormatted.isNotBlank()) "留空默认显示 $autoFormatted" else "留空则自动格式化显示模型名",
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        },
                                        singleLine = true,
                                        shape = ContinuousRoundedCornerShape(tokens.components.inputRadius),
                                        modifier = Modifier.fillMaxWidth(),
                                    )

                                    if (reasoningSpec.isAdjustable) {
                                        CodexReasoningEffortSlider(
                                            availableLevels = reasoningSpec.availableLevels,
                                            selectedLevel = effectiveReasoningEffort,
                                            familyLabel = reasoningSpec.familyLabel,
                                            onSelectLevel = { reasoningEffortName = it.name },
                                        )
                                    } else {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Text(
                                                text = "思考深度",
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.onSurface,
                                            )
                                            Text(
                                                text = if (reasoningSpec.isSupported) {
                                                    "${effectiveReasoningEffort.label}（固定档位）"
                                                } else {
                                                    reasoningSpec.hint
                                                },
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }

                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("支持看图（多模态 VLM）", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                            Text(
                                                "发前自动压缩 PPT/相册大图至 ≤500 KB",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Switch(checked = supportsVision, onCheckedChange = { supportsVision = it })
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("Answer Engine V2 Tools 调用", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                            Text(
                                                "优先 submit_answer，不支持时自动降级",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Switch(checked = useToolCalling, onCheckedChange = { useToolCalling = it })
                                    }
                                }
                            }
                        }
                    }

                    // Section 4: Connectivity Probe
                    RainSurfaceCard(
                        contentPadding = tokens.spacing.cardPadding,
                        tactileExtrusion = false,
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            RainTonalButton(
                                text = if (isTesting) "正在检测端点连通性与延迟…" else "测试连通性与延迟",
                                leadingIcon = Icons.Rounded.NetworkCheck,
                                loading = isTesting,
                                enabled = baseUrl.isNotBlank() && resolvedModelsList().isNotEmpty() && apiKey.isNotBlank(),
                                onClick = {
                                    isTesting = true
                                    testResult = null
                                    val candidate = buildCandidate()
                                    scope.launch {
                                        testResult = onTestConnection(candidate, apiKey.trim())
                                        isTesting = false
                                    }
                                },
                                modifier = Modifier.fillMaxWidth(),
                            )

                            testResult?.let { res ->
                                Surface(
                                    shape = ContinuousRoundedCornerShape(tokens.controlRadius),
                                    color = if (res.ok) tokens.successContainer else MaterialTheme.colorScheme.errorContainer,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Icon(
                                            imageVector = if (res.ok) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,
                                            contentDescription = null,
                                            tint = if (res.ok) tokens.successContent else MaterialTheme.colorScheme.onErrorContainer,
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Text(
                                            text = res.message,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (res.ok) tokens.successContent else MaterialTheme.colorScheme.onErrorContainer,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))
                }

                // 3. Sticky Bottom Action Bar (theme-respecting elevation & RainPrimaryButton)
                Surface(
                    color = tokens.cardSurface,
                    shadowElevation = safeSurfaceShadowElevation(tokens.elevation.floatingBar, tokens.cardSurface),
                    border = BorderStroke(
                        width = if (tokens.border.cardWidth > 0.dp) tokens.border.cardWidth else 0.75.dp,
                        color = tokens.border.cardColor.takeIf { it != Color.Transparent }
                            ?: MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                    ),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Row(
                        modifier = Modifier
                            .widthIn(max = 720.dp)
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RainOutlinedButton(
                            text = "取消",
                            onClick = ::requestDismiss,
                            modifier = Modifier.weight(0.9f),
                        )
                        RainPrimaryButton(
                            text = "加密保存",
                            leadingIcon = Icons.Rounded.Check,
                            onClick = {
                                validationAttempted = true
                                if (baseUrl.isNotBlank() && resolvedModelsList().isNotEmpty()) {
                                    onSave(buildCandidate(), apiKey.trim())
                                    onDismiss()
                                }
                            },
                            modifier = Modifier.weight(1.4f),
                        )
                    }
                    }
                }
            }
        }
    }
}

@Composable
private fun ModelMultiSelectDialog(
    availableModels: List<String>,
    initialSelected: Set<String>,
    baseUrl: String,
    providerId: String,
    onConfirm: (List<String>) -> Unit,
    onDismiss: () -> Unit,
) {
    val tokens = LocalRainTokens.current
    var query by rememberSaveable { mutableStateOf("") }
    var selected by remember {
        mutableStateOf(
            if (initialSelected.isNotEmpty()) initialSelected
            else availableModels.take(4).toSet(),
        )
    }

    val filtered = remember(availableModels, query) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) availableModels
        else availableModels.filter { m ->
            m.lowercase().contains(q) || formatDefaultModelDisplayName(m).lowercase().contains(q)
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        RainSystemBarsSync(isDark = tokens.isDark)
        Surface(
            shape = ContinuousRoundedCornerShape(tokens.components.dialogRadius),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            modifier = Modifier
                .widthIn(max = 560.dp)
                .fillMaxWidth(0.94f)
                .heightIn(max = 640.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "选择要填入的模型 (${availableModels.size})",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "同一 API Key 可自由勾选多个常用模型",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.defaultMinSize(
                            minWidth = RainAccessibility.MinTouchTarget,
                            minHeight = RainAccessibility.MinTouchTarget,
                        ),
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = "关闭")
                    }
                }

                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("搜索模型 ID…") },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                    },
                    singleLine = true,
                    shape = ContinuousRoundedCornerShape(tokens.components.inputRadius),
                    modifier = Modifier.fillMaxWidth(),
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    TextButton(
                        onClick = { selected = selected + filtered.toSet() },
                        modifier = Modifier.defaultMinSize(minHeight = RainAccessibility.MinTouchTarget),
                    ) {
                        Text("全选当前 (${filtered.size})", style = MaterialTheme.typography.labelMedium)
                    }
                    if (selected.isNotEmpty()) {
                        TextButton(
                            onClick = { selected = emptySet() },
                            modifier = Modifier.defaultMinSize(minHeight = RainAccessibility.MinTouchTarget),
                        ) {
                            Text("清空", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }

                val listDividerColor = tokens.border.dividerColor.takeIf { it != Color.Transparent }
                    ?: MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (tokens.isDark) 0.45f else 0.55f)
                val listBorderColor = tokens.border.subtleColor.takeIf { it != Color.Transparent }
                    ?: MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (tokens.isDark) 0.40f else 0.50f)
                Surface(
                    shape = ContinuousRoundedCornerShape(tokens.cardRadius),
                    color = tokens.subtleSurface,
                    border = BorderStroke(0.75.dp, listBorderColor),
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .heightIn(max = 380.dp),
                ) {
                    LazyColumn(modifier = Modifier.fillMaxWidth()) {
                        itemsIndexed(filtered, key = { _, id -> id }) { idx, modelId ->
                            val isChecked = modelId in selected
                            Column(modifier = Modifier.fillMaxWidth()) {
                                if (idx > 0) {
                                    HorizontalDivider(
                                        thickness = tokens.border.dividerThickness,
                                        color = listDividerColor,
                                    )
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(
                                            if (isChecked) {
                                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.36f)
                                            } else {
                                                Color.Transparent
                                            },
                                        )
                                        .defaultMinSize(minHeight = RainAccessibility.MinTouchTarget)
                                        .elasticClickable(
                                            pressStyle = RainPressStyle.SUBTLE_TINT,
                                            onClick = {
                                                selected = if (isChecked) selected - modelId else selected + modelId
                                            },
                                        )
                                        .padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Checkbox(
                                        checked = isChecked,
                                        onCheckedChange = {
                                            selected = if (isChecked) selected - modelId else selected + modelId
                                        },
                                    )
                                    AiVendorIcon(
                                        model = modelId,
                                        baseUrl = baseUrl,
                                        providerId = providerId,
                                        size = 22.dp,
                                    )
                                    val formattedName = remember(modelId) { formatDefaultModelDisplayName(modelId) }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = formattedName,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = if (isChecked) FontWeight.Bold else FontWeight.Medium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        if (formattedName != modelId) {
                                            Text(
                                                text = modelId,
                                                style = MaterialTheme.typography.labelSmall.merge(TabularMonoTextStyle),
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    RainOutlinedButton(
                        text = "取消",
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f),
                    )
                    RainPrimaryButton(
                        text = "填入已选 (${selected.size})",
                        leadingIcon = Icons.Rounded.Check,
                        enabled = selected.isNotEmpty(),
                        onClick = {
                            val ordered = availableModels.filter { it in selected }
                            onConfirm(ordered)
                        },
                        modifier = Modifier.weight(1.4f),
                    )
                }
            }
        }
    }
}
