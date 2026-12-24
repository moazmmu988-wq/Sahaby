package com.moaz.sahaby

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.firebase.firestore.FieldValue
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UserScreen(uid: String, onBack: () -> Unit, onOpenChat: (String) -> Unit) {
    val me = LocalMe.current
    val scope = rememberCoroutineScope()
    var user by remember { mutableStateOf<UserRow?>(null) }
    var following by remember { mutableStateOf(false) }
    var best by remember { mutableStateOf(0L) }
    var err by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(true) }

    LaunchedEffect(uid) {
        try {
            val d = Db.fs.collection("users").document(uid).get().await()
            user = UserRow(
                uid = uid,
                name = d.s("name"),
                emoji = d.s("emoji").ifBlank { "🙂" },
                color = d.s("color").ifBlank { "#1B5E20" },
                bio = d.s("bio"),
                game = d.s("game"),
                birthday = d.s("birthday"),
                following = d.strs("following")
            )
            val mine = Db.fs.collection("users").document(me.uid).get().await()
            following = mine.strs("following").contains(uid)
            best = runCatching { myBest(uid) }.getOrDefault(0L)
        } catch (e: Exception) {
            err = arabicError(e)
        } finally {
            loading = false
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        TopAppBar(
            title = { Text(user?.name ?: "بروفايل", fontWeight = FontWeight.Bold) },
            navigationIcon = { TextButton(onClick = onBack) { Text("رجوع") } }
        )
        if (err.isNotEmpty()) NoteText(err, true)
        if (loading) {
            LoadingBox()
        } else {
            val u = user
            if (u == null) {
                EmptyNote("مفيش بروفايل بالاسم ده")
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Avatar(u.emoji, u.color, 64.dp)
                        Column(modifier = Modifier.padding(start = 12.dp)) {
                            Text(u.name, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                            Text(u.following.size.toString() + " متابَع", fontSize = 12.sp)
                        }
                    }
                    Text(u.bio.ifBlank { "مفيش بايو" }, fontSize = 15.sp, modifier = Modifier.padding(top = 14.dp))
                    if (u.game.isNotBlank()) {
                        Text("أحسن لعبة: " + u.game, fontSize = 14.sp, modifier = Modifier.padding(top = 8.dp))
                    }
                    if (u.birthday.isNotBlank()) {
                        Text("عيد الميلاد: " + u.birthday, fontSize = 14.sp, modifier = Modifier.padding(top = 4.dp))
                    }
                    if (best > 0L) {
                        Text("أحسن نتيجة في اللعبة: " + best.toString() + " مللي", fontSize = 14.sp, modifier = Modifier.padding(top = 4.dp))
                    }
                    if (u.uid != me.uid) {
                        Row(modifier = Modifier.fillMaxWidth().padding(top = 16.dp)) {
                            Button(
                                onClick = {
                                    scope.launch {
                                        try {
                                            val ref = Db.fs.collection("users").document(me.uid)
                                            if (following) {
                                                ref.update("following", FieldValue.arrayRemove(u.uid)).await()
                                            } else {
                                                ref.update("following", FieldValue.arrayUnion(u.uid)).await()
                                            }
                                            following = !following
                                        } catch (e: Exception) {
                                            err = arabicError(e)
                                        }
                                    }
                                },
                                modifier = Modifier.weight(1f)
                            ) { Text(if (following) "متابَع ✓" else "متابعة") }
                            Button(
                                onClick = {
                                    scope.launch {
                                        try {
                                            val other = Member(u.uid, u.name, u.emoji, u.color)
                                            val id = ensureDm(other)
                                            onOpenChat(id)
                                        } catch (e: Exception) {
                                            err = arabicError(e)
                                        }
                                    }
                                },
                                modifier = Modifier.weight(1f).padding(start = 8.dp)
                            ) { Text("💬 رسالة") }
                        }
                    }
                }
            }
        }
    }
}
