package com.ayan.dialer

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import com.ayan.dialer.data.AppSettings
import com.ayan.dialer.ui.settings.SettingsLinks
import com.ayan.dialer.ui.settings.SettingsPage
import com.ayan.dialer.ui.settings.SettingsScreen
import com.ayan.dialer.call.CallVideo
import com.ayan.dialer.call.VideoRequest
import com.ayan.dialer.ui.call.VideoHandlers
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.Box
import com.ayan.dialer.ui.dialpad.DialMatch
import com.ayan.dialer.ui.dialpad.DialpadScreen
import com.ayan.dialer.ui.dialpad.DialpadUiState
import com.ayan.dialer.model.HiddenNumber
import android.graphics.Color
import android.os.Bundle
import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.ayan.dialer.call.AudioRoute
import com.ayan.dialer.call.AudioSnapshot
import com.ayan.dialer.call.CallParty
import com.ayan.dialer.call.CallState
import com.ayan.dialer.call.CallStateHolder
import com.ayan.dialer.call.SampleCallDriver
import com.ayan.dialer.call.SimChoice
import com.ayan.dialer.data.android.Sim
import com.ayan.dialer.ui.call.ActiveCallScreen
import com.ayan.dialer.ui.call.ActiveHandlers
import com.ayan.dialer.ui.call.CallRoot
import com.ayan.dialer.ui.call.RecordingUi
import com.ayan.dialer.ui.recordings.KeepChoice
import com.ayan.dialer.ui.recordings.RecordingItem
import com.ayan.dialer.ui.recordings.RecordingsScreen
import com.ayan.dialer.ui.recordings.RecordingsUiState
import com.ayan.dialer.recorder.CallRecorder
import com.ayan.dialer.recorder.KeepRecordings
import java.io.File
import com.ayan.dialer.ui.call.IncomingHandlers
import com.ayan.dialer.data.sample.SampleData
import com.ayan.dialer.domain.Grouping
import com.ayan.dialer.ui.ListStatus
import com.ayan.dialer.ui.call.IncomingCallScreen
import com.ayan.dialer.ui.call.OutgoingCallScreen
import com.ayan.dialer.ui.components.Backdrop
import com.ayan.dialer.ui.components.Light
import com.ayan.dialer.ui.components.TabBar
import com.ayan.dialer.ui.components.TabItem
import com.ayan.dialer.call.CallNotifications
import com.ayan.dialer.call.CallSnapshot
import com.ayan.dialer.ui.contacts.ContactsScreen
import com.ayan.dialer.ui.contacts.ContactsUiState
import com.ayan.dialer.ui.details.ContactDetailsScreen
import com.ayan.dialer.ui.details.ContactDetailsUiState
import com.ayan.dialer.ui.permissions.PermissionStatus
import com.ayan.dialer.ui.recents.RecentsFilter
import com.ayan.dialer.ui.recents.RecentsScreen
import com.ayan.dialer.ui.recents.RecentsUiState
import com.ayan.dialer.ui.setup.RoleStep
import com.ayan.dialer.ui.setup.SetupScreen
import com.ayan.dialer.ui.theme.DialerTheme
import com.ayan.dialer.ui.theme.Dimens
import java.time.ZoneId

/**
 * DEBUG BUILDS ONLY. Shows one screen filled with the made-up people from [SampleData], so the
 * design can be checked on the phone without showing anyone's real contacts or calls.
 * `adb shell am start -n com.ayan.dialer/.DesignPreviewActivity --es screen recents`
 * Screens: recents, recents_empty, recents_off, contacts, contacts_empty, details, setup,
 * dialpad, calling, connected, incoming, unknown, waiting, private, sim, routes, held, merge, conference, number. Nothing here reads the phone's data or places calls.
 */
class DesignPreviewActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(SystemBarStyle.dark(Color.TRANSPARENT), SystemBarStyle.dark(Color.TRANSPARENT))
        window.isNavigationBarContrastEnforced = false
        super.onCreate(savedInstanceState)
        val screen = intent.getStringExtra("screen") ?: "recents"
        // The phone's own call chip, for a pretend call: press Home to see it. "chip_off" removes it.
        val notifications = CallNotifications(this) { true }
        if (screen == "chip") notifications.show(CallSnapshot(MeeraParty, CallSnapshot.Phase.Active, SystemClock.elapsedRealtime() - 41_000))
        if (screen == "chip_off") notifications.cancel()
        setContent { DialerTheme { Preview(screen) } }
    }
}

private val Meera = SampleData.contacts.first { it.name == "Meera Sen" }
private val MeeraParty = CallParty(Meera.number, Meera.name, "Mobile")
private val TwoSims = listOf(Sim("a", "SIM 1", "Jio"), Sim("b", "SIM 2", "Airtel"))
private val NoIncoming = IncomingHandlers({}, {}, {}, {}, {}, {}, {}, {})
private val NoVideoIncoming = IncomingHandlers({}, {}, {}, {}, {}, {}, {}, {}, {})
private val NoVideo = VideoHandlers({}, {}, {}, {}, {}, { _, _, _ -> })
private val NoActive = ActiveHandlers({}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, NoVideo)

@Composable
private fun Preview(screen: String) {
    val sections = Grouping.byDay(SampleData.calls(), System.currentTimeMillis(), ZoneId.systemDefault()) { it.timestampMillis }
    when (screen) {
        "dialpad" -> Tabs("dialpad", Light.Tabs) { bar ->
            DialpadScreen(
                DialpadUiState("634", "634", listOf(DialMatch(Meera, byNumber = false))),
                onKey = {}, onPlus = {}, onBackspace = {}, onClear = {}, onCall = {}, onOpenContact = {},
                modifier = Modifier.padding(bottom = bar), onSettings = {},
            )
        }
        "settings", "settings_callerid", "settings_display", "settings_gesture", "settings_sounds", "settings_announcement", "settings_flip", "settings_island" -> Backdrop(Light.Tabs) {
            var set by remember { mutableStateOf(AppSettings()) }
            var page by remember { mutableStateOf(SettingsPage.entries.firstOrNull { "settings_${it.name.lowercase()}" == screen } ?: SettingsPage.Main) }
            SettingsScreen(
                page, set, true, { set = it }, SettingsLinks({ page = it }, {}, {}, {}, {}, {}, {}, {}), { page = SettingsPage.Main },
                Modifier.statusBarsPadding().navigationBarsPadding(),
            )
        }
        "incoming_tap" -> Backdrop(Light.Incoming) { IncomingCallScreen(MeeraParty, NoIncoming, sim = "SIM 1", tapToAnswer = true) }
        "recents" -> Tabs("recents", Light.Tabs) { bar ->
            RecentsScreen(RecentsUiState(status = ListStatus.Ready, sections = sections), {}, {}, {}, bottomBar = bar, onSettings = {})
        }
        "recents_empty" -> Tabs("recents", Light.Empty) { bar ->
            RecentsScreen(RecentsUiState(status = ListStatus.Ready), {}, {}, {}, bottomBar = bar)
        }
        "recents_off" -> Tabs("recents", Light.Empty) { bar ->
            RecentsScreen(RecentsUiState(status = ListStatus.NoAccess), {}, {}, {}, bottomBar = bar)
        }
        "contacts" -> Tabs("contacts", Light.Tabs) { bar ->
            ContactsScreen(
                ContactsUiState(
                    status = ListStatus.Ready, total = SampleData.contacts.size,
                    groups = Grouping.byLetter(SampleData.contacts) { it.name },
                    favourites = SampleData.contacts.filter { it.starred },
                ),
                onQuery = {}, onCall = {}, onMessage = {}, onOpen = {}, onAdd = {}, showSwipeGuide = true, bottomBar = bar, onSettings = {},
            )
        }
        "contacts_empty" -> Tabs("contacts", Light.Empty) { bar ->
            ContactsScreen(ContactsUiState(status = ListStatus.Ready), {}, {}, {}, {}, {}, showSwipeGuide = false, bottomBar = bar)
        }
        "details" -> Backdrop(Light.Tabs) {
            ContactDetailsScreen(
                ContactDetailsUiState(
                    false, Meera, Meera.number, SampleData.calls().filter { it.number == Meera.number },
                    sims = TwoSims, simId = TwoSims[0].id, blocked = false,
                    recordings = SampleData.calls().filter { it.number == Meera.number && it.durationSeconds > 0 }.take(1)
                        .map { CallRecorder.Recording(File("m.m4a"), it.timestampMillis + 20_000, 92_000) },
                ),
                onVideo = {}, onBack = {}, onCall = {}, onMessage = {},
                modifier = Modifier.statusBarsPadding().navigationBarsPadding(),
            )
        }
        "number" -> Backdrop(Light.Tabs) {
            ContactDetailsScreen(
                ContactDetailsUiState(false, null, "+917000012345", sims = TwoSims, blocked = true),
                onBack = {}, onCall = {}, onMessage = {},
                modifier = Modifier.statusBarsPadding().navigationBarsPadding(),
            )
        }
        "setup" -> Backdrop(Light.Tabs) {
            SetupScreen(PermissionStatus.Granted, PermissionStatus.Granted, PermissionStatus.CanAsk, RoleStep.CanSet, {}, {}, {}, {}, {}, update = true)
        }
        // calling_routes: with a headset and Bluetooth, Speaker opens a choice.
        "calling", "calling_routes" -> Backdrop(Light.Calling) {
            var audio by remember { mutableStateOf(AudioSnapshot(routes = if (screen == "calling") AudioSnapshot().routes else AudioRoute.entries.toSet())) }
            OutgoingCallScreen(MeeraParty, {}, sim = "SIM 1", audio = audio, onMute = { audio = audio.copy(muted = !audio.muted) }, onRoute = { audio = audio.copy(route = it) })
        }
        // A whole pretend call through the real call screens: calls, then connects after 3 seconds.
        "dial" -> {
            val scope = rememberCoroutineScope()
            val holder = remember { CallStateHolder(scope) }
            val phone = remember { SampleCallDriver(holder, scope) }
            LaunchedEffect(Unit) { phone.dial(MeeraParty) }
            CallRoot(holder.state.collectAsState().value, phone, {}, {}, {}, {}, canBlock = false)
        }
        "connected" -> Backdrop(Light.Connected) { OutgoingCallScreen(MeeraParty, {}, sim = "SIM 1") }
        "incoming" -> Backdrop(Light.Incoming) { IncomingCallScreen(MeeraParty, NoIncoming, sim = "SIM 1") }
        "unknown" -> Backdrop(Light.Unknown) { IncomingCallScreen(CallParty("+917000012345"), NoIncoming, sim = "SIM 1") }
        "network" -> Backdrop(Light.Unknown) {
            IncomingCallScreen(CallParty("+917000012345", networkName = "RAVI KUMAR SAMPLE"), NoIncoming, sim = "SIM 1")
        }
        "network_active" -> Backdrop(Light.Active) {
            ActiveCallScreen(
                CallState.Active(
                    CallParty("+917000012345", networkName = "RAVI KUMAR SAMPLE"), SystemClock.elapsedRealtime() - 41_000,
                    canHold = true, canAddCall = true,
                ),
                showKeypad = false, NoActive,
            )
        }
        "video" -> Backdrop(Light.Active) {
            ActiveCallScreen(
                CallState.Active(
                    MeeraParty, SystemClock.elapsedRealtime() - 41_000, route = AudioRoute.Speaker,
                    video = CallVideo(sending = true, receiving = true, peerWidth = 480, peerHeight = 640, cameraWidth = 640, cameraHeight = 480),
                ),
                showKeypad = false, NoActive,
            )
        }
        "video_asked" -> Backdrop(Light.Active) {
            ActiveCallScreen(
                CallState.Active(
                    MeeraParty, SystemClock.elapsedRealtime() - 41_000, canHold = true, canAddCall = true,
                    video = CallVideo(canStart = true, request = VideoRequest.Received),
                ),
                showKeypad = false, NoActive,
            )
        }
        "video_incoming" -> Backdrop(Light.Incoming) { IncomingCallScreen(MeeraParty, NoVideoIncoming, sim = "SIM 1", video = true) }
        "waiting" -> Backdrop(Light.Unknown) {
            IncomingCallScreen(CallParty("+917000012345"), NoIncoming, sim = "SIM 1", other = MeeraParty)
        }
        "private" -> Backdrop(Light.Unknown) { IncomingCallScreen(CallParty("", hidden = HiddenNumber.Private), NoIncoming) }
        "conference" -> Backdrop(Light.Active) {
            ActiveCallScreen(
                CallState.Active(CallParty("", conferenceSize = 3), SystemClock.elapsedRealtime() - 312_000, canHold = true, canAddCall = true),
                showKeypad = false, NoActive,
            )
        }
        "merge" -> Backdrop(Light.Active) {
            ActiveCallScreen(
                CallState.Active(
                    CallParty("+917000012345"), SystemClock.elapsedRealtime() - 41_000,
                    canHold = true, canAddCall = true, other = MeeraParty, canMerge = true,
                ),
                showKeypad = false, NoActive,
            )
        }
        "sim" -> Backdrop(Light.Calling) {
            OutgoingCallScreen(MeeraParty, {}, simChoices = listOf(SimChoice("0", "SIM 1"), SimChoice("1", "SIM 2")))
        }
        "routes" -> Backdrop(Light.Active) {
            ActiveCallScreen(
                CallState.Active(
                    MeeraParty, SystemClock.elapsedRealtime() - 95_000,
                    route = AudioRoute.Bluetooth, routes = AudioRoute.entries.toSet(), canHold = true, canAddCall = true,
                ),
                showKeypad = false, NoActive,
            )
        }
        "held" -> Backdrop(Light.Active) {
            ActiveCallScreen(
                CallState.Active(
                    CallParty("+917000012345"), SystemClock.elapsedRealtime() - 5_000,
                    onHold = true, canHold = true, canAddCall = true, other = MeeraParty,
                ),
                showKeypad = false, NoActive,
            )
        }
        // Call recording: the call screen's row (ready / recording / not set up), Call recording, Recorded.
        "rec_ready", "rec_on", "rec_setup" -> Backdrop(Light.Active) {
            ActiveCallScreen(
                CallState.Active(MeeraParty, SystemClock.elapsedRealtime() - 95_000, canHold = true, canAddCall = true),
                showKeypad = false, NoActive,
                recording = when (screen) {
                    "rec_ready" -> RecordingUi.Ready
                    "rec_on" -> RecordingUi.On(SystemClock.elapsedRealtime() - 41_000, 0.18f)
                    else -> RecordingUi.NotSetUp
                },
                onRecording = {},
            )
        }
        "recordings", "rec_keep" -> Backdrop(Light.Tabs) {
            val calls = SampleData.calls().filter { it.durationSeconds > 0 }.take(2)
            RecordingsScreen(
                RecordingsUiState(
                    CallRecorder.Setup(microphone = true, accessibility = screen == "rec_keep"),
                    calls.map { RecordingItem(CallRecorder.Recording(File("${it.id}.m4a"), it.timestampMillis + 20_000, 92_000), it) } +
                        RecordingItem(CallRecorder.Recording(File("x.m4a"), System.currentTimeMillis() - 86_400_000, 41_000), null),
                    // rec_keep: 30 days chosen, which would delete 3 recordings at once.
                    keep = if (screen == "rec_keep") KeepRecordings.Year else KeepRecordings.Forever,
                    confirmKeep = if (screen == "rec_keep") KeepChoice(KeepRecordings.Days30, 3) else null,
                ),
                null, {}, {}, {}, {}, {}, {},
            )
        }
        "recorded" -> Tabs("recents", Light.Tabs) { bar ->
            val recorded = SampleData.calls().filter { it.durationSeconds > 0 }.take(2)
            val rs = Grouping.byDay(recorded, System.currentTimeMillis(), ZoneId.systemDefault()) { it.timestampMillis }
            RecentsScreen(RecentsUiState(RecentsFilter.Recorded, ListStatus.Ready, rs, recorded.mapTo(HashSet()) { it.id }), {}, {}, {}, bottomBar = bar)
        }
    }
}

@Composable
private fun Tabs(selected: String, light: Light, content: @Composable (bottomBar: Dp) -> Unit) {
    Backdrop(light) {
        Box(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            content(Dimens.TabBarSpace)
            TabBar(
                listOf(
                    TabItem("dialpad", "Keypad", R.drawable.ic_keypad),
                    TabItem("recents", "Recents", R.drawable.ic_recents),
                    TabItem("contacts", "Contacts", R.drawable.ic_contacts),
                ),
                selected, {},
                Modifier.align(Alignment.BottomCenter).padding(start = Dimens.ScreenH, end = Dimens.ScreenH, bottom = Dimens.ScreenBottom),
            )
        }
    }
}
