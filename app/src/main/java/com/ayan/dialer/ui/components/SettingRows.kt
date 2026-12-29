package com.ayan.dialer.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import com.ayan.dialer.R
import com.ayan.dialer.ui.theme.DialerColors
import com.ayan.dialer.ui.theme.DialerType
import com.ayan.dialer.ui.theme.Dimens
import com.ayan.dialer.ui.theme.Radii

/** One glass card holding a group of [SettingRow]s or [ChoiceRow]s. */
@Composable
fun SettingsCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier.fillMaxWidth().glass(Radii.R22, border = DialerColors.BorderCard, lift = Lift.Card).padding(vertical = 4.dp), content = content)
}

/** A setting that opens something: icon, name and, if useful, what it is set to. No [onClick]: only information. */
@Composable
fun SettingRow(@DrawableRes icon: Int, title: String, summary: String? = null, onClick: (() -> Unit)? = null) {
    val source = remember { MutableInteractionSource() }
    Row(
        Modifier.fillMaxWidth().heightIn(min = Dimens.SettingHeight)
            .pressFeedback(source, 0.98f)
            .then(if (onClick != null) Modifier.clickable(source, indication = null, role = Role.Button, onClick = onClick) else Modifier)
            .padding(horizontal = 18.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(18.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        DIcon(icon, DialerColors.Secondary, 22.dp)
        Column(Modifier.weight(1f)) {
            DText(title, DialerType.Name, DialerColors.Text, maxLines = 2)
            if (summary != null) DText(summary, DialerType.Details, DialerColors.Secondary, maxLines = 3)
        }
    }
}

/** One of several choices, inside a [SettingsCard] with `Modifier.selectableGroup()`. */
@Composable
fun ChoiceRow(label: String, selected: Boolean, onSelect: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    Row(
        Modifier.fillMaxWidth().heightIn(min = Dimens.SettingHeight)
            .selectable(selected, source, indication = null, role = Role.RadioButton, onClick = onSelect)
            .padding(horizontal = 18.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        DText(label, DialerType.Name, if (selected) DialerColors.Call else DialerColors.Text, Modifier.weight(1f), maxLines = 2)
        if (selected) DIcon(R.drawable.ic_check, DialerColors.Call, 20.dp)
    }
}

/** A card of [options], one of them chosen. */
@Composable
fun <T> ChoiceCard(options: List<Pair<T, String>>, selected: T, onSelect: (T) -> Unit) {
    SettingsCard(Modifier.selectableGroup()) {
        options.forEach { (value, label) -> ChoiceRow(label, value == selected) { onSelect(value) } }
    }
}

/** A setting that is on or off, and what it does; a switch for TalkBack. */
@Composable
fun ToggleCard(title: String, body: String, on: Boolean, onChange: (Boolean) -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    Row(
        Modifier.fillMaxWidth().heightIn(min = Dimens.RowHeight)
            .glass(Radii.R22, border = DialerColors.BorderCard, lift = Lift.Card)
            .toggleable(on, interaction, indication = null, role = Role.Switch, onValueChange = onChange)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            DText(title, DialerType.Name, DialerColors.Text, maxLines = 2)
            DText(body, DialerType.Details, DialerColors.Secondary, maxLines = Int.MAX_VALUE)
        }
        DText(
            stringResource(if (on) R.string.toggle_on else R.string.toggle_off), DialerType.Action,
            if (on) DialerColors.Call else DialerColors.Secondary, Modifier.clearAndSetSemantics { },
        )
    }
}
