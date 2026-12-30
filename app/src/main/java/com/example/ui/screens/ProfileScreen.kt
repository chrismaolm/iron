package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BrightnessMedium
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.SyncStatus
import com.example.i18n.LocalAppStrings
import com.example.ui.components.SettingsGroupCard
import com.example.ui.components.SettingsRow
import com.example.ui.components.bouncyClickable
import com.example.ui.components.jellyOverscroll
import java.io.File
import com.example.ui.theme.AppShapes
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.SettingsIconPalette
import com.example.ui.viewmodel.IronPulseUiState
import java.util.Locale

/**
 * Profile screen strictly following Design Standard 11:
 * - Zero redundant "Profile" / "Settings" title
 * - Open transparent header floating directly on canvas (no card container)
 * - 56dp avatar with optional 1.5dp soft white inner ring (only exception to zero-border rule)
 * - Borderless text-only Sign Out action
 * - Smoothly converges to subtle frosted compact bar on scroll
 * - Android system-style floating island settings groups with dedicated semantic colorful icons
 */
@Composable
fun ProfileScreen(
    state: IronPulseUiState,
    listState: LazyListState,
    scrollToTopTrigger: Int,
    onSignInClick: () -> Unit,
    onSignOutClick: () -> Unit,
    onSyncClick: () -> Unit,
    onOpenThemePicker: () -> Unit,
    onOpenLanguagePicker: () -> Unit,
    onOpenGoalsEditor: () -> Unit,
    onOpenRating: () -> Unit,
    onOpenAssistantSettings: () -> Unit,
    onOpenLlmSettings: () -> Unit,
    onOpenGatewayDiagnostics: () -> Unit,
    onOpenAuditLogs: () -> Unit,
    onAvatarPicked: (Uri) -> Unit = {},
    onOpenAbout: () -> Unit,
) {
    val strings = LocalAppStrings.current
    val isDark = LocalIsDarkTheme.current
    val avatarPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) onAvatarPicked(uri)
    }
    val avatarModel = remember(state.avatarUri) {
        if (state.avatarUri.isNotBlank()) {
            val f = File(state.avatarUri)
            if (f.exists()) f else state.avatarUri
        } else null
    }

    val isScrolled by remember {
        derivedStateOf {
            listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 70
        }
    }
    val compactBarAlpha by animateFloatAsState(
        targetValue = if (isScrolled) 1f else 0f,
        animationSpec = tween(200),
        label = "profileBarAlpha",
    )

    LaunchedEffect(scrollToTopTrigger) {
        if (scrollToTopTrigger > 0) {
            listState.animateScrollToItem(0)
        }
    }

    val session = state.modongSession
    val displayName = if (session.isLoggedIn) {
        session.nickname.ifBlank { session.phone }.ifBlank { strings.guestUser }
    } else {
        strings.guestUser
    }
    val displaySubtitle = if (session.isLoggedIn) {
        session.email.ifBlank { session.phone }.ifBlank { strings.guestSubtitle }
    } else {
        strings.guestSubtitle
    }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp)
                .align(Alignment.TopCenter)
                .jellyOverscroll(),
            contentPadding = PaddingValues(
                top = 12.dp,
                bottom = 112.dp,
                start = 16.dp,
                end = 16.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Open transparent header (NO container card, NO "Profile" title)
            item(key = "open_header", contentType = "header") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 4.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    val avatarRingColor = if (isDark) {
                        Color.White.copy(alpha = 0.22f)
                    } else {
                        Color.White.copy(alpha = 0.90f)
                    }
                    Box(
                        modifier = Modifier
                            .size(58.dp)
                            .bouncyClickable(
                                pressedScale = 0.94f,
                                shape = CircleShape,
                                onClick = {
                                    avatarPicker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                            )
                            .testTag("profile_avatar_picker"),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(56.dp)
                                .align(Alignment.Center)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.surface)
                                .border(1.5.dp, avatarRingColor, CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (avatarModel != null) {
                                AsyncImage(
                                    model = avatarModel,
                                    contentDescription = "点击更换头像",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.Person,
                                    contentDescription = "点击设置头像",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(28.dp),
                                )
                            }
                        }
                        Box(
                            modifier = Modifier
                                .size(20.dp)
                                .align(Alignment.BottomEnd)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary)
                                .border(1.5.dp, MaterialTheme.colorScheme.background, CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CameraAlt,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(11.dp),
                            )
                        }
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Text(
                            text = displayName,
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontSize = 19.sp,
                                fontWeight = FontWeight.SemiBold,
                            ),
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = displaySubtitle,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    if (!session.isLoggedIn) {
                        Box(
                            modifier = Modifier
                                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                .bouncyClickable(
                                    pressedScale = 0.94f,
                                    shape = AppShapes.Pill,
                                    onClick = onSignInClick,
                                )
                                .padding(horizontal = 10.dp)
                                .testTag("profile_sign_in_button"),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = strings.signIn,
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }

            // Group 1: Cloud Sync & Daily Self-Rating & Goals
            item(key = "group_core", contentType = "settings_group") {
                val syncLabel = when {
                    !session.isLoggedIn -> strings.localOnlyLabel
                    state.syncStatus is SyncStatus.Syncing -> strings.syncingLabel
                    state.syncStatus is SyncStatus.Synced || state.lastSyncEpochMs > 0L -> strings.syncedLabel
                    else -> strings.syncNowHint
                }
                SettingsGroupCard {
                    SettingsRow(
                        icon = if (session.isLoggedIn) Icons.Rounded.CloudDone else Icons.Rounded.CloudSync,
                        iconBg = if (isDark) SettingsIconPalette.SyncBgDark else SettingsIconPalette.SyncBgLight,
                        iconFg = if (isDark) SettingsIconPalette.SyncFgDark else SettingsIconPalette.SyncFgLight,
                        title = strings.cloudSync,
                        value = syncLabel,
                        onClick = onSyncClick,
                        modifier = Modifier.testTag("settings_cloud_sync"),
                    )
                    SettingsRow(
                        icon = Icons.Rounded.Star,
                        iconBg = if (isDark) SettingsIconPalette.RatingBgDark else SettingsIconPalette.RatingBgLight,
                        iconFg = if (isDark) SettingsIconPalette.RatingFgDark else SettingsIconPalette.RatingFgLight,
                        title = strings.selfRating,
                        value = state.todayRating?.let { "${it.score}/10" } ?: "--",
                        onClick = onOpenRating,
                        modifier = Modifier.testTag("settings_self_rating"),
                    )
                    SettingsRow(
                        icon = Icons.Rounded.Flag,
                        iconBg = if (isDark) SettingsIconPalette.GoalBgDark else SettingsIconPalette.GoalBgLight,
                        iconFg = if (isDark) SettingsIconPalette.GoalFgDark else SettingsIconPalette.GoalFgLight,
                        title = strings.dailyGoals,
                        value = String.format(Locale.US, "%.1f kg", state.goals.targetWeightKg),
                        onClick = onOpenGoalsEditor,
                        modifier = Modifier.testTag("settings_goals"),
                    )
                }
            }

            // Group 1.5: AI Coach Assistant & dedicated LLM Settings + API Diagnostics
            item(key = "group_assistant", contentType = "settings_group") {
                SettingsGroupCard {
                    SettingsRow(
                        icon = Icons.Rounded.AutoAwesome,
                        iconBg = if (isDark) SettingsIconPalette.CoachBgDark else SettingsIconPalette.CoachBgLight,
                        iconFg = if (isDark) SettingsIconPalette.CoachFgDark else SettingsIconPalette.CoachFgLight,
                        title = "训练助手设置",
                        onClick = onOpenAssistantSettings,
                        modifier = Modifier.testTag("settings_assistant"),
                    )
                    SettingsRow(
                        icon = Icons.Rounded.Tune,
                        iconBg = if (isDark) SettingsIconPalette.CoachBgDark else SettingsIconPalette.CoachBgLight,
                        iconFg = if (isDark) SettingsIconPalette.CoachFgDark else SettingsIconPalette.CoachFgLight,
                        title = "大模型设置",
                        value = if (state.assistant.isDeepSeekKeyConfigured) state.assistantPrefs.llmModel else "待配密钥",
                        onClick = onOpenLlmSettings,
                        modifier = Modifier.testTag("settings_llm"),
                    )
                    SettingsRow(
                        icon = Icons.Rounded.Dns,
                        iconBg = if (isDark) SettingsIconPalette.SyncBgDark else SettingsIconPalette.SyncBgLight,
                        iconFg = if (isDark) SettingsIconPalette.SyncFgDark else SettingsIconPalette.SyncFgLight,
                        title = "API 服务诊断",
                        onClick = onOpenGatewayDiagnostics,
                        modifier = Modifier.testTag("settings_gateway"),
                    )
                    SettingsRow(
                        icon = Icons.Rounded.History,
                        iconBg = if (isDark) SettingsIconPalette.ThemeBgDark else SettingsIconPalette.ThemeBgLight,
                        iconFg = if (isDark) SettingsIconPalette.ThemeFgDark else SettingsIconPalette.ThemeFgLight,
                        title = "助手审计日志",
                        value = "${state.assistant.auditLogs.size}",
                        onClick = onOpenAuditLogs,
                        modifier = Modifier.testTag("settings_audit_logs"),
                    )
                }
            }

            // Group 2: Appearance (Dark Mode) & Language
            item(key = "group_prefs", contentType = "settings_group") {
                SettingsGroupCard {
                    SettingsRow(
                        icon = Icons.Rounded.BrightnessMedium,
                        iconBg = if (isDark) SettingsIconPalette.ThemeBgDark else SettingsIconPalette.ThemeBgLight,
                        iconFg = if (isDark) SettingsIconPalette.ThemeFgDark else SettingsIconPalette.ThemeFgLight,
                        title = strings.appearance,
                        value = strings.themeLabel(state.themeMode),
                        onClick = onOpenThemePicker,
                        modifier = Modifier.testTag("settings_appearance"),
                    )
                    SettingsRow(
                        icon = Icons.Rounded.Language,
                        iconBg = if (isDark) SettingsIconPalette.LanguageBgDark else SettingsIconPalette.LanguageBgLight,
                        iconFg = if (isDark) SettingsIconPalette.LanguageFgDark else SettingsIconPalette.LanguageFgLight,
                        title = strings.language,
                        value = state.language.nativeName,
                        onClick = onOpenLanguagePicker,
                        modifier = Modifier.testTag("settings_language"),
                    )
                }
            }

            // Group 3: About
            item(key = "group_misc", contentType = "settings_group") {
                SettingsGroupCard {
                    SettingsRow(
                        icon = Icons.Rounded.Info,
                        iconBg = if (isDark) SettingsIconPalette.AboutBgDark else SettingsIconPalette.AboutBgLight,
                        iconFg = if (isDark) SettingsIconPalette.AboutFgDark else SettingsIconPalette.AboutFgLight,
                        title = strings.about,
                        value = strings.versionLabel,
                        onClick = onOpenAbout,
                        modifier = Modifier.testTag("settings_about"),
                    )
                }
            }

            // Bottom full-width pill Sign Out button (shown when logged in)
            if (session.isLoggedIn) {
                item(key = "bottom_sign_out", contentType = "sign_out") {
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .clip(AppShapes.Pill)
                            .background(MaterialTheme.colorScheme.errorContainer, AppShapes.Pill)
                            .bouncyClickable(
                                pressedScale = 0.97f,
                                shape = AppShapes.Pill,
                                onClick = onSignOutClick,
                            )
                            .testTag("profile_sign_out_button"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Logout,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = strings.signOut,
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }
        }

        // Converging compact frosted top bar on scroll (transparent when at top)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .graphicsLayer { alpha = compactBarAlpha }
                .background(
                    MaterialTheme.colorScheme.background.copy(alpha = 0.88f)
                )
                .statusBarsPadding()
                .padding(horizontal = 20.dp, vertical = 10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surface),
                    contentAlignment = Alignment.Center,
                ) {
                    if (avatarModel != null) {
                        AsyncImage(
                            model = avatarModel,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Person,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
                Text(
                    text = displayName,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
