package com.fchat.mobile.ui

import android.app.Activity
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import com.fchat.mobile.data.FcApi
import com.fchat.mobile.data.FcException
import com.fchat.mobile.data.Prefs
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.cos
import kotlin.math.sin

private enum class Step { Loading, Email, Code, Name, Done }

private val EmailRegex = Regex("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")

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

    var step by remember { mutableStateOf(if (prefs.token.isNullOrBlank()) Step.Email else Step.Loading) }
    var signupMode by remember { mutableStateOf(false) }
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
        "rate_limited" -> t.rateLimited
        "network" -> t.networkError
        "api_key_required", "client_not_allowed", "api_not_configured" -> t.keyError
        else -> if (e.serverMessage == "The code is not correct.") {
            t.wrongCode
        } else {
            e.serverMessage.ifBlank { t.genericError }
        }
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
                prefs.email = clean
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
                token = result.token
                userEmail = result.user.email ?: email
                userName = result.user.displayName
                prefs.token = result.token
                prefs.email = userEmail
                prefs.displayName = userName
                if (result.user.displayName.isNullOrBlank()) {
                    name = ""
                    step = Step.Name
                } else {
                    step = Step.Done
                }
            } catch (e: FcException) {
                error = authError(e)
            } finally {
                busy = false
            }
        }
    }

    fun saveName() {
        val currentToken = token ?: return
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
                userName = user.displayName ?: clean
                prefs.displayName = userName
                step = Step.Done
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
            step = Step.Email
            signupMode = false
            busy = false
        }
    }

    // Restore a saved session from the backend when the app opens.
    LaunchedEffect(Unit) {
        val saved = prefs.token
        if (!saved.isNullOrBlank()) {
            try {
                val user = FcApi.me(saved)
                token = saved
                userEmail = user.email ?: prefs.email
                userName = user.displayName
                step = if (user.displayName.isNullOrBlank()) Step.Name else Step.Done
            } catch (e: FcException) {
                if (e.code == "network") {
                    token = saved
                    userEmail = prefs.email
                    userName = prefs.displayName
                    step = if (userName.isNullOrBlank()) Step.Email else Step.Done
                } else {
                    prefs.clearSession()
                    token = null
                    step = Step.Email
                }
            }
        }
    }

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
            isAppearanceLightStatusBars = !dark
            isAppearanceLightNavigationBars = !dark
        }
    }

    CompositionLocalProvider(
        LocalLayoutDirection provides if (rtl) LayoutDirection.Rtl else LayoutDirection.Ltr,
    ) {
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
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .heightIn(min = viewportHeight)
                        .padding(horizontal = 26.dp, vertical = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .widthIn(max = 420.dp)
                            .fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.align(Alignment.CenterEnd),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(palette.fieldBg)
                                    .border(1.dp, palette.fieldBorder, RoundedCornerShape(50))
                                    .padding(3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                LangChip("EN", lang == "en", palette) {
                                    lang = "en"
                                    prefs.lang = "en"
                                }
                                LangChip("فا", lang == "fa", palette) {
                                    lang = "fa"
                                    prefs.lang = "fa"
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(palette.fieldBg)
                                    .border(1.dp, palette.fieldBorder, CircleShape)
                                    .clickable {
                                        dark = !dark
                                        prefs.dark = dark
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                ThemeGlyph(dark, palette)
                            }
                        }
                    }
                    Spacer(Modifier.height(14.dp))

                    Column(
                        modifier = Modifier
                            .widthIn(max = 420.dp)
                            .fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        LogoMark()
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = "FChat",
                            color = palette.text,
                            fontSize = 40.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 0.5.sp,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = t.tagline,
                            color = palette.muted,
                            fontSize = 14.sp,
                            letterSpacing = 0.4.sp,
                        )
                        Spacer(Modifier.height(30.dp))

                        when (step) {
                            Step.Loading -> {
                                CircularProgressIndicator(
                                    color = palette.accentStart,
                                    strokeWidth = 2.5.dp,
                                    modifier = Modifier.size(28.dp),
                                )
                                Spacer(Modifier.height(14.dp))
                                Text(t.checking, color = palette.muted, fontSize = 14.sp)
                                Spacer(Modifier.height(10.dp))
                            }

                            Step.Email -> {
                                Text(
                                    text = if (signupMode) t.createTitle else t.welcomeBack,
                                    color = palette.text,
                                    fontSize = 27.sp,
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.Center,
                                )
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    text = if (signupMode) t.createSub else t.signInSub,
                                    color = palette.muted,
                                    fontSize = 15.sp,
                                    textAlign = TextAlign.Center,
                                )
                                Spacer(Modifier.height(26.dp))
                                ThemedField(
                                    value = email,
                                    onValueChange = {
                                        email = it
                                        if (error != null) error = null
                                    },
                                    placeholder = t.emailLabel,
                                    palette = palette,
                                    icon = Icons.Default.Email,
                                    keyboardType = KeyboardType.Email,
                                    imeAction = ImeAction.Done,
                                    onDone = { startWithEmail() },
                                )
                                if (passwordNeeded) {
                                    Spacer(Modifier.height(12.dp))
                                    ThemedField(
                                        value = password,
                                        onValueChange = {
                                            password = it
                                            if (error != null) error = null
                                        },
                                        placeholder = t.passwordLabel,
                                        palette = palette,
                                        icon = Icons.Default.Lock,
                                        keyboardType = KeyboardType.Password,
                                        imeAction = ImeAction.Done,
                                        onDone = { startWithEmail() },
                                        isPassword = true,
                                    )
                                    Spacer(Modifier.height(8.dp))
                                    Text(
                                        text = t.needPassword,
                                        color = palette.muted,
                                        fontSize = 12.sp,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                }
                                ErrorText(error, palette)
                                Spacer(Modifier.height(20.dp))
                                GradientButton(
                                    text = t.continueLabel,
                                    busy = busy,
                                    palette = palette,
                                    showArrow = true,
                                    onClick = { startWithEmail() },
                                )
                                Spacer(Modifier.height(18.dp))
                                OrDivider(t.orLabel, palette)
                                Spacer(Modifier.height(18.dp))
                                SecondaryButton(
                                    text = if (signupMode) t.signInBtn else t.createBtn,
                                    palette = palette,
                                    onClick = {
                                        signupMode = !signupMode
                                        error = null
                                        passwordNeeded = false
                                        password = ""
                                    },
                                )
                            }

                            Step.Code -> {
                                Text(
                                    text = t.codeTitle,
                                    color = palette.text,
                                    fontSize = 25.sp,
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.Center,
                                )
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    text = if (delivery == "session") {
                                        t.codeSentSession
                                    } else {
                                        t.codeSentEmail.replace("%s", email)
                                    },
                                    color = palette.muted,
                                    fontSize = 14.sp,
                                    textAlign = TextAlign.Center,
                                )
                                Spacer(Modifier.height(24.dp))
                                ThemedField(
                                    value = code,
                                    onValueChange = { value ->
                                        code = value.filter { it.isDigit() }.take(6)
                                        if (error != null) error = null
                                    },
                                    placeholder = t.codeLabel,
                                    palette = palette,
                                    icon = Icons.Default.Lock,
                                    keyboardType = KeyboardType.NumberPassword,
                                    imeAction = ImeAction.Done,
                                    onDone = { verifyCode() },
                                    centerText = true,
                                )
                                if (passwordNeeded) {
                                    Spacer(Modifier.height(12.dp))
                                    ThemedField(
                                        value = password,
                                        onValueChange = {
                                            password = it
                                            if (error != null) error = null
                                        },
                                        placeholder = t.passwordLabel,
                                        palette = palette,
                                        icon = Icons.Default.Lock,
                                        keyboardType = KeyboardType.Password,
                                        imeAction = ImeAction.Done,
                                        onDone = { sendCodeToEmail() },
                                        isPassword = true,
                                    )
                                    Spacer(Modifier.height(8.dp))
                                    Text(
                                        text = t.needPassword,
                                        color = palette.muted,
                                        fontSize = 12.sp,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                }
                                ErrorText(error, palette)
                                Spacer(Modifier.height(20.dp))
                                GradientButton(
                                    text = t.verifyBtn,
                                    busy = busy,
                                    palette = palette,
                                    onClick = { verifyCode() },
                                )
                                Spacer(Modifier.height(10.dp))
                                if (delivery == "session") {
                                    TextActionButton(
                                        text = t.sendEmail,
                                        palette = palette,
                                        enabled = !busy,
                                        onClick = { sendCodeToEmail() },
                                    )
                                    Spacer(Modifier.height(2.dp))
                                } else {
                                    TextActionButton(
                                        text = if (cooldown > 0) {
                                            t.resendIn.replace("%d", cooldown.toString())
                                        } else {
                                            t.resend
                                        },
                                        palette = palette,
                                        enabled = cooldown == 0 && !busy,
                                        onClick = { resendCode() },
                                    )
                                    Spacer(Modifier.height(2.dp))
                                }
                                TextActionButton(
                                    text = t.changeEmail,
                                    palette = palette,
                                    enabled = !busy,
                                    onClick = {
                                        step = Step.Email
                                        error = null
                                        passwordNeeded = false
                                        password = ""
                                        code = ""
                                    },
                                )
                            }

                            Step.Name -> {
                                Text(
                                    text = t.nameTitle,
                                    color = palette.text,
                                    fontSize = 25.sp,
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.Center,
                                )
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    text = t.nameSub,
                                    color = palette.muted,
                                    fontSize = 14.sp,
                                    textAlign = TextAlign.Center,
                                )
                                Spacer(Modifier.height(24.dp))
                                ThemedField(
                                    value = name,
                                    onValueChange = {
                                        name = it
                                        if (error != null) error = null
                                    },
                                    placeholder = t.nameLabel,
                                    palette = palette,
                                    icon = Icons.Default.Person,
                                    keyboardType = KeyboardType.Text,
                                    imeAction = ImeAction.Done,
                                    onDone = { saveName() },
                                )
                                ErrorText(error, palette)
                                Spacer(Modifier.height(20.dp))
                                GradientButton(
                                    text = t.continueLabel,
                                    busy = busy,
                                    palette = palette,
                                    onClick = { saveName() },
                                )
                            }

                            Step.Done -> {
                                Box(
                                    modifier = Modifier
                                        .size(78.dp)
                                        .clip(CircleShape)
                                        .background(
                                            Brush.linearGradient(
                                                listOf(palette.accentStart, palette.accentEnd),
                                            ),
                                        ),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(38.dp),
                                    )
                                }
                                Spacer(Modifier.height(22.dp))
                                Text(
                                    text = t.doneTitle,
                                    color = palette.text,
                                    fontSize = 27.sp,
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.Center,
                                )
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    text = t.signedInAs.replace(
                                        "%s",
                                        userName?.takeIf { it.isNotBlank() } ?: userEmail.orEmpty(),
                                    ),
                                    color = palette.muted,
                                    fontSize = 15.sp,
                                    textAlign = TextAlign.Center,
                                )
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    text = t.nextNote,
                                    color = palette.muted,
                                    fontSize = 13.sp,
                                    textAlign = TextAlign.Center,
                                )
                                Spacer(Modifier.height(26.dp))
                                SecondaryButton(
                                    text = t.logout,
                                    palette = palette,
                                    onClick = { signOut() },
                                )
                            }
                        }

                        if (step != Step.Loading) {
                            Spacer(Modifier.height(26.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Lock,
                                    contentDescription = null,
                                    tint = palette.muted,
                                    modifier = Modifier.size(15.dp),
                                )
                                Spacer(Modifier.size(7.dp))
                                Text(
                                    text = t.safeNote,
                                    color = palette.muted,
                                    fontSize = 12.sp,
                                )
                                Spacer(Modifier.size(7.dp))
                                Icon(
                                    imageVector = Icons.Default.FavoriteBorder,
                                    contentDescription = null,
                                    tint = palette.accentStart,
                                    modifier = Modifier.size(15.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ErrorText(error: String?, palette: Palette) {
    if (error == null) return
    Spacer(Modifier.height(10.dp))
    Text(
        text = error,
        color = palette.error,
        fontSize = 13.sp,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun OrDivider(label: String, palette: Palette) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth(),
    ) {
        HorizontalDivider(
            modifier = Modifier.weight(1f),
            color = palette.outline.copy(alpha = 0.55f),
        )
        Text(
            text = label,
            color = palette.muted,
            fontSize = 13.sp,
            modifier = Modifier.padding(horizontal = 14.dp),
        )
        HorizontalDivider(
            modifier = Modifier.weight(1f),
            color = palette.outline.copy(alpha = 0.55f),
        )
    }
}

@Composable
private fun LangChip(label: String, active: Boolean, palette: Palette, onClick: () -> Unit) {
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
            .padding(horizontal = 13.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = if (active) Color.White else palette.muted,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
private fun ThemeGlyph(dark: Boolean, palette: Palette) {
    Canvas(Modifier.size(17.dp)) {
        val color = palette.text
        val strokeWidth = size.minDimension * 0.11f
        if (dark) {
            // Sun: switch to light theme.
            val radius = size.minDimension * 0.22f
            drawCircle(
                color = color,
                radius = radius,
                center = center,
                style = Stroke(width = strokeWidth),
            )
            for (i in 0 until 8) {
                val angle = Math.toRadians(i * 45.0)
                val dir = Offset(cos(angle).toFloat(), sin(angle).toFloat())
                drawLine(
                    color = color,
                    start = center + dir * (radius * 1.75f),
                    end = center + dir * (radius * 2.35f),
                    strokeWidth = strokeWidth,
                    cap = StrokeCap.Round,
                )
            }
        } else {
            // Moon: switch to dark theme.
            drawCircle(
                color = color,
                radius = size.minDimension * 0.34f,
                center = center,
            )
            drawCircle(
                color = palette.fieldBg,
                radius = size.minDimension * 0.30f,
                center = Offset(center.x + size.minDimension * 0.20f, center.y - size.minDimension * 0.14f),
            )
        }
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
private fun LogoMark() {
    Canvas(Modifier.size(width = 86.dp, height = 64.dp)) {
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
            style = Stroke(width = 13.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
    }
}

@Composable
private fun GradientButton(
    text: String,
    busy: Boolean,
    palette: Palette,
    showArrow: Boolean = false,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(
                brush = Brush.horizontalGradient(listOf(palette.accentStart, palette.accentEnd)),
            )
            .clickable(enabled = !busy, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        if (busy) {
            CircularProgressIndicator(
                color = Color.White,
                strokeWidth = 2.5.dp,
                modifier = Modifier.size(22.dp),
            )
        } else {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = text,
                    color = Color.White,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                if (showArrow) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(19.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun SecondaryButton(text: String, palette: Palette, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp)
            .clip(RoundedCornerShape(20.dp))
            .border(1.dp, palette.outline, RoundedCornerShape(20.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(9.dp),
        ) {
            Icon(
                imageVector = Icons.Default.Person,
                contentDescription = null,
                tint = palette.text,
                modifier = Modifier.size(19.dp),
            )
            Text(
                text = text,
                color = palette.text,
                fontSize = 16.sp,
                fontWeight = FontWeight.Medium,
            )
        }
    }
}

@Composable
private fun TextActionButton(text: String, palette: Palette, enabled: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            color = if (enabled) palette.muted else palette.muted.copy(alpha = 0.5f),
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
        )
    }
}

@Composable
private fun ThemedField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    palette: Palette,
    icon: ImageVector,
    keyboardType: KeyboardType = KeyboardType.Text,
    imeAction: ImeAction = ImeAction.Done,
    onDone: () -> Unit = {},
    isPassword: Boolean = false,
    centerText: Boolean = false,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = Modifier.fillMaxWidth(),
        singleLine = true,
        placeholder = {
            Text(
                text = placeholder,
                color = palette.muted,
                fontSize = 15.sp,
            )
        },
        leadingIcon = {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = palette.muted,
                modifier = Modifier.size(20.dp),
            )
        },
        shape = RoundedCornerShape(18.dp),
        textStyle = LocalTextStyle.current.copy(
            color = palette.text,
            fontSize = 16.sp,
            textAlign = if (centerText) TextAlign.Center else TextAlign.Start,
            letterSpacing = if (centerText) 6.sp else 0.sp,
        ),
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = palette.text,
            unfocusedTextColor = palette.text,
            cursorColor = palette.accentStart,
            focusedContainerColor = palette.fieldBg,
            unfocusedContainerColor = palette.fieldBg,
            focusedBorderColor = palette.accentStart,
            unfocusedBorderColor = palette.fieldBorder,
            focusedLeadingIconColor = palette.muted,
            unfocusedLeadingIconColor = palette.muted,
            focusedPlaceholderColor = palette.muted,
            unfocusedPlaceholderColor = palette.muted,
        ),
        visualTransformation = if (isPassword) {
            PasswordVisualTransformation()
        } else {
            VisualTransformation.None
        },
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType, imeAction = imeAction),
        keyboardActions = KeyboardActions(onDone = { onDone() }),
    )
}
