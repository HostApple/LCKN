package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.firestore.StudyRepository
import com.example.data.model.StudySubject
import com.example.ui.theme.AppleSansFontFamily
import com.example.ui.theme.CardDark
import com.example.ui.theme.Fill1
import com.example.ui.theme.Fill2
import com.example.ui.theme.Fill3
import com.example.ui.theme.MutedGray
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SurfaceDark
import com.example.ui.theme.VoidBlack
import kotlinx.coroutines.delay

@Composable
fun LogScreen(
    subjects: List<StudySubject>,
    selectedSubjectId: String,
    isSubmitting: Boolean,
    statusBanner: String?,
    onSelectSubject: (String) -> Unit,
    onAddSubject: (String, () -> Unit) -> Unit,
    onSubmitHours: (String, () -> Unit) -> Unit,
    onClearStatusBanner: () -> Unit,
    modifier: Modifier = Modifier
) {
    var hoursInput by rememberSaveable { mutableStateOf("") }
    var isFocused by remember { mutableStateOf(false) }
    var subjectMenuExpanded by remember { mutableStateOf(false) }
    var showAddSubjectDialog by remember { mutableStateOf(false) }
    var newSubjectInput by remember { mutableStateOf("") }
    val focusManager = LocalFocusManager.current

    val activeSubjectName = remember(subjects, selectedSubjectId) {
        subjects.firstOrNull { it.id == selectedSubjectId }?.name
            ?: "General"
    }

    val isReady = hoursInput.isNotBlank() && !isSubmitting
    val submitInteraction = remember { MutableInteractionSource() }
    val submitPressed by submitInteraction.collectIsPressedAsState()
    val buttonScale by animateFloatAsState(
        targetValue = when {
            submitPressed && isReady -> 0.96f
            isReady -> 1f
            else -> 0.985f
        },
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = 520f
        ),
        label = "submit_scale"
    )

    val barContainerColor by animateColorAsState(
        targetValue = if (isFocused || isReady) SurfaceDark else CardDark,
        animationSpec = tween(durationMillis = 220),
        label = "bar_bg"
    )

    LaunchedEffect(statusBanner) {
        if (statusBanner != null) {
            delay(2800L)
            onClearStatusBanner()
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(VoidBlack)
            .navigationBarsPadding()
            .imePadding()
            .padding(start = 24.dp, end = 24.dp, bottom = 72.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 460.dp)
                .animateContentSize(
                    animationSpec = spring(
                        dampingRatio = 0.85f,
                        stiffness = 320f
                    )
                ),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Single clean Time Log Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 68.dp)
                    .clip(MaterialTheme.shapes.large)
                    .background(barContainerColor)
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    if (hoursInput.isEmpty()) {
                        Text(
                            text = "0.0 h",
                            style = TextStyle(
                                fontFamily = AppleSansFontFamily,
                                fontSize = 28.sp,
                                fontWeight = FontWeight.SemiBold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = MutedGray.copy(alpha = 0.4f)
                        )
                    }
                    BasicTextField(
                        value = hoursInput,
                        onValueChange = { raw ->
                            val filtered = raw.filter { it.isDigit() || it == '.' || it == ',' }
                            if (filtered.count { it == '.' || it == ',' } <= 1 && filtered.length <= 6) {
                                hoursInput = filtered
                            }
                        },
                        singleLine = true,
                        cursorBrush = SolidColor(PureWhite),
                        textStyle = TextStyle(
                            fontFamily = AppleSansFontFamily,
                            fontSize = 28.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = PureWhite,
                            fontFeatureSettings = "tnum"
                        ),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Decimal,
                            imeAction = ImeAction.Done
                        ),
                        keyboardActions = KeyboardActions(
                            onDone = {
                                focusManager.clearFocus()
                                onSubmitHours(hoursInput) { hoursInput = "" }
                            }
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .onFocusChanged { isFocused = it.isFocused }
                            .testTag("hours_log_input")
                    )
                }

                Box {
                    val chipInteraction = remember { MutableInteractionSource() }
                    val chipPressed by chipInteraction.collectIsPressedAsState()
                    val chipScale by animateFloatAsState(
                        targetValue = if (chipPressed) 0.94f else 1f,
                        animationSpec = spring(stiffness = 600f, dampingRatio = 0.7f),
                        label = "chip_scale"
                    )

                    Row(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .graphicsLayer {
                                scaleX = chipScale
                                scaleY = chipScale
                            }
                            .clip(CircleShape)
                            .background(Fill2)
                            .clickable(
                                interactionSource = chipInteraction,
                                indication = null
                            ) { subjectMenuExpanded = true }
                            .padding(horizontal = 14.dp, vertical = 9.dp)
                            .testTag("subject_selector_button"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = activeSubjectName.take(12),
                            style = MaterialTheme.typography.labelMedium,
                            color = PureWhite
                        )
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowDown,
                            contentDescription = "Select subject",
                            tint = MutedGray,
                            modifier = Modifier.size(16.dp)
                        )
                    }

                    DropdownMenu(
                        expanded = subjectMenuExpanded,
                        onDismissRequest = { subjectMenuExpanded = false },
                        modifier = Modifier.background(SurfaceDark)
                    ) {
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = "General",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = PureWhite
                                )
                            },
                            onClick = {
                                onSelectSubject(StudyRepository.GENERAL_SUBJECT_ID)
                                subjectMenuExpanded = false
                            }
                        )
                        subjects.forEach { subj ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = subj.name,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = PureWhite
                                    )
                                },
                                onClick = {
                                    onSelectSubject(subj.id)
                                    subjectMenuExpanded = false
                                }
                            )
                        }
                        HorizontalDivider(color = Fill2)
                        DropdownMenuItem(
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = null,
                                    tint = PureWhite,
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            text = {
                                Text(
                                    text = "New Subject",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = PureWhite
                                )
                            },
                            onClick = {
                                subjectMenuExpanded = false
                                showAddSubjectDialog = true
                            },
                            modifier = Modifier.testTag("menu_add_subject")
                        )
                    }
                }
            }

            // Single Submit Button
            Button(
                onClick = {
                    focusManager.clearFocus()
                    onSubmitHours(hoursInput) { hoursInput = "" }
                },
                enabled = isReady,
                interactionSource = submitInteraction,
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = PureWhite,
                    contentColor = VoidBlack,
                    disabledContainerColor = CardDark,
                    disabledContentColor = MutedGray
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .graphicsLayer {
                        scaleX = buttonScale
                        scaleY = buttonScale
                    }
                    .testTag("submit_hours_button")
            ) {
                if (isSubmitting) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        color = VoidBlack,
                        strokeWidth = 2.dp
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.ArrowUpward,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.submit_cta),
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }

            AnimatedVisibility(
                visible = statusBanner != null,
                enter = fadeIn(tween(200)) + scaleIn(initialScale = 0.92f),
                exit = fadeOut(tween(180)) + scaleOut(targetScale = 0.94f)
            ) {
                Text(
                    text = statusBanner.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MutedGray,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
        }
    }

    if (showAddSubjectDialog) {
        AlertDialog(
            onDismissRequest = { showAddSubjectDialog = false },
            containerColor = CardDark,
            titleContentColor = PureWhite,
            textContentColor = PureWhite,
            shape = MaterialTheme.shapes.extraLarge,
            title = {
                Text(
                    text = "New Subject",
                    style = MaterialTheme.typography.titleLarge
                )
            },
            text = {
                OutlinedTextField(
                    value = newSubjectInput,
                    onValueChange = { if (it.length <= 40) newSubjectInput = it },
                    placeholder = {
                        Text(
                            text = "Algorithms",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MutedGray
                        )
                    },
                    singleLine = true,
                    shape = MaterialTheme.shapes.small,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = PureWhite,
                        unfocusedBorderColor = Fill3,
                        focusedContainerColor = Fill1,
                        unfocusedContainerColor = Fill1,
                        focusedTextColor = PureWhite,
                        unfocusedTextColor = PureWhite,
                        cursorColor = PureWhite
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dialog_subject_input")
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val trimmed = newSubjectInput.trim()
                        if (trimmed.isNotEmpty()) {
                            onAddSubject(trimmed) {
                                newSubjectInput = ""
                                showAddSubjectDialog = false
                            }
                        }
                    },
                    modifier = Modifier.testTag("dialog_confirm_subject")
                ) {
                    Text(
                        text = "Add",
                        style = MaterialTheme.typography.labelLarge,
                        color = PureWhite
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddSubjectDialog = false }) {
                    Text(
                        text = "Cancel",
                        style = MaterialTheme.typography.labelMedium,
                        color = MutedGray
                    )
                }
            }
        )
    }
}
