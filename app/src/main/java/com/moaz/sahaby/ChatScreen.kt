package com.moaz.sahaby

import android.Manifest
import android.content.pm.PackageManager
import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.Query
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatScreen(chatId: String, onBack: () -> Unit) {
    val me = LocalMe.current
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()

    val msgs = remember { mutableStateListOf<Msg>() }
    var members by remember { mutableStateOf(listOf<String>()) }
    var chatName by remember { mutableStateOf("شات") }
    var chatType by remember { mutableStateOf("") }
    var oldest by remember { mutableStateOf<DocumentSnapshot?>(null) }
    var text by remember { mutableStateOf("") }
    var err by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(true) }
    var recording by remember { mutableStateOf(false) }
    var recSecs by remember { mutableStateOf(0) }
    var playing by remember { mutableStateOf("") }
    var addPeople by remember { mutableStateOf(false) }

    val recorder = remember { VoiceRecorder(ctx) }
    val player = remember { VoicePlayer(ctx) }

    DisposableEffect(chatId) {
        onDispose { player.stop() }
    }

    LaunchedEffect(chatId) {
        try {
            val d = Db.fs.collection("chats").document(chatId).get().await()
            members = d.strs("members")
            chatType = d.s("type")
            var title = d.s("name")
            if (chatType == "dm") {
                val other = members.firstOrNull { it != me.uid }
                if (other != null) {
                    val u = Db.fs.collection("users").document(other).get().await()
                    title = u.s("name").ifBlank { "شات خاص" }
                }
            }
            chatName = title.ifBlank { "شات" }
            markRead(chatId, me.uid)
        } catch (e: Exception) {
            err = arabicError(e)
        }
        loading = false
    }

    DisposableEffect(chatId) {
        val reg = Db.fs.collection("chats").document(chatId).collection("messages")
            .orderBy("at", Query.Direction.DESCENDING)
            .limit(30)
            .addSnapshotListener { snap, e ->
                if (e != null) {
                    err = arabicError(e)
                    return@addSnapshotListener
                }
                if (snap != null) {
                    msgs.clear()
                    snap.documents.forEach { msgs.add(toMsg(it)) }
                    oldest = snap.documents.lastOrNull()
                    val newest = snap.documents.firstOrNull()
                    if (newest != null && newest.s("sender") != me.uid) {
                        scope.launch {
                            try {
                                markRead(chatId, me.uid)
                            } catch (ignored: Exception) {
                            }
                        }
                    }
                }
            }
        onDispose { reg.remove() }
    }

    fun startRec() {
        if (!recorder.start()) {
            err = "مش قادر أفتح المايك"
            return
        }
        recSecs = 0
        recording = true
    }

    fun finishRec() {
        if (!recording) return
        recording = false
        val f = recorder.stop() ?: return
        val secs = recSecs
        scope.launch {
            try {
                val bytes = f.readBytes()
                if (bytes.size > 600000) {
                    err = "التسجيل طويل أوي، جرّب أقصر"
                    f.delete()
                    return@launch
                }
                val b64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
                val vref = Db.fs.collection("chats").document(chatId).collection("voice").document()
                vref.set(
                    mapOf(
                        "data" to b64,
                        "secs" to secs.toLong(),
                        "owner" to me.uid,
                        "at" to System.currentTimeMillis()
                    )
                ).await()
                sendMessage(chatId, members, me, "", vref.id, secs.toLong())
                f.delete()
            } catch (e: Exception) {
                err = arabicError(e)
            }
        }
    }

    val permLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) startRec() else err = "لازم تسمح بالمايك عشان الرسايل الصوتية"
    }

    LaunchedEffect(recording) {
        if (recording) {
            for (i in 1..30) {
                delay(1000L)
                recSecs = i
                if (!recording) break
            }
            if (recording) finishRec()
        }
    }

    fun playVoice(m: Msg) {
        if (playing.isNotEmpty()) return
        playing = m.id
        scope.launch {
            try {
                val d = Db.fs.collection("chats").document(chatId)
                    .collection("voice").document(m.voiceId).get().await()
                val data = d.s("data")
                if (data.isBlank()) {
                    err = "الرسالة الصوتية دي مش موجودة"
                    playing = ""
                } else {
                    player.play(data) { playing = "" }
                }
            } catch (e: Exception) {
                err = arabicError(e)
                playing = ""
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        TopAppBar(
            title = {
                Column {
                    Text(chatName, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    if (chatType != "dm") Text(members.size.toString() + " عضو", fontSize = 11.sp)
                }
            },
            navigationIcon = {
                TextButton(onClick = onBack) { Text("رجوع") }
            },
            actions = {
                if (chatType == "group") {
                    TextButton(onClick = { addPeople = true }) { Text("➕") }
                }
            }
        )

        if (err.isNotEmpty()) NoteText(err, true)

        if (loading) {
            LoadingBox()
        } else {
            LazyColumn(modifier = Modifier.weight(1f).fillMaxWidth()) {
                item {
                    if (oldest != null) {
                        TextButton(
                            onClick = {
                                scope.launch {
                                    try {
                                        val snap = Db.fs.collection("chats").document(chatId)
                                            .collection("messages")
                                            .orderBy("at", Query.Direction.DESCENDING)
                                            .startAfter(oldest)
                                            .limit(30)
                                            .get()
                                            .await()
                                        val extra = snap.documents.map { toMsg(it) }
                                        msgs.addAll(extra)
                                        oldest = snap.documents.lastOrNull() ?: oldest
                                    } catch (e: Exception) {
                                        err = arabicError(e)
                                    }
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("حمّل رسايل أقدم") }
                    }
                }
                items(msgs.reversed(), key = { it.id }) { m ->
                    val mine = m.sender == me.uid
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 3.dp),
                        horizontalArrangement = if (mine) androidx.compose.foundation.layout.Arrangement.End else androidx.compose.foundation.layout.Arrangement.Start
                    ) {
                        Column(
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (mine) colorOf("#DCEDC8") else colorOf("#FFFFFF"))
                                .padding(10.dp)
                        ) {
                            if (!mine) Text(m.senderName, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            if (m.voiceId.isNotBlank()) {
                                Box(modifier = Modifier.clickable { playVoice(m) }) {
                                    Text(
                                        if (playing == m.id) "🔊 بيشتغل..." else "▶️ رسالة صوتية " + m.voiceSecs.toString() + "ث",
                                        fontSize = 15.sp
                                    )
                                }
                            } else {
                                Text(m.text, fontSize = 15.sp)
                            }
                            Text(timeAgo(m.at), fontSize = 10.sp)
                        }
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = text,
                    onValueChange = { if (it.length <= 500) text = it },
                    placeholder = { Text("اكتب رسالة") },
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = {
                        if (recording) {
                            finishRec()
                        } else {
                            val ok = ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) ==
                                PackageManager.PERMISSION_GRANTED
                            if (ok) startRec() else permLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        }
                    }
                ) {
                    Text(if (recording) "⏹️ " + recSecs.toString() else "🎤", fontSize = 20.sp)
                }
                IconButton(
                    onClick = {
                        val body = text.trim()
                        if (body.isEmpty()) return@IconButton
                        text = ""
                        scope.launch {
                            try {
                                sendMessage(chatId, members, me, body)
                            } catch (e: Exception) {
                                err = arabicError(e)
                            }
                        }
                    }
                ) { Text("➡️", fontSize = 20.sp) }
            }
        }
    }

    if (addPeople) {
        AddPeopleDialog(
            chatId = chatId,
            me = me,
            existing = members,
            onDismiss = { addPeople = false },
            onAdded = { newMembers ->
                members = newMembers
                addPeople = false
            }
        )
    }
}

@Composable
fun AddPeopleDialog(
    chatId: String,
    me: Member,
    existing: List<String>,
    onDismiss: () -> Unit,
    onAdded: (List<String>) -> Unit
) {
    val scope = rememberCoroutineScope()
    var users by remember { mutableStateOf(listOf<UserRow>()) }
    val selected = remember { mutableStateListOf<String>() }
    var err by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        users = runCatching { fetchUsers() }.getOrDefault(listOf())
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("ضيف ناس للجروب") },
        confirmButton = {
            TextButton(
                onClick = {
                    if (busy || selected.isEmpty()) return@TextButton
                    busy = true
                    scope.launch {
                        try {
                            val ref = Db.fs.collection("chats").document(chatId)
                            selected.forEach { uid ->
                                ref.update("members", FieldValue.arrayUnion(uid)).await()
                            }
                            onAdded(existing + selected)
                        } catch (e: Exception) {
                            err = arabicError(e)
                        } finally {
                            busy = false
                        }
                    }
                }
            ) { Text(if (busy) "لحظة" else "ضيف") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء") } },
        text = {
            Column {
                LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 320.dp)) {
                    items(users.filter { it.uid != me.uid && !existing.contains(it.uid) }, key = { it.uid }) { u ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    if (selected.contains(u.uid)) selected.remove(u.uid) else selected.add(u.uid)
                                },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = selected.contains(u.uid),
                                onCheckedChange = {
                                    if (selected.contains(u.uid)) selected.remove(u.uid) else selected.add(u.uid)
                                }
                            )
                            Text(u.emoji + " " + u.name, fontSize = 15.sp)
                        }
                    }
                }
                if (err.isNotEmpty()) NoteText(err, true)
            }
        }
    )
}
