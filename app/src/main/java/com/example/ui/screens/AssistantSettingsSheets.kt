package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.MonitorWeight
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.assistant.AuditLogEntry
import com.example.data.StoredAssistantPrefs
import com.example.data.WeightItem
import com.example.i18n.LocalAppStrings
import com.example.network.ApiHosts
import com.example.network.ApiPaths
import com.example.network.ApiUrl
import com.example.ui.components.FeedbackIconButton
import com.example.ui.components.FeedbackPillButton
import com.example.ui.components.ItemOverflowMenu
import com.example.ui.components.OverflowMenuItem
import com.example.ui.components.bouncyClickable
import com.example.ui.theme.AppShapes
import com.example.ui.theme.tnum
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
private fun sheetFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
    focusedBorderColor = Color.Transparent,
    unfocusedBorderColor = Color.Transparent,
    cursorColor = MaterialTheme.colorScheme.primary,
    focusedTextColor = MaterialTheme.colorScheme.onSurface,
    unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
)

@Composable
fun AssistantSettingsSheetContent(
    prefs: StoredAssistantPrefs,
    isDeepSeekKeyConfigured: Boolean,
    onUpdatePrefs: (StoredAssistantPrefs) -> Unit,
    onOpenAuditLogs: () -> Unit,
    onOpenLlmSettings: () -> Unit,
    onDone: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = "训练助手设置",
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface,
        )

        SettingToggleRow(
            title = "写操作前二次确认",
            subtitle = "新增/删除训练、餐食或目标前展示确认卡",
            checked = prefs.confirmWrites,
            onCheckedChange = { onUpdatePrefs(prefs.copy(confirmWrites = it)) },
        )
        SettingToggleRow(
            title = "允许读取历史记录",
            subtitle = "让助手结合近 7/30/90 天历史给出建议",
            checked = prefs.readHistoryEnabled,
            onCheckedChange = { onUpdatePrefs(prefs.copy(readHistoryEnabled = it)) },
        )
        SettingToggleRow(
            title = "允许联网公开检索",
            subtitle = "仅限只读检索并附带来源链接",
            checked = prefs.webSearchEnabled,
            onCheckedChange = { onUpdatePrefs(prefs.copy(webSearchEnabled = it)) },
        )
        SettingToggleRow(
            title = "允许拉起外部应用",
            subtitle = "仅允许白名单协议且必须手动确认",
            checked = prefs.externalLaunchEnabled,
            onCheckedChange = { onUpdatePrefs(prefs.copy(externalLaunchEnabled = it)) },
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(AppShapes.InnerCard)
                .background(MaterialTheme.colorScheme.surfaceContainerLow)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "上下文记忆条数",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(6, 12, 20).forEach { count ->
                    val selected = prefs.contextWindowMessages == count
                    Box(
                        modifier = Modifier
                            .defaultMinSize(minWidth = 44.dp, minHeight = 36.dp)
                            .clip(AppShapes.Pill)
                            .background(
                                if (selected) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.surfaceContainer,
                            )
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = { onUpdatePrefs(prefs.copy(contextWindowMessages = count)) },
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "$count",
                            style = MaterialTheme.typography.labelMedium.tnum(),
                            color = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FeedbackPillButton(onClick = onOpenLlmSettings, modifier = Modifier.weight(1f)) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = if (isDeepSeekKeyConfigured) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(16.dp),
                )
                Text("大模型设置", style = MaterialTheme.typography.labelLarge)
            }
            FeedbackPillButton(onClick = onOpenAuditLogs, modifier = Modifier.weight(1f)) {
                Text("审计日志", style = MaterialTheme.typography.labelLarge)
            }
        }

        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
            FeedbackPillButton(onClick = onDone, isPrimary = true) {
                Text("完成", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
private fun SettingToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(AppShapes.InnerCard)
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
fun AuditLogsSheetContent(
    logs: List<AuditLogEntry>,
    onClear: () -> Unit,
    onClose: () -> Unit,
) {
    val formatter = remember { SimpleDateFormat("MM/dd HH:mm:ss", Locale.US) }
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "工具调用审计日志",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (logs.isNotEmpty()) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = onClear,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "清空日志", tint = MaterialTheme.colorScheme.error)
                }
            }
        }

        if (logs.isEmpty()) {
            Text(
                text = "暂无工具调用记录。",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 20.dp),
            )
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 320.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(logs, key = { it.id }) { entry ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(AppShapes.InnerCard)
                            .background(MaterialTheme.colorScheme.surfaceContainerLow)
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = "${entry.toolName} · ${entry.scope}",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = entry.status,
                                style = MaterialTheme.typography.labelSmall,
                                color = when (entry.status) {
                                    "SUCCESS" -> MaterialTheme.colorScheme.primary
                                    "BLOCKED" -> MaterialTheme.colorScheme.error
                                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                                },
                            )
                        }
                        Text(
                            text = entry.summary,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = formatter.format(Date(entry.timestampMs)),
                            style = MaterialTheme.typography.labelSmall.tnum().copy(fontSize = 10.5.sp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                        )
                    }
                }
            }
        }

        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
            FeedbackPillButton(onClick = onClose, isPrimary = true) {
                Text("关闭", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

/**
 * Full-screen secondary page for LLM gateway & model configuration.
 * Strictly NO API key text input field here — LLM_API_KEY is injected via AI Studio Secrets panel.
 */
@Composable
fun LlmSettingsScreen(
    llmBaseUrl: String,
    llmModel: String,
    isDeepSeekKeyConfigured: Boolean,
    llmTestStatus: String?,
    isTestingLlm: Boolean,
    onSaveLlmEndpoint: (baseUrl: String, model: String) -> Unit,
    onTestLlmConnection: () -> Unit,
    onClose: () -> Unit,
) {
    BackHandler(onBack = onClose)

    var draftLlmUrl by remember(llmBaseUrl) { mutableStateOf(llmBaseUrl) }
    var draftLlmModel by remember(llmModel) { mutableStateOf(llmModel) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp)
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .navigationBarsPadding(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                FeedbackIconButton(
                    onClick = onClose,
                    contentDescription = "返回",
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = null,
                        modifier = Modifier.size(22.dp),
                    )
                }
                Text(
                    text = "大模型设置",
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onBackground,
                )
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(AppShapes.IslandCard)
                        .background(MaterialTheme.colorScheme.surface, AppShapes.IslandCard)
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp),
                        )
                        Text(
                            text = "OpenAI 兼容网关",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(AppShapes.InnerCard)
                            .background(
                                if (isDeepSeekKeyConfigured) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
                                else MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.6f)
                            )
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = if (isDeepSeekKeyConfigured) Icons.Rounded.CheckCircle else Icons.Rounded.WarningAmber,
                            contentDescription = null,
                            tint = if (isDeepSeekKeyConfigured) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = if (isDeepSeekKeyConfigured) {
                                "已检测到 LLM_API_KEY（来自 Secrets）"
                            } else {
                                "未配置 LLM_API_KEY：请在 AI Studio 的 Secrets 面板填入后重新构建"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = if (isDeepSeekKeyConfigured) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onErrorContainer,
                        )
                    }

                    Text(
                        text = "用于智能助手对话以及新增训练/饮食后自动估算消耗与营养素。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    OutlinedTextField(
                        value = draftLlmUrl,
                        onValueChange = { draftLlmUrl = it },
                        label = { Text("Base URL") },
                        singleLine = true,
                        shape = AppShapes.InputBox,
                        colors = sheetFieldColors(),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = draftLlmModel,
                        onValueChange = { draftLlmModel = it },
                        label = { Text("Model ID") },
                        singleLine = true,
                        shape = AppShapes.InputBox,
                        colors = sheetFieldColors(),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text(
                        text = "实际请求地址：\n${ApiUrl.join(draftLlmUrl, ApiPaths.LLM_CHAT_COMPLETIONS, fallbackBaseUrl = ApiHosts.LLM_API)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    if (!llmTestStatus.isNullOrBlank()) {
                        Text(
                            text = llmTestStatus,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        FeedbackPillButton(
                            onClick = { onSaveLlmEndpoint(draftLlmUrl, draftLlmModel) },
                            modifier = Modifier.weight(1f),
                        ) {
                            Text("保存设置", style = MaterialTheme.typography.labelLarge)
                        }
                        FeedbackPillButton(
                            isPrimary = true,
                            enabled = !isTestingLlm,
                            onClick = {
                                onSaveLlmEndpoint(draftLlmUrl, draftLlmModel)
                                onTestLlmConnection()
                            },
                            modifier = Modifier.weight(1f),
                        ) {
                            if (isTestingLlm) {
                                CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                            } else {
                                Text("测试连通", style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Weight history bottom sheet (replaces inline daily weight list on Stats screen).
 */
@Composable
fun WeightHistorySheetContent(
    weights: List<WeightItem>,
    onAddWeight: () -> Unit,
    onEditWeight: (WeightItem) -> Unit,
    onDeleteWeight: (WeightItem) -> Unit,
    onClose: () -> Unit,
) {
    val strings = LocalAppStrings.current
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "体重历史记录",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
            )
            FeedbackIconButton(
                onClick = onAddWeight,
                contentDescription = strings.logWeight,
                tint = MaterialTheme.colorScheme.primary,
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(22.dp))
            }
        }

        if (weights.isEmpty()) {
            Text(
                text = strings.emptyWeights,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 24.dp),
            )
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 360.dp),
                contentPadding = PaddingValues(vertical = 2.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(weights, key = { it.id }) { item ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(AppShapes.InnerCard)
                            .background(MaterialTheme.colorScheme.surfaceContainerLow, AppShapes.InnerCard)
                            .bouncyClickable(pressedScale = 0.985f, shape = AppShapes.InnerCard, onClick = { onEditWeight(item) })
                            .padding(start = 12.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(AppShapes.IconContainer)
                                .background(MaterialTheme.colorScheme.secondaryContainer),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MonitorWeight,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = String.format(Locale.US, "%.1f %s", item.weightKg, strings.kgUnit) +
                                    (item.bodyFatPercent?.let { String.format(Locale.US, " · %.1f%%", it) } ?: ""),
                                style = MaterialTheme.typography.titleMedium.tnum().copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = if (item.note.isNotBlank()) "${item.dateKey} · ${item.note}" else item.dateKey,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        ItemOverflowMenu(
                            contentDescription = strings.edit,
                            items = listOf(
                                OverflowMenuItem(strings.edit, Icons.Rounded.Edit, onClick = { onEditWeight(item) }),
                                OverflowMenuItem(strings.delete, Icons.Rounded.DeleteOutline, isDanger = true, onClick = { onDeleteWeight(item) }),
                            ),
                        )
                    }
                }
            }
        }

        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
            FeedbackPillButton(onClick = onClose, isPrimary = true) {
                Text("关闭", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

/**
 * Diagnostics sheet for the MODONG REST API backend (SYNC_API_BASE_URL).
 */
@Composable
fun GatewayDiagnosticsSheetContent(
    apiBaseUrl: String,
    apiHealthStatus: String?,
    isCheckingApi: Boolean,
    onSaveApiBaseUrl: (String) -> Unit,
    onCheckApiHealth: () -> Unit,
    onClose: () -> Unit,
) {
    var draftApiUrl by remember(apiBaseUrl) { mutableStateOf(apiBaseUrl) }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = "API 服务诊断",
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface,
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(AppShapes.InnerCard)
                .background(MaterialTheme.colorScheme.surfaceContainerLow)
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Dns,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = "墨动空间 REST API (SYNC_API_BASE_URL)",
                    style = MaterialTheme.typography.titleMedium.copy(fontSize = 14.5.sp),
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            Text(
                text = "默认读取 Secrets 面板的 SYNC_API_BASE_URL（留空保存可恢复默认）",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OutlinedTextField(
                value = draftApiUrl,
                onValueChange = { draftApiUrl = it },
                placeholder = { Text(ApiHosts.SYNC_API) },
                singleLine = true,
                shape = AppShapes.InputBox,
                colors = sheetFieldColors(),
                modifier = Modifier.fillMaxWidth(),
            )
            val normalizedPreview = ApiUrl.normalizeBaseUrl(draftApiUrl, ApiHosts.SYNC_API)
                .removeSuffix("/api/v1")
            Text(
                text = "健康检查：${ApiUrl.join(draftApiUrl, ApiPaths.HEALTH, fallbackBaseUrl = ApiHosts.SYNC_API)}\n在线文档：${normalizedPreview}/api-docs.html",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
            if (!apiHealthStatus.isNullOrBlank()) {
                Text(
                    text = apiHealthStatus,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FeedbackPillButton(onClick = { onSaveApiBaseUrl(draftApiUrl) }) {
                    Text("保存", style = MaterialTheme.typography.labelMedium)
                }
                FeedbackPillButton(
                    enabled = !isCheckingApi,
                    onClick = {
                        onSaveApiBaseUrl(draftApiUrl)
                        onCheckApiHealth()
                    },
                ) {
                    if (isCheckingApi) {
                        CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(14.dp))
                    } else {
                        Text("健康检查 /health", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }

        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
            FeedbackPillButton(onClick = onClose, isPrimary = true) {
                Text("关闭", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}
