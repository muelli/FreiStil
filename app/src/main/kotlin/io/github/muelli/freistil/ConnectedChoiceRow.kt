// SPDX-License-Identifier: AGPL-3.0-or-later
// D117: one row of connected toggle buttons. One item is checked.
package io.github.muelli.freistil

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.sp

/** Shows the items as one connected row. Each label stays on one line. */
@Composable
fun <T> ConnectedChoiceRow(
    items: List<T>,
    current: T,
    onSelect: (T) -> Unit,
    label: @Composable (T) -> String,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
    ) {
        items.forEachIndexed { index, item ->
            val isChecked = item == current
            val shapes = when (index) {
                0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                items.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
            }
            ToggleButton(
                checked = isChecked,
                onCheckedChange = { onSelect(item) },
                modifier = Modifier.weight(1f).semantics {
                    selected = isChecked
                    role = Role.RadioButton
                },
                shapes = shapes,
                // Narrow padding leaves more room for the label.
                contentPadding = ButtonDefaults.ExtraSmallContentPadding,
            ) {
                Text(
                    label(item),
                    maxLines = 1,
                    softWrap = false,
                    // Long labels shrink to fit.
                    autoSize = TextAutoSize.StepBased(
                        minFontSize = 10.sp,
                        maxFontSize = LocalTextStyle.current.fontSize,
                    ),
                )
            }
        }
    }
}
