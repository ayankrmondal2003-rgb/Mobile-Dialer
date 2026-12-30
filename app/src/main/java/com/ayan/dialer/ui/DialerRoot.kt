package com.ayan.dialer.ui

import androidx.compose.runtime.CompositionLocalProvider
import com.ayan.dialer.ui.dialpad.LocalKeyVibration
import com.ayan.dialer.ui.settings.SettingsLinks
import com.ayan.dialer.ui.settings.SettingsPage
import com.ayan.dialer.ui.settings.SettingsScreen
import android.Manifest
import com.ayan.dialer.call.isEmergency
import com.ayan.dialer.ui.components.blockTouches
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.layout.onSizeChanged
import com.ayan.dialer.ui.theme.screenFade
import androidx.compose.animation.AnimatedVisibility
import com.ayan.dialer.ui.theme.Motion
import com.ayan.dialer.ui.theme.appear
import com.ayan.dialer.ui.recordings.RecordingsActivity
import com.ayan.dialer.ui.recordings.rememberRecordingPlayer
import kotlinx.coroutines.flow.map
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.ayan.dialer.AppContainer
import com.ayan.dialer.BuildConfig
import com.ayan.dialer.R
import com.ayan.dialer.call.CallParty
import com.ayan.dialer.call.CallState
import com.ayan.dialer.call.CallerText
import com.ayan.dialer.call.DialerRole
import com.ayan.dialer.call.EndReason
import com.ayan.dialer.call.party
import com.ayan.dialer.data.AppPermissions
import com.ayan.dialer.data.AppPrefs
import com.ayan.dialer.data.IslandStyle
import com.ayan.dialer.system.SystemApps
import com.ayan.dialer.ui.call.CallActivity
import com.ayan.dialer.ui.island.CallIsland
import com.ayan.dialer.call.IslandRule
import android.content.res.Configuration
import androidx.compose.ui.platform.LocalConfiguration
import com.ayan.dialer.ui.components.Backdrop
import com.ayan.dialer.ui.components.DIcon
import com.ayan.dialer.ui.components.DText
import com.ayan.dialer.ui.components.Lift
import com.ayan.dialer.ui.components.Light
import com.ayan.dialer.ui.components.TabBar
import com.ayan.dialer.ui.components.TabItem
import com.ayan.dialer.ui.components.pressFeedback
import com.ayan.dialer.ui.components.solid
import com.ayan.dialer.ui.contacts.ContactsScreen
import com.ayan.dialer.ui.contacts.ContactsViewModel
import com.ayan.dialer.ui.details.ContactDetailsScreen
import com.ayan.dialer.ui.details.ContactDetailsViewModel
import com.ayan.dialer.ui.details.DetailsTarget
import com.ayan.dialer.ui.dialpad.DialpadScreen
import com.ayan.dialer.ui.dialpad.DialpadViewModel
import com.ayan.dialer.ui.permissions.PermissionStatus
import com.ayan.dialer.ui.permissions.rememberPermissionRequester
import com.ayan.dialer.ui.recents.RecentsScreen
import com.ayan.dialer.ui.recents.RecentsViewModel
import com.ayan.dialer.ui.setup.RoleStep
import com.ayan.dialer.ui.setup.SetupScreen
import com.ayan.dialer.ui.theme.DialerColors
import com.ayan.dialer.ui.theme.DialerType
import com.ayan.dialer.ui.theme.Dimens
import com.ayan.dialer.ui.theme.LocalReducedMotion
import com.ayan.dialer.ui.theme.Radii

object Routes {
    const val DIALPAD = "dialpad"
    const val RECENTS = "recents"
    const val CONTACTS = "contacts"
    const val DETAILS = "contact/{id}"
    const val NUMBER = "number/{number}"
    const val SETTINGS = "settings/{page}"
    val TABS = setOf(DIALPAD, RECENTS, CONTACTS)
    fun settings(page: SettingsPage) = "settings/${page.name}"
    fun details(id: Long) = "contact/$id"
    fun number(number: String) = "number/" + Uri.encode(number)

    /** Which side [to] comes from, seen from [from]: 1 = right, -1 = left. */
    fun direction(from: String?, to: String?): Int = place(to).compareTo(place(from))
    private fun place(route: String?) = when (route) { DIALPAD -> 0; RECENTS -> 1; CONTACTS -> 2; else -> 3 }
}

@Composable
fun DialerRoot(container: AppContainer) {
    val context = LocalContext.current
    val prefs = container.prefs
    val permissions = container.permissions
    val requester = rememberPermissionRequester(permissions, prefs)
    val contactsGranted by permissions.contacts.collectAsStateWithLifecycle()
    val callLogGranted by permissions.callLog.collectAsStateWithLifecycle()
    // Re-read when a permission changes or after the user answers a request.
    val contactsStatus = remember(requester, contactsGranted) { requester.status(AppPermissions.CONTACTS) }
    val callLogStatus = remember(requester, callLogGranted) { requester.status(AppPermissions.CALL_LOG) }
    val notificationsGranted by permissions.notifications.collectAsStateWithLifecycle()
    val notificationsStatus = remember(requester, notificationsGranted) { requester.status(AppPermissions.NOTIFICATIONS) }
    var setupSeen by remember { mutableIntStateOf(prefs.setupSeen) }
    var setupJustDone by remember { mutableStateOf(false) }
    val setupDone = setupSeen >= AppPrefs.SETUP_VERSION
    var roleHeld by remember { mutableStateOf(DialerRole.isHeld(context)) }
    var canOverlay by remember { mutableStateOf(CallIsland.isAllowed(context)) }
    val roleLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        roleHeld = DialerRole.isHeld(context)
        // The role usually grants the call permission too; ask only if it didn't.
        if (roleHeld && !permissions.has(AppPermissions.CALL_PHONE)) requester.request(AppPermissions.CALL_PHONE)
    }
    // The default phone app can be changed in Settings while Dialer is in the background.
    LifecycleResumeEffect(Unit) {
        roleHeld = DialerRole.isHeld(context)
        canOverlay = CallIsland.isAllowed(context)
        onPauseOrDispose { }
    }

    val nav = rememberNavController()
    val backStack by nav.currentBackStackEntryAsState()
    val current = backStack?.destination?.route ?: Routes.DIALPAD
    val reduced = LocalReducedMotion.current
    val callState by container.callState.state.collectAsStateWithLifecycle()
    var showHints by remember { mutableStateOf(!prefs.swipeUsed) }

    val goTo: (String) -> Unit = { route ->
        nav.navigate(route) {
            popUpTo(nav.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    // Figma prototype: Decline and End call (after a connected call) land on Recents.
    LaunchedEffect(callState) {
        val s = callState
        if (s is CallState.Ended && (s.wasConnected || s.reason == EndReason.Declined)) goTo(Routes.RECENTS)
    }

    val noApp = stringResource(R.string.no_app_for_this)
    // Messages and contacts are handed to the phone's own apps, with the number filled in.
    val open: (Intent?) -> Unit = { intent -> if (!SystemApps.open(context, intent)) toast(context, noApp) }
    val onMessage: (String) -> Unit = { number -> if (number.isNotBlank()) open(SystemApps.messageIntent(number)) }
    val swiped: () -> Unit = { if (showHints) { prefs.swipeUsed = true; showHints = false } }

    val dialpadVm: DialpadViewModel = viewModel(factory = viewModelFactory { initializer { DialpadViewModel(container.contacts, container.callLauncher) } })
    val recentsVm: RecentsViewModel = viewModel(factory = viewModelFactory { initializer { RecentsViewModel(container.callLog, container.contacts, container.callLauncher, container.recordings.map { list -> list.map { it.startMillis } }) } })
    val contactsVm: ContactsViewModel = viewModel(factory = viewModelFactory { initializer { ContactsViewModel(container.contacts, container.callLauncher, prefs.settings) } })

    // A tel: link (ACTION_DIAL) puts its number on the dialpad; nothing is dialled.
    val dialRequest by container.pendingDial.collectAsStateWithLifecycle()
    LaunchedEffect(dialRequest) {
        val request = dialRequest ?: return@LaunchedEffect
        request.number?.let(dialpadVm::setNumber)
        // During first-run setup the tabs don't exist yet; they open on the dialpad afterwards.
        if (setupDone) goTo(Routes.DIALPAD)
        container.pendingDial.value = null
    }

    if (!setupDone) {
        Backdrop(Light.Tabs) { SetupScreen(
            update = setupSeen > 0,
            contacts = contactsStatus,
            callLog = callLogStatus,
            notifications = notificationsStatus,
            role = when {
                roleHeld -> RoleStep.Done
                DialerRole.canRequest(context) -> RoleStep.CanSet
                else -> RoleStep.Later
            },
            onContacts = { requester.request(AppPermissions.CONTACTS) },
            onCallLog = { requester.request(AppPermissions.CALL_LOG) },
            onNotifications = { requester.request(AppPermissions.NOTIFICATIONS) },
            onRole = { if (DialerRole.canRequest(context)) roleLauncher.launch(DialerRole.requestIntent(context)) },
            onDone = { prefs.setupSeen = AppPrefs.SETUP_VERSION; setupSeen = AppPrefs.SETUP_VERSION; setupJustDone = true },
        ) }
        return
    }

    val recentsState by recentsVm.state.collectAsStateWithLifecycle()
    val contactsState by contactsVm.state.collectAsStateWithLifecycle()
    // Figma lights the empty states with the cool light; everything else is warm.
    val light = when (current) {
        Routes.RECENTS -> if (recentsState.status == ListStatus.NoAccess || (recentsState.status == ListStatus.Ready && recentsState.sections.isEmpty())) Light.Empty else Light.Tabs
        Routes.CONTACTS -> if (contactsState.status == ListStatus.NoAccess || (contactsState.status == ListStatus.Ready && contactsState.total == 0)) Light.Empty else Light.Tabs
        else -> Light.Tabs
    }
    val openContact: (Long) -> Unit = { id -> nav.navigate(Routes.details(id)) { launchSingleTop = true } }
    val openSettings: (SettingsPage) -> Unit = { page -> nav.navigate(Routes.settings(page)) { launchSingleTop = page == SettingsPage.Main } }
    val settings by prefs.settings.collectAsStateWithLifecycle()
    val openNumber: (String) -> Unit = { number -> nav.navigate(Routes.number(number)) { launchSingleTop = true } }

    Box(Modifier.fillMaxSize().then(if (setupJustDone) Modifier.appear() else Modifier)) {
        Backdrop(light) {
            Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding()) {
                val party = callState.party
                // The call island does the same job, when it is on.
                val island = settings.island == IslandStyle.Pill && canOverlay && IslandRule.shows(callState) &&
                    LocalConfiguration.current.orientation != Configuration.ORIENTATION_LANDSCAPE
                val live = if (party != null && callState !is CallState.Ended && !island) party to callState else null
                // Keeps what it said while it folds away.
                var lastLive by remember { mutableStateOf(live) }
                if (live != null) lastLive = live
                AnimatedVisibility(live != null, enter = Motion.unfold(reduced), exit = Motion.fold(reduced)) {
                    lastLive?.let { (who, call) -> ReturnToCallBar(who, call) { CallActivity.start(context) } }
                }
                // The tab bar floats over the screens; lists run under it and fade out.
                val density = LocalDensity.current
                var barHeight by remember { mutableStateOf(Dimens.TabBarSpace) }
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    NavHost(
                        navController = nav,
                        startDestination = Routes.DIALPAD,
                        modifier = Modifier.fillMaxSize(),
                        // Tabs slide the way they sit in the tab bar; details come from the right and go back there.
                        enterTransition = { Motion.screenEnter(Routes.direction(initialState.destination.route, targetState.destination.route), reduced) },
                        exitTransition = { Motion.screenExit(Routes.direction(initialState.destination.route, targetState.destination.route), reduced) },
                    ) {
                        composable(Routes.DIALPAD) {
                            val state by dialpadVm.state.collectAsStateWithLifecycle()
                            CompositionLocalProvider(LocalKeyVibration provides settings.keypadVibration) { DialpadScreen(
                                onSettings = { openSettings(SettingsPage.Main) },
                                modifier = Modifier.screenFade(this).padding(bottom = barHeight),
                                state = state,
                                onKey = dialpadVm::press,
                                onPlus = dialpadVm::plus,
                                onBackspace = dialpadVm::backspace,
                                onClear = dialpadVm::clear,
                                onCall = dialpadVm::call,
                                onOpenContact = { openContact(it.id) },
                                // Debug builds only: long-press "Keypad" to try the call screens with a pretend call.
                                onTitleLongPress = if (BuildConfig.DEBUG) {
                                    {
                                        if (container.inCall == null) {
                                            container.sampleCalls.simulateIncoming(CallParty("+919810044218", "Meera Sen", "Mobile"))
                                            CallActivity.start(context)
                                        }
                                    }
                                } else null,
                            ) }
                        }
                        composable(Routes.RECENTS) {
                            RecentsScreen(
                                onSettings = { openSettings(SettingsPage.Main) },
                                bottomBar = barHeight,
                                modifier = Modifier.screenFade(this),
                                state = recentsState,
                                onFilter = recentsVm::setFilter,
                                onCall = recentsVm::call,
                                onMessage = { onMessage(it.number) },
                                onSwiped = swiped,
                                onAllow = { requester.request(AppPermissions.CALL_LOG) },
                                accessBlocked = callLogStatus == PermissionStatus.Blocked,
                                onOpen = { openNumber(it.number) },
                                onManageRecordings = { context.startActivity(RecordingsActivity.intent(context)) },
                            )
                        }
                        composable(Routes.CONTACTS) {
                            ContactsScreen(
                                onSettings = { openSettings(SettingsPage.Main) },
                                bottomBar = barHeight,
                                modifier = Modifier.screenFade(this),
                                state = contactsState,
                                onQuery = contactsVm::setQuery,
                                onCall = contactsVm::call,
                                onMessage = { onMessage(it.number) },
                                onOpen = { openContact(it.id) },
                                onAdd = { open(SystemApps.addContactIntent(null)) },
                                showSwipeGuide = showHints,
                                onSwiped = swiped,
                                onAllow = { requester.request(AppPermissions.CONTACTS) },
                                accessBlocked = contactsStatus == PermissionStatus.Blocked,
                            )
                        }
                        composable(Routes.SETTINGS, arguments = listOf(navArgument("page") { type = NavType.StringType })) { entry ->
                            SettingsScreen(
                                modifier = Modifier.screenFade(this),
                                page = SettingsPage.valueOf(entry.arguments?.getString("page") ?: SettingsPage.Main.name),
                                settings = settings,
                                isDefaultPhoneApp = roleHeld,
                                canOverlay = canOverlay,
                                onChange = prefs::update,
                                onBack = nav::popBackStack,
                                links = SettingsLinks(
                                    page = openSettings,
                                    accessibility = { open(SystemApps.callAccessibilityIntent()) },
                                    blockedNumbers = { open(SystemApps.blockedNumbersIntent(context)) },
                                    callingAccounts = { open(SystemApps.callingAccountsIntent()) },
                                    voicemail = { open(SystemApps.voicemailIntent()) },
                                    phoneSounds = { open(SystemApps.soundSettingsIntent()) },
                                    defaultApp = { open(SystemApps.defaultAppsIntent()) },
                                    recordings = { context.startActivity(RecordingsActivity.intent(context)) },
                                    overlay = { open(SystemApps.overlayIntent(context)) },
                                    appInfo = { open(SystemApps.appInfoIntent(context)) },
                                ),
                            )
                        }
                        composable(Routes.DETAILS, arguments = listOf(navArgument("id") { type = NavType.LongType })) { entry ->
                            Details(DetailsTarget.Person(entry.arguments?.getLong("id") ?: 0L), container, nav::popBackStack, onMessage, open, Modifier.screenFade(this))
                        }
                        composable(Routes.NUMBER, arguments = listOf(navArgument("number") { type = NavType.StringType })) { entry ->
                            Details(DetailsTarget.Number(entry.arguments?.getString("number").orEmpty()), container, nav::popBackStack, onMessage, open, Modifier.screenFade(this))
                        }
                    }
                    // Figma draws no tab bar on contact details; Settings has none either.
                    androidx.compose.animation.AnimatedVisibility(
                        current in Routes.TABS,
                        Modifier.align(Alignment.BottomCenter),
                        enter = Motion.barIn(reduced),
                        exit = Motion.barOut(reduced),
                    ) {
                        TabBar(
                            items = listOf(
                                TabItem(Routes.DIALPAD, stringResource(R.string.tab_keypad), R.drawable.ic_keypad),
                                TabItem(Routes.RECENTS, stringResource(R.string.tab_recents), R.drawable.ic_recents),
                                TabItem(Routes.CONTACTS, stringResource(R.string.tab_contacts), R.drawable.ic_contacts),
                            ),
                            selectedKey = current,
                            onSelect = goTo,
                            modifier = Modifier.onSizeChanged { barHeight = with(density) { it.height.toDp() } }.blockTouches()
                                .padding(start = Dimens.ScreenH, end = Dimens.ScreenH, bottom = Dimens.ScreenBottom),
                        )
                    }
                }
            }
        }

    }
}

/** Contact details, or number details for a number from Recents. */
@Composable
private fun Details(target: DetailsTarget, container: AppContainer, onBack: () -> Unit, onMessage: (String) -> Unit, open: (Intent?) -> Unit, modifier: Modifier) {
    val context = LocalContext.current
    val vm: ContactDetailsViewModel = viewModel(
        key = target.toString(),
        factory = viewModelFactory {
            initializer {
                ContactDetailsViewModel(
                    target, container.contacts, container.callLog, container.callLauncher, container.sims, container.prefs, container.blocked,
                    container.recordings, container.recorder::delete,
                )
            }
        },
    )
    val state by vm.state.collectAsStateWithLifecycle()
    val player = rememberRecordingPlayer()
    val shareTitle = stringResource(R.string.recordings_share)
    // Only where the call can really be video: a SIM that can, as the default phone app, and
    // never for an emergency number.
    val number = state.number
    val canVideo = remember(state.sims, number) {
        number != null && state.sims.any { it.video } && DialerRole.isHeld(context) && !context.isEmergency(number)
    }
    val askCamera = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { allowed ->
        if (allowed) vm.videoCall() else Toast.makeText(context, R.string.video_needs_camera, Toast.LENGTH_LONG).show()
    }
    // Back from Android's blocked list, or from the contacts app: read the blocked state again.
    LifecycleResumeEffect(vm) {
        vm.recheckBlocked()
        onPauseOrDispose { player.stop() }
    }
    ContactDetailsScreen(
        modifier = modifier,
        state = state,
        onBack = onBack,
        onCall = { vm.call() },
        onVideo = if (canVideo) ({ askCamera.launch(Manifest.permission.CAMERA) }) else null,
        onMessage = { state.number?.let(onMessage) },
        onEdit = { state.contact?.let { open(SystemApps.editContactIntent(it.id)) } },
        onSave = { open(SystemApps.addContactIntent(state.number)) },
        onSim = vm::setSim,
        onToggleBlock = vm::toggleBlock,
        onBlockedList = { open(SystemApps.blockedNumbersIntent(context)) },
        playing = player.playing,
        onPlay = { player.toggle(it.file) },
        onDeleteRecording = {
            if (player.playing == it.file) player.stop()
            vm.deleteRecording(it)
        },
        onShareRecording = { context.startActivity(container.recorder.shareIntent(it, shareTitle)) },
    )
}

/** Shown on the tabs while a call is going on: back to the call screen with one tap. */
@Composable
private fun ReturnToCallBar(party: CallParty, state: CallState, onClick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    val name = CallerText.label(LocalResources.current, party)
    val status = stringResource(
        when (state) {
            is CallState.Ringing -> R.string.call_status_incoming
            is CallState.Dialing -> R.string.call_status_calling
            else -> R.string.call_status_active
        },
    )
    Row(
        Modifier.padding(start = Dimens.ScreenH, end = Dimens.ScreenH, top = 8.dp).fillMaxWidth()
            .heightIn(min = Dimens.MinTouch)
            .pressFeedback(source)
            .solid(Radii.Round, DialerColors.Call, DialerColors.CallButtonBorder, Lift.Action)
            .clickable(source, indication = null, role = Role.Button, onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        DIcon(R.drawable.ic_phone, DialerColors.OnAction, 20.dp)
        DText(stringResource(R.string.return_to_call), DialerType.Action, DialerColors.OnAction)
        DText("$name · $status", DialerType.Details, DialerColors.OnAction, Modifier.weight(1f), align = TextAlign.End)
    }
}

private fun toast(context: Context, text: String) = Toast.makeText(context, text, Toast.LENGTH_SHORT).show()
