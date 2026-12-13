package com.example.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.core.content.ContextCompat
import androidx.credentials.CredentialManager
import com.example.R
import com.example.auth.signOut
import com.example.data.model.LockInChallenge
import com.example.data.model.StudySubject
import com.example.notifications.ReminderScheduler
import com.example.ui.components.JellySlider
import com.example.ui.components.JellyTickLabel
import com.example.ui.theme.CardDark
import com.example.ui.theme.DimGray
import com.example.ui.theme.Fill1
import com.example.ui.theme.Fill2
import com.example.ui.theme.Fill3
import com.example.ui.theme.MutedGray
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SurfaceDark
import com.example.ui.theme.VoidBlack
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale

@Composable
fun ConfigScreen(
    challenge: LockInChallenge,
    subjects: List<StudySubject>,
    userEmail: String?,
    statusBanner: String?,
    onSaveChallenge: (rawDays: String, rawGoal: String, resetStartToToday: Boolean, existingStartEpoch: Long) -> Unit,
    onAddSubject: (String, () -> Unit) -> Unit,
    onDeleteSubject: (String) -> Unit,
    onUpdateReminder: (Boolean, Int, Int) -> Unit,
    onReportStatus: (String) -> Unit,
    onBackToLog: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBackToLog)

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var daysText by remember(challenge.durationDays) {
        mutableStateOf(challenge.durationDays.toString())
    }
    var goalText by remember(challenge.dailyGoalHours) {
        mutableStateOf(formatHours(challenge.dailyGoalHours))
    }
    var newSubjectText by remember { mutableStateOf("") }

    var reminderEnabled by remember(challenge.reminderEnabled) {
        mutableStateOf(challenge.reminderEnabled)
    }
    var reminderHour by remember(challenge.reminderHour) {
        mutableIntStateOf(challenge.reminderHour.toInt().coerceIn(0, 23))
    }
    var reminderMinute by remember(challenge.reminderMinute) {
        mutableIntStateOf(challenge.reminderMinute.toInt().coerceIn(0, 59))
    }

    val parsedGoalHours = goalText.replace(',', '.').toFloatOrNull()?.coerceIn(0.5f, 16f)
        ?: challenge.dailyGoalHours.toFloat().coerceIn(0.5f, 16f)

    val goalTickLabels = remember {
        listOf(
            JellyTickLabel(0.5f, "0.5"),
            JellyTickLabel(4f, "4"),
            JellyTickLabel(8f, "8"),
            JellyTickLabel(12f, "12"),
            JellyTickLabel(16f, "16")
        )
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            reminderEnabled = true
            ReminderScheduler.scheduleDailyReminder(context, reminderHour, reminderMinute)
            onUpdateReminder(true, reminderHour, reminderMinute)
        } else {
            reminderEnabled = false
            onReportStatus("Notifications blocked")
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(VoidBlack),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
                .padding(horizontal = 16.dp),
            contentPadding = PaddingValues(top = 12.dp, bottom = 112.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (statusBanner != null) {
                item {
                    AnimatedVisibility(
                        visible = statusBanner != null,
                        enter = fadeIn(tween(220)),
                        exit = fadeOut(tween(180))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(MaterialTheme.shapes.small)
                                .background(SurfaceDark)
                                .padding(horizontal = 16.dp, vertical = 12.dp)
                        ) {
                            Text(
                                text = statusBanner.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = PureWhite
                            )
                        }
                    }
                }
            }

            // Challenge
            item {
                ConfigSectionEntrance(index = 0) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(MaterialTheme.shapes.large)
                            .background(CardDark)
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Text(
                            text = "Challenge",
                            style = MaterialTheme.typography.titleLarge,
                            color = PureWhite
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(7, 14, 16, 30).forEach { preset ->
                                val selected = daysText == preset.toString()
                                val chipBg by animateColorAsState(
                                    targetValue = if (selected) PureWhite else Fill2,
                                    animationSpec = spring(stiffness = Spring.StiffnessMedium),
                                    label = "preset_bg"
                                )
                                val chipText by animateColorAsState(
                                    targetValue = if (selected) VoidBlack else PureWhite,
                                    animationSpec = spring(stiffness = Spring.StiffnessMedium),
                                    label = "preset_txt"
                                )
                                val chipScale by animateFloatAsState(
                                    targetValue = if (selected) 1.03f else 1f,
                                    animationSpec = spring(
                                        dampingRatio = Spring.DampingRatioMediumBouncy,
                                        stiffness = Spring.StiffnessMedium
                                    ),
                                    label = "preset_scale"
                                )
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .minimumInteractiveComponentSize()
                                        .graphicsLayer {
                                            scaleX = chipScale
                                            scaleY = chipScale
                                        }
                                        .clip(CircleShape)
                                        .background(chipBg)
                                        .clickable { daysText = preset.toString() }
                                        .padding(vertical = 10.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "${preset}d",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = chipText
                                    )
                                }
                            }
                        }

                        // Daily Goal Jelly Slider
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(Fill1)
                                .padding(horizontal = 14.dp, vertical = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Daily Goal",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MutedGray
                                )
                                Text(
                                    text = "${formatHours(parsedGoalHours.toDouble())}h",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = PureWhite
                                )
                            }

                            JellySlider(
                                value = parsedGoalHours,
                                valueRange = 0.5f..16f,
                                stepSize = 0.5f,
                                tickLabels = goalTickLabels,
                                formatBubble = { "${formatHours(it.toDouble())}h" },
                                onValueChange = { snapped ->
                                    goalText = formatHours(snapped.toDouble())
                                },
                                sliderTag = "goal_jelly_slider",
                                modifier = Modifier.zIndex(2f)
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedTextField(
                                value = daysText,
                                onValueChange = { raw ->
                                    daysText = raw.filter { it.isDigit() }.take(3)
                                },
                                label = { Text("Days", style = MaterialTheme.typography.labelSmall) },
                                singleLine = true,
                                shape = MaterialTheme.shapes.small,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                colors = monochromeTextFieldColors(),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("config_days_input")
                            )

                            OutlinedTextField(
                                value = goalText,
                                onValueChange = { raw ->
                                    val filtered = raw.filter { it.isDigit() || it == '.' || it == ',' }
                                    if (filtered.count { it == '.' || it == ',' } <= 1 && filtered.length <= 5) {
                                        goalText = filtered
                                    }
                                },
                                label = { Text("Goal (h)", style = MaterialTheme.typography.labelSmall) },
                                singleLine = true,
                                shape = MaterialTheme.shapes.small,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                colors = monochromeTextFieldColors(),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("config_goal_input")
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            val saveInteraction = remember { MutableInteractionSource() }
                            val savePressed by saveInteraction.collectIsPressedAsState()
                            val saveScale by animateFloatAsState(
                                targetValue = if (savePressed) 0.96f else 1f,
                                animationSpec = spring(stiffness = 600f, dampingRatio = 0.7f),
                                label = "save_press_scale"
                            )

                            Button(
                                onClick = {
                                    onSaveChallenge(daysText, goalText, false, challenge.startEpochDay)
                                },
                                interactionSource = saveInteraction,
                                shape = CircleShape,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = PureWhite,
                                    contentColor = VoidBlack
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .graphicsLayer {
                                        scaleX = saveScale
                                        scaleY = saveScale
                                    }
                                    .testTag("save_challenge_button")
                            ) {
                                Text("Save", style = MaterialTheme.typography.labelLarge)
                            }

                            val restartInteraction = remember { MutableInteractionSource() }
                            val restartPressed by restartInteraction.collectIsPressedAsState()
                            val restartScale by animateFloatAsState(
                                targetValue = if (restartPressed) 0.96f else 1f,
                                animationSpec = spring(stiffness = 600f, dampingRatio = 0.7f),
                                label = "restart_press_scale"
                            )

                            Button(
                                onClick = {
                                    onSaveChallenge(daysText, goalText, true, challenge.startEpochDay)
                                },
                                interactionSource = restartInteraction,
                                shape = CircleShape,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Fill2,
                                    contentColor = PureWhite
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .graphicsLayer {
                                        scaleX = restartScale
                                        scaleY = restartScale
                                    }
                                    .testTag("restart_challenge_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = null,
                                    tint = PureWhite,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Restart", style = MaterialTheme.typography.labelMedium, color = PureWhite)
                            }
                        }
                    }
                }
            }

            // Subjects
            item {
                ConfigSectionEntrance(index = 1) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(MaterialTheme.shapes.large)
                            .background(CardDark)
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "Subjects",
                            style = MaterialTheme.typography.titleLarge,
                            color = PureWhite
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = newSubjectText,
                                onValueChange = { if (it.length <= 40) newSubjectText = it },
                                placeholder = {
                                    Text(
                                        text = "Add subject",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = DimGray
                                    )
                                },
                                singleLine = true,
                                shape = MaterialTheme.shapes.small,
                                colors = monochromeTextFieldColors(),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("config_subject_input")
                            )

                            Button(
                                onClick = {
                                    val trimmed = newSubjectText.trim()
                                    if (trimmed.isNotEmpty()) {
                                        onAddSubject(trimmed) { newSubjectText = "" }
                                    }
                                },
                                enabled = newSubjectText.isNotBlank(),
                                shape = CircleShape,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = PureWhite,
                                    contentColor = VoidBlack,
                                    disabledContainerColor = Fill2,
                                    disabledContentColor = MutedGray
                                ),
                                modifier = Modifier
                                    .heightIn(min = 52.dp)
                                    .testTag("config_add_subject_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = "Add subject",
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }

                        subjects.forEach { subj ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(MaterialTheme.shapes.small)
                                    .background(Fill1)
                                    .padding(start = 14.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = subj.name,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = PureWhite
                                )
                                Box(
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clip(CircleShape)
                                        .clickable { onDeleteSubject(subj.id) }
                                        .testTag("delete_subject_${subj.id}"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Remove subject",
                                        tint = MutedGray,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Reminders
            item {
                ConfigSectionEntrance(index = 2) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(MaterialTheme.shapes.large)
                            .background(CardDark)
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.NotificationsNone,
                                    contentDescription = null,
                                    tint = PureWhite,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = "Reminder",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = PureWhite
                                )
                            }
                            Switch(
                                checked = reminderEnabled,
                                onCheckedChange = { wantEnable ->
                                    if (wantEnable) {
                                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                            ContextCompat.checkSelfPermission(
                                                context,
                                                Manifest.permission.POST_NOTIFICATIONS
                                            ) != PackageManager.PERMISSION_GRANTED
                                        ) {
                                            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                        } else {
                                            reminderEnabled = true
                                            ReminderScheduler.scheduleDailyReminder(
                                                context,
                                                reminderHour,
                                                reminderMinute
                                            )
                                            onUpdateReminder(true, reminderHour, reminderMinute)
                                        }
                                    } else {
                                        reminderEnabled = false
                                        ReminderScheduler.cancelReminder(context)
                                        onUpdateReminder(false, reminderHour, reminderMinute)
                                    }
                                },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = VoidBlack,
                                    checkedTrackColor = PureWhite,
                                    uncheckedThumbColor = MutedGray,
                                    uncheckedTrackColor = Fill2,
                                    uncheckedBorderColor = Color.Transparent
                                ),
                                modifier = Modifier.testTag("reminder_toggle_switch")
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = String.format(Locale.US, "%02d:%02d", reminderHour, reminderMinute),
                                style = MaterialTheme.typography.headlineMedium,
                                color = PureWhite
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                StepperChip("-1h") {
                                    reminderHour = (reminderHour + 23) % 24
                                    if (reminderEnabled) {
                                        ReminderScheduler.scheduleDailyReminder(context, reminderHour, reminderMinute)
                                        onUpdateReminder(true, reminderHour, reminderMinute)
                                    }
                                }
                                StepperChip("+1h") {
                                    reminderHour = (reminderHour + 1) % 24
                                    if (reminderEnabled) {
                                        ReminderScheduler.scheduleDailyReminder(context, reminderHour, reminderMinute)
                                        onUpdateReminder(true, reminderHour, reminderMinute)
                                    }
                                }
                                StepperChip("+15m") {
                                    reminderMinute = (reminderMinute + 15) % 60
                                    if (reminderEnabled) {
                                        ReminderScheduler.scheduleDailyReminder(context, reminderHour, reminderMinute)
                                        onUpdateReminder(true, reminderHour, reminderMinute)
                                    }
                                }
                            }
                        }

                        Button(
                            onClick = {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                    ContextCompat.checkSelfPermission(
                                        context,
                                        Manifest.permission.POST_NOTIFICATIONS
                                    ) != PackageManager.PERMISSION_GRANTED
                                ) {
                                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                } else {
                                    ReminderScheduler.sendImmediateTestReminder(context)
                                    onReportStatus("Test reminder sent")
                                }
                            },
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Fill2,
                                contentColor = PureWhite
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("test_notification_button")
                        ) {
                            Text(
                                text = "Send Test",
                                style = MaterialTheme.typography.labelMedium,
                                color = PureWhite
                            )
                        }
                    }
                }
            }

            // Account
            item {
                ConfigSectionEntrance(index = 3) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(MaterialTheme.shapes.large)
                            .background(CardDark)
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.ic_lckn_logo),
                                contentDescription = stringResource(R.string.app_name),
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(MaterialTheme.shapes.extraSmall)
                            )
                            Column {
                                Text(
                                    text = stringResource(R.string.app_name),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = PureWhite
                                )
                                if (!userEmail.isNullOrBlank()) {
                                    Text(
                                        text = userEmail,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MutedGray
                                    )
                                }
                            }
                        }
                        HorizontalDivider(color = Fill2)
                        Button(
                            onClick = { signOut(credentialManager, scope) },
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Fill2,
                                contentColor = PureWhite
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("sign_out_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Logout,
                                contentDescription = null,
                                tint = PureWhite,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Sign Out", style = MaterialTheme.typography.labelLarge, color = PureWhite)
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.navigationBarsPadding()) }
        }
    }
}

@Composable
private fun ConfigSectionEntrance(
    index: Int,
    content: @Composable () -> Unit
) {
    val alpha = remember { Animatable(0f) }
    val offsetY = remember { Animatable(18f) }

    LaunchedEffect(Unit) {
        delay(index * 45L)
        launch {
            alpha.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 300, easing = FastOutSlowInEasing)
            )
        }
        launch {
            offsetY.animateTo(
                targetValue = 0f,
                animationSpec = spring(dampingRatio = 0.85f, stiffness = 320f)
            )
        }
    }

    Box(
        modifier = Modifier.graphicsLayer {
            this.alpha = alpha.value
            this.translationY = offsetY.value
        }
    ) {
        content()
    }
}

@Composable
private fun StepperChip(label: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(CircleShape)
            .background(Fill2)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = PureWhite
        )
    }
}

@Composable
private fun monochromeTextFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = PureWhite,
    unfocusedBorderColor = Fill3,
    focusedContainerColor = Fill1,
    unfocusedContainerColor = Fill1,
    focusedLabelColor = PureWhite,
    unfocusedLabelColor = MutedGray,
    focusedTextColor = PureWhite,
    unfocusedTextColor = PureWhite,
    cursorColor = PureWhite
)
