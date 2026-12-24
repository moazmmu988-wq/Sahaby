package com.moaz.sahaby

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

@Composable
fun AuthScreen(onDone: () -> Unit) {
    var signupTab by remember { mutableStateOf(false) }
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var code by remember { mutableStateOf("") }
    var emoji by remember { mutableStateOf(EMOJI_CHOICES[0]) }
    var color by remember { mutableStateOf(COLOR_CHOICES[0]) }
    var err by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp)
    ) {
        Text("صحابي", fontSize = 34.sp, fontWeight = FontWeight.Bold)
        Text("موقع الدايرة: أخبار، شات، تصويت، ولعبة.", fontSize = 14.sp)

        TabRow(selectedTabIndex = if (signupTab) 1 else 0, modifier = Modifier.padding(top = 16.dp)) {
            Tab(selected = !signupTab, onClick = { signupTab = false; err = "" }) {
                Text("دخول", modifier = Modifier.padding(12.dp))
            }
            Tab(selected = signupTab, onClick = { signupTab = true; err = "" }) {
                Text("حساب جديد", modifier = Modifier.padding(12.dp))
            }
        }

        OutlinedTextField(
            value = username,
            onValueChange = { username = it },
            label = { Text("اسم المستخدم") },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 12.dp)
        )

        OutlinedTextField(
            value = password,
            onValueChange = { password = it },
            label = { Text("الباسورد") },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp)
        )

        if (signupTab) {
            OutlinedTextField(
                value = code,
                onValueChange = { code = it },
                label = { Text("كود الدعوة") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp)
            )

            Text("اختار شكلك", fontSize = 15.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 14.dp))
            EMOJI_CHOICES.chunked(7).forEach { rowEmojis ->
                Row(modifier = Modifier.fillMaxWidth().padding(top = 4.dp)) {
                    rowEmojis.forEach { e ->
                        Box(
                            modifier = Modifier
                                .padding(2.dp)
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(if (e == emoji) colorOf(color) else androidx.compose.ui.graphics.Color(0x22000000))
                                .clickable { emoji = e },
                            contentAlignment = Alignment.Center
                        ) { Text(e, fontSize = 18.sp) }
                    }
                }
            }

            Text("اختار لونك", fontSize = 15.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 14.dp))
            COLOR_CHOICES.chunked(8).forEach { rowColors ->
                Row(modifier = Modifier.fillMaxWidth().padding(top = 4.dp)) {
                    rowColors.forEach { c ->
                        Box(
                            modifier = Modifier
                                .padding(3.dp)
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(colorOf(c))
                                .clickable { color = c },
                            contentAlignment = Alignment.Center
                        ) {
                            if (c == color) Text("✓", color = androidx.compose.ui.graphics.Color.White, fontSize = 14.sp)
                        }
                    }
                }
            }
        }

        if (err.isNotEmpty()) {
            Text(err, color = androidx.compose.ui.graphics.Color(0xFFC62828), fontSize = 14.sp, modifier = Modifier.padding(top = 10.dp))
        }

        Button(
            onClick = {
                if (busy) return@Button
                busy = true
                err = ""
                scope.launch {
                    try {
                        if (signupTab) {
                            doSignUp(username, password, code, emoji, color)
                        } else {
                            doSignIn(username, password)
                        }
                        onDone()
                    } catch (e: Exception) {
                        err = arabicError(e)
                    } finally {
                        busy = false
                    }
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 16.dp)
        ) {
            Text(if (busy) "لحظة..." else if (signupTab) "اعمل الحساب" else "ادخل")
        }

        Text(
            "مفيش إيميل خالص. الاسم والباسورد بس، وكود الدعوة من صاحب الدايرة.",
            fontSize = 12.sp,
            modifier = Modifier.padding(top = 14.dp)
        )
    }
}

fun arabicError(e: Exception): String {
    val raw = e.message ?: "حصل خطأ"
    return when {
        raw.contains("password is invalid", true) -> "الباسورد غلط"
        raw.contains("no user record", true) -> "مفيش حساب بالاسم ده"
        raw.contains("email address is badly formatted", true) -> "اسم المستخدم مش مقبول"
        raw.contains("already in use", true) -> "الاسم ده محجوز"
        raw.contains("network", true) -> "مشكلة في النت"
        raw.contains("CONFIGURATION_NOT_FOUND", true) ->
            "الحساب مش مفعّل في مشروع فايربيز. افتح Firebase Console وفعّل Email/Password."
        raw.contains("OPERATION_NOT_ALLOWED", true) ->
            "الدخول بالإيميل والباسورد مش مفعّل في مشروع فايربيز."
        raw.contains("FAILED_PRECONDITION", true) ->
            "محتاج تعمل قاعدة بيانات Firestore في مشروع فايربيز الأول."
        raw.contains("NOT_FOUND", true) ->
            "مش لاقي قاعدة البيانات. تأكد إن Firestore معمولة في نفس المشروع."
        raw.contains("PERMISSION_DENIED", true) -> "مسموحش للعملية دي (راجع قواعد فايربيز)"
        raw.contains("UNAVAILABLE", true) -> "السيرفر مش متاح دلوقتي"
        else -> raw
    }
}
