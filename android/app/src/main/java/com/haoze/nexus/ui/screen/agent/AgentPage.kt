package com.haoze.nexus.ui.screen.agent

import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.haoze.nexus.R
import com.haoze.nexus.macro.Macro
import com.haoze.nexus.macro.MacroRepository
import com.haoze.nexus.ui.compose.AgentScreen
import com.haoze.nexus.ui.compose.CoreCommand
import com.haoze.nexus.ui.compose.MacroEditorAlertDialog
import com.haoze.nexus.ui.compose.NexusConfirmationDialog

/**
 * Agent 页面的宿主组合项：在 [AgentScreen] 之上托管宏的增删改状态，
 * 使宏编辑能力不再依赖旧的 AgentActivity。
 */
@Composable
fun AgentPage(
    isConnected: Boolean,
    connectedDeviceName: String?,
    onBack: () -> Unit,
    onCoreCommand: (CoreCommand) -> Unit,
    onMacroClick: (Macro) -> Unit,
    showBackIcon: Boolean = true,
    contentBottomPadding: Dp = 0.dp
) {
    val context = LocalContext.current
    val repository = remember { MacroRepository(context) }
    var macros by remember { mutableStateOf(repository.getAllMacros()) }
    var showEditor by remember { mutableStateOf(false) }
    var editingMacro by remember { mutableStateOf<Macro?>(null) }
    var pendingDeleteId by remember { mutableStateOf<String?>(null) }

    AgentScreen(
        isConnected = isConnected,
        connectedDeviceName = connectedDeviceName,
        macros = macros,
        onBack = onBack,
        onCoreCommand = onCoreCommand,
        onMacroClick = onMacroClick,
        onMacroLongClick = { macro ->
            editingMacro = macro
            showEditor = true
        },
        onAddMacro = {
            editingMacro = null
            showEditor = true
        },
        showBackIcon = showBackIcon,
        contentBottomPadding = contentBottomPadding
    )

    if (showEditor) {
        MacroEditorAlertDialog(
            macro = editingMacro,
            onDismiss = { showEditor = false },
            onSave = { label, description, command, sendEnter ->
                val id = editingMacro?.id
                if (id == null) {
                    repository.addCustomMacro(label, description, command, sendEnter)
                    Toast.makeText(context, R.string.toast_macro_added, Toast.LENGTH_SHORT).show()
                } else {
                    repository.updateCustomMacro(id, label, description, command, sendEnter)
                    Toast.makeText(context, R.string.toast_macro_updated, Toast.LENGTH_SHORT).show()
                }
                showEditor = false
                macros = repository.getAllMacros()
            },
            onDelete = editingMacro?.id?.let { id ->
                {
                    showEditor = false
                    pendingDeleteId = id
                }
            }
        )
    }

    pendingDeleteId?.let { id ->
        NexusConfirmationDialog(
            title = stringResource(R.string.dialog_delete_macro),
            message = stringResource(R.string.dialog_delete_macro_message),
            confirmLabel = stringResource(R.string.dialog_delete),
            destructive = true,
            onConfirm = {
                repository.deleteCustomMacro(id)
                pendingDeleteId = null
                macros = repository.getAllMacros()
            },
            onDismiss = { pendingDeleteId = null }
        )
    }
}
