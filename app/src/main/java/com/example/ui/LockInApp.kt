package com.example.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.auth.AuthScreen
import com.example.data.firestore.StudyRepository
import com.example.data.model.ChallengeOutcome
import com.example.data.model.UiState
import com.example.notifications.ReminderScheduler
import com.example.ui.components.RubberDock
import com.example.ui.components.RubberDockItem
import com.example.ui.theme.CardDark
import com.example.ui.theme.LockInIcons
import com.example.ui.theme.MutedGray
import com.example.ui.theme.PureWhite
import com.example.ui.theme.VoidBlack
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth

private enum class LockInTab(val tag: String) {
    LOG("tab_log"),
    NOGN("tab_nogn"),
    GRAPH("tab_graph"),
    CONFIG("tab_config")
}

@Composable
fun LockInApp() {
    var showSplash by rememberSaveable { mutableStateOf(true) }
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    AnimatedContent(
        targetState = showSplash,
        transitionSpec = {
            fadeIn(tween(300, easing = FastOutSlowInEasing)) togetherWith
                fadeOut(tween(240, easing = FastOutSlowInEasing))
        },
        label = "splash_transition"
    ) { splashActive ->
        if (splashActive) {
            SplashScreen(onFinished = { showSplash = false })
        } else {
            val user = currentUser
            if (user == null) {
                AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
            } else {
                key(user.uid) {
                    AuthenticatedShell(
                        currentUserId = user.uid,
                        userEmail = user.email
                    )
                }
            }
        }
    }
}

@Composable
private fun AuthenticatedShell(
    currentUserId: String,
    userEmail: String?
) {
    val context = LocalContext.current
    val viewModel: StudyViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = StudyRepository.lowMemoryFirestore(databaseId)
                StudyViewModel(StudyRepository(db), currentUserId)
            }
        }
    )

    val dashboardState by viewModel.dashboardState.collectAsStateWithLifecycle()
    val selectedSubjectId by viewModel.selectedSubjectId.collectAsStateWithLifecycle()
    val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()
    val isSubmitting by viewModel.isSubmitting.collectAsStateWithLifecycle()
    val availableUpdate by viewModel.availableUpdate.collectAsStateWithLifecycle()
    val isCheckingUpdate by viewModel.isCheckingUpdate.collectAsStateWithLifecycle()
    var activeTab by rememberSaveable { mutableStateOf(LockInTab.LOG) }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, viewModel) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.checkForUpdates()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Hard block: do not render app shell or tabs when a mandatory update is available
    val pendingUpdate = availableUpdate
    if (pendingUpdate != null && pendingUpdate.forceUpdate) {
        ForceUpdateScreen(
            update = pendingUpdate,
            isChecking = isCheckingUpdate,
            onCheckAgain = viewModel::checkForUpdates
        )
        return
    }

    val successPayload = (dashboardState as? UiState.Success)?.data
    LaunchedEffect(
        successPayload?.analytics?.challenge?.reminderEnabled,
        successPayload?.analytics?.challenge?.reminderHour,
        successPayload?.analytics?.challenge?.reminderMinute
    ) {
        val c = successPayload?.analytics?.challenge ?: return@LaunchedEffect
        if (c.reminderEnabled) {
            ReminderScheduler.scheduleDailyReminder(
                context = context,
                hour = c.reminderHour.toInt(),
                minute = c.reminderMinute.toInt()
            )
        } else {
            ReminderScheduler.cancelReminder(context)
        }
    }

    val logLabel = stringResource(R.string.tab_log)
    val nognLabel = stringResource(R.string.tab_nogn)
    val graphLabel = stringResource(R.string.tab_graph)
    val configLabel = stringResource(R.string.tab_config)
    val dockItems = remember(logLabel, nognLabel, graphLabel, configLabel) {
        listOf(
            RubberDockItem(LockInTab.LOG, LockInIcons.Schedule, logLabel, LockInTab.LOG.tag),
            RubberDockItem(LockInTab.NOGN, LockInIcons.Shield, nognLabel, LockInTab.NOGN.tag),
            RubberDockItem(LockInTab.GRAPH, LockInIcons.Insights, graphLabel, LockInTab.GRAPH.tag),
            RubberDockItem(LockInTab.CONFIG, LockInIcons.Tune, configLabel, LockInTab.CONFIG.tag)
        )
    }

    val density = LocalDensity.current
    val wideScreenPx = remember(density) { with(density) { 700.dp.roundToPx() } }
    var isWideScreen by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(VoidBlack)
            .onSizeChanged {
                val wide = it.width >= wideScreenPx
                if (isWideScreen != wide) isWideScreen = wide
            }
    ) {

        if (isWideScreen) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
            ) {
                AppleNavigationRail(
                    activeTab = activeTab,
                    onSelectTab = { activeTab = it }
                )
                Box(modifier = Modifier.weight(1f)) {
                    ShellContent(
                        activeTab = activeTab,
                        dashboardState = dashboardState,
                        selectedSubjectId = selectedSubjectId,
                        isSubmitting = isSubmitting,
                        statusBanner = statusBanner,
                        userEmail = userEmail,
                        viewModel = viewModel,
                        onSelectTab = { activeTab = it }
                    )
                }
            }
        } else {
            Box(modifier = Modifier.fillMaxSize()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
                ) {
                    ShellContent(
                        activeTab = activeTab,
                        dashboardState = dashboardState,
                        selectedSubjectId = selectedSubjectId,
                        isSubmitting = isSubmitting,
                        statusBanner = statusBanner,
                        userEmail = userEmail,
                        viewModel = viewModel,
                        onSelectTab = { activeTab = it }
                    )
                }

                RubberDock(
                    items = dockItems,
                    selectedKey = activeTab,
                    onSelect = { activeTab = it },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(bottom = 14.dp)
                )
            }
        }
    }

    if (pendingUpdate != null) {
        UpdateDialog(
            update = pendingUpdate,
            onDismiss = viewModel::dismissUpdateDialog
        )
    } else if (successPayload != null &&
        successPayload.analytics.challengeOutcome != ChallengeOutcome.IN_PROGRESS &&
        !successPayload.analytics.challenge.verdictDismissed
    ) {
        VerdictDialog(
            analytics = successPayload.analytics,
            onDismiss = { viewModel.dismissVerdict() },
            onRestartChallenge = {
                viewModel.startFreshChallenge(
                    durationDays = successPayload.analytics.challenge.durationDays,
                    dailyGoalHours = successPayload.analytics.challenge.dailyGoalHours
                )
            }
        )
    }
}

@Composable
private fun ShellContent(
    activeTab: LockInTab,
    dashboardState: UiState<DashboardPayload>,
    selectedSubjectId: String,
    isSubmitting: Boolean,
    statusBanner: String?,
    userEmail: String?,
    viewModel: StudyViewModel,
    onSelectTab: (LockInTab) -> Unit
) {
    when (dashboardState) {
        UiState.Loading -> {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = PureWhite, strokeWidth = 2.dp)
            }
        }

        is UiState.Error -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = dashboardState.message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = PureWhite
                )
            }
        }

        is UiState.Success -> {
            val payload = dashboardState.data
            when (activeTab) {
                LockInTab.LOG -> {
                    LogScreen(
                        subjects = payload.subjects,
                        selectedSubjectId = selectedSubjectId,
                        isSubmitting = isSubmitting,
                        statusBanner = statusBanner,
                        onSelectSubject = viewModel::selectSubject,
                        onAddSubject = { name, onDone ->
                            viewModel.addSubject(name, selectAfterAdd = true, onDone = onDone)
                        },
                        onSubmitHours = { rawHours, onDone ->
                            viewModel.submitStudyHours(rawHours, payload.subjects, onDone)
                        },
                        onClearStatusBanner = viewModel::clearStatusBanner
                    )
                }

                LockInTab.NOGN -> {
                    NoGnScreen(
                        summary = payload.analytics.nognSummary,
                        statusBanner = statusBanner,
                        onLogNoGn = viewModel::logNoGnStatus,
                        onClearStatusBanner = viewModel::clearStatusBanner,
                        onBackToLog = { onSelectTab(LockInTab.LOG) }
                    )
                }

                LockInTab.GRAPH -> {
                    GraphScreen(
                        analytics = payload.analytics,
                        onBackToLog = { onSelectTab(LockInTab.LOG) }
                    )
                }

                LockInTab.CONFIG -> {
                    ConfigScreen(
                        challenge = payload.analytics.challenge,
                        subjects = payload.subjects,
                        userEmail = userEmail,
                        statusBanner = statusBanner,
                        onSaveChallenge = viewModel::saveChallengeConfig,
                        onAddSubject = { name, onDone ->
                            viewModel.addSubject(name, selectAfterAdd = false, onDone = onDone)
                        },
                        onDeleteSubject = viewModel::deleteSubject,
                        onUpdateReminder = viewModel::updateReminderSettings,
                        onReportStatus = viewModel::reportStatus,
                        onBackToLog = { onSelectTab(LockInTab.LOG) }
                    )
                }
            }
        }
    }
}

@Composable
private fun tabIcon(tab: LockInTab): ImageVector = when (tab) {
    LockInTab.LOG -> LockInIcons.Schedule
    LockInTab.NOGN -> LockInIcons.Shield
    LockInTab.GRAPH -> LockInIcons.Insights
    LockInTab.CONFIG -> LockInIcons.Tune
}

@Composable
private fun tabLabel(tab: LockInTab): String = when (tab) {
    LockInTab.LOG -> stringResource(R.string.tab_log)
    LockInTab.NOGN -> stringResource(R.string.tab_nogn)
    LockInTab.GRAPH -> stringResource(R.string.tab_graph)
    LockInTab.CONFIG -> stringResource(R.string.tab_config)
}

@Composable
private fun AppleNavigationRail(
    activeTab: LockInTab,
    onSelectTab: (LockInTab) -> Unit
) {
    val density = LocalDensity.current
    val itemHeight = 58.dp
    val itemGap = 8.dp
    val stepPx = with(density) { (itemHeight + itemGap).toPx() }
    val pillOffsetPx by animateFloatAsState(
        targetValue = stepPx * activeTab.ordinal,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioLowBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "rail_pill_offset"
    )

    Box(
        modifier = Modifier
            .padding(start = 12.dp, top = 16.dp, bottom = 16.dp)
            .width(74.dp)
            .fillMaxHeight()
            .clip(MaterialTheme.shapes.large)
            .background(CardDark)
            .padding(horizontal = 8.dp, vertical = 12.dp)
    ) {
        Box(
            modifier = Modifier
                .graphicsLayer { translationY = pillOffsetPx }
                .fillMaxWidth()
                .height(itemHeight)
                .clip(CircleShape)
                .background(PureWhite)
        )

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(itemGap),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            LockInTab.entries.forEach { tab ->
                val selected = tab == activeTab
                val tint = if (selected) VoidBlack else MutedGray
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(itemHeight)
                        .minimumInteractiveComponentSize()
                        .clip(CircleShape)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { onSelectTab(tab) }
                        .testTag(tab.tag),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = tabIcon(tab),
                        contentDescription = tabLabel(tab),
                        tint = tint,
                        modifier = Modifier.size(21.dp)
                    )
                    Text(
                        text = tabLabel(tab),
                        style = MaterialTheme.typography.labelSmall,
                        color = tint
                    )
                }
            }
        }
    }
}
