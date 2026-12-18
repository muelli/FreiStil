// SPDX-License-Identifier: AGPL-3.0-or-later
// The top-level destinations and their bar and rail (D117).
package io.github.muelli.freistil

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationItemIconPosition
import androidx.compose.material3.ShortNavigationBar
import androidx.compose.material3.ShortNavigationBarItem
import androidx.compose.material3.Text
import androidx.compose.material3.WideNavigationRail
import androidx.compose.material3.WideNavigationRailItem
import androidx.compose.material3.WideNavigationRailValue
import androidx.compose.material3.rememberWideNavigationRailState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource

// Tag for UI tests.
const val NAV_BAR_TAG = "nav_bar"

// Top-level destinations.
enum class FreiStilDestination(
    @StringRes val label: Int,
    @DrawableRes val icon: Int,
    @DrawableRes val selectedIcon: Int,
) {
    HOME(R.string.nav_home, R.drawable.ic_symbol_home, R.drawable.ic_symbol_home_filled),
    STATS(R.string.home_statistics, R.drawable.ic_symbol_bar_chart, R.drawable.ic_symbol_bar_chart_filled),
    LOGBOOK(R.string.home_logbook, R.drawable.ic_symbol_edit_note, R.drawable.ic_symbol_edit_note_filled),
    SENSOR(R.string.nav_sensor, R.drawable.ic_symbol_info, R.drawable.ic_symbol_info_filled),
    SETTINGS(R.string.home_settings, R.drawable.ic_symbol_settings, R.drawable.ic_symbol_settings_filled),
}

@Composable
// Bar for narrow windows.
fun FreiStilNavigationBar(
    items: List<FreiStilDestination>,
    selected: FreiStilDestination,
    onSelect: (FreiStilDestination) -> Unit,
    windowInsets: WindowInsets = WindowInsets(0, 0, 0, 0),
) {
    // The bar fills the inset it gets.
    ShortNavigationBar(modifier = Modifier.testTag(NAV_BAR_TAG), windowInsets = windowInsets) {
        items.forEach { item ->
            val isSelected = item == selected
            ShortNavigationBarItem(
                selected = isSelected,
                onClick = { onSelect(item) },
                icon = {
                    Icon(painterResource(if (isSelected) item.selectedIcon else item.icon), contentDescription = null)
                },
                label = { Text(stringResource(item.label)) },
            )
        }
    }
}

@Composable
// Rail for wide windows.
fun FreiStilNavigationRail(
    items: List<FreiStilDestination>,
    selected: FreiStilDestination,
    onSelect: (FreiStilDestination) -> Unit,
    expanded: Boolean,
) {
    key(expanded) {
        // Restarts the state on a width change.
        val state = rememberWideNavigationRailState(
            if (expanded) WideNavigationRailValue.Expanded else WideNavigationRailValue.Collapsed,
        )
        // The label sits beside the icon only in the expanded rail.
        val iconPosition = if (expanded) NavigationItemIconPosition.Start else NavigationItemIconPosition.Top
        WideNavigationRail(state = state, windowInsets = WindowInsets(0, 0, 0, 0)) {
            items.forEach { item ->
                val isSelected = item == selected
                WideNavigationRailItem(
                    selected = isSelected,
                    onClick = { onSelect(item) },
                    icon = {
                        Icon(painterResource(if (isSelected) item.selectedIcon else item.icon), contentDescription = null)
                    },
                    label = { Text(stringResource(item.label)) },
                    railExpanded = expanded,
                    iconPosition = iconPosition,
                    modifier = if (expanded) Modifier.fillMaxWidth() else Modifier,
                )
            }
        }
    }
}
