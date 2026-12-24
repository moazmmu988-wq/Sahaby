package com.moaz.sahaby

import android.os.SystemClock
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.random.Random
import kotlinx.coroutines.tasks.await

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GameScreen(onBack: () -> Unit) {
    val me = LocalMe.current
    val scope = rememberCoroutineScope()

    var phase by remember { mutableStateOf("ready") }
    var times by remember { mutableStateOf(listOf<Long>()) }
    var round by remember { mutableStateOf(0) }
    var goAt by remember { mutableStateOf(0L) }
    var msg by remember { mutableStateOf("اضغط ابدأ، وبعدين دوس أول ما اللون يبقى أخضر.") }
    var best by remember { mutableStateOf(0L) }
    var saved by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        best = runCatching { myBest(me.uid) }.getOrDefault(0L)
    }

    LaunchedEffect(phase, round) {
        if (phase == "wait") {
            delay(Random.nextLong(1200L, 3500L))
            goAt = SystemClock.elapsedRealtime()
            phase = "go"
        }
    }

    val bg = when (phase) {
        "go" -> colorOf("#43A047")
        "wait" -> colorOf("#C62828")
        else -> colorOf("#37474F")
    }

    Column(modifier = Modifier.fillMaxSize()) {
        TopAppBar(
            title = { Text("لعبة رد الفعل", fontWeight = FontWeight.Bold) },
            navigationIcon = { TextButton(onClick = onBack) { Text("رجوع") } }
        )
        Column(modifier = Modifier.padding(16.dp)) {
            Text("5 جولات. النتيجة متوسط الزمن بالمللي، والأقل أحسن.", fontSize = 13.sp)
            Text(
                "أحسن نتيجة عندك: " + if (best > 0L) best.toString() + " مللي" else "لسه",
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 16.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(bg)
                    .clickable {
                        when (phase) {
                            "ready" -> {
                                times = emptyList()
                                round = 1
                                saved = ""
                                msg = "استنى... متدوسش دلوقتي"
                                phase = "wait"
                            }
                            "wait" -> {
                                msg = "بدري! استنى اللون الأخضر. اضغط ابدأ تاني."
                                phase = "ready"
                            }
                            "go" -> {
                                val t = SystemClock.elapsedRealtime() - goAt
                                val newTimes = times + t
                                times = newTimes
                                if (round >= 5) {
                                    phase = "done"
                                    val avg = newTimes.sum() / newTimes.size
                                    msg = "خلصت. متوسطك " + avg.toString() + " مللي"
                                    scope.launch {
                                        try {
                                            val current = runCatching { myBest(me.uid) }.getOrDefault(0L)
                                            if (current == 0L || avg < current) {
                                                Db.fs.collection("scores").document(me.uid).set(
                                                    mapOf(
                                                        "best" to avg,
                                                        "name" to me.name,
                                                        "emoji" to me.emoji,
                                                        "at" to System.currentTimeMillis()
                                                    )
                                                ).await()
                                                Db.fs.collection("users").document(me.uid)
                                                    .update("bestScore", avg).await()
                                                best = avg
                                                saved = "أحسن نتيجة جديدة ✓"
                                            } else {
                                                saved = "أحسن نتيجة عندك " + current.toString() + " مللي، مجبتش أحسن."
                                            }
                                        } catch (e: Exception) {
                                            saved = arabicError(e)
                                        }
                                    }
                                } else {
                                    round += 1
                                    msg = "الجولة " + round.toString() + " من 5: استنى..."
                                    phase = "wait"
                                }
                            }
                            else -> {
                                times = emptyList()
                                round = 1
                                msg = "استنى..."
                                phase = "wait"
                            }
                        }
                    }
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 60.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = when (phase) {
                            "ready" -> "ابدأ"
                            "wait" -> "استنى"
                            "go" -> "دوس!"
                            else -> "خلصت"
                        },
                        fontSize = 30.sp,
                        fontWeight = FontWeight.Bold,
                        color = androidx.compose.ui.graphics.Color.White,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = "الجولة " + round.toString() + " / 5",
                        fontSize = 14.sp,
                        color = androidx.compose.ui.graphics.Color.White
                    )
                }
            }
            Text(msg, fontSize = 14.sp, modifier = Modifier.padding(top = 14.dp))
            if (saved.isNotEmpty()) {
                Text(saved, fontSize = 14.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 6.dp))
            }
            if (times.isNotEmpty()) {
                Text("جولاتك: " + times.joinToString(" / ") { it.toString() }, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp))
            }
        }
    }
}
