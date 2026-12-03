package com.haoze.nexus.ui.compose

import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.haoze.nexus.R

@Composable
fun ConnectionTimeoutAlertDialog(onDismiss: () -> Unit) {
    AppAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.dialog_connect_timeout_title)) },
        text = { Text(stringResource(R.string.dialog_connect_timeout_message)) },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.dialog_ok)) }
        }
    )
}
