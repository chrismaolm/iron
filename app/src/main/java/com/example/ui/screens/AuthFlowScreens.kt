package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MailOutline
import androidx.compose.material.icons.rounded.PersonOutline
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Pin
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.components.jellyOverscroll
import com.example.ui.theme.AppShapes
import com.example.ui.theme.tnum
import kotlinx.coroutines.delay

enum class AuthScreenRoute { NONE, LOGIN, REGISTER, RESET_PASSWORD }

/**
 * Full-screen Phone Auth flow connected strictly to the MODONG REST API (/api/v1/auth).
 * Never calls Firebase signInWithEmailAndPassword() or signInAnonymously().
 */
@Composable
fun AuthFlowHost(
    route: AuthScreenRoute,
    isLoading: Boolean,
    errorText: String?,
    infoText: String?,
    onNavigate: (AuthScreenRoute) -> Unit,
    onClose: () -> Unit,
    onSendCode: (phone: String?, email: String?, purpose: String, onSent: (String?) -> Unit) -> Unit,
    onLoginPassword: (phone: String, password: String) -> Unit,
    onLoginCode: (phone: String, code: String) -> Unit,
    onRegister: (phone: String, email: String, code: String, password: String, nickname: String) -> Unit,
    onResetPassword: (phone: String, code: String, newPassword: String) -> Unit,
) {
    if (route == AuthScreenRoute.NONE) return

    var sharedPhone by rememberSaveable { mutableStateOf("") }
    var countdownSec by rememberSaveable { mutableIntStateOf(0) }

    LaunchedEffect(countdownSec) {
        if (countdownSec > 0) {
            delay(1000L)
            countdownSec--
        }
    }

    BackHandler(enabled = true) {
        if (route == AuthScreenRoute.LOGIN) onClose() else onNavigate(AuthScreenRoute.LOGIN)
    }

    val focusManager = LocalFocusManager.current
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .pointerInput(Unit) { detectTapGestures(onTap = { focusManager.clearFocus() }) }
            .statusBarsPadding()
            .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime)),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 520.dp)
                .align(Alignment.TopCenter)
                .verticalScroll(rememberScrollState())
                .jellyOverscroll()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Minimal back bar
            Row(
                modifier = Modifier.fillMaxWidth().height(48.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = { if (route == AuthScreenRoute.LOGIN) onClose() else onNavigate(AuthScreenRoute.LOGIN) },
                        ),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "返回",
                        tint = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.size(24.dp),
                    )
                }
            }

            AnimatedContent(
                targetState = route,
                transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(140)) },
                label = "authRoute",
            ) { current ->
                when (current) {
                    AuthScreenRoute.LOGIN -> LoginContent(
                        phone = sharedPhone,
                        onPhoneChange = { sharedPhone = it },
                        countdownSec = countdownSec,
                        isLoading = isLoading,
                        errorText = errorText,
                        infoText = infoText,
                        onSendCode = {
                            onSendCode(sharedPhone, null, "login") { _ -> countdownSec = 60 }
                        },
                        onLoginPassword = onLoginPassword,
                        onLoginCode = onLoginCode,
                        onGoRegister = { onNavigate(AuthScreenRoute.REGISTER) },
                        onGoReset = { onNavigate(AuthScreenRoute.RESET_PASSWORD) },
                    )

                    AuthScreenRoute.REGISTER -> RegisterContent(
                        phone = sharedPhone,
                        onPhoneChange = { sharedPhone = it },
                        countdownSec = countdownSec,
                        isLoading = isLoading,
                        errorText = errorText,
                        infoText = infoText,
                        onSendCode = { email ->
                            onSendCode(null, email, "register") { _ -> countdownSec = 60 }
                        },
                        onRegister = onRegister,
                        onGoLogin = { onNavigate(AuthScreenRoute.LOGIN) },
                    )

                    AuthScreenRoute.RESET_PASSWORD -> ResetPasswordContent(
                        phone = sharedPhone,
                        onPhoneChange = { sharedPhone = it },
                        countdownSec = countdownSec,
                        isLoading = isLoading,
                        errorText = errorText,
                        infoText = infoText,
                        onSendCode = {
                            onSendCode(sharedPhone, null, "reset_password") { _ -> countdownSec = 60 }
                        },
                        onResetPassword = onResetPassword,
                    )

                    AuthScreenRoute.NONE -> Unit
                }
            }
        }
    }
}

@Composable
private fun LoginContent(
    phone: String,
    onPhoneChange: (String) -> Unit,
    countdownSec: Int,
    isLoading: Boolean,
    errorText: String?,
    infoText: String?,
    onSendCode: () -> Unit,
    onLoginPassword: (String, String) -> Unit,
    onLoginCode: (String, String) -> Unit,
    onGoRegister: () -> Unit,
    onGoReset: () -> Unit,
) {
    var useCodeMode by rememberSaveable { mutableStateOf(false) }
    var password by rememberSaveable { mutableStateOf("") }
    var code by rememberSaveable { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = "账号登录",
                style = MaterialTheme.typography.headlineLarge,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
                text = "使用手机号登录墨动空间 API",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        // Borderless floating mode switcher
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(AppShapes.Pill)
                .background(MaterialTheme.colorScheme.surface)
                .padding(4.dp),
        ) {
            listOf(false to "密码登录", true to "验证码登录").forEach { (isCode, label) ->
                val selected = useCodeMode == isCode
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                        .clip(AppShapes.Pill)
                        .background(if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = { useCodeMode = isCode },
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                        ),
                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        // Borderless floating island form fields
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(AppShapes.IslandCard)
                .background(MaterialTheme.colorScheme.surface)
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            AuthFieldRow(
                icon = Icons.Rounded.PhoneAndroid,
                value = phone,
                onValueChange = onPhoneChange,
                placeholder = "手机号",
                keyboardType = KeyboardType.Phone,
            )
            if (!useCodeMode) {
                AuthFieldRow(
                    icon = Icons.Rounded.Lock,
                    value = password,
                    onValueChange = { password = it },
                    placeholder = "密码",
                    isPassword = true,
                    passwordVisible = passwordVisible,
                    onTogglePassword = { passwordVisible = !passwordVisible },
                )
            } else {
                AuthFieldRow(
                    icon = Icons.Rounded.Pin,
                    value = code,
                    onValueChange = { if (it.length <= 6) code = it },
                    placeholder = "6 位邮箱验证码",
                    keyboardType = KeyboardType.Number,
                    trailingAction = {
                        SendCodeButton(
                            countdownSec = countdownSec,
                            enabled = phone.length >= 6 && countdownSec == 0 && !isLoading,
                            onClick = onSendCode,
                        )
                    },
                )
            }
        }

        StatusBanners(errorText = errorText, infoText = infoText)

        AuthPrimaryButton(
            label = "登录",
            isLoading = isLoading,
            enabled = phone.isNotBlank() && if (useCodeMode) code.length >= 4 else password.isNotBlank(),
            onClick = {
                if (useCodeMode) onLoginCode(phone, code) else onLoginPassword(phone, password)
            },
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            TextLink(label = "忘记密码？", onClick = onGoReset)
            TextLink(label = "注册新账号", onClick = onGoRegister)
        }
    }
}

@Composable
private fun RegisterContent(
    phone: String,
    onPhoneChange: (String) -> Unit,
    countdownSec: Int,
    isLoading: Boolean,
    errorText: String?,
    infoText: String?,
    onSendCode: (email: String) -> Unit,
    onRegister: (String, String, String, String, String) -> Unit,
    onGoLogin: () -> Unit,
) {
    var email by rememberSaveable { mutableStateOf("") }
    var nickname by rememberSaveable { mutableStateOf("") }
    var code by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var confirmPassword by rememberSaveable { mutableStateOf("") }
    var pwVisible by remember { mutableStateOf(false) }

    val mismatch = confirmPassword.isNotEmpty() && password != confirmPassword
    val weakPassword = password.isNotEmpty() && !isValidModongPassword(password)

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text("注册账号", style = MaterialTheme.typography.headlineLarge, color = MaterialTheme.colorScheme.onBackground)

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(AppShapes.IslandCard)
                .background(MaterialTheme.colorScheme.surface)
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            AuthFieldRow(Icons.Rounded.PhoneAndroid, phone, onPhoneChange, "手机号", KeyboardType.Phone)
            AuthFieldRow(Icons.Rounded.MailOutline, email, { email = it }, "绑定邮箱（接收验证码）", KeyboardType.Email)
            AuthFieldRow(Icons.Rounded.PersonOutline, nickname, { nickname = it }, "昵称（可选）")
            AuthFieldRow(
                icon = Icons.Rounded.Pin,
                value = code,
                onValueChange = { if (it.length <= 6) code = it },
                placeholder = "6 位邮箱验证码",
                keyboardType = KeyboardType.Number,
                trailingAction = {
                    SendCodeButton(
                        countdownSec = countdownSec,
                        enabled = email.contains("@") && countdownSec == 0 && !isLoading,
                        onClick = { onSendCode(email) },
                    )
                },
            )
            AuthFieldRow(
                Icons.Rounded.Lock,
                password,
                { password = it },
                "设置密码（8-64 位，含字母与数字）",
                isPassword = true,
                passwordVisible = pwVisible,
                onTogglePassword = { pwVisible = !pwVisible },
            )
            AuthFieldRow(
                Icons.Rounded.Lock,
                confirmPassword,
                { confirmPassword = it },
                "确认密码",
                isPassword = true,
                passwordVisible = pwVisible,
            )
        }

        StatusBanners(
            errorText = when {
                weakPassword -> "密码需为 8–64 位，且同时包含字母与数字"
                mismatch -> "两次输入的密码不一致"
                else -> errorText
            },
            infoText = infoText,
        )

        AuthPrimaryButton(
            label = "注册并登录",
            isLoading = isLoading,
            enabled = phone.isNotBlank() && email.contains("@") && code.length == 6 && isValidModongPassword(password) && !mismatch,
            onClick = { onRegister(phone, email, code, password, nickname) },
        )

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
            TextLink("已有账号？返回登录", onClick = onGoLogin)
        }
    }
}

@Composable
private fun ResetPasswordContent(
    phone: String,
    onPhoneChange: (String) -> Unit,
    countdownSec: Int,
    isLoading: Boolean,
    errorText: String?,
    infoText: String?,
    onSendCode: () -> Unit,
    onResetPassword: (String, String, String) -> Unit,
) {
    var code by rememberSaveable { mutableStateOf("") }
    var newPassword by rememberSaveable { mutableStateOf("") }
    var confirmPassword by rememberSaveable { mutableStateOf("") }
    var pwVisible by remember { mutableStateOf(false) }

    val mismatch = confirmPassword.isNotEmpty() && newPassword != confirmPassword
    val weakPassword = newPassword.isNotEmpty() && !isValidModongPassword(newPassword)

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text("重置密码", style = MaterialTheme.typography.headlineLarge, color = MaterialTheme.colorScheme.onBackground)

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(AppShapes.IslandCard)
                .background(MaterialTheme.colorScheme.surface)
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            AuthFieldRow(Icons.Rounded.PhoneAndroid, phone, onPhoneChange, "注册手机号", KeyboardType.Phone)
            AuthFieldRow(
                icon = Icons.Rounded.Pin,
                value = code,
                onValueChange = { if (it.length <= 6) code = it },
                placeholder = "6 位邮箱验证码",
                keyboardType = KeyboardType.Number,
                trailingAction = {
                    SendCodeButton(
                        countdownSec = countdownSec,
                        enabled = phone.length >= 6 && countdownSec == 0 && !isLoading,
                        onClick = onSendCode,
                    )
                },
            )
            AuthFieldRow(
                Icons.Rounded.Lock,
                newPassword,
                { newPassword = it },
                "新密码（8-64 位，含字母与数字）",
                isPassword = true,
                passwordVisible = pwVisible,
                onTogglePassword = { pwVisible = !pwVisible },
            )
            AuthFieldRow(
                Icons.Rounded.Lock,
                confirmPassword,
                { confirmPassword = it },
                "确认新密码",
                isPassword = true,
                passwordVisible = pwVisible,
            )
        }

        StatusBanners(
            errorText = when {
                weakPassword -> "密码需为 8–64 位，且同时包含字母与数字"
                mismatch -> "两次输入的密码不一致"
                else -> errorText
            },
            infoText = infoText,
        )

        AuthPrimaryButton(
            label = "确认重置",
            isLoading = isLoading,
            enabled = phone.isNotBlank() && code.length == 6 && isValidModongPassword(newPassword) && !mismatch,
            onClick = { onResetPassword(phone, code, newPassword) },
        )
    }
}

private fun isValidModongPassword(password: String): Boolean =
    password.length in 8..64 && password.any { it.isLetter() } && password.any { it.isDigit() }

@Composable
private fun AuthFieldRow(
    icon: ImageVector,
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    keyboardType: KeyboardType = KeyboardType.Text,
    isPassword: Boolean = false,
    passwordVisible: Boolean = false,
    onTogglePassword: (() -> Unit)? = null,
    trailingAction: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 48.dp)
            .clip(AppShapes.InnerCard)
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(19.dp),
        )
        Box(modifier = Modifier.weight(1f)) {
            if (value.isEmpty()) {
                Text(
                    text = placeholder,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                )
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
                visualTransformation = if (isPassword && !passwordVisible) PasswordVisualTransformation() else VisualTransformation.None,
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (isPassword && onTogglePassword != null) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onTogglePassword,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (passwordVisible) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                    contentDescription = "切换密码可见",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(19.dp),
                )
            }
        }
        trailingAction?.invoke()
    }
}

@Composable
private fun SendCodeButton(
    countdownSec: Int,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .defaultMinSize(minWidth = 76.dp, minHeight = 40.dp)
            .clip(AppShapes.Pill)
            .background(
                if (enabled) MaterialTheme.colorScheme.primaryContainer
                else MaterialTheme.colorScheme.surfaceContainer,
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                enabled = enabled,
                onClick = onClick,
            )
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = if (countdownSec > 0) "${countdownSec}s" else "获取验证码",
            style = MaterialTheme.typography.labelMedium.tnum().copy(fontWeight = FontWeight.SemiBold),
            color = if (enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun StatusBanners(errorText: String?, infoText: String?) {
    if (!errorText.isNullOrBlank()) {
        Text(
            text = errorText,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onErrorContainer,
            modifier = Modifier
                .fillMaxWidth()
                .clip(AppShapes.InnerCard)
                .background(MaterialTheme.colorScheme.errorContainer)
                .padding(horizontal = 12.dp, vertical = 10.dp),
        )
    } else if (!infoText.isNullOrBlank()) {
        Text(
            text = infoText,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier
                .fillMaxWidth()
                .clip(AppShapes.InnerCard)
                .background(MaterialTheme.colorScheme.primaryContainer)
                .padding(horizontal = 12.dp, vertical = 10.dp),
        )
    }
}

@Composable
private fun AuthPrimaryButton(
    label: String,
    isLoading: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp)
            .clip(AppShapes.Pill)
            .background(if (enabled && !isLoading) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                enabled = enabled && !isLoading,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (isLoading) {
            CircularProgressIndicator(
                color = Color.White,
                strokeWidth = 2.dp,
                modifier = Modifier.size(20.dp),
            )
        } else {
            Text(
                text = label,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = Color.White,
            )
        }
    }
}

@Composable
private fun TextLink(label: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .defaultMinSize(minHeight = 48.dp)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            )
            .padding(horizontal = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
            color = MaterialTheme.colorScheme.primary,
        )
    }
}
