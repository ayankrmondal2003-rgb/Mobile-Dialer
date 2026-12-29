package com.ayan.dialer.ui.setup

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.ayan.dialer.R
import com.ayan.dialer.ui.components.ActionButton
import com.ayan.dialer.ui.components.ButtonLooks
import com.ayan.dialer.ui.components.DIcon
import com.ayan.dialer.ui.components.DText
import com.ayan.dialer.ui.components.Lift
import com.ayan.dialer.ui.components.Light
import com.ayan.dialer.ui.components.ScreenTitle
import com.ayan.dialer.ui.components.SmallButton
import com.ayan.dialer.ui.components.StatusPill
import com.ayan.dialer.ui.components.glass
import com.ayan.dialer.ui.permissions.PermissionStatus
import com.ayan.dialer.ui.theme.DialerColors
import com.ayan.dialer.ui.theme.DialerType
import com.ayan.dialer.ui.theme.Dimens
import com.ayan.dialer.ui.theme.Glass
import com.ayan.dialer.ui.theme.Radii
import com.ayan.dialer.ui.theme.ScreenPreview

/** The state of the "Default phone app" step. */
enum class RoleStep { Later, CanSet, Done }

/**
 * First run: what Dialer would like to use and why, one step at a time. Every step can be
 * skipped; the app works without any of them and asks again on the screen that needs it.
 * Not in Figma: built from the same glass card, pill, buttons and type. The backdrop comes
 * from [com.ayan.dialer.ui.DialerRoot].
 */
@Composable
fun SetupScreen(
    contacts: PermissionStatus,
    callLog: PermissionStatus,
    notifications: PermissionStatus,
    role: RoleStep,
    onContacts: () -> Unit,
    onCallLog: () -> Unit,
    onNotifications: () -> Unit,
    onRole: () -> Unit,
    onDone: () -> Unit,
    /** Shown again after an update added steps: says what's new instead of "Welcome". */
    update: Boolean = false,
) {
    Column(
        Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()
            .padding(start = Dimens.ScreenH, end = Dimens.ScreenH, bottom = 12.dp),
    ) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(top = Dimens.ScreenTop)) {
            StatusPill(stringResource(if (update) R.string.setup_pill_update else R.string.setup_pill))
            Spacer(Modifier.height(16.dp))
            ScreenTitle(stringResource(if (update) R.string.setup_title_update else R.string.setup_title))
            Spacer(Modifier.height(8.dp))
            DText(
                stringResource(if (update) R.string.setup_subtitle_update else R.string.setup_subtitle),
                DialerType.Details, DialerColors.Secondary, maxLines = Int.MAX_VALUE,
            )
            Spacer(Modifier.height(24.dp))

            Column(Modifier.fillMaxWidth().glass(Radii.R24, border = DialerColors.BorderCard, lift = Lift.Card)) {
                Step(
                    R.drawable.ic_contacts, stringResource(R.string.setup_contacts_title),
                    stringResource(R.string.setup_contacts_body), contacts.toTrailing(), onContacts,
                )
                Divider()
                Step(
                    R.drawable.ic_recents, stringResource(R.string.setup_calllog_title),
                    stringResource(R.string.setup_calllog_body), callLog.toTrailing(), onCallLog,
                )
                Divider()
                Step(
                    R.drawable.ic_answer, stringResource(R.string.setup_notifications_title),
                    stringResource(R.string.setup_notifications_body), notifications.toTrailing(), onNotifications,
                )
                Divider()
                Step(
                    R.drawable.ic_keypad, stringResource(R.string.setup_role_title),
                    stringResource(if (role == RoleStep.Later) R.string.setup_role_body_later else R.string.setup_role_body),
                    when (role) {
                        RoleStep.Later -> Trailing.Later
                        RoleStep.CanSet -> Trailing.Set
                        RoleStep.Done -> Trailing.Done
                    },
                    onRole,
                )
            }
            Spacer(Modifier.height(18.dp))
            DText(
                stringResource(R.string.setup_privacy), DialerType.Details, DialerColors.Secondary,
                Modifier.fillMaxWidth().padding(horizontal = 12.dp), maxLines = Int.MAX_VALUE, align = TextAlign.Center,
            )
            Spacer(Modifier.height(24.dp))
        }
        ActionButton(stringResource(R.string.setup_continue), null, ButtonLooks.Call, onDone, Modifier.fillMaxWidth())
    }
}

private enum class Trailing { Allow, Settings, Set, Done, Later }

private fun PermissionStatus.toTrailing() = when (this) {
    PermissionStatus.Granted -> Trailing.Done
    PermissionStatus.CanAsk -> Trailing.Allow
    PermissionStatus.Blocked -> Trailing.Settings
}

@Composable
private fun Step(@DrawableRes icon: Int, title: String, body: String, trailing: Trailing, onAction: () -> Unit) {
    // Large font sizes: the button moves under the text so the text keeps the full width.
    val stacked = LocalDensity.current.fontScale >= 1.5f
    Row(
        Modifier.fillMaxWidth().heightIn(min = 76.dp).padding(start = 14.dp, end = 12.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = if (stacked) Alignment.Top else Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            Modifier.size(44.dp).glass(Radii.Round, Glass.Raised, DialerColors.BorderAvatar),
            contentAlignment = Alignment.Center,
        ) { DIcon(icon, DialerColors.Secondary, 22.dp) }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            DText(title, DialerType.Name, DialerColors.Text, Modifier.semantics { heading() }, maxLines = Int.MAX_VALUE)
            DText(body, DialerType.Details, DialerColors.Secondary, maxLines = Int.MAX_VALUE)
            if (stacked) StepTrailing(trailing, onAction)
        }
        if (!stacked) StepTrailing(trailing, onAction)
    }
}

@Composable
private fun StepTrailing(trailing: Trailing, onAction: () -> Unit) {
    when (trailing) {
        Trailing.Allow -> SmallButton(stringResource(R.string.action_allow), onAction)
        Trailing.Settings -> SmallButton(stringResource(R.string.action_settings), onAction)
        Trailing.Set -> SmallButton(stringResource(R.string.action_set), onAction)
        Trailing.Done -> Row(
            Modifier.heightIn(min = Dimens.MinTouch),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            DIcon(R.drawable.ic_check, DialerColors.Call, 18.dp)
            DText(stringResource(R.string.status_allowed), DialerType.Action, DialerColors.Call)
        }
        Trailing.Later -> DText(stringResource(R.string.status_later), DialerType.Action, DialerColors.Secondary, Modifier.padding(end = 6.dp))
    }
}

@Composable
private fun Divider() = Box(Modifier.fillMaxWidth().padding(horizontal = 14.dp).height(1.dp).background(DialerColors.BorderSegment))

@Preview(widthDp = 384, heightDp = 853)
@Composable
private fun SetupPreview() = ScreenPreview(Light.Tabs) {
    SetupScreen(PermissionStatus.Granted, PermissionStatus.Granted, PermissionStatus.CanAsk, RoleStep.CanSet, {}, {}, {}, {}, {}, update = true)
}
