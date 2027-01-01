package com.fchat.mobile.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import com.fchat.mobile.data.FcApi
import com.fchat.mobile.data.FcException
import com.fchat.mobile.data.FcUser
import kotlinx.coroutines.launch

@Composable
internal fun PasswordWarningDialog(
    t: ChatStrings,
    font: FontFamily,
    onDismiss: () -> Unit,
    onCreate: () -> Unit,
) {
    GlassDialog(onDismiss = onDismiss) {
        Text(
            text = t.passwordWarningTitle,
            color = ChatColors.Text,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = font,
        )
        Spacer(Modifier.height(10.dp))
        Text(
            text = t.passwordWarningText,
            color = ChatColors.Preview,
            fontSize = 13.5.sp,
            fontFamily = font,
            lineHeight = 20.sp,
        )
        Spacer(Modifier.height(18.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            GlassButton(
                text = t.later,
                primary = false,
                enabled = true,
                busy = false,
                modifier = Modifier.weight(1f),
                onClick = onDismiss,
            )
            GlassButton(
                text = t.createPassword,
                primary = true,
                enabled = true,
                busy = false,
                modifier = Modifier.weight(1f),
                onClick = onCreate,
            )
        }
    }
}

@Composable
internal fun CreatePasswordDialog(
    token: String,
    t: ChatStrings,
    font: FontFamily,
    onDismiss: () -> Unit,
    onCreated: (FcUser) -> Unit,
) {
    val scope = rememberCoroutineScope()
    var password by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    GlassDialog(onDismiss = { if (!busy) onDismiss() }) {
        Text(
            text = t.createPassword,
            color = ChatColors.Text,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = font,
        )
        Spacer(Modifier.height(10.dp))
        PasswordInput(
            value = password,
            onValueChange = { password = it; error = null },
            placeholder = t.newPassword,
            font = font,
        )
        Spacer(Modifier.height(10.dp))
        PasswordInput(
            value = confirm,
            onValueChange = { confirm = it; error = null },
            placeholder = t.confirmPassword,
            font = font,
        )
        if (error != null) {
            Spacer(Modifier.height(8.dp))
            Text(text = error ?: "", color = ChatColors.Danger, fontSize = 12.5.sp, fontFamily = font)
        }
        Spacer(Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            GlassButton(
                text = t.cancel,
                primary = false,
                enabled = !busy,
                busy = false,
                modifier = Modifier.weight(1f),
                onClick = onDismiss,
            )
            GlassButton(
                text = t.create,
                primary = true,
                enabled = password.length >= 8 && confirm.isNotEmpty() && !busy,
                busy = busy,
                modifier = Modifier.weight(1f),
                onClick = {
                    if (password.length < 8) {
                        error = t.passwordTooShort
                        return@GlassButton
                    }
                    if (password != confirm) {
                        error = t.passwordsDoNotMatch
                        return@GlassButton
                    }
                    busy = true
                    error = null
                    scope.launch {
                        try {
                            val user = FcApi.setPassword(token, password)
                            busy = false
                            onCreated(user)
                        } catch (e: FcException) {
                            busy = false
                            error = e.serverMessage.ifBlank { t.genericError }
                        } catch (_: Exception) {
                            busy = false
                            error = t.genericError
                        }
                    }
                },
            )
        }
    }
}

@Composable
private fun PasswordInput(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    font: FontFamily,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xCC161331))
            .border(1.dp, Color(0xFF35315E), RoundedCornerShape(14.dp))
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        if (value.isEmpty()) {
            Text(text = placeholder, color = Color(0xFF8E90B2), fontSize = 14.sp, fontFamily = font)
        }
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            textStyle = TextStyle(
                color = Color(0xFFECEBFF),
                fontSize = 14.sp,
                fontFamily = font,
            ),
            cursorBrush = SolidColor(Color(0xFFA98CFF)),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
