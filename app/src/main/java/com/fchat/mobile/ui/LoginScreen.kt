package com.fchat.mobile.ui

import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animateFloat
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import com.fchat.mobile.R
import com.fchat.mobile.data.FcApi
import com.fchat.mobile.data.StoredAccount
import com.fchat.mobile.data.FcException
import com.fchat.mobile.data.Prefs
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.min

private enum class Step { Loading, Email, Code, Name, Done }

private val EmailRegex = Regex("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")

// Same breakpoints and scale rule as the Windows app.
private const val WideBreakpointDp = 760f
private const val BaseFormWidthDp = 420f

@Composable
fun FChatLoginApp() {
    val context = LocalContext.current
    val prefs = remember { Prefs(context) }
    var lang by remember { mutableStateOf(prefs.lang) }
    var dark by remember { mutableStateOf(prefs.dark) }
    val t = remember(lang) { strings(lang) }
    val palette = if (dark) DarkPalette else LightPalette
    val rtl = lang == "fa"
    val scope = rememberCoroutineScope()

    var step by remember { mutableStateOf(if (prefs.token.isNullOrBlank()) Step.Email else Step.Done) }
    var addingAccount by remember { mutableStateOf(false) }
    var pendingToken by remember { mutableStateOf<String?>(null) }
    var pendingEmail by remember { mutableStateOf<String?>(null) }
    var pendingName by remember { mutableStateOf<String?>(null) }
    var accounts by remember { mutableStateOf(prefs.accounts()) }
    var email by remember { mutableStateOf(prefs.email ?: "") }
    var password by remember { mutableStateOf("") }
    var passwordNeeded by remember { mutableStateOf(false) }
    var code by remember { mutableStateOf("") }
    var delivery by remember { mutableStateOf("email") }
    var name by remember { mutableStateOf("") }
    var token by remember { mutableStateOf(prefs.token) }
    var userEmail by remember { mutableStateOf(prefs.email) }
    var userName by remember { mutableStateOf(prefs.displayName) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var cooldown by remember { mutableIntStateOf(0) }

    fun authError(e: FcException): String = when (e.code) {
        "email_code_password_required" -> {
            passwordNeeded = true
            t.needPassword
        }
        "password_incorrect" -> {
            passwordNeeded = true
            t.wrongPassword
        }
        "code_cooldown" -> t.waitSeconds.replace("%d", (e.retryAfter ?: 60).toString())
        "too_many_codes" -> t.tooManyCodes
        "email_send_failed" -> t.emailFailed
        "rate_limited" -> t.rateLimited
        "network" -> t.networkError
        "api_key_required", "client_not_allowed", "api_not_configured" -> t.keyError
        else -> when (e.serverMessage) {
            "The code is not correct." -> t.wrongCode
            "Too many attempts. Request a new code." -> t.tooManyAttempts
            "This code is invalid or expired. Request a new one." -> t.codeExpired
            "An account with this email already exists.",
            "No account with this email.",
            "You are already logged in.",
            "We could not send the code email. Please try again.", -> t.genericError
            else -> e.serverMessage.ifBlank { t.genericError }
        }
    }

    fun finishAddAccount() {
        val newToken = pendingToken ?: return
        val newEmail = pendingEmail ?: email
        prefs.addAccount(newToken, newEmail, pendingName)
        token = newToken
        userEmail = newEmail
        userName = pendingName
        accounts = prefs.accounts()
        addingAccount = false
        pendingToken = null
        pendingEmail = null
        pendingName = null
        error = null
        step = Step.Done
    }

    fun startAddAccount() {
        if (busy) return
        addingAccount = true
        pendingToken = null
        pendingEmail = null
        pendingName = null
        email = ""
        password = ""
        code = ""
        name = ""
        passwordNeeded = false
        cooldown = 0
        error = null
        step = Step.Email
    }

    fun cancelAddAccount() {
        if (busy) return
        addingAccount = false
        pendingToken = null
        pendingEmail = null
        pendingName = null
        password = ""
        code = ""
        passwordNeeded = false
        cooldown = 0
        error = null
        email = userEmail ?: ""
        step = if (token.isNullOrBlank()) Step.Email else Step.Done
    }

    fun startWithEmail() {
        val clean = email.trim()
        if (busy) return
        if (!EmailRegex.matches(clean)) {
            error = t.invalidEmail
            return
        }
        scope.launch {
            busy = true
            error = null
            try {
                val result = if (passwordNeeded && password.isNotEmpty()) {
                    FcApi.start(clean, delivery = "email", password = password)
                } else {
                    FcApi.start(clean)
                }
                email = clean
                delivery = result.deliveredTo
                code = ""
                password = ""
                passwordNeeded = false
                step = Step.Code
                cooldown = 60
                if (!addingAccount) prefs.email = clean
            } catch (e: FcException) {
                error = authError(e)
            } finally {
                busy = false
            }
        }
    }

    fun resendCode() {
        if (busy) return
        scope.launch {
            busy = true
            error = null
            try {
                val result = FcApi.resend(email)
                delivery = result.deliveredTo
                cooldown = 60
            } catch (e: FcException) {
                error = authError(e)
            } finally {
                busy = false
            }
        }
    }

    fun sendCodeToEmail() {
        if (busy) return
        scope.launch {
            busy = true
            error = null
            try {
                val pwd = password.takeIf { it.isNotEmpty() }
                val result = FcApi.resend(email, delivery = "email", password = pwd)
                delivery = result.deliveredTo
                password = ""
                passwordNeeded = false
                cooldown = 60
            } catch (e: FcException) {
                error = authError(e)
            } finally {
                busy = false
            }
        }
    }

    fun verifyCode() {
        val cleanCode = code.filter { it.isDigit() }
        if (busy) return
        if (cleanCode.length != 6) {
            error = t.sixDigits
            return
        }
        scope.launch {
            busy = true
            error = null
            try {
                val result = FcApi.verify(email, cleanCode)
                if (addingAccount) {
                    pendingToken = result.token
                    pendingEmail = result.user.email ?: email
                    pendingName = result.user.displayName
                    if (result.user.displayName.isNullOrBlank()) {
                        name = ""
                        step = Step.Name
                    } else {
                        finishAddAccount()
                    }
                } else {
                    token = result.token
                    userEmail = result.user.email ?: email
                    userName = result.user.displayName
                    prefs.addAccount(result.token, userEmail.orEmpty(), userName)
                    accounts = prefs.accounts()
                    if (result.user.displayName.isNullOrBlank()) {
                        name = ""
                        step = Step.Name
                    } else {
                        step = Step.Done
                    }
                }
            } catch (e: FcException) {
                error = authError(e)
            } finally {
                busy = false
            }
        }
    }

    fun saveName() {
        val currentToken = if (addingAccount) pendingToken else token
        if (currentToken == null) return
        val clean = name.trim()
        if (busy) return
        if (clean.length < 2) {
            error = t.nameTooShort
            return
        }
        scope.launch {
            busy = true
            error = null
            try {
                val user = FcApi.setDisplayName(currentToken, clean)
                val savedName = user.displayName ?: clean
                if (addingAccount) {
                    pendingName = savedName
                    finishAddAccount()
                } else {
                    userName = savedName
                    prefs.addAccount(currentToken, userEmail ?: prefs.email.orEmpty(), savedName)
                    accounts = prefs.accounts()
                    step = Step.Done
                }
            } catch (e: FcException) {
                error = when (e.code) {
                    "network" -> t.networkError
                    "rate_limited" -> t.rateLimited
                    "api_key_required", "client_not_allowed", "api_not_configured" -> t.keyError
                    else -> e.serverMessage.ifBlank { t.genericError }
                }
            } finally {
                busy = false
            }
        }
    }

    fun signOut() {
        val currentToken = token
        if (busy) return
        scope.launch {
            busy = true
            if (currentToken != null) FcApi.logout(currentToken)
            token = null
            userName = null
            userEmail = null
            password = ""
            code = ""
            prefs.clearSession()
            accounts = prefs.accounts()
            addingAccount = false
            pendingToken = null
            pendingEmail = null
            pendingName = null
            step = Step.Email
            busy = false
        }
    }

    // Open saved accounts right away from app data. No account check on startup.
    LaunchedEffect(Unit) {
        val saved = prefs.token
        if (!saved.isNullOrBlank()) {
            token = saved
            userEmail = prefs.email
            userName = prefs.displayName
            accounts = prefs.accounts()
            step = Step.Done
        } else {
            step = Step.Email
        }
    }

    BackHandler(enabled = addingAccount) { cancelAddAccount() }

    LaunchedEffect(cooldown) {
        if (cooldown > 0) {
            delay(1000)
            cooldown -= 1
        }
    }

    val view = LocalView.current
    SideEffect {
        val window = (view.context as? Activity)?.window ?: return@SideEffect
        WindowCompat.getInsetsController(window, view).apply {
            val lightIcons = step != Step.Done && !dark
            isAppearanceLightStatusBars = lightIcons
            isAppearanceLightNavigationBars = lightIcons
        }
    }

    CompositionLocalProvider(
        LocalLayoutDirection provides if (rtl) LayoutDirection.Rtl else LayoutDirection.Ltr,
        LocalTextStyle provides LocalTextStyle.current.copy(fontFamily = appFont(lang)),
    ) {
        if (step == Step.Done && !token.isNullOrBlank() && !addingAccount) {
            FChatChatsScreen(
                token = token.orEmpty(),
                lang = lang,
                displayName = userName,
                email = userEmail,
                prefs = prefs,
                accounts = accounts,
                onSignOut = { signOut() },
                onAddAccount = { startAddAccount() },
                onSwitchAccount = { account ->
                    if (prefs.switchAccount(account)) {
                        token = prefs.token
                        userEmail = prefs.email
                        userName = prefs.displayName
                        accounts = prefs.accounts()
                        addingAccount = false
                        step = Step.Done
                    }
                },
            )
        } else {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(listOf(palette.bgTop, palette.bgBottom))),
        ) {
            BlobBackground(palette)
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .systemBarsPadding()
                    .imePadding(),
            ) {
                val viewportHeight = maxHeight
                val wide = maxWidth.value >= WideBreakpointDp
                val s = if (wide) {
                    min(maxWidth.value / 820f, maxHeight.value / 700f).coerceIn(1f, 1.35f)
                } else {
                    1f
                }
                val heroScale = if (wide) s * 1.3f else 1f
                val formWidth = if (wide) {
                    (BaseFormWidthDp * s).dp
                } else {
                    (maxWidth.value - 52f).coerceIn(0f, BaseFormWidthDp).dp
                }
                val hPad = if (wide) (48f * s).dp else 26.dp
                val vPad = if (wide) (28f * s).dp else 16.dp

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .heightIn(min = viewportHeight)
                        .padding(horizontal = hPad, vertical = vPad),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    if (wide) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            if (addingAccount) {
                                BackPill(t.back, palette) { cancelAddAccount() }
                            } else {
                                Spacer(Modifier.width(1.dp))
                            }
                            TogglesRow(lang, dark, palette, s, onLangChange = { newLang ->
                                lang = newLang
                                prefs.lang = newLang
                            }, onToggleTheme = {
                                dark = !dark
                                prefs.dark = dark
                            })
                        }
                        Spacer(Modifier.height((18f * s).dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy((44f * s).dp),
                        ) {
                            Box(
                                modifier = Modifier.weight(1f),
                                contentAlignment = Alignment.Center,
                            ) {
                                HeroSection(t, palette, heroScale)
                            }
                            Column(
                                modifier = Modifier.width(formWidth),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                StepContent(
                                    step, email, password, passwordNeeded, code, delivery,
                                    name, userEmail, userName, busy, error, cooldown, t, palette, s,
                                    onEmailChange = { email = it; if (error != null) error = null },
                                    onPasswordChange = { password = it; if (error != null) error = null },
                                    onCodeChange = { value ->
                                        code = value.filter { it.isDigit() }.take(6)
                                        if (error != null) error = null
                                    },
                                    onNameChange = { name = it; if (error != null) error = null },
                                    onStart = { startWithEmail() },
                                    onVerify = { verifyCode() },
                                    onSaveName = { saveName() },
                                    onResend = { resendCode() },
                                    onSendToEmail = { sendCodeToEmail() },
                                    onBackToEmail = {
                                        step = Step.Email
                                        error = null
                                        passwordNeeded = false
                                        password = ""
                                        code = ""
                                    },
                                    onSignOut = { signOut() },
                                )
                                Spacer(Modifier.height((26f * s).dp))
                                FooterSection(t, palette, s)
                            }
                        }
                    } else {
                        Column(
                            modifier = Modifier.width(formWidth),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                if (addingAccount) {
                                    BackPill(t.back, palette) { cancelAddAccount() }
                                } else {
                                    Spacer(Modifier.width(1.dp))
                                }
                                TogglesRow(lang, dark, palette, s, onLangChange = { newLang ->
                                    lang = newLang
                                    prefs.lang = newLang
                                }, onToggleTheme = {
                                    dark = !dark
                                    prefs.dark = dark
                                })
                            }
                            Spacer(Modifier.height((14f * s).dp))
                            HeroSection(t, palette, heroScale)
                            Spacer(Modifier.height((30f * s).dp))
                            StepContent(
                                step, email, password, passwordNeeded, code, delivery,
                                name, userEmail, userName, busy, error, cooldown, t, palette, s,
                                onEmailChange = { email = it; if (error != null) error = null },
                                onPasswordChange = { password = it; if (error != null) error = null },
                                onCodeChange = { value ->
                                    code = value.filter { it.isDigit() }.take(6)
                                    if (error != null) error = null
                                },
                                onNameChange = { name = it; if (error != null) error = null },
                                onStart = { startWithEmail() },
                                onVerify = { verifyCode() },
                                onSaveName = { saveName() },
                                onResend = { resendCode() },
                                onSendToEmail = { sendCodeToEmail() },
                                onBackToEmail = {
                                    step = Step.Email
                                    error = null
                                    passwordNeeded = false
                                    password = ""
                                    code = ""
                                },
                                onSignOut = { signOut() },
                            )
                            Spacer(Modifier.height((26f * s).dp))
                            FooterSection(t, palette, s)
                        }
                    }
                }
            }
        }
        }
    }
}

@Composable
private fun BackPill(text: String, palette: Palette, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(palette.fieldBg)
            .border(1.dp, palette.fieldBorder, RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        IconImage(R.drawable.ic_chevron_left, palette.text, 16.dp)
        Text(text = text, color = palette.text, fontSize = 13.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun TogglesRow(
    lang: String,
    dark: Boolean,
    palette: Palette,
    s: Float,
    onLangChange: (String) -> Unit,
    onToggleTheme: () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy((8f * s).dp),
    ) {
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .background(palette.fieldBg)
                .border(1.dp, palette.fieldBorder, RoundedCornerShape(50))
                .padding((3f * s).dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LangChip("EN", lang == "en", palette, s) { onLangChange("en") }
            LangChip("فا", lang == "fa", palette, s) { onLangChange("fa") }
        }
        Box(
            modifier = Modifier
                .size((38f * s).dp)
                .clip(CircleShape)
                .background(palette.fieldBg)
                .border(1.dp, palette.fieldBorder, CircleShape)
                .clickable(onClick = onToggleTheme),
            contentAlignment = Alignment.Center,
        ) {
            IconImage(
                icon = if (dark) R.drawable.ic_sun else R.drawable.ic_moon,
                tint = palette.text,
                size = (17f * s).dp,
            )
        }
    }
}

@Composable
private fun HeroSection(t: Strings, palette: Palette, heroScale: Float) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        LogoMark(heroScale)
        Spacer(Modifier.height((10f * heroScale).dp))
        Text(
            text = "FChat",
            color = palette.text,
            fontSize = (40f * heroScale).sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = (0.5f * heroScale).sp,
        )
        Spacer(Modifier.height((4f * heroScale).dp))
        Text(
            text = t.tagline,
            color = palette.muted,
            fontSize = (14f * heroScale).sp,
            letterSpacing = (0.4f * heroScale).sp,
        )
    }
}

@Composable
private fun FooterSection(t: Strings, palette: Palette, s: Float) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        IconImage(R.drawable.ic_lock, palette.muted, (15f * s).dp)
        Spacer(Modifier.width((7f * s).dp))
        Text(text = t.safeNote, color = palette.muted, fontSize = (12f * s).sp)
        Spacer(Modifier.width((7f * s).dp))
        IconImage(R.drawable.ic_heart, palette.accentStart, (15f * s).dp)
    }
}

@Composable
private fun StepContent(
    step: Step,
    email: String,
    password: String,
    passwordNeeded: Boolean,
    code: String,
    delivery: String,
    name: String,
    userEmail: String?,
    userName: String?,
    busy: Boolean,
    error: String?,
    cooldown: Int,
    t: Strings,
    palette: Palette,
    s: Float,
    onEmailChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    onCodeChange: (String) -> Unit,
    onNameChange: (String) -> Unit,
    onStart: () -> Unit,
    onVerify: () -> Unit,
    onSaveName: () -> Unit,
    onResend: () -> Unit,
    onSendToEmail: () -> Unit,
    onBackToEmail: () -> Unit,
    onSignOut: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        when (step) {
            Step.Loading -> {
                BusySpinner(color = palette.accentStart, size = (28f * s).dp)
                Spacer(Modifier.height((14f * s).dp))
                Text(t.checking, color = palette.muted, fontSize = (14f * s).sp)
                Spacer(Modifier.height((10f * s).dp))
            }

            Step.Email -> {
                Text(
                    text = t.welcomeBack,
                    color = palette.text,
                    fontSize = (27f * s).sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height((8f * s).dp))
                Text(
                    text = t.signInSub,
                    color = palette.muted,
                    fontSize = (15f * s).sp,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height((26f * s).dp))
                ThemedField(
                    value = email,
                    onValueChange = onEmailChange,
                    placeholder = t.emailLabel,
                    palette = palette,
                    icon = R.drawable.ic_mail,
                    scale = s,
                    keyboardType = KeyboardType.Email,
                    imeAction = ImeAction.Done,
                    onDone = onStart,
                )
                if (passwordNeeded) {
                    Spacer(Modifier.height((12f * s).dp))
                    ThemedField(
                        value = password,
                        onValueChange = onPasswordChange,
                        placeholder = t.passwordLabel,
                        palette = palette,
                        icon = R.drawable.ic_lock,
                        scale = s,
                        keyboardType = KeyboardType.Password,
                        imeAction = ImeAction.Done,
                        onDone = onStart,
                        isPassword = true,
                    )
                    Spacer(Modifier.height((8f * s).dp))
                    Text(
                        text = t.needPassword,
                        color = palette.muted,
                        fontSize = (12f * s).sp,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                ErrorText(error, palette, s)
                Spacer(Modifier.height((20f * s).dp))
                GradientButton(
                    text = t.continueLabel,
                    busy = busy,
                    palette = palette,
                    scale = s,
                    showArrow = true,
                    onClick = onStart,
                )
            }

            Step.Code -> {
                Text(
                    text = t.codeTitle,
                    color = palette.text,
                    fontSize = (25f * s).sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height((8f * s).dp))
                Text(
                    text = if (delivery == "session") {
                        t.codeSentSession
                    } else {
                        t.codeSentEmail.replace("%s", email)
                    },
                    color = palette.muted,
                    fontSize = (14f * s).sp,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height((24f * s).dp))
                ThemedField(
                    value = code,
                    onValueChange = onCodeChange,
                    placeholder = t.codeLabel,
                    palette = palette,
                    icon = R.drawable.ic_lock,
                    scale = s,
                    keyboardType = KeyboardType.NumberPassword,
                    imeAction = ImeAction.Done,
                    onDone = onVerify,
                    centerText = true,
                )
                if (passwordNeeded) {
                    Spacer(Modifier.height((12f * s).dp))
                    ThemedField(
                        value = password,
                        onValueChange = onPasswordChange,
                        placeholder = t.passwordLabel,
                        palette = palette,
                        icon = R.drawable.ic_lock,
                        scale = s,
                        keyboardType = KeyboardType.Password,
                        imeAction = ImeAction.Done,
                        onDone = onSendToEmail,
                        isPassword = true,
                    )
                    Spacer(Modifier.height((8f * s).dp))
                    Text(
                        text = t.needPassword,
                        color = palette.muted,
                        fontSize = (12f * s).sp,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                ErrorText(error, palette, s)
                Spacer(Modifier.height((20f * s).dp))
                GradientButton(
                    text = t.verifyBtn,
                    busy = busy,
                    palette = palette,
                    scale = s,
                    onClick = onVerify,
                )
                Spacer(Modifier.height((10f * s).dp))
                if (delivery == "session") {
                    TextActionButton(
                        text = t.sendEmail,
                        palette = palette,
                        scale = s,
                        enabled = !busy,
                        onClick = onSendToEmail,
                    )
                } else {
                    TextActionButton(
                        text = if (cooldown > 0) {
                            t.resendIn.replace("%d", cooldown.toString())
                        } else {
                            t.resend
                        },
                        palette = palette,
                        scale = s,
                        enabled = cooldown == 0 && !busy,
                        onClick = onResend,
                    )
                }
                Spacer(Modifier.height((2f * s).dp))
                TextActionButton(
                    text = t.changeEmail,
                    palette = palette,
                    scale = s,
                    enabled = !busy,
                    onClick = onBackToEmail,
                )
            }

            Step.Name -> {
                Text(
                    text = t.nameTitle,
                    color = palette.text,
                    fontSize = (25f * s).sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height((8f * s).dp))
                Text(
                    text = t.nameSub,
                    color = palette.muted,
                    fontSize = (14f * s).sp,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height((24f * s).dp))
                ThemedField(
                    value = name,
                    onValueChange = onNameChange,
                    placeholder = t.nameLabel,
                    palette = palette,
                    icon = R.drawable.ic_user,
                    scale = s,
                    keyboardType = KeyboardType.Text,
                    imeAction = ImeAction.Done,
                    onDone = onSaveName,
                )
                ErrorText(error, palette, s)
                Spacer(Modifier.height((20f * s).dp))
                GradientButton(
                    text = t.continueLabel,
                    busy = busy,
                    palette = palette,
                    scale = s,
                    onClick = onSaveName,
                )
            }

            Step.Done -> {
                Box(
                    modifier = Modifier
                        .size((78f * s).dp)
                        .clip(CircleShape)
                        .background(
                            Brush.linearGradient(
                                listOf(palette.accentStart, palette.accentEnd),
                            ),
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    IconImage(R.drawable.ic_check, Color.White, (38f * s).dp)
                }
                Spacer(Modifier.height((22f * s).dp))
                Text(
                    text = t.doneTitle,
                    color = palette.text,
                    fontSize = (27f * s).sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height((8f * s).dp))
                Text(
                    text = t.signedInAs.replace(
                        "%s",
                        userName?.takeIf { it.isNotBlank() } ?: userEmail.orEmpty(),
                    ),
                    color = palette.muted,
                    fontSize = (15f * s).sp,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height((8f * s).dp))
                Text(
                    text = t.nextNote,
                    color = palette.muted,
                    fontSize = (13f * s).sp,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height((26f * s).dp))
                SecondaryButton(
                    text = t.logout,
                    palette = palette,
                    scale = s,
                    onClick = onSignOut,
                )
            }
        }
    }
}

@Composable
private fun ErrorText(error: String?, palette: Palette, s: Float) {
    if (error == null) return
    Spacer(Modifier.height((10f * s).dp))
    Text(
        text = error,
        color = palette.error,
        fontSize = (13f * s).sp,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun LangChip(label: String, active: Boolean, palette: Palette, s: Float, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(
                if (active) {
                    Brush.horizontalGradient(listOf(palette.accentStart, palette.accentEnd))
                } else {
                    SolidColor(Color.Transparent)
                },
            )
            .clickable(onClick = onClick)
            .padding(horizontal = (13f * s).dp, vertical = (6f * s).dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = if (active) Color.White else palette.muted,
            fontSize = (12f * s).sp,
            fontWeight = FontWeight.SemiBold,
            fontFamily = if (label == "EN") InterFamily else VazirmatnFamily,
        )
    }
}

@Composable
private fun BlobBackground(palette: Palette) {
    Canvas(Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val topCenter = Offset(w * 0.08f, h * 0.10f)
        val bottomCenter = Offset(w * 0.95f, h * 0.92f)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(palette.blobA, Color.Transparent),
                center = topCenter,
                radius = w * 0.65f,
            ),
            radius = w * 0.65f,
            center = topCenter,
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(palette.blobB, Color.Transparent),
                center = bottomCenter,
                radius = w * 0.72f,
            ),
            radius = w * 0.72f,
            center = bottomCenter,
        )
    }
}

@Composable
private fun LogoMark(scale: Float) {
    Canvas(Modifier.size(width = (86f * scale).dp, height = (64f * scale).dp)) {
        val w = size.width
        val h = size.height
        val path = Path().apply {
            moveTo(w * 0.10f, h * 0.80f)
            cubicTo(w * 0.26f, h * 0.80f, w * 0.24f, h * 0.18f, w * 0.40f, h * 0.18f)
            cubicTo(w * 0.54f, h * 0.18f, w * 0.48f, h * 0.72f, w * 0.62f, h * 0.72f)
            cubicTo(w * 0.76f, h * 0.72f, w * 0.74f, h * 0.20f, w * 0.90f, h * 0.18f)
        }
        drawPath(
            path = path,
            brush = Brush.linearGradient(
                colors = listOf(Color(0xFF8B5CF6), Color(0xFF3B82F6)),
                start = Offset(0f, 0f),
                end = Offset(w, h),
            ),
            style = Stroke(width = (13f * scale).dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
    }
}

@Composable
private fun IconImage(icon: Int, tint: Color, size: Dp) {
    Image(
        painter = painterResource(icon),
        contentDescription = null,
        colorFilter = ColorFilter.tint(tint),
        modifier = Modifier.size(size),
    )
}

// Custom spinner. Same shape as the Windows spinner.
@Composable
private fun BusySpinner(color: Color, size: Dp) {
    val transition = rememberInfiniteTransition(label = "spinner")
    val angle by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(durationMillis = 900, easing = LinearEasing)),
        label = "angle",
    )
    Canvas(
        modifier = Modifier
            .size(size)
            .graphicsLayer { rotationZ = angle },
    ) {
        val f = this.size.minDimension / 24f
        val cx = 12f * f
        val cy = 12f * f
        val r = 9f * f
        drawArc(
            color = color,
            startAngle = -90f,
            sweepAngle = 290f,
            useCenter = false,
            topLeft = Offset(cx - r, cy - r),
            size = Size(r * 2f, r * 2f),
            style = Stroke(width = 2.6f * f, cap = StrokeCap.Round),
        )
    }
}

@Composable
private fun GradientButton(
    text: String,
    busy: Boolean,
    palette: Palette,
    scale: Float,
    showArrow: Boolean = false,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height((56f * scale).dp)
            .clip(RoundedCornerShape((20f * scale).dp))
            .background(
                brush = Brush.horizontalGradient(listOf(palette.accentStart, palette.accentEnd)),
            )
            .clickable(enabled = !busy, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        if (busy) {
            BusySpinner(color = Color.White, size = (22f * scale).dp)
        } else {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy((10f * scale).dp),
            ) {
                Text(
                    text = text,
                    color = Color.White,
                    fontSize = (16f * scale).sp,
                    fontWeight = FontWeight.SemiBold,
                )
                if (showArrow) {
                    IconImage(R.drawable.ic_arrow_right, Color.White, (19f * scale).dp)
                }
            }
        }
    }
}

@Composable
private fun SecondaryButton(text: String, palette: Palette, scale: Float, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height((56f * scale).dp)
            .clip(RoundedCornerShape((20f * scale).dp))
            .border(1.dp, palette.outline, RoundedCornerShape((20f * scale).dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy((9f * scale).dp),
        ) {
            IconImage(R.drawable.ic_user, palette.text, (19f * scale).dp)
            Text(
                text = text,
                color = palette.text,
                fontSize = (16f * scale).sp,
                fontWeight = FontWeight.Medium,
            )
        }
    }
}

@Composable
private fun TextActionButton(
    text: String,
    palette: Palette,
    scale: Float,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape((12f * scale).dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = (14f * scale).dp, vertical = (10f * scale).dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            color = if (enabled) palette.muted else palette.muted.copy(alpha = 0.5f),
            fontSize = (14f * scale).sp,
            fontWeight = FontWeight.Medium,
        )
    }
}

// Custom text field. Same look as the Windows field: rounded box, leading icon, accent focus border.
@Composable
private fun ThemedField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    palette: Palette,
    icon: Int,
    scale: Float,
    keyboardType: KeyboardType = KeyboardType.Text,
    imeAction: ImeAction = ImeAction.Done,
    onDone: () -> Unit = {},
    isPassword: Boolean = false,
    centerText: Boolean = false,
) {
    var focused by remember { mutableStateOf(false) }
    val radius = RoundedCornerShape((18f * scale).dp)
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = Modifier
            .fillMaxWidth()
            .onFocusChanged { focused = it.isFocused },
        singleLine = true,
        textStyle = LocalTextStyle.current.copy(
            color = palette.text,
            fontSize = (16f * scale).sp,
            textAlign = if (centerText) TextAlign.Center else TextAlign.Start,
            letterSpacing = if (centerText) (6f * scale).sp else 0.sp,
        ),
        cursorBrush = SolidColor(palette.accentStart),
        visualTransformation = if (isPassword) {
            PasswordVisualTransformation()
        } else {
            VisualTransformation.None
        },
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType, imeAction = imeAction),
        keyboardActions = KeyboardActions(onDone = { onDone() }),
        decorationBox = { innerTextField ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height((56f * scale).dp)
                    .clip(radius)
                    .background(palette.fieldBg)
                    .border(1.dp, if (focused) palette.accentStart else palette.fieldBorder, radius)
                    .padding(start = (16f * scale).dp, end = (12f * scale).dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconImage(icon, palette.muted, (20f * scale).dp)
                Spacer(Modifier.width((10f * scale).dp))
                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = if (centerText) Alignment.Center else Alignment.CenterStart,
                ) {
                    if (value.isEmpty()) {
                        Text(
                            text = placeholder,
                            color = palette.muted,
                            fontSize = (15f * scale).sp,
                        )
                    }
                    innerTextField()
                }
            }
        },
    )
}
