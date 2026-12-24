package com.moaz.sahaby

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
    me: Member,
    onLogout: () -> Unit,
    onGame: () -> Unit,
    onBoard: () -> Unit,
    onSaved: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var emoji by remember { mutableStateOf(me.emoji) }
    var color by remember { mutableStateOf(me.color) }
    var bio by remember { mutableStateOf("") }
    var birthday by remember { mutableStateOf("") }
    var game by remember { mutableStateOf("") }
    var best by remember { mutableStateOf(0L) }
    var msg by remember { mutableStateOf("") }
    var err by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }

    LaunchedEffect(me.uid) {
        try {
            val d = Db.fs.collection("users").document(me.uid).get().await()
            bio = d.s("bio")
            birthday = d.s("birthday")
            game = d.s("game")
            emoji = d.s("emoji").ifBlank { me.emoji }
            color = d.s("color").ifBlank { me.color }
            best = runCatching { myBest(me.uid) }.getOrDefault(0L)
        } catch (e: Exception) {
            err = arabicError(e)
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        TopAppBar(title = { Text("أنا", fontWeight = FontWeight.Bold) })

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Avatar(emoji, color, 64.dp)
                Column(modifier = Modifier.padding(start = 12.dp)) {
                    Text(me.name, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    Text("أحسن نتيجة: " + if (best > 0L) best.toString() + " مللي" else "لسه", fontSize = 13.sp)
                }
            }

            Text("شكلك", fontSize = 15.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 16.dp))
            EMOJI_CHOICES.chunked(7).forEach { rowEmojis ->
                Row(modifier = Modifier.fillMaxWidth().padding(top = 4.dp)) {
                    rowEmojis.forEach { e ->
                        Box(
                            modifier = Modifier
                                .padding(2.dp)
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(if (e == emoji) colorOf(color) else colorOf("#22000000"))
                                .clickable { emoji = e },
                            contentAlignment = Alignment.Center
                        ) { Text(e, fontSize = 18.sp) }
                    }
                }
            }

            Text("لونك", fontSize = 15.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 14.dp))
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

            OutlinedTextField(
                value = bio,
                onValueChange = { if (it.length <= 200) bio = it },
                label = { Text("بايو (200 حرف)") },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 14.dp)
            )
            OutlinedTextField(
                value = birthday,
                onValueChange = { if (it.length <= 20) birthday = it },
                label = { Text("عيد الميلاد (اختياري)") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp)
            )
            OutlinedTextField(
                value = game,
                onValueChange = { if (it.length <= 40) game = it },
                label = { Text("لعبتك المفضلة") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp)
            )

            if (err.isNotEmpty()) NoteText(err, true)
            if (msg.isNotEmpty()) NoteText(msg)

            Button(
                onClick = {
                    if (busy) return@Button
                    busy = true
                    scope.launch {
                        try {
                            Db.fs.collection("users").document(me.uid).update(
                                mapOf(
                                    "emoji" to emoji,
                                    "color" to color,
                                    "bio" to bio.trim(),
                                    "birthday" to birthday.trim(),
                                    "game" to game.trim()
                                )
                            ).await()
                            msg = "اتحفظ ✓"
                            onSaved()
                        } catch (e: Exception) {
                            err = arabicError(e)
                        } finally {
                            busy = false
                        }
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 14.dp)
            ) { Text(if (busy) "بيحفظ..." else "احفظ") }

            Row(modifier = Modifier.fillMaxWidth().padding(top = 10.dp)) {
                OutlinedButton(onClick = onGame, modifier = Modifier.weight(1f)) { Text("اللعبة") }
                OutlinedButton(onClick = onBoard, modifier = Modifier.weight(1f).padding(start = 8.dp)) { Text("الترتيب") }
            }

            OutlinedButton(
                onClick = onLogout,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 20.dp)
            ) { Text("تسجيل خروج") }
        }
    }
}
