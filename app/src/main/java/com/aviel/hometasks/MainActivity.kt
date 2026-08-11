@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.aviel.hometasks

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.aviel.hometasks.data.Prefs
import com.aviel.hometasks.data.Repo
import com.aviel.hometasks.notify.AppPresence
import com.aviel.hometasks.notify.Notifier
import com.aviel.hometasks.notify.SyncService
import com.aviel.hometasks.ui.*
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    companion object {
        const val EXTRA_OPEN_ADD = "open_add"
    }


    private val notifPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    override fun onResume() {
        super.onResume()
        AppPresence.appInForeground = true
    }

    override fun onPause() {
        super.onPause()
        AppPresence.appInForeground = false
        AppPresence.chatOpen = false
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }

        val prefs = Prefs(this)
        val wantsAdd = intent?.getBooleanExtra(EXTRA_OPEN_ADD, false) == true

        setContent {
            var themeMode by remember { mutableStateOf(prefs.themeMode) }
            var dynamicColor by remember { mutableStateOf(prefs.dynamicColor) }
            AppTheme(themeMode, dynamicColor) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    var configured by remember { mutableStateOf(prefs.isConfigured) }

                    when {
                        !HomeTasksApp.firebaseReady ->
                            ErrorScreen(HomeTasksApp.initError ?: "Firebase לא אותחל")

                        !configured -> SetupScreen(prefs) { configured = true }

                        else -> {
                            LaunchedEffect(Unit) {
                                try {
                                    SyncService.start(this@MainActivity)
                                } catch (e: Throwable) {
                                    android.util.Log.e("HomeTasks", "service start failed", e)
                                }
                            }
                            val repo = remember(prefs.household) {
                                Repo(prefs.household, prefs.userId)
                            }
                            LaunchedEffect(repo) { repo.registerMember(prefs.userName) }
                            MainScaffold(
                                repo = repo,
                                prefs = prefs,
                                myId = prefs.userId,
                                householdCode = prefs.household,
                                themeMode = themeMode,
                                onThemeChanged = { prefs.themeMode = it; themeMode = it },
                                dynamicColor = dynamicColor,
                                onDynamicColorChanged = {
                                    prefs.dynamicColor = it
                                    dynamicColor = it
                                },
                                startWithAdd = wantsAdd,
                                onLeaveHouse = { configured = false }
                            )
                        }
                    }
                }
            }
        }
    }
}

private data class Tab(val label: String, val icon: ImageVector)

@Composable
private fun MainScaffold(
    repo: Repo,
    prefs: Prefs,
    myId: String,
    householdCode: String,
    themeMode: String,
    onThemeChanged: (String) -> Unit,
    dynamicColor: Boolean = false,
    onDynamicColorChanged: (Boolean) -> Unit = {},
    startWithAdd: Boolean = false,
    onLeaveHouse: () -> Unit
) {
    val tabs = listOf(
        Tab("משימות", Icons.Default.CheckCircle),
        Tab("קניות", Icons.Default.ShoppingCart),
        Tab("חוזרות", Icons.Default.Repeat),
        Tab("היסטוריה", Icons.Default.History),
        Tab("סטטיסטיקה", Icons.Default.Insights)
    )
    // בבית → משימות. מחוץ לבית → רשימת הקניות
    var selected by rememberSaveable { mutableStateOf(if (prefs.atHome) 0 else 1) }
    var showSettings by rememberSaveable { mutableStateOf(false) }
    var showChat by rememberSaveable { mutableStateOf(false) }
    var myName by remember { mutableStateOf(prefs.userName) }

    val names by remember(repo) { repo.memberNames() }.collectAsState(initial = emptyMap())
    val houseName by remember(repo) { repo.houseName() }.collectAsState(initial = "")
    val history by remember(repo) { repo.history() }.collectAsState(initial = emptyList())
    val members by remember(repo) { repo.members() }.collectAsState(initial = emptyList())
    val chat by remember(repo) { repo.chat() }.collectAsState(initial = emptyList())
    val context = androidx.compose.ui.platform.LocalContext.current
    LaunchedEffect(Unit) { Notifier.clearAll(context) }

    // כפתור החזרה: קודם סוגר מסך פנימי, אחר כך חוזר לטאב הראשי,
    // ורק אם אנחנו כבר בבית — יוצא מהאפליקציה.
    BackHandler(enabled = showSettings || showChat || selected != 0) {
        when {
            showSettings -> showSettings = false
            showChat -> showChat = false
            else -> selected = 0
        }
    }

    val snackbarHost = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val undo: UndoRequest = { message, onUndo ->
        scope.launch {
            val result = snackbarHost.showSnackbar(
                message = message,
                actionLabel = "בטל",
                duration = SnackbarDuration.Short
            )
            if (result == SnackbarResult.ActionPerformed) onUndo()
        }
    }

    var chatSeenAt by remember { mutableStateOf(prefs.chatSeenAt) }
    val unread = chat.count { it.who != myId && it.at > chatSeenAt }

    LaunchedEffect(showChat, chat.size) {
        if (showChat && chat.isNotEmpty()) {
            val newest = chat.last().at
            prefs.chatSeenAt = newest
            chatSeenAt = newest
        }
    }


    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHost) },
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        when {
                            showSettings -> "הגדרות"
                            showChat -> "צ׳אט"
                            else -> houseName.ifEmpty { "הבית שלנו" }
                        }
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    titleContentColor = MaterialTheme.colorScheme.onPrimary,
                    actionIconContentColor = MaterialTheme.colorScheme.onPrimary,
                    navigationIconContentColor = MaterialTheme.colorScheme.onPrimary
                ),
                navigationIcon = {
                    if (showSettings || showChat) {
                        IconButton(onClick = { showSettings = false; showChat = false }) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, "חזור")
                        }
                    }
                },
                actions = {
                    if (!showSettings && !showChat) {
                        IconButton(onClick = { showChat = true }) {
                            BadgedBox(badge = {
                                if (unread > 0) Badge { Text(unread.toString()) }
                            }) {
                                Icon(Icons.AutoMirrored.Filled.Chat, "צ׳אט")
                            }
                        }
                        IconButton(onClick = { showSettings = true }) {
                            Icon(Icons.Default.Settings, "הגדרות")
                        }
                    }
                }
            )
        },
        bottomBar = {
            if (!showSettings && !showChat) {
                NavigationBar {
                    tabs.forEachIndexed { i, t ->
                        NavigationBarItem(
                            selected = selected == i,
                            onClick = { selected = i },
                            icon = { Icon(t.icon, contentDescription = t.label) },
                            label = { Text(t.label) }
                        )
                    }
                }
            }
        }
    ) { inner ->
        CompositionLocalProvider(LocalUndo provides undo) {
        Column(
            Modifier
                .padding(inner)
                .imePadding()          // המקלדת מרימה את התוכן במקום לכסות אותו
        ) {
            if (showChat) {
                DisposableEffect(Unit) {
                    AppPresence.chatOpen = true
                    Notifier.clearGroup(context, Notifier.GROUP_CHAT)
                    onDispose { AppPresence.chatOpen = false }
                }
                ChatScreen(repo, names, members, myId)
            } else if (showSettings) {
                SettingsScreen(
                    repo = repo,
                    prefs = prefs,
                    currentHouseName = houseName,
                    currentMyName = myName,
                    householdCode = householdCode,
                    myId = myId,
                    myPhotoId = members.firstOrNull { it.id == myId }?.photoId ?: "",
                    currentTheme = themeMode,
                    onThemeChanged = onThemeChanged,
                    dynamicColor = dynamicColor,
                    onDynamicColorChanged = onDynamicColorChanged,
                    onMyNameChanged = { myName = it },
                    onLeaveHouse = {
                        showSettings = false
                        onLeaveHouse()
                    }
                )
            } else {
                AnimatedContent(
                    targetState = selected,
                    transitionSpec = {
                        fadeIn(tween(180)) togetherWith fadeOut(tween(120))
                    },
                    label = "tabs"
                ) { tab ->
                    when (tab) {
                        0 -> TasksScreen(repo, names, members, history, myId, startWithAdd)
                        1 -> ShoppingScreen(repo, names, members, history, myId)
                        2 -> RecurringScreen(repo, names, members, history, myId)
                        3 -> HistoryScreen(repo, history, members, names)
                        else -> SummaryScreen(repo, names, history, members, myId, householdCode)
                    }
                }
            }
        }
        }
    }
}
