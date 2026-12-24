package com.moaz.sahaby

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FeedScreen() {
    val me = LocalMe.current
    val scope = rememberCoroutineScope()
    val posts = remember { mutableStateListOf<Post>() }
    var lastDoc by remember { mutableStateOf<DocumentSnapshot?>(null) }
    var loading by remember { mutableStateOf(true) }
    var hasMore by remember { mutableStateOf(false) }
    var text by remember { mutableStateOf("") }
    var err by remember { mutableStateOf("") }
    var commentsFor by remember { mutableStateOf<Post?>(null) }

    suspend fun load(first: Boolean) {
        try {
            val base = latestPostsQuery()
            val q = if (first) base else base.startAfter(lastDoc)
            val snap = q.get().await()
            if (first) posts.clear()
            snap.documents.forEach { posts.add(toPost(it)) }
            lastDoc = snap.documents.lastOrNull() ?: lastDoc
            hasMore = snap.size() >= 30
            err = ""
        } catch (e: Exception) {
            err = arabicError(e)
        } finally {
            loading = false
        }
    }

    LaunchedEffect(Unit) { load(true) }

    Column(modifier = Modifier.fillMaxSize()) {
        TopAppBar(title = { Text("أخبار الدايرة", fontWeight = FontWeight.Bold) })

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = text,
                onValueChange = { if (it.length <= 500) text = it },
                placeholder = { Text("اكتب حاجة للدايرة...") },
                modifier = Modifier.weight(1f)
            )
            Button(
                onClick = {
                    val body = text.trim()
                    if (body.isEmpty()) return@Button
                    scope.launch {
                        try {
                            Db.fs.collection("posts").add(
                                mapOf(
                                    "author" to me.uid,
                                    "authorName" to me.name,
                                    "authorEmoji" to me.emoji,
                                    "text" to body,
                                    "at" to System.currentTimeMillis(),
                                    "likes" to emptyList<String>(),
                                    "commentCount" to 0L
                                )
                            ).await()
                            text = ""
                            load(true)
                        } catch (e: Exception) {
                            err = arabicError(e)
                        }
                    }
                },
                modifier = Modifier.padding(start = 6.dp)
            ) { Text("نشر") }
        }
        if (text.isNotEmpty()) {
            Text((500 - text.length).toString() + " حرف فاضل", fontSize = 11.sp, modifier = Modifier.padding(start = 16.dp))
        }
        if (err.isNotEmpty()) NoteText(err, true)

        if (loading) {
            LoadingBox()
        } else {
            LazyColumn(modifier = Modifier.fillMaxSize()) {
                items(posts, key = { it.id }) { p ->
                    PostCard(
                        post = p,
                        liked = p.likes.contains(me.uid),
                        onLike = {
                            scope.launch {
                                try {
                                    val ref = Db.fs.collection("posts").document(p.id)
                                    val nowLiked = p.likes.contains(me.uid)
                                    if (nowLiked) {
                                        ref.update("likes", FieldValue.arrayRemove(me.uid)).await()
                                    } else {
                                        ref.update("likes", FieldValue.arrayUnion(me.uid)).await()
                                    }
                                    val idx = posts.indexOfFirst { it.id == p.id }
                                    if (idx >= 0) {
                                        val newLikes = if (nowLiked) p.likes - me.uid else p.likes + me.uid
                                        posts[idx] = p.copy(likes = newLikes)
                                    }
                                } catch (e: Exception) {
                                    err = arabicError(e)
                                }
                            }
                        },
                        onComments = { commentsFor = p }
                    )
                }
                item {
                    if (hasMore) {
                        TextButton(
                            onClick = { scope.launch { load(false) } },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("حمّل بوستات أقدم") }
                    } else {
                        EmptyNote("خلصت البوستات. اكتب حاجة جديدة.")
                    }
                }
            }
        }
    }

    val openPost = commentsFor
    if (openPost != null) {
        CommentsDialog(
            post = openPost,
            onDismiss = { commentsFor = null },
            onCountChange = { newCount ->
                val idx = posts.indexOfFirst { it.id == openPost.id }
                if (idx >= 0) posts[idx] = posts[idx].copy(commentCount = newCount)
            }
        )
    }
}

@Composable
fun PostCard(post: Post, liked: Boolean, onLike: () -> Unit, onComments: () -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Avatar(post.authorEmoji, "#EEEEEE", 36.dp)
                Column(modifier = Modifier.padding(start = 8.dp)) {
                    Text(post.authorName, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    Text(timeAgo(post.at), fontSize = 11.sp)
                }
            }
            Text(post.text, fontSize = 15.sp, modifier = Modifier.padding(top = 8.dp))
            Row(modifier = Modifier.fillMaxWidth().padding(top = 10.dp)) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(20.dp))
                        .background(if (liked) colorOf("#FFE0B2") else colorOf("#00000000"))
                        .clickable { onLike() }
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text(if (liked) "❤️ " + post.likes.size.toString() else "🤍 " + post.likes.size.toString(), fontSize = 14.sp)
                }
                Box(
                    modifier = Modifier
                        .padding(start = 8.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .clickable { onComments() }
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text("💬 " + post.commentCount.toString(), fontSize = 14.sp)
                }
            }
        }
    }
}

@Composable
fun CommentsDialog(post: Post, onDismiss: () -> Unit, onCountChange: (Long) -> Unit) {
    val me = LocalMe.current
    val scope = rememberCoroutineScope()
    val list = remember { mutableStateListOf<Comment>() }
    var text by remember { mutableStateOf("") }
    var err by remember { mutableStateOf("") }
    var count by remember { mutableStateOf(post.commentCount) }

    LaunchedEffect(post.id) {
        try {
            val snap = Db.fs.collection("posts").document(post.id).collection("comments")
                .orderBy("at", com.google.firebase.firestore.Query.Direction.ASCENDING)
                .limit(50)
                .get()
                .await()
            snap.documents.forEach { d ->
                list.add(
                    Comment(
                        id = d.id,
                        author = d.s("author"),
                        authorName = d.s("authorName"),
                        text = d.s("text"),
                        at = d.l("at")
                    )
                )
            }
        } catch (e: Exception) {
            err = arabicError(e)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton(onClick = onDismiss) { Text("قفل") } },
        title = { Text("تعليقات") },
        text = {
            Column {
                LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 320.dp).padding(bottom = 8.dp)) {
                    items(list, key = { it.id }) { c ->
                        Row(modifier = Modifier.padding(vertical = 4.dp)) {
                            Text(c.authorName + ": ", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            Text(c.text, fontSize = 14.sp)
                        }
                    }
                }
                if (err.isNotEmpty()) NoteText(err, true)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = text,
                        onValueChange = { if (it.length <= 300) text = it },
                        placeholder = { Text("اكتب تعليق") },
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(
                        onClick = {
                            val body = text.trim()
                            if (body.isEmpty()) return@TextButton
                            scope.launch {
                                try {
                                    val postRef = Db.fs.collection("posts").document(post.id)
                                    postRef.collection("comments").add(
                                        mapOf(
                                            "author" to me.uid,
                                            "authorName" to me.name,
                                            "text" to body,
                                            "at" to System.currentTimeMillis()
                                        )
                                    ).await()
                                    postRef.update("commentCount", FieldValue.increment(1L)).await()
                                    list.add(
                                        Comment(
                                            id = System.currentTimeMillis().toString(),
                                            author = me.uid,
                                            authorName = me.name,
                                            text = body,
                                            at = System.currentTimeMillis()
                                        )
                                    )
                                    count += 1
                                    onCountChange(count)
                                    text = ""
                                } catch (e: Exception) {
                                    err = arabicError(e)
                                }
                            }
                        }
                    ) { Text("أضف") }
                }
            }
        }
    )
}
