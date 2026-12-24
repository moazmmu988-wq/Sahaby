package com.moaz.sahaby

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.firebase.firestore.FieldValue
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FriendsScreen(onOpenUser: (String) -> Unit) {
    val me = LocalMe.current
    val scope = rememberCoroutineScope()
    var users by remember { mutableStateOf(listOf<UserRow>()) }
    var loading by remember { mutableStateOf(true) }
    var err by remember { mutableStateOf("") }
    var query by remember { mutableStateOf("") }
    var following by remember { mutableStateOf(listOf<String>()) }

    suspend fun load() {
        try {
            val list = fetchUsers()
            users = list
            following = list.firstOrNull { it.uid == me.uid }?.following ?: emptyList()
            err = ""
        } catch (e: Exception) {
            err = arabicError(e)
        } finally {
            loading = false
        }
    }

    LaunchedEffect(Unit) { load() }

    fun toggleFollow(target: String) {
        scope.launch {
            try {
                val nowFollowing = following.contains(target)
                val ref = Db.fs.collection("users").document(me.uid)
                if (nowFollowing) {
                    ref.update("following", FieldValue.arrayRemove(target)).await()
                } else {
                    ref.update("following", FieldValue.arrayUnion(target)).await()
                }
                following = if (nowFollowing) following - target else following + target
            } catch (e: Exception) {
                err = arabicError(e)
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        TopAppBar(title = { Text("الأعضاء", fontWeight = FontWeight.Bold) })

        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text("دوّر على حد") },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp)
        )

        if (err.isNotEmpty()) NoteText(err, true)
        if (loading) {
            LoadingBox()
        } else {
            val shown = users.filter { query.isBlank() || it.name.contains(query, true) }
            LazyColumn(modifier = Modifier.fillMaxSize()) {
                items(shown, key = { it.uid }) { u ->
                    val isMe = u.uid == me.uid
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                            .clickable { onOpenUser(u.uid) }
                    ) {
                        Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Avatar(u.emoji, u.color, 42.dp)
                            Column(modifier = Modifier.weight(1f).padding(start = 10.dp)) {
                                Text(u.name + if (isMe) " (انت)" else "", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                Text(u.bio.ifBlank { "مفيش بايو" }, fontSize = 12.sp)
                                Text(u.following.size.toString() + " متابَع", fontSize = 11.sp)
                            }
                            if (!isMe) {
                                Button(onClick = { toggleFollow(u.uid) }) {
                                    Text(if (following.contains(u.uid)) "متابَع ✓" else "متابعة", fontSize = 12.sp)
                                }
                            }
                        }
                    }
                }
                item { EmptyNote("لو حد ناقص، ابعتله كود الدعوة من صاحب الدايرة. الكود مش موجود في التطبيق.") }
            }
        }
    }
}
