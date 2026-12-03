package com.haoze.nexus.ui.audio

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.haoze.nexus.R
import com.haoze.nexus.audio.PcAuthPrompt

@Composable
internal fun PcAuthDialog(
    prompt: PcAuthPrompt,
    onRespond: (allow: Boolean, remember: Boolean) -> Unit
) {
    var remember by remember { mutableStateOf(true) }
    AlertDialog(
        onDismissRequest = { onRespond(false, false) },
        title = { Text(stringResource(R.string.auth_title)) },
        text = {
            Column {
                Text(stringResource(R.string.auth_message, prompt.name), style = MaterialTheme.typography.bodyMedium)
                Text(prompt.host, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(14.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = remember, onCheckedChange = { remember = it })
                    Text(stringResource(R.string.auth_remember), style = MaterialTheme.typography.bodyMedium)
                }
            }
        },
        confirmButton = { TextButton(onClick = { onRespond(true, remember) }) { Text(stringResource(R.string.auth_allow)) } },
        dismissButton = { TextButton(onClick = { onRespond(false, false) }) { Text(stringResource(R.string.auth_deny)) } },
    )
}
