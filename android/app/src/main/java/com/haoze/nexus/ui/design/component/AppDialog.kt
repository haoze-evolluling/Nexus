package com.haoze.nexus.ui.design.component

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.launch

interface DialogHandle {
    val isShown: Boolean
    fun show()
    fun hide()
}

sealed interface ConfirmResult {
    data object Confirmed : ConfirmResult
    data object Canceled : ConfirmResult
}

interface ConfirmDialogHandle : DialogHandle {
    fun showConfirm(
        title: String,
        content: String,
        confirm: String? = null,
        dismiss: String? = null
    )

    suspend fun awaitConfirm(
        title: String,
        content: String,
        confirm: String? = null,
        dismiss: String? = null
    ): ConfirmResult
}

interface LoadingDialogHandle : DialogHandle {
    suspend fun <R> withLoading(block: suspend () -> R): R
    fun showLoading()
}

private data class ConfirmVisuals(
    val title: String = "",
    val content: String = "",
    val confirm: String? = null,
    val dismiss: String? = null,
)

@Composable
fun rememberCustomDialog(
    content: @Composable (dismiss: () -> Unit) -> Unit
): DialogHandle {
    var shown by remember { mutableStateOf(false) }
    val currentContent by rememberUpdatedState(content)

    val handle = remember {
        object : DialogHandle {
            override val isShown: Boolean get() = shown
            override fun show() { shown = true }
            override fun hide() { shown = false }
        }
    }

    if (shown) {
        Dialog(onDismissRequest = { shown = false }) {
            currentContent { shown = false }
        }
    }
    return handle
}

@Composable
fun rememberConfirmDialog(
    onConfirm: (() -> Unit)? = null,
    onDismiss: (() -> Unit)? = null
): ConfirmDialogHandle {
    var shown by remember { mutableStateOf(false) }
    var visuals by remember { mutableStateOf(ConfirmVisuals()) }
    var pending by remember { mutableStateOf<CompletableDeferred<ConfirmResult>?>(null) }
    val currentOnConfirm by rememberUpdatedState(onConfirm)
    val currentOnDismiss by rememberUpdatedState(onDismiss)

    fun finish(result: ConfirmResult) {
        shown = false
        pending?.complete(result)
        pending = null
        if (result == ConfirmResult.Confirmed) currentOnConfirm?.invoke() else currentOnDismiss?.invoke()
    }

    val handle = remember {
        object : ConfirmDialogHandle {
            override val isShown: Boolean get() = shown

            override fun show() { shown = true }
            override fun hide() { finish(ConfirmResult.Canceled) }

            override fun showConfirm(
                title: String,
                content: String,
                confirm: String?,
                dismiss: String?
            ) {
                visuals = ConfirmVisuals(title, content, confirm, dismiss)
                shown = true
            }

            override suspend fun awaitConfirm(
                title: String,
                content: String,
                confirm: String?,
                dismiss: String?
            ): ConfirmResult {
                val deferred = CompletableDeferred<ConfirmResult>()
                pending = deferred
                visuals = ConfirmVisuals(title, content, confirm, dismiss)
                shown = true
                return deferred.await()
            }
        }
    }

    if (shown) {
        AlertDialog(
            onDismissRequest = { finish(ConfirmResult.Canceled) },
            title = visuals.title.takeIf { it.isNotEmpty() }?.let { { Text(it) } },
            text = visuals.content.takeIf { it.isNotEmpty() }?.let { { Text(it) } },
            confirmButton = {
                TextButton(onClick = { finish(ConfirmResult.Confirmed) }) {
                    Text(visuals.confirm ?: stringResource(android.R.string.ok))
                }
            },
            dismissButton = {
                TextButton(onClick = { finish(ConfirmResult.Canceled) }) {
                    Text(visuals.dismiss ?: stringResource(android.R.string.cancel))
                }
            }
        )
    }
    return handle
}

@Composable
fun rememberLoadingDialog(): LoadingDialogHandle {
    var shown by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    val handle = remember {
        object : LoadingDialogHandle {
            override val isShown: Boolean get() = shown

            override fun show() { shown = true }
            override fun hide() { shown = false }
            override fun showLoading() { shown = true }

            override suspend fun <R> withLoading(block: suspend () -> R): R {
                shown = true
                return try {
                    block()
                } finally {
                    shown = false
                }
            }
        }
    }

    if (shown) {
        Dialog(onDismissRequest = {}) {
            Surface(shape = RoundedCornerShape(16.dp)) {
                CircularProgressIndicator(
                    modifier = Modifier
                        .padding(24.dp)
                        .size(40.dp)
                )
            }
        }
    }
    return handle
}
