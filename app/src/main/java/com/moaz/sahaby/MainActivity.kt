package com.moaz.sahaby

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            SahabyTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    Root()
                }
            }
        }
    }
}

@Composable
fun Root() {
    if (!Fb.configured) {
        ConfigMissingScreen()
        return
    }

    var uid by remember { mutableStateOf(Db.auth.currentUser?.uid ?: "") }
    var me by remember { mutableStateOf<Member?>(null) }
    var loading by remember { mutableStateOf(uid.isNotEmpty()) }
    var refreshTick by remember { mutableStateOf(0) }

    LaunchedEffect(uid, refreshTick) {
        if (uid.isEmpty()) {
            me = null
            loading = false
        } else {
            loading = true
            me = runCatching { fetchMe(uid) }.getOrNull()
            loading = false
        }
    }

    if (uid.isEmpty()) {
        AuthScreen(onDone = {
            uid = Db.auth.currentUser?.uid ?: ""
        })
        return
    }

    val current = me
    if (loading || current == null) {
        if (!loading && current == null) {
            // الحساب موجود بس مفيش بروفايل
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                NoteText("مفيش بروفايل للحساب ده. جرّب تسجل خروج وتدخل تاني.", true)
                androidx.compose.material3.Button(onClick = {
                    Db.auth.signOut()
                    uid = ""
                }) { Text("تسجيل خروج") }
            }
        } else {
            LoadingBox()
        }
        return
    }

    CompositionLocalProvider(LocalMe provides current) {
        MainNav(
            me = current,
            onLogout = {
                Db.auth.signOut()
                uid = ""
            },
            onRefresh = { refreshTick = refreshTick + 1 }
        )
    }
}

@Composable
fun ConfigMissingScreen() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp)
            .verticalScroll(rememberScrollState())
    ) {
        Text("صحابي", fontSize = 30.sp, fontWeight = FontWeight.Bold)
        Text(
            "التطبيق لسه مش متوصل بفايربيز، فمش هيعرف يسجل دخول ولا يجيب الداتا.",
            fontSize = 16.sp,
            modifier = Modifier.padding(top = 12.dp)
        )
        Text(Fb.configError, fontSize = 14.sp, modifier = Modifier.padding(top = 8.dp))
        Text(
            "المطلوب: صاحب المشروع يعمل مشروع فايربيز ويحط 6 قيم في إعدادات المستودع على جيت هاب " +
                "(FB_API_KEY, FB_APP_ID, FB_PROJECT_ID, FB_SENDER_ID, FB_STORAGE_BUCKET, FB_AUTH_DOMAIN) " +
                "وبعدها يعمل تشغيل للبيلد من جديد.",
            fontSize = 14.sp,
            modifier = Modifier.padding(top = 16.dp)
        )
    }
}

@Composable
fun MainNav(me: Member, onLogout: () -> Unit, onRefresh: () -> Unit) {
    val nav = rememberNavController()
    val backStack by nav.currentBackStackEntryAsState()
    val route = backStack?.destination?.route ?: "feed"

    val tabs = listOf(
        Triple("feed", "الأخبار", "📰"),
        Triple("chats", "الشات", "💬"),
        Triple("friends", "الأعضاء", "👥"),
        Triple("polls", "تصويت", "🗳️"),
        Triple("profile", "أنا", "🙂")
    )

    Scaffold(
        bottomBar = {
            if (tabs.any { it.first == route }) {
                NavigationBar {
                    tabs.forEach { tab ->
                        NavigationBarItem(
                            selected = route == tab.first,
                            onClick = {
                                nav.navigate(tab.first) {
                                    popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = { Text(tab.third, fontSize = 20.sp) },
                            label = { Text(tab.second, fontSize = 11.sp) }
                        )
                    }
                }
            }
        }
    ) { pad ->
        NavHost(
            navController = nav,
            startDestination = "feed",
            modifier = Modifier.padding(pad)
        ) {
            composable("feed") { FeedScreen() }
            composable("chats") { ChatsScreen(onOpen = { id -> nav.navigate("chat/" + id) }) }
            composable("chat/{id}") { entry ->
                ChatScreen(
                    chatId = entry.arguments?.getString("id") ?: "",
                    onBack = { nav.popBackStack() }
                )
            }
            composable("friends") { FriendsScreen(onOpenUser = { u -> nav.navigate("user/" + u) }) }
            composable("polls") { PollsScreen() }
            composable("profile") {
                ProfileScreen(
                    me = me,
                    onLogout = onLogout,
                    onGame = { nav.navigate("game") },
                    onBoard = { nav.navigate("board") },
                    onSaved = onRefresh
                )
            }
            composable("user/{uid}") { entry ->
                UserScreen(
                    uid = entry.arguments?.getString("uid") ?: "",
                    onBack = { nav.popBackStack() },
                    onOpenChat = { id -> nav.navigate("chat/" + id) }
                )
            }
            composable("game") { GameScreen(onBack = { nav.popBackStack() }) }
            composable("board") { BoardScreen(onBack = { nav.popBackStack() }) }
        }
    }
}
