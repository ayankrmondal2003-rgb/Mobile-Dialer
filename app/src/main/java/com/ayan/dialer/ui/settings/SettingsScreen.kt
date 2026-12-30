package com.ayan.dialer.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.ayan.dialer.BuildConfig
import com.ayan.dialer.R
import com.ayan.dialer.data.Announce
import com.ayan.dialer.data.AppSettings
import com.ayan.dialer.data.IslandStyle
import com.ayan.dialer.ui.components.BackHeader
import com.ayan.dialer.ui.components.ChoiceCard
import com.ayan.dialer.ui.components.DText
import com.ayan.dialer.ui.components.SectionLabel
import com.ayan.dialer.ui.components.SettingRow
import com.ayan.dialer.ui.components.SettingsCard
import com.ayan.dialer.ui.components.ToggleCard
import com.ayan.dialer.ui.theme.DialerColors
import com.ayan.dialer.ui.theme.DialerType
import com.ayan.dialer.ui.theme.Dimens
import com.ayan.dialer.ui.theme.ScreenPreview

/** Settings and the pages inside it, laid out like Google Phone's settings (owner's request; not in Figma). */
enum class SettingsPage(val title: Int) {
    Main(R.string.settings_title),
    CallerId(R.string.settings_caller_id),
    Display(R.string.settings_display),
    Gesture(R.string.settings_gesture),
    Sounds(R.string.settings_sounds),
    Announcement(R.string.settings_announce),
    Flip(R.string.settings_flip),
    Island(R.string.settings_island),
}

/** What Settings hands to the phone's own settings, or to other screens of the app. */
class SettingsLinks(
    val page: (SettingsPage) -> Unit,
    val accessibility: () -> Unit,
    val blockedNumbers: () -> Unit,
    val callingAccounts: () -> Unit,
    val voicemail: () -> Unit,
    val phoneSounds: () -> Unit,
    val defaultApp: () -> Unit,
    val recordings: () -> Unit,
    val overlay: () -> Unit = {},
    val appInfo: () -> Unit = {},
)

@Composable
fun SettingsScreen(
    page: SettingsPage,
    settings: AppSettings,
    isDefaultPhoneApp: Boolean,
    onChange: (AppSettings) -> Unit,
    links: SettingsLinks,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    canRecord: Boolean = BuildConfig.RECORDING,
    /** Android allows "Display over other apps", which the call island needs. */
    canOverlay: Boolean = true,
) {
    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState())
            .padding(start = Dimens.ScreenH, end = Dimens.ScreenH, top = Dimens.ScreenTop, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        BackHeader(stringResource(page.title), onBack, Modifier.padding(bottom = 8.dp))
        when (page) {
            SettingsPage.Main -> Main(settings, isDefaultPhoneApp, links, canRecord, canOverlay)
            SettingsPage.CallerId -> {
                ToggleCard(stringResource(R.string.settings_network_names), stringResource(R.string.settings_network_names_body), settings.networkNames) {
                    onChange(settings.copy(networkNames = it))
                }
                Note(stringResource(R.string.settings_spam_note))
            }
            SettingsPage.Display -> Display(settings, onChange)
            SettingsPage.Gesture -> {
                ChoiceCard(
                    listOf(false to stringResource(R.string.settings_gesture_slide), true to stringResource(R.string.settings_gesture_tap)),
                    settings.tapToAnswer,
                ) { onChange(settings.copy(tapToAnswer = it)) }
                Note(stringResource(if (settings.tapToAnswer) R.string.settings_gesture_tap_body else R.string.settings_gesture_slide_body))
            }
            SettingsPage.Sounds -> {
                ToggleCard(stringResource(R.string.settings_call_vibration), stringResource(R.string.settings_call_vibration_body), settings.callVibration) {
                    onChange(settings.copy(callVibration = it))
                }
                ToggleCard(stringResource(R.string.settings_key_vibration), stringResource(R.string.settings_key_vibration_body), settings.keypadVibration) {
                    onChange(settings.copy(keypadVibration = it))
                }
                SettingsCard {
                    SettingRow(R.drawable.ic_speaker, stringResource(R.string.settings_phone_sounds), stringResource(R.string.settings_phone_sounds_body), links.phoneSounds)
                }
            }
            SettingsPage.Announcement -> {
                ChoiceCard(Announce.entries.map { it to announceLabel(it) }, settings.announce) { onChange(settings.copy(announce = it)) }
                Note(stringResource(R.string.settings_announce_body))
            }
            SettingsPage.Flip -> ToggleCard(stringResource(R.string.settings_flip), stringResource(R.string.settings_flip_body), settings.flipToSilence) {
                onChange(settings.copy(flipToSilence = it))
            }
            SettingsPage.Island -> Island(settings, canOverlay, onChange, links)
        }
    }
}

@Composable
private fun Main(settings: AppSettings, isDefaultPhoneApp: Boolean, links: SettingsLinks, canRecord: Boolean, canOverlay: Boolean) {
    val onOff = @Composable { on: Boolean -> stringResource(if (on) R.string.toggle_on else R.string.toggle_off) }
    SectionLabel(stringResource(R.string.settings_call_assist))
    SettingsCard {
        SettingRow(R.drawable.ic_caller_id, stringResource(R.string.settings_caller_id)) { links.page(SettingsPage.CallerId) }
        if (canRecord) SettingRow(R.drawable.ic_record, stringResource(R.string.recordings_title), onClick = links.recordings)
    }
    SectionLabel(stringResource(R.string.settings_general), Modifier.padding(top = 10.dp))
    SettingsCard {
        SettingRow(R.drawable.ic_accessibility, stringResource(R.string.settings_accessibility), onClick = links.accessibility)
        // Android shows the blocked list only to the default phone app.
        if (isDefaultPhoneApp) SettingRow(R.drawable.ic_block, stringResource(R.string.details_blocked_numbers), onClick = links.blockedNumbers)
        SettingRow(R.drawable.ic_sim, stringResource(R.string.settings_accounts), onClick = links.callingAccounts)
        SettingRow(R.drawable.ic_display, stringResource(R.string.settings_display)) { links.page(SettingsPage.Display) }
        SettingRow(R.drawable.ic_island, stringResource(R.string.settings_island), islandLabel(settings.island.takeIf { it != IslandStyle.Pill || canOverlay } ?: IslandStyle.Off)) { links.page(SettingsPage.Island) }
        SettingRow(
            R.drawable.ic_gesture, stringResource(R.string.settings_gesture),
            stringResource(if (settings.tapToAnswer) R.string.settings_gesture_tap else R.string.settings_gesture_slide),
        ) { links.page(SettingsPage.Gesture) }
        SettingRow(R.drawable.ic_speaker, stringResource(R.string.settings_sounds)) { links.page(SettingsPage.Sounds) }
        SettingRow(R.drawable.ic_voicemail, stringResource(R.string.settings_voicemail), onClick = links.voicemail)
    }
    SectionLabel(stringResource(R.string.settings_advanced), Modifier.padding(top = 10.dp))
    SettingsCard {
        SettingRow(R.drawable.ic_announce, stringResource(R.string.settings_announce), announceLabel(settings.announce)) { links.page(SettingsPage.Announcement) }
        SettingRow(R.drawable.ic_flip, stringResource(R.string.settings_flip), onOff(settings.flipToSilence)) { links.page(SettingsPage.Flip) }
    }
    SectionLabel(stringResource(R.string.settings_about), Modifier.padding(top = 10.dp))
    SettingsCard {
        SettingRow(
            R.drawable.ic_phone, stringResource(R.string.settings_default_app),
            stringResource(if (isDefaultPhoneApp) R.string.settings_default_yes else R.string.settings_default_no), links.defaultApp,
        )
        SettingRow(R.drawable.ic_info, stringResource(R.string.settings_version), BuildConfig.VERSION_NAME)
    }
}

@Composable
private fun Island(settings: AppSettings, canOverlay: Boolean, onChange: (AppSettings) -> Unit, links: SettingsLinks) {
    Note(stringResource(R.string.settings_island_body))
    ChoiceCard(IslandStyle.entries.map { it to islandLabel(it) }, settings.island) {
        onChange(settings.copy(island = it))
        if (it == IslandStyle.Pill && !canOverlay) links.overlay()
    }
    if (settings.island == IslandStyle.Pill && !canOverlay) {
        Note(stringResource(R.string.settings_island_allow))
        SettingsCard {
            SettingRow(R.drawable.ic_island, stringResource(R.string.settings_island_overlay), onClick = links.overlay)
            SettingRow(R.drawable.ic_info, stringResource(R.string.settings_island_app_info), stringResource(R.string.settings_island_app_info_body), links.appInfo)
        }
    }
    when (settings.island) {
        IslandStyle.Off -> Unit
        IslandStyle.Pill -> Note(stringResource(R.string.settings_island_note))
        IslandStyle.Chip -> Note(stringResource(R.string.settings_island_chip_note))
    }
}

@Composable
private fun Display(settings: AppSettings, onChange: (AppSettings) -> Unit) {
    val first = stringResource(R.string.settings_first_name)
    val last = stringResource(R.string.settings_last_name)
    ToggleCard(stringResource(R.string.settings_portrait), stringResource(R.string.settings_portrait_body), settings.portraitCalls) {
        onChange(settings.copy(portraitCalls = it))
    }
    SectionLabel(stringResource(R.string.settings_sort_by), Modifier.padding(top = 10.dp))
    ChoiceCard(listOf(false to first, true to last), settings.sortByLastName) { onChange(settings.copy(sortByLastName = it)) }
    SectionLabel(stringResource(R.string.settings_name_format), Modifier.padding(top = 10.dp))
    ChoiceCard(
        listOf(false to stringResource(R.string.settings_first_first), true to stringResource(R.string.settings_last_first)),
        settings.lastNameFirst,
    ) { onChange(settings.copy(lastNameFirst = it)) }
    Note(stringResource(R.string.settings_names_note))
}

@Composable
private fun islandLabel(style: IslandStyle) = stringResource(
    when (style) {
        IslandStyle.Off -> R.string.toggle_off
        IslandStyle.Pill -> R.string.settings_island_pill
        IslandStyle.Chip -> R.string.settings_island_chip
    },
)

@Composable
private fun announceLabel(mode: Announce) = stringResource(
    when (mode) {
        Announce.Never -> R.string.settings_announce_never
        Announce.HeadsetOnly -> R.string.settings_announce_headset
        Announce.Always -> R.string.settings_announce_always
    },
)

@Composable
private fun Note(text: String) = DText(text, DialerType.Details, DialerColors.Secondary, Modifier.padding(horizontal = 4.dp), maxLines = Int.MAX_VALUE)

@Preview(widthDp = 384, heightDp = 853)
@Composable
private fun SettingsPreview() = ScreenPreview {
    SettingsScreen(SettingsPage.Main, AppSettings(), true, {}, SettingsLinks({}, {}, {}, {}, {}, {}, {}, {}), {})
}
