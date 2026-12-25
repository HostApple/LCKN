package com.example.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.model.AppUpdateInfo
import com.example.ui.theme.CardDark
import com.example.ui.theme.Fill2
import com.example.ui.theme.GraphGreen
import com.example.ui.theme.GraphGreenSoft
import com.example.ui.theme.LockInIcons
import com.example.ui.theme.MutedGray
import com.example.ui.theme.PureWhite
import com.example.ui.theme.VoidBlack

@Composable
fun ForceUpdateScreen(
    update: AppUpdateInfo,
    isChecking: Boolean,
    onCheckAgain: () -> Unit,
    modifier: Modifier = Modifier
) {
    // Prevent dismissing or bypassing the mandatory update gate with back navigation
    BackHandler(enabled = true) {}
    val context = LocalContext.current

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(VoidBlack)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 24.dp)
            .testTag("force_update_screen"),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 420.dp)
                .clip(MaterialTheme.shapes.extraLarge)
                .background(CardDark)
                .padding(28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(GraphGreenSoft),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = LockInIcons.ArrowUpward,
                    contentDescription = stringResource(R.string.update_required_title),
                    tint = GraphGreen,
                    modifier = Modifier.size(26.dp)
                )
            }

            Text(
                text = stringResource(R.string.update_required_title),
                style = MaterialTheme.typography.headlineMedium,
                color = PureWhite,
                textAlign = TextAlign.Center
            )

            Text(
                text = "v${update.versionName}",
                style = MaterialTheme.typography.labelMedium,
                color = GraphGreen
            )

            Text(
                text = stringResource(R.string.update_required_body),
                style = MaterialTheme.typography.bodySmall,
                color = MutedGray,
                textAlign = TextAlign.Center
            )

            if (update.notes.isNotEmpty()) {
                Text(
                    text = update.notes,
                    style = MaterialTheme.typography.bodySmall,
                    color = MutedGray,
                    textAlign = TextAlign.Center
                )
            }

            Button(
                onClick = { openUpdateUrl(context, update.downloadUrl) },
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = PureWhite,
                    contentColor = VoidBlack
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp)
                    .heightIn(min = 52.dp)
                    .testTag("force_update_button")
            ) {
                Text(
                    text = stringResource(R.string.update_now_cta),
                    style = MaterialTheme.typography.labelLarge
                )
            }

            TextButton(
                onClick = onCheckAgain,
                enabled = !isChecking,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("force_update_retry_button")
            ) {
                if (isChecking) {
                    CircularProgressIndicator(
                        color = MutedGray,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(16.dp)
                    )
                } else {
                    Text(
                        text = stringResource(R.string.update_check_again_cta),
                        style = MaterialTheme.typography.labelMedium,
                        color = MutedGray
                    )
                }
            }
        }
    }
}

@Composable
fun UpdateDialog(
    update: AppUpdateInfo,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current

    Dialog(
        onDismissRequest = { if (!update.forceUpdate) onDismiss() },
        properties = DialogProperties(
            dismissOnBackPress = !update.forceUpdate,
            dismissOnClickOutside = !update.forceUpdate
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(MaterialTheme.shapes.extraLarge)
                .background(CardDark)
                .padding(24.dp)
                .testTag("app_update_dialog"),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = stringResource(R.string.update_dialog_title),
                style = MaterialTheme.typography.headlineMedium,
                color = PureWhite,
                textAlign = TextAlign.Center
            )

            Text(
                text = "v${update.versionName}",
                style = MaterialTheme.typography.labelMedium,
                color = GraphGreen
            )

            if (update.notes.isNotEmpty()) {
                Text(
                    text = update.notes,
                    style = MaterialTheme.typography.bodySmall,
                    color = MutedGray,
                    textAlign = TextAlign.Center
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (!update.forceUpdate) {
                    Button(
                        onClick = onDismiss,
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Fill2,
                            contentColor = PureWhite
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("update_later_button")
                    ) {
                        Text(
                            text = stringResource(R.string.update_later_cta),
                            style = MaterialTheme.typography.labelMedium,
                            color = PureWhite
                        )
                    }
                }

                Button(
                    onClick = { openUpdateUrl(context, update.downloadUrl) },
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = PureWhite,
                        contentColor = VoidBlack
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("update_now_button")
                ) {
                    Text(
                        text = stringResource(R.string.update_now_cta),
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }
    }
}

private fun openUpdateUrl(context: Context, rawUrl: String) {
    val uri = Uri.parse(rawUrl)
    if (!uri.scheme.equals("https", ignoreCase = true)) return
    try {
        val intent = Intent(Intent.ACTION_VIEW, uri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        // No browser installed to open release link
    }
}
