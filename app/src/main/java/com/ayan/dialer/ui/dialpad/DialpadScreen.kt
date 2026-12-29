package com.ayan.dialer.ui.dialpad

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import com.ayan.dialer.ui.theme.LocalReducedMotion
import com.ayan.dialer.ui.theme.Motion
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ayan.dialer.R
import com.ayan.dialer.data.sample.SampleData
import com.ayan.dialer.model.Contact
import com.ayan.dialer.ui.components.ActionButton
import com.ayan.dialer.ui.components.Avatar
import com.ayan.dialer.ui.components.ButtonLooks
import com.ayan.dialer.ui.components.DText
import com.ayan.dialer.ui.components.Lift
import com.ayan.dialer.ui.components.RoundIconButton
import com.ayan.dialer.ui.components.ScreenTitle
import com.ayan.dialer.ui.components.combinedClickableNoRipple
import com.ayan.dialer.ui.components.glass
import com.ayan.dialer.ui.components.pressFeedback
import com.ayan.dialer.ui.theme.DialerColors
import com.ayan.dialer.ui.theme.DialerType
import com.ayan.dialer.ui.theme.Dimens
import com.ayan.dialer.ui.theme.Radii
import com.ayan.dialer.ui.theme.ScreenPreview

/** Settings > Sounds and vibration > Keypad vibration. */
val LocalKeyVibration = staticCompositionLocalOf { true }

private val Keys = listOf(
    listOf('1' to "", '2' to "ABC", '3' to "DEF"),
    listOf('4' to "GHI", '5' to "JKL", '6' to "MNO"),
    listOf('7' to "PQRS", '8' to "TUV", '9' to "WXYZ"),
    listOf('*' to "", '0' to "+", '#' to ""),
)

/** Figma "01 Keypad". The tab bar below it belongs to [com.ayan.dialer.ui.DialerRoot]. */
@Composable
fun DialpadScreen(
    state: DialpadUiState,
    onKey: (Char) -> Unit,
    onPlus: () -> Unit,
    onBackspace: () -> Unit,
    onClear: () -> Unit,
    onCall: () -> Unit,
    onOpenContact: (Contact) -> Unit,
    modifier: Modifier = Modifier,
    onTitleLongPress: (() -> Unit)? = null,
    /** Opens Settings (the gear beside the title). */
    onSettings: (() -> Unit)? = null,
) {
    BoxWithConstraints(modifier.fillMaxSize()) {
        // Keys shrink from 59 dp (down to 48) when the screen is short or the text is large.
        val fontScale = LocalDensity.current.fontScale.coerceAtMost(1.6f)
        val fixed = Dimens.ScreenTop.value + (52f + 24f + 15f + 48f + 58f) * fontScale + 16f + 16f +
            Dimens.CallButtonHeight.value * fontScale.coerceAtMost(1.2f) + Dimens.AboveTabBar.value
        val keyHeight: Dp = ((maxHeight.value - fixed - 3 * Dimens.KeyGap.value) / 4f).dp.coerceIn(Dimens.KeyHeightMin, Dimens.KeyHeight)

        // Huge text on a small screen: if even the smallest keys don't fit, the page scrolls so
        // Call is never squeezed out (the space for name matches shrinks first).
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).heightIn(min = maxHeight)
                .padding(start = Dimens.ScreenH, end = Dimens.ScreenH, top = Dimens.ScreenTop),
        ) {
            ScreenTitle(stringResource(R.string.tab_keypad), onLongPress = onTitleLongPress, onSettings = onSettings)
            Spacer(Modifier.height(24.dp))
            DText(stringResource(R.string.dialpad_number_label).uppercase(), DialerType.Eyebrow, DialerColors.Secondary)
            NumberRow(state.display, onBackspace, onClear)
            // Figma's "Flexible space": live name matches sit at its top.
            Box(Modifier.weight(1f).fillMaxWidth().clipToBounds()) {
                val reduced = LocalReducedMotion.current
                AnimatedContent(
                    state.matches,
                    Modifier.fillMaxWidth(),
                    transitionSpec = { Motion.swap(reduced) },
                    contentAlignment = Alignment.TopCenter,
                    contentKey = { list -> list.map { it.contact.id } },
                    label = "matches",
                ) { matches ->
                    Column(Modifier.fillMaxWidth().padding(top = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        matches.forEach { Match(it, onOpenContact) }
                    }
                }
            }
            DialKeys(keyHeight, onKey, onPlus)
            Spacer(Modifier.height(16.dp))
            ActionButton(stringResource(R.string.dialpad_call), R.drawable.ic_phone, ButtonLooks.Call, onCall, Modifier.fillMaxWidth())
            Spacer(Modifier.height(Dimens.AboveTabBar))
        }
    }
}

@Composable
private fun NumberRow(display: String, onBackspace: () -> Unit, onClear: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        DText(
            display,
            DialerType.Number,
            DialerColors.Text,
            Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite },
            minSize = 20.sp,
        )
        val reduced = LocalReducedMotion.current
        AnimatedVisibility(display.isNotEmpty(), enter = Motion.popIn(reduced), exit = Motion.popOut(reduced)) {
            RoundIconButton(
                icon = R.drawable.ic_backspace,
                contentDescription = stringResource(R.string.cd_backspace),
                onClick = onBackspace,
                onLongClick = onClear,
            )
        }
    }
}

/** "Live name matches": tap to open the contact. */
@Composable
private fun Match(match: DialMatch, onOpen: (Contact) -> Unit) {
    val source = remember { MutableInteractionSource() }
    val c = match.contact
    val detail = stringResource(if (match.byNumber) R.string.dialpad_match_number else R.string.dialpad_match_name, c.label)
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = Dimens.MatchHeight)
            .pressFeedback(source, 0.98f)
            .glass(Radii.R16, border = DialerColors.BorderCard, lift = Lift.Card)
            .clickable(source, indication = null, role = Role.Button, onClickLabel = stringResource(R.string.cd_open_contact, c.name)) { onOpen(c) }
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Avatar(c.name, 40.dp, photoUri = c.photoUri)
        Column(Modifier.weight(1f)) {
            DText(c.name, DialerType.Name, DialerColors.Text)
            DText(detail, DialerType.Details, DialerColors.Secondary)
        }
    }
}

/** The 4 × 3 key grid, shared with the in-call keypad. [onPlus] is the long-press on 0. */
@Composable
fun DialKeys(keyHeight: Dp, onKey: (Char) -> Unit, onPlus: (() -> Unit)? = null) {
    Column(verticalArrangement = Arrangement.spacedBy(Dimens.KeyGap)) {
        Keys.forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(Dimens.KeyGap)) {
                row.forEach { (digit, letters) ->
                    Key(
                        digit, letters, keyHeight, Modifier.weight(1f),
                        onClick = { onKey(digit) },
                        onLongClick = if (digit == '0') onPlus else null,
                    )
                }
            }
        }
    }
}

/** "Key": 59 dp glass, digit over letters. 1, * and # have no letters; 0 shows "+". */
@Composable
private fun Key(digit: Char, letters: String, height: Dp, modifier: Modifier, onClick: () -> Unit, onLongClick: (() -> Unit)?) {
    val haptics = LocalHapticFeedback.current
    val vibrate = LocalKeyVibration.current
    val source = remember { MutableInteractionSource() }
    Column(
        modifier
            .heightIn(min = height)
            .pressFeedback(source, 0.94f)
            .glass(Radii.R20, lift = Lift.Key)
            .combinedClickableNoRipple(
                source,
                onClick = { if (vibrate) haptics.performHapticFeedback(HapticFeedbackType.KeyboardTap); onClick() },
                onLongClick = onLongClick?.let { { if (vibrate) haptics.performHapticFeedback(HapticFeedbackType.LongPress); it() } },
                role = Role.Button,
            )
            .semantics { contentDescription = if (letters.isBlank() || letters == "+") digit.toString() else "$digit $letters" },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        DText(digit.toString(), DialerType.Digit, DialerColors.Text)
        if (letters.isNotEmpty()) DText(letters, DialerType.Caption, DialerColors.Secondary)
    }
}

@Preview(widthDp = 384, heightDp = 760)
@Composable
private fun DialpadPreview() = ScreenPreview {
    DialpadScreen(
        state = DialpadUiState(
            "+919810044218", "+91 98100 44218",
            listOf(DialMatch(SampleData.contacts.first { it.name == "Meera Sen" }, byNumber = true)),
        ),
        onKey = {}, onPlus = {}, onBackspace = {}, onClear = {}, onCall = {}, onOpenContact = {},
    )
}
