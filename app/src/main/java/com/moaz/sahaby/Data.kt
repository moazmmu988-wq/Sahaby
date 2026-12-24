package com.moaz.sahaby

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

val EMOJI_CHOICES = listOf(
    "😀", "😎", "🦁", "🐺", "🐯", "🐼", "🦊", "🐸", "🐵", "🦅",
    "🐬", "🐝", "🌙", "⭐", "🔥", "⚡", "🍀", "🎮", "🎧", "👑"
)

val COLOR_CHOICES = listOf(
    "#1B5E20", "#2E7D32", "#00695C", "#0277BD", "#283593", "#4527A0",
    "#6A1B9A", "#AD1457", "#C62828", "#EF6C00", "#F9A825", "#5D4037",
    "#37474F", "#00838F", "#558B2F", "#D84315"
)

object Db {
    val fs: FirebaseFirestore get() = FirebaseFirestore.getInstance()
    val auth: FirebaseAuth get() = FirebaseAuth.getInstance()
    val myUid: String get() = auth.currentUser?.uid ?: ""
}

fun DocumentSnapshot.s(key: String): String = getString(key) ?: ""
fun DocumentSnapshot.l(key: String): Long = getLong(key) ?: 0L
fun DocumentSnapshot.strs(key: String): List<String> =
    (get(key) as? List<*>)?.mapNotNull { it as? String } ?: emptyList()

fun DocumentSnapshot.longs(key: String): List<Long> =
    (get(key) as? List<*>)?.map { (it as? Number)?.toLong() ?: 0L } ?: emptyList()

fun DocumentSnapshot.unreadMap(): Map<String, Long> {
    val raw = get("unread") as? Map<*, *> ?: return emptyMap()
    val out = mutableMapOf<String, Long>()
    raw.forEach { (k, v) ->
        val key = k as? String ?: return@forEach
        out[key] = (v as? Number)?.toLong() ?: 0L
    }
    return out
}

data class Member(val uid: String, val name: String, val emoji: String, val color: String)

data class UserRow(
    val uid: String,
    val name: String,
    val emoji: String,
    val color: String,
    val bio: String,
    val game: String,
    val birthday: String,
    val following: List<String>
)

data class Post(
    val id: String,
    val author: String,
    val authorName: String,
    val authorEmoji: String,
    val text: String,
    val at: Long,
    val likes: List<String>,
    val commentCount: Long
)

data class Chat(
    val id: String,
    val type: String,
    val name: String,
    val members: List<String>,
    val lastText: String,
    val lastAt: Long,
    val lastSender: String,
    val unread: Map<String, Long>
)

data class Msg(
    val id: String,
    val sender: String,
    val senderName: String,
    val text: String,
    val at: Long,
    val voiceId: String,
    val voiceSecs: Long
)

data class Comment(val id: String, val author: String, val authorName: String, val text: String, val at: Long)

data class Poll(
    val id: String,
    val question: String,
    val options: List<String>,
    val counts: List<Long>,
    val voters: List<String>,
    val authorName: String,
    val at: Long
)

fun toPost(d: DocumentSnapshot): Post = Post(
    id = d.id,
    author = d.s("author"),
    authorName = d.s("authorName"),
    authorEmoji = d.s("authorEmoji"),
    text = d.s("text"),
    at = d.l("at"),
    likes = d.strs("likes"),
    commentCount = d.l("commentCount")
)

fun toChat(d: DocumentSnapshot): Chat = Chat(
    id = d.id,
    type = d.s("type"),
    name = d.s("name"),
    members = d.strs("members"),
    lastText = d.s("lastText"),
    lastAt = d.l("lastAt"),
    lastSender = d.s("lastSender"),
    unread = d.unreadMap()
)

fun toMsg(d: DocumentSnapshot): Msg = Msg(
    id = d.id,
    sender = d.s("sender"),
    senderName = d.s("senderName"),
    text = d.s("text"),
    at = d.l("at"),
    voiceId = d.s("voiceId"),
    voiceSecs = d.l("voiceSecs")
)

fun toPoll(d: DocumentSnapshot): Poll = Poll(
    id = d.id,
    question = d.s("question"),
    options = d.strs("options"),
    counts = d.longs("counts"),
    voters = d.strs("voters"),
    authorName = d.s("authorName"),
    at = d.l("at")
)

fun timeAgo(ms: Long): String {
    if (ms <= 0L) return ""
    val diff = System.currentTimeMillis() - ms
    return when {
        diff < 60_000L -> "الآن"
        diff < 3_600_000L -> (diff / 60_000L).toString() + " د"
        diff < 86_400_000L -> (diff / 3_600_000L).toString() + " س"
        else -> SimpleDateFormat("d/M", Locale.US).format(Date(ms))
    }
}

fun usernameToEmail(username: String): String = username.trim().lowercase(Locale.US) + "@friends.local"

suspend fun doSignUp(username: String, password: String, code: String, emoji: String, color: String): Member {
    val lower = username.trim().lowercase(Locale.US)
    if (!Regex("^[a-z0-9_]{3,15}$").matches(lower)) {
        throw IllegalStateException("اسم المستخدم لازم من 3 لـ 15 حرف إنجليزي صغير أو أرقام أو _")
    }
    if (password.length < 6) {
        throw IllegalStateException("الباسورد لازم 6 حروف على الأقل")
    }
    if (code.trim().length < 4) {
        throw IllegalStateException("اكتب كود الدعوة اللي صاحب الدايرة باعتهولك")
    }

    val fs = Db.fs

    val res = Db.auth.createUserWithEmailAndPassword(usernameToEmail(lower), password).await()
    val uid = res.user?.uid ?: throw IllegalStateException("مش عارف أعمل الحساب دلوقتي")
    val now = System.currentTimeMillis()

    val invite = code.trim().uppercase(Locale.US)

    try {
        val batch = fs.batch()
        batch.set(
            fs.collection("users").document(uid),
            mapOf(
                "name" to username.trim(),
                "username" to lower,
                "usernameLower" to lower,
                "emoji" to emoji,
                "color" to color,
                "bio" to "",
                "birthday" to "",
                "game" to "",
                "following" to emptyList<String>(),
                "inviteCode" to invite,
                "createdAt" to now
            )
        )
        batch.set(fs.collection("usernames").document(lower), mapOf("uid" to uid))
        batch.commit().await()
    } catch (e: Exception) {
        try { res.user?.delete() } catch (ignored: Exception) { }
        val raw = e.message ?: ""
        if (raw.contains("PERMISSION_DENIED", true)) {
            throw IllegalStateException("كود الدعوة غلط أو التسجيل مقفول دلوقتي")
        }
        throw IllegalStateException("مقدرتش أحفظ بيانات الحساب: " + raw)
    }
    return Member(uid, username.trim(), emoji, color)
}

suspend fun doSignIn(username: String, password: String) {
    val lower = username.trim().lowercase(Locale.US)
    if (lower.isEmpty()) throw IllegalStateException("اكتب اسم المستخدم")
    if (password.isEmpty()) throw IllegalStateException("اكتب الباسورد")
    Db.auth.signInWithEmailAndPassword(usernameToEmail(lower), password).await()
}

suspend fun fetchMe(uid: String): Member? {
    if (uid.isEmpty()) return null
    val d = Db.fs.collection("users").document(uid).get().await()
    if (!d.exists()) return null
    val name = d.s("name")
    if (name.isBlank()) return null
    return Member(uid, name, d.s("emoji").ifBlank { "🙂" }, d.s("color").ifBlank { "#1B5E20" })
}

suspend fun fetchUsers(limit: Long = 100L): List<UserRow> {
    val snap = Db.fs.collection("users").limit(limit).get().await()
    val out = mutableListOf<UserRow>()
    snap.documents.forEach { d ->
        val name = d.s("name")
        if (name.isNotBlank()) {
            out.add(
                UserRow(
                    uid = d.id,
                    name = name,
                    emoji = d.s("emoji").ifBlank { "🙂" },
                    color = d.s("color").ifBlank { "#1B5E20" },
                    bio = d.s("bio"),
                    game = d.s("game"),
                    birthday = d.s("birthday"),
                    following = d.strs("following")
                )
            )
        }
    }
    return out
}

suspend fun ensureDm(other: Member): String {
    val a = Db.myUid
    if (a.isEmpty()) throw IllegalStateException("لازم تسجل دخول")
    val id = listOf(a, other.uid).sorted().joinToString("_")
    val ref = Db.fs.collection("chats").document(id)
    val snap = ref.get().await()
    if (!snap.exists()) {
        ref.set(
            mapOf(
                "type" to "dm",
                "name" to "",
                "members" to listOf(a, other.uid),
                "lastText" to "",
                "lastAt" to System.currentTimeMillis(),
                "lastSender" to "",
                "unread" to emptyMap<String, Long>()
            )
        ).await()
    }
    return id
}

suspend fun sendMessage(
    chatId: String,
    members: List<String>,
    sender: Member,
    text: String,
    voiceId: String = "",
    secs: Long = 0L
) {
    val now = System.currentTimeMillis()
    val fs = Db.fs
    val msg = mapOf(
        "sender" to sender.uid,
        "senderName" to sender.name,
        "senderEmoji" to sender.emoji,
        "text" to text,
        "at" to now,
        "voiceId" to voiceId,
        "voiceSecs" to secs
    )
    fs.collection("chats").document(chatId).collection("messages").add(msg).await()

    val updates = mutableMapOf<String, Any>(
        "lastText" to (if (voiceId.isNotEmpty()) "🎤 رسالة صوتية" else text),
        "lastAt" to now,
        "lastSender" to sender.uid
    )
    members.forEach { m ->
        if (m != sender.uid) updates["unread." + m] = FieldValue.increment(1L)
    }
    updates["unread." + sender.uid] = 0L
    fs.collection("chats").document(chatId).update(updates).await()
}

suspend fun markRead(chatId: String, uid: String) {
    if (uid.isEmpty()) return
    Db.fs.collection("chats").document(chatId).update("unread." + uid, 0L).await()
}

suspend fun myBest(uid: String): Long {
    val d = Db.fs.collection("scores").document(uid).get().await()
    return if (d.exists()) d.l("best") else 0L
}

suspend fun allChats(): List<Chat> {
    val uid = Db.myUid
    val snap = Db.fs.collection("chats")
        .whereArrayContains("members", uid)
        .limit(50)
        .get()
        .await()
    val out = snap.documents.map { toChat(it) }
    return out.sortedByDescending { it.lastAt }
}

suspend fun publicChats(): List<Chat> {
    val snap = Db.fs.collection("chats")
        .whereEqualTo("type", "public")
        .limit(30)
        .get()
        .await()
    return snap.documents.map { toChat(it) }.sortedByDescending { it.lastAt }
}

fun latestPostsQuery(): Query =
    Db.fs.collection("posts").orderBy("at", Query.Direction.DESCENDING).limit(30)
