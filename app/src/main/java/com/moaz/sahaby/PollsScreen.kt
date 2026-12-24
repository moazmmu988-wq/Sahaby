package com.moaz.sahaby

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PollsScreen() {
    val me = LocalMe.current
    val scope = rememberCoroutineScope()
    val polls = remember { mutableStateListOf<Poll>() }
    var loading by remember { mutableStateOf(true) }
    var err by remember { mutableStateOf("") }
    var creating by remember { mutableStateOf(false) }

    suspend fun load() {
        try {
            val snap = Db.fs.collection("polls")
                .orderBy("at", com.google.firebase.firestore.Query.Direction.DESCENDING)
                .limit(30)
                .get()
                .await()
            polls.clear()
            snap.documents.forEach { polls.add(toPoll(it)) }
            err = ""
        } catch (e: Exception) {
            err = arabicError(e)
        } finally {
            loading = false
        }
    }

    LaunchedEffect(Unit) { load() }

    fun vote(p: Poll, index: Int) {
        scope.launch {
            try {
                if (p.voters.contains(me.uid)) {
                    err = "انت صوتت في التصويت ده خلاص"
                    return@launch
                }
                val counts = p.counts.toMutableList()
                while (counts.size < p.options.size) counts.add(0L)
                counts[index] = counts[index] + 1
                val batch = Db.fs.batch()
                batch.set(
                    Db.fs.collection("polls").document(p.id).collection("votes").document(me.uid),
                    mapOf("uid" to me.uid, "option" to index.toLong(), "at" to System.currentTimeMillis())
                )
                batch.update(
                    Db.fs.collection("polls").document(p.id),
                    mapOf(
                        "counts" to counts,
                        "voters" to (p.voters + me.uid)
                    )
                )
                batch.commit().await()
                load()
            } catch (e: Exception) {
                err = arabicError(e)
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        TopAppBar(title = { Text("التصويتات", fontWeight = FontWeight.Bold) })
        Button(
            onClick = { creating = true },
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp)
        ) { Text("تصويت جديد") }

        if (err.isNotEmpty()) NoteText(err, true)
        if (loading) {
            LoadingBox()
        } else {
            if (polls.isEmpty()) EmptyNote("مفيش تصويتات لسه. اعمل واحد واسأل الدايرة.")
            LazyColumn(modifier = Modifier.fillMaxSize()) {
                items(polls, key = { it.id }) { p ->
                    val voted = p.voters.contains(me.uid)
                    val total = p.counts.sum()
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(p.question, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                            Text("من " + p.authorName, fontSize = 11.sp)
                            p.options.forEachIndexed { i, opt ->
                                val count = if (i < p.counts.size) p.counts[i] else 0L
                                val pct = if (total > 0L) (count * 100 / total) else 0L
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 6.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(colorOf("#F1F1E6"))
                                        .clickable { if (!voted) vote(p, i) }
                                        .padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(opt, fontSize = 14.sp, modifier = Modifier.weight(1f))
                                    if (voted) {
                                        Text(count.toString() + " (" + pct.toString() + "%)", fontSize = 13.sp)
                                    }
                                }
                            }
                            if (voted) {
                                Text("صوتك اتسجل، النتيجة فوق", fontSize = 11.sp, modifier = Modifier.padding(top = 6.dp))
                            }
                        }
                    }
                }
            }
        }
    }

    if (creating) {
        NewPollDialog(
            me = me,
            onDismiss = { creating = false },
            onCreated = {
                creating = false
                scope.launch { load() }
            }
        )
    }
}

@Composable
fun NewPollDialog(me: Member, onDismiss: () -> Unit, onCreated: () -> Unit) {
    val scope = rememberCoroutineScope()
    var question by remember { mutableStateOf("") }
    val options = remember { mutableStateListOf("", "") }
    var err by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("تصويت جديد") },
        confirmButton = {
            TextButton(
                onClick = {
                    if (busy) return@TextButton
                    val q = question.trim()
                    val clean = options.map { it.trim() }.filter { it.isNotEmpty() }
                    if (q.isEmpty()) {
                        err = "اكتب السؤال"
                        return@TextButton
                    }
                    if (clean.size < 2) {
                        err = "محتاج اختيارين على الأقل"
                        return@TextButton
                    }
                    busy = true
                    scope.launch {
                        try {
                            Db.fs.collection("polls").add(
                                mapOf(
                                    "question" to q,
                                    "options" to clean,
                                    "counts" to clean.map { 0L },
                                    "voters" to emptyList<String>(),
                                    "author" to me.uid,
                                    "authorName" to me.name,
                                    "at" to System.currentTimeMillis()
                                )
                            ).await()
                            onCreated()
                        } catch (e: Exception) {
                            err = arabicError(e)
                        } finally {
                            busy = false
                        }
                    }
                }
            ) { Text(if (busy) "لحظة" else "انشر") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء") } },
        text = {
            Column {
                OutlinedTextField(
                    value = question,
                    onValueChange = { if (it.length <= 120) question = it },
                    label = { Text("السؤال") },
                    modifier = Modifier.fillMaxWidth()
                )
                options.forEachIndexed { i, value ->
                    OutlinedTextField(
                        value = value,
                        onValueChange = { options[i] = it },
                        label = { Text("اختيار " + (i + 1).toString()) },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp)
                    )
                }
                if (options.size < 4) {
                    TextButton(onClick = { options.add("") }) { Text("ضيف اختيار") }
                }
                if (err.isNotEmpty()) NoteText(err, true)
            }
        }
    )
}
