package com.moaz.sahaby

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.tasks.await

data class ScoreRow(val uid: String, val best: Long, val name: String, val emoji: String)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BoardScreen(onBack: () -> Unit) {
    var rows by remember { mutableStateOf(listOf<ScoreRow>()) }
    var loading by remember { mutableStateOf(true) }
    var err by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        try {
            val snap = Db.fs.collection("scores").orderBy("best").limit(20).get().await()
            rows = snap.documents.map {
                ScoreRow(it.id, it.l("best"), it.s("name"), it.s("emoji").ifBlank { "🙂" })
            }
        } catch (e: Exception) {
            err = arabicError(e)
        } finally {
            loading = false
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        TopAppBar(
            title = { Text("أحسن 20", fontWeight = FontWeight.Bold) },
            navigationIcon = { TextButton(onClick = onBack) { Text("رجوع") } }
        )
        if (err.isNotEmpty()) NoteText(err, true)
        if (loading) {
            LoadingBox()
        } else {
            if (rows.isEmpty()) EmptyNote("مفيش نتايج لسه. العب اللعبة وانت أول واحد.")
            LazyColumn(modifier = Modifier.fillMaxSize()) {
                items(rows, key = { it.uid }) { r ->
                    val place = rows.indexOf(r) + 1
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(place.toString(), fontSize = 16.sp, fontWeight = FontWeight.Bold)
                            Avatar(r.emoji, "#DDDDDD", 36.dp)
                            Text(r.name, fontSize = 15.sp, modifier = Modifier.weight(1f).padding(start = 10.dp))
                            Text(r.best.toString() + " مللي", fontSize = 13.sp)
                        }
                    }
                }
            }
        }
    }
}
