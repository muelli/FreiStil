// SPDX-License-Identifier: AGPL-3.0-or-later
package io.github.muelli.freistil

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource

/** Runs [onSecondary] on a right click. The right press is consumed, so a left click is unchanged. */
internal fun Modifier.onSecondaryClick(onSecondary: () -> Unit): Modifier =
    pointerInput(onSecondary) {
        awaitEachGesture {
            // Runs before the row.
            val down = awaitPointerEvent(PointerEventPass.Initial)
            if (down.type == PointerEventType.Press && down.buttons.isSecondaryPressed) {
                down.changes.forEach { it.consume() }
                onSecondary()
                do {
                    // Waits for the release of every pointer.
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                } while (event.changes.any { it.pressed })
            }
        }
    }

/** The Edit and Delete menu of a list row. Delete is left out when [onDelete] is null. */
@Composable
internal fun RowMenu(
    expanded: Boolean,
    deleteLabel: String,
    onDismiss: () -> Unit,
    onEdit: () -> Unit,
    onDelete: (() -> Unit)?,
) {
    // Closes the menu before the action runs.
    DropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
        DropdownMenuItem(
            text = { Text(stringResource(R.string.list_edit)) },
            leadingIcon = { Icon(painterResource(R.drawable.ic_symbol_edit), contentDescription = null) },
            onClick = {
                onDismiss()
                onEdit()
            },
        )
        if (onDelete != null) {
            DropdownMenuItem(
                text = { Text(deleteLabel) },
                leadingIcon = { Icon(painterResource(R.drawable.ic_symbol_delete), contentDescription = null) },
                onClick = {
                    onDismiss()
                    onDelete()
                },
            )
        }
    }
}

/** A row with its menu. The menu anchors on this box and opens on a right click. */
@Composable
internal fun RowMenuBox(
    modifier: Modifier,
    menuOpen: Boolean,
    onMenuOpen: (Boolean) -> Unit,
    deleteLabel: String,
    onEdit: () -> Unit,
    onDelete: (() -> Unit)?,
    content: @Composable () -> Unit,
) {
    // The menu anchors on the row box.
    Box(modifier = modifier.onSecondaryClick { onMenuOpen(true) }) {
        content()
        RowMenu(
            expanded = menuOpen,
            deleteLabel = deleteLabel,
            onDismiss = { onMenuOpen(false) },
            onEdit = onEdit,
            onDelete = onDelete,
        )
    }
}
