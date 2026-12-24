package com.moaz.sahaby

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatsScreen(onOpen: (String) -> Unit) {
    val me = LocalMe.current
    val scope = rememberCoroutineScope()
    val chats = remember { mutableStateListOf<Chat>() }
    val publicList = remember { mutableStateListOf<Chat>() }
    val users = remember { mutableStateMapOf<String, UserRow>() }
    var tab by remember { mutableStateOf(0) }
    var loading by remember { mutableStateOf(true) }
    var err by remember { mutableStateOf("") }
    var newGroup by remember { mutableStateOf(false) }
    var newPublic by remember { mutableStateOf(false) }

    suspend fun reload() {
        try {
            val us = fetchUsers()
            users.clear()
            us.forEach { users[it.uid] = it }
            val mine = allChats()
            chats.clear()
            chats.addAll(mine)
            val pub = publicChats()
            publicList.clear()
            publicList.addAll(pub)
            err = ""
        } catch (e: Exception) {
            err = arabicError(e)
        } finally {
            loading = false
        }
    }

    LaunchedEffect(Unit) { reload() }

    fun titleOf(c: Chat): String {
        if (c.type == "dm") {
            val other = c.members.firstOrNull { it != me.uid }
            return users[other ?: ""]?.name ?: "شات خاص"
        }
        return c.name.ifBlank { "جروب" }
    }

    fun emojiOf(c: Chat): String {
        if (c.type == "dm") {
            val other = c.members.firstOrNull { it != me.uid }
            return users[other ?: ""]?.emoji ?: "💬"
        }
        if (c.type == "public") return "🌍"
        return "👥"
    }

    Column(modifier = Modifier.fillMaxSize()) {
        TopAppBar(title = { Text("الشاتات", fontWeight = FontWeight.Bold) })

        TabRow(selectedTabIndex = tab) {
            Tab(selected = tab == 0, onClick = { tab = 0 }) { Text("شاتاتي", modifier = Modifier.padding(12.dp)) }
            Tab(selected = tab == 1, onClick = { tab = 1 }) { Text("شاتات عامة", modifier = Modifier.padding(12.dp)) }
        }

        Row(modifier = Modifier.fillMaxWidth().padding(8.dp)) {
            Button(onClick = { newGroup = true }, modifier = Modifier.weight(1f)) { Text("جروب جديد") }
            Button(onClick = { newPublic = true }, modifier = Modifier.weight(1f).padding(start = 6.dp)) { Text("شات عام") }
        }

        if (err.isNotEmpty()) NoteText(err, true)
        if (loading) {
            LoadingBox()
        } else if (tab == 0) {
            if (chats.isEmpty()) {
                EmptyNote("مفيش شاتات لسه. اعمل جروب أو ابعت رسالة لحد من صفحة الأعضاء.")
            }
            LazyColumn(modifier = Modifier.fillMaxSize()) {
                items(chats, key = { it.id }) { c ->
                    val unread = c.unread[me.uid] ?: 0L
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                            .clickable { onOpen(c.id) }
                    ) {
                        Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Avatar(emojiOf(c), "#DDDDDD", 42.dp)
                            Column(modifier = Modifier.weight(1f).padding(start = 10.dp)) {
                                Text(titleOf(c), fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                Text(c.lastText.ifBlank { "لسه مفيش رسايل" }, fontSize = 13.sp)
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(timeAgo(c.lastAt), fontSize = 11.sp)
                                if (unread > 0) {
                                    Text("● " + unread.toString(), color = colorOf("#C62828"), fontSize = 12.sp)
                                }
                            }
                        }
                    }
                }
            }
        } else {
            if (publicList.isEmpty()) {
                EmptyNote("مفيش شاتات عامة. اعمل واحد والناس تنضم.")
            }
            LazyColumn(modifier = Modifier.fillMaxSize()) {
                items(publicList, key = { it.id }) { c ->
                    val joined = c.members.contains(me.uid)
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Avatar("🌍", "#0277BD", 42.dp)
                            Column(modifier = Modifier.weight(1f).padding(start = 10.dp)) {
                                Text(c.name.ifBlank { "شات عام" }, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                Text(c.members.size.toString() + " عضو", fontSize = 12.sp)
                            }
                            if (joined) {
                                Button(onClick = { onOpen(c.id) }) { Text("افتح") }
                            } else {
                                Button(onClick = {
                                    scope.launch {
                                        try {
                                            Db.fs.collection("chats").document(c.id)
                                                .update("members", com.google.firebase.firestore.FieldValue.arrayUnion(me.uid))
                                                .await()
                                            reload()
                                        } catch (e: Exception) {
                                            err = arabicError(e)
                                        }
                                    }
                                }) { Text("انضم") }
                            }
                        }
                    }
                }
            }
        }
    }

    if (newGroup || newPublic) {
        NewChatDialog(
            isPublic = newPublic,
            users = users.values.toList(),
            me = me,
            onDismiss = { newGroup = false; newPublic = false },
            onCreated = { id ->
                newGroup = false
                newPublic = false
                onOpen(id)
            }
        )
    }
}

@Composable
fun NewChatDialog(
    isPublic: Boolean,
    users: List<UserRow>,
    me: Member,
    onDismiss: () -> Unit,
    onCreated: (String) -> Unit
) {
    val scope = rememberCoroutineScope()
    var name by remember { mutableStateOf("") }
    val selected = remember { mutableStateListOf<String>() }
    var err by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isPublic) "شات عام جديد" else "جروب جديد") },
        confirmButton = {
            TextButton(
                onClick = {
                    if (busy) return@TextButton
                    val title = name.trim()
                    if (title.isEmpty()) {
                        err = "اكتب اسم"
                        return@TextButton
                    }
                    busy = true
                    scope.launch {
                        try {
                            val members = mutableListOf(me.uid)
                            if (!isPublic) {
                                selected.forEach { if (!members.contains(it)) members.add(it) }
                            }
                            val ref = Db.fs.collection("chats").document()
                            ref.set(
                                mapOf(
                                    "type" to (if (isPublic) "public" else "group"),
                                    "name" to title,
                                    "members" to members,
                                    "lastText" to "",
                                    "lastAt" to System.currentTimeMillis(),
                                    "lastSender" to "",
                                    "unread" to emptyMap<String, Long>()
                                )
                            ).await()
                            onCreated(ref.id)
                        } catch (e: Exception) {
                            err = arabicError(e)
                        } finally {
                            busy = false
                        }
                    }
                }
            ) { Text(if (busy) "لحظة" else "اعمل") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء") } },
        text = {
            Column {
                OutlinedTextField(
                    value = name,
                    onValueChange = { if (it.length <= 40) name = it },
                    label = { Text("اسم الشات") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (!isPublic) {
                    Text("اختار الناس", fontSize = 14.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 10.dp))
                    LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 320.dp)) {
                        items(users.filter { it.uid != me.uid }, key = { it.uid }) { u ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        if (selected.contains(u.uid)) selected.remove(u.uid) else selected.add(u.uid)
                                    },
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(checked = selected.contains(u.uid), onCheckedChange = {
                                    if (selected.contains(u.uid)) selected.remove(u.uid) else selected.add(u.uid)
                                })
                                Text(u.emoji + " " + u.name, fontSize = 15.sp)
                            }
                        }
                    }
                }
                if (err.isNotEmpty()) NoteText(err, true)
            }
        }
    )
}
