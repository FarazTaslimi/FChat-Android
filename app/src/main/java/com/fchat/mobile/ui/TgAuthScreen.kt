package com.fchat.mobile.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fchat.mobile.R
import com.fchat.mobile.data.FcApi
import com.fchat.mobile.data.FcException
import com.fchat.mobile.data.FcUser
import com.fchat.mobile.data.resetPasswordStart
import com.fchat.mobile.data.resetPasswordVerify
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private enum class TgAuthStep { Welcome, Email, Code, Name, ResetEmail, ResetVerify }
private val TgEmailRegex = Regex("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")

@Composable
fun TgAuthFlow(
    initialEmail: String,
    lang: String,
    dark: Boolean,
    onToggleLang: () -> Unit,
    onToggleDark: () -> Unit,
    onCancelAddAccount: (() -> Unit)? = null,
    onAuthenticated: (token: String, email: String, user: FcUser) -> Unit,
) {
    val tg = LocalTg.current
    val font = LocalTgFont.current
    val t = remember(lang) { strings(lang) }
    val scope = rememberCoroutineScope()

    var step by remember { mutableStateOf(if (onCancelAddAccount != null) TgAuthStep.Email else TgAuthStep.Welcome) }
    var email by remember { mutableStateOf(initialEmail) }
    var password by remember { mutableStateOf("") }
    var passwordNeeded by remember { mutableStateOf(false) }
    var code by remember { mutableStateOf("") }
    var delivery by remember { mutableStateOf("email") }
    var displayName by remember { mutableStateOf("") }
    var newPassword by remember { mutableStateOf("") }
    var pendingToken by remember { mutableStateOf<String?>(null) }
    var pendingUser by remember { mutableStateOf<FcUser?>(null) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var info by remember { mutableStateOf<String?>(null) }
    var cooldown by remember { mutableIntStateOf(0) }

    LaunchedEffect(cooldown) {
        if (cooldown > 0) {
            delay(1000)
            cooldown -= 1
        }
    }

    fun mapAuthError(e: FcException): String = when (e.code) {
        "email_code_password_required" -> { passwordNeeded = true; t.needPassword }
        "password_incorrect" -> { passwordNeeded = true; t.wrongPassword }
        "code_cooldown" -> t.waitSeconds.replace("%d", (e.retryAfter ?: 60).toString())
        "too_many_codes" -> t.tooManyCodes
        "email_send_failed" -> t.emailFailed
        "rate_limited" -> t.rateLimited
        "network" -> t.networkError
        "api_key_required", "client_not_allowed", "api_not_configured" ->
            "API key missing or rejected. Set FCHAT_API_KEY in AI Studio Secrets."
        else -> e.serverMessage.ifBlank { t.genericError }
    }

    fun submitEmail(forceEmail: Boolean = false) {
        val clean = email.trim()
        if (!TgEmailRegex.matches(clean)) { error = t.invalidEmail; return }
        if (busy) return
        busy = true; error = null; info = null
        scope.launch {
            try {
                val res = if (step == TgAuthStep.Code) {
                    FcApi.resend(clean, if (forceEmail) "email" else null, password.takeIf { passwordNeeded && it.isNotEmpty() })
                } else {
                    FcApi.start(clean, if (forceEmail) "email" else null, password.takeIf { passwordNeeded && it.isNotEmpty() })
                }
                delivery = res.deliveredTo
                cooldown = 60
                if (res.devCode != null) {
                    info = "Dev code: ${res.devCode}"
                }
                step = TgAuthStep.Code
            } catch (e: FcException) {
                error = mapAuthError(e)
            } finally {
                busy = false
            }
        }
    }

    fun submitCode() {
        val cleanCode = code.filter { it.isDigit() }
        if (cleanCode.length != 6) { error = t.sixDigits; return }
        if (busy) return
        busy = true; error = null
        scope.launch {
            try {
                val res = FcApi.verify(email.trim(), cleanCode)
                if (res.user.displayName.isNullOrBlank()) {
                    pendingToken = res.token
                    pendingUser = res.user
                    step = TgAuthStep.Name
                } else {
                    onAuthenticated(res.token, email.trim(), res.user)
                }
            } catch (e: FcException) {
                error = mapAuthError(e)
            } finally {
                busy = false
            }
        }
    }

    fun submitName() {
        val clean = displayName.trim()
        if (clean.length < 2) { error = t.nameTooShort; return }
        val tok = pendingToken ?: return
        if (busy) return
        busy = true; error = null
        scope.launch {
            try {
                val updated = FcApi.setDisplayName(tok, clean)
                onAuthenticated(tok, email.trim(), updated)
            } catch (e: FcException) {
                error = mapAuthError(e)
            } finally {
                busy = false
            }
        }
    }

    fun submitResetStart() {
        val clean = email.trim()
        if (!TgEmailRegex.matches(clean)) { error = t.invalidEmail; return }
        if (busy) return
        busy = true; error = null; info = null
        scope.launch {
            try {
                FcApi.resetPasswordStart(clean)
                info = "If this account has a password, we emailed a 6-digit reset code."
                step = TgAuthStep.ResetVerify
            } catch (e: FcException) {
                error = mapAuthError(e)
            } finally {
                busy = false
            }
        }
    }

    fun submitResetVerify() {
        val cleanCode = code.filter { it.isDigit() }
        if (cleanCode.length != 6) { error = t.sixDigits; return }
        if (newPassword.trim().length < 8) { error = "Password must be at least 8 characters."; return }
        if (busy) return
        busy = true; error = null
        scope.launch {
            try {
                FcApi.resetPasswordVerify(email.trim(), cleanCode, newPassword)
                password = ""
                newPassword = ""
                code = ""
                info = "Password updated. Sign in with your email code."
                step = TgAuthStep.Email
            } catch (e: FcException) {
                error = mapAuthError(e)
            } finally {
                busy = false
            }
        }
    }

    BackHandler(enabled = step != TgAuthStep.Welcome || onCancelAddAccount != null) {
        when {
            step == TgAuthStep.Code -> { step = TgAuthStep.Email; error = null }
            step == TgAuthStep.Name -> { step = TgAuthStep.Email; error = null }
            step == TgAuthStep.ResetEmail -> { step = TgAuthStep.Email; error = null }
            step == TgAuthStep.ResetVerify -> { step = TgAuthStep.ResetEmail; error = null }
            step == TgAuthStep.Email && onCancelAddAccount != null -> onCancelAddAccount()
            step == TgAuthStep.Email -> { step = TgAuthStep.Welcome; error = null }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(tg.bg)
            .systemBarsPadding()
            .imePadding(),
    ) {
        // Minimal Telegram-style top controls
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            if (step != TgAuthStep.Welcome || onCancelAddAccount != null) {
                IconButton(onClick = {
                    when {
                        step == TgAuthStep.Code -> step = TgAuthStep.Email
                        step == TgAuthStep.ResetEmail -> step = TgAuthStep.Email
                        step == TgAuthStep.ResetVerify -> step = TgAuthStep.ResetEmail
                        step == TgAuthStep.Email && onCancelAddAccount != null -> onCancelAddAccount()
                        else -> step = TgAuthStep.Welcome
                    }
                    error = null
                }) {
                    Image(
                        painter = painterResource(R.drawable.ic_chevron_left),
                        contentDescription = t.back,
                        colorFilter = ColorFilter.tint(tg.textSecondary),
                        modifier = Modifier.size(24.dp),
                    )
                }
            } else {
                Spacer(Modifier.size(48.dp))
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = if (lang == "fa") "EN" else "فارسی",
                    color = tg.accent,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp,
                    fontFamily = font,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onToggleLang() }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                )
                IconButton(onClick = onToggleDark) {
                    Image(
                        painter = painterResource(if (dark) R.drawable.ic_sun else R.drawable.ic_moon),
                        contentDescription = "Toggle theme",
                        colorFilter = ColorFilter.tint(tg.textSecondary),
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
        }

        AnimatedContent(
            targetState = step,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            modifier = Modifier.weight(1f).fillMaxWidth(),
            label = "auth_step",
        ) { current ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = if (current == TgAuthStep.Welcome) Arrangement.Center else Arrangement.Top,
            ) {
                Column(
                    modifier = Modifier.widthIn(max = 420.dp).fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    when (current) {
                        TgAuthStep.Welcome -> {
                            val pulse by animateFloatAsState(
                                targetValue = 1f,
                                animationSpec = spring(stiffness = Spring.StiffnessLow),
                                label = "logo",
                            )
                            Box(
                                modifier = Modifier
                                    .size(124.dp)
                                    .scale(pulse)
                                    .clip(CircleShape)
                                    .background(
                                        Brush.linearGradient(listOf(Color(0xFF37AEE2), Color(0xFF1E96C8))),
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                Image(
                                    painter = painterResource(R.drawable.ic_send),
                                    contentDescription = "FChat Logo",
                                    colorFilter = ColorFilter.tint(Color.White),
                                    modifier = Modifier.size(56.dp),
                                )
                            }
                            Spacer(Modifier.height(28.dp))
                            Text(
                                text = "FChat",
                                color = tg.text,
                                fontSize = 30.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = font,
                            )
                            Spacer(Modifier.height(10.dp))
                            Text(
                                text = "The fast, clean and secure messaging app.\nEmail-only sign-in — no phone number needed.",
                                color = tg.textSecondary,
                                fontSize = 15.sp,
                                lineHeight = 22.sp,
                                textAlign = TextAlign.Center,
                                fontFamily = font,
                            )
                            Spacer(Modifier.height(36.dp))
                            TgPrimaryButton(
                                text = "Start Messaging",
                                busy = false,
                                modifier = Modifier.testTag("start_messaging_btn"),
                                onClick = { step = TgAuthStep.Email },
                            )
                        }

                        TgAuthStep.Email -> {
                            Spacer(Modifier.height(16.dp))
                            Text(
                                text = "Your Email",
                                color = tg.text,
                                fontSize = 24.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = font,
                            )
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = "We will send a 6-digit login code to your inbox or active FChat device.",
                                color = tg.textSecondary,
                                fontSize = 14.sp,
                                textAlign = TextAlign.Center,
                                lineHeight = 20.sp,
                                fontFamily = font,
                            )
                            Spacer(Modifier.height(28.dp))
                            TgOutlinedField(
                                value = email,
                                onValueChange = { email = it; error = null },
                                label = t.emailLabel,
                                placeholder = "you@example.com",
                                keyboardType = KeyboardType.Email,
                                imeAction = if (passwordNeeded) ImeAction.Next else ImeAction.Done,
                                onDone = { if (!passwordNeeded) submitEmail() },
                                modifier = Modifier.testTag("email_input"),
                            )
                            if (passwordNeeded) {
                                Spacer(Modifier.height(14.dp))
                                TgOutlinedField(
                                    value = password,
                                    onValueChange = { password = it; error = null },
                                    label = t.passwordLabel,
                                    placeholder = "Account password",
                                    isPassword = true,
                                    imeAction = ImeAction.Done,
                                    onDone = { submitEmail() },
                                )
                            }
                            AuthMessages(error, info)
                            Spacer(Modifier.height(24.dp))
                            TgPrimaryButton(
                                text = t.continueLabel,
                                busy = busy,
                                modifier = Modifier.testTag("email_continue_btn"),
                                onClick = { submitEmail() },
                            )
                            Spacer(Modifier.height(14.dp))
                            Text(
                                text = "Forgot password?",
                                color = tg.accent,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                                fontFamily = font,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { step = TgAuthStep.ResetEmail; error = null; info = null }
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                            )
                        }

                        TgAuthStep.Code -> {
                            Spacer(Modifier.height(16.dp))
                            Box(
                                modifier = Modifier
                                    .size(72.dp)
                                    .clip(CircleShape)
                                    .background(tg.accentSoft),
                                contentAlignment = Alignment.Center,
                            ) {
                                Image(
                                    painter = painterResource(if (delivery == "session") R.drawable.ic_chat_bubble else R.drawable.ic_mail),
                                    contentDescription = null,
                                    colorFilter = ColorFilter.tint(tg.accent),
                                    modifier = Modifier.size(34.dp),
                                )
                            }
                            Spacer(Modifier.height(18.dp))
                            Text(
                                text = if (delivery == "session") "Check your FChat app" else t.codeTitle,
                                color = tg.text,
                                fontSize = 22.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = font,
                            )
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = if (delivery == "session") t.codeSentSession else t.codeSentEmail.replace("%s", email.trim()),
                                color = tg.textSecondary,
                                fontSize = 14.sp,
                                textAlign = TextAlign.Center,
                                fontFamily = font,
                            )
                            Spacer(Modifier.height(28.dp))
                            TgOtpBoxes(
                                value = code,
                                onValueChange = { next ->
                                    val digits = next.filter { it.isDigit() }.take(6)
                                    code = digits
                                    error = null
                                    if (digits.length == 6) submitCode()
                                },
                                modifier = Modifier.testTag("otp_input"),
                            )
                            AuthMessages(error, info)
                            Spacer(Modifier.height(24.dp))
                            TgPrimaryButton(
                                text = t.verifyBtn,
                                busy = busy,
                                modifier = Modifier.testTag("verify_btn"),
                                onClick = { submitCode() },
                            )
                            Spacer(Modifier.height(14.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                                Text(
                                    text = if (cooldown > 0) t.resendIn.replace("%d", cooldown.toString()) else t.resend,
                                    color = if (cooldown > 0) tg.textHint else tg.accent,
                                    fontSize = 14.sp,
                                    fontFamily = font,
                                    modifier = Modifier
                                        .clickable(enabled = cooldown == 0 && !busy) { submitEmail(false) }
                                        .padding(8.dp),
                                )
                                if (delivery == "session") {
                                    Text(
                                        text = t.sendEmail,
                                        color = if (cooldown > 0) tg.textHint else tg.accent,
                                        fontSize = 14.sp,
                                        fontFamily = font,
                                        modifier = Modifier
                                            .clickable(enabled = cooldown == 0 && !busy) { submitEmail(true) }
                                            .padding(8.dp),
                                    )
                                }
                            }
                        }

                        TgAuthStep.Name -> {
                            Spacer(Modifier.height(16.dp))
                            Text(
                                text = "Profile Info",
                                color = tg.text,
                                fontSize = 24.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = font,
                            )
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = t.nameSub,
                                color = tg.textSecondary,
                                fontSize = 14.sp,
                                fontFamily = font,
                            )
                            Spacer(Modifier.height(28.dp))
                            TgOutlinedField(
                                value = displayName,
                                onValueChange = { displayName = it; error = null },
                                label = t.nameLabel,
                                placeholder = "Ali Rezaei",
                                imeAction = ImeAction.Done,
                                onDone = { submitName() },
                                modifier = Modifier.testTag("display_name_input"),
                            )
                            AuthMessages(error, info)
                            Spacer(Modifier.height(24.dp))
                            TgPrimaryButton(
                                text = t.continueLabel,
                                busy = busy,
                                onClick = { submitName() },
                            )
                        }

                        TgAuthStep.ResetEmail -> {
                            Spacer(Modifier.height(16.dp))
                            Text(
                                text = "Reset Password",
                                color = tg.text,
                                fontSize = 24.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = font,
                            )
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = "Enter your email to receive a password reset code.",
                                color = tg.textSecondary,
                                fontSize = 14.sp,
                                textAlign = TextAlign.Center,
                                fontFamily = font,
                            )
                            Spacer(Modifier.height(24.dp))
                            TgOutlinedField(
                                value = email,
                                onValueChange = { email = it; error = null },
                                label = t.emailLabel,
                                placeholder = "you@example.com",
                                keyboardType = KeyboardType.Email,
                                onDone = { submitResetStart() },
                            )
                            AuthMessages(error, info)
                            Spacer(Modifier.height(24.dp))
                            TgPrimaryButton(text = "Send Reset Code", busy = busy, onClick = { submitResetStart() })
                        }

                        TgAuthStep.ResetVerify -> {
                            Spacer(Modifier.height(16.dp))
                            Text(
                                text = "New Password",
                                color = tg.text,
                                fontSize = 24.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = font,
                            )
                            Spacer(Modifier.height(18.dp))
                            TgOtpBoxes(value = code, onValueChange = { code = it.filter { c -> c.isDigit() }.take(6); error = null })
                            Spacer(Modifier.height(14.dp))
                            TgOutlinedField(
                                value = newPassword,
                                onValueChange = { newPassword = it; error = null },
                                label = "New password (8+ chars)",
                                placeholder = "••••••••",
                                isPassword = true,
                                onDone = { submitResetVerify() },
                            )
                            AuthMessages(error, info)
                            Spacer(Modifier.height(24.dp))
                            TgPrimaryButton(text = "Update Password", busy = busy, onClick = { submitResetVerify() })
                        }
                    }
                    Spacer(Modifier.height(32.dp))
                }
            }
        }
    }
}

@Composable
private fun AuthMessages(error: String?, info: String?) {
    val tg = LocalTg.current
    val font = LocalTgFont.current
    if (!error.isNullOrBlank()) {
        Spacer(Modifier.height(12.dp))
        Text(text = error, color = tg.danger, fontSize = 13.sp, textAlign = TextAlign.Center, fontFamily = font)
    }
    if (!info.isNullOrBlank()) {
        Spacer(Modifier.height(12.dp))
        Text(text = info, color = tg.success, fontSize = 13.sp, textAlign = TextAlign.Center, fontFamily = font)
    }
}

@Composable
fun TgPrimaryButton(
    text: String,
    busy: Boolean,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    danger: Boolean = false,
    onClick: () -> Unit,
) {
    val tg = LocalTg.current
    val font = LocalTgFont.current
    val bg = when {
        danger -> tg.danger
        !enabled -> tg.badgeMuted
        else -> tg.accent
    }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(50.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(bg)
            .clickable(enabled = enabled && !busy, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        if (busy) {
            CircularProgressIndicator(color = Color.White, strokeWidth = 2.2.dp, modifier = Modifier.size(22.dp))
        } else {
            Text(text = text, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, fontFamily = font)
        }
    }
}

@Composable
fun TgOutlinedField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    placeholder: String = "",
    keyboardType: KeyboardType = KeyboardType.Text,
    imeAction: ImeAction = ImeAction.Done,
    isPassword: Boolean = false,
    singleLine: Boolean = true,
    onDone: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val tg = LocalTg.current
    val font = LocalTgFont.current
    Column(modifier = modifier.fillMaxWidth()) {
        Text(text = label, color = tg.accent, fontSize = 12.5.sp, fontWeight = FontWeight.Medium, fontFamily = font, modifier = Modifier.padding(start = 4.dp, bottom = 6.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .clip(RoundedCornerShape(10.dp))
                .border(1.4.dp, tg.accent.copy(alpha = 0.7f), RoundedCornerShape(10.dp))
                .background(tg.surface)
                .padding(horizontal = 14.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            if (value.isEmpty() && placeholder.isNotEmpty()) {
                Text(text = placeholder, color = tg.textHint, fontSize = 16.sp, fontFamily = font)
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = singleLine,
                textStyle = TextStyle(color = tg.text, fontSize = 16.sp, fontFamily = font),
                cursorBrush = SolidColor(tg.accent),
                visualTransformation = if (isPassword) PasswordVisualTransformation() else VisualTransformation.None,
                keyboardOptions = KeyboardOptions(keyboardType = keyboardType, imeAction = imeAction),
                keyboardActions = KeyboardActions(onDone = { onDone() }),
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun TgOtpBoxes(value: String, onValueChange: (String) -> Unit, modifier: Modifier = Modifier) {
    val tg = LocalTg.current
    val font = LocalTgFont.current
    Box(modifier = modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword, imeAction = ImeAction.Done),
            cursorBrush = SolidColor(Color.Transparent),
            textStyle = TextStyle(color = Color.Transparent),
            decorationBox = { inner ->
                Box {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        repeat(6) { idx ->
                            val ch = value.getOrNull(idx)?.toString().orEmpty()
                            val focused = value.length == idx
                            Box(
                                modifier = Modifier
                                    .size(width = 44.dp, height = 52.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .border(
                                        width = if (focused) 2.dp else 1.2.dp,
                                        color = if (focused) tg.accent else tg.divider,
                                        shape = RoundedCornerShape(10.dp),
                                    )
                                    .background(tg.surface),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(text = ch, color = tg.text, fontSize = 22.sp, fontWeight = FontWeight.Bold, fontFamily = font)
                            }
                        }
                    }
                    Box(modifier = Modifier.matchParentSize()) { inner() }
                }
            },
        )
    }
}
