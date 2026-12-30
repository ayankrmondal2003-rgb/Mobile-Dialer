package com.ayan.dialer.ui.call

import android.annotation.SuppressLint
import android.content.pm.ActivityInfo
import androidx.compose.runtime.CompositionLocalProvider
import com.ayan.dialer.ui.dialpad.LocalKeyVibration
import android.Manifest
import android.content.pm.PackageManager
import android.view.WindowManager
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.DisposableEffect
import com.ayan.dialer.ui.theme.Motion
import com.ayan.dialer.ui.theme.appear
import com.ayan.dialer.system.preferFastestRefreshRate
import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.os.PowerManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ayan.dialer.BuildConfig
import com.ayan.dialer.DialerApp
import com.ayan.dialer.MainActivity
import com.ayan.dialer.R
import com.ayan.dialer.call.CallActions
import com.ayan.dialer.call.CallState
import com.ayan.dialer.call.audio
import com.ayan.dialer.call.isEmergency
import com.ayan.dialer.call.screenOffWhenCovered
import com.ayan.dialer.recorder.CallRecorder
import com.ayan.dialer.ui.recordings.RecordingsActivity
import com.ayan.dialer.system.SystemApps
import com.ayan.dialer.ui.components.Backdrop
import com.ayan.dialer.ui.components.Light
import com.ayan.dialer.ui.components.rememberContactPhoto
import com.ayan.dialer.ui.theme.DialerTheme
import com.ayan.dialer.ui.theme.LocalReducedMotion
import kotlinx.coroutines.delay

/**
 * The call screens, in their own task so they can show over the lock screen and over other apps,
 * and go away when the call ends. Opened by [com.ayan.dialer.call.DialerInCallService], by the
 * call notification, and by "Return to call" in the app.
 */
class CallActivity : ComponentActivity() {
    private val container get() = (application as DialerApp).container
    private var proximity: PowerManager.WakeLock? = null
    /** What to do once the camera is allowed. */
    private var withCameraAction: (() -> Unit)? = null
    private val askCamera = registerForActivityResult(ActivityResultContracts.RequestPermission()) { allowed ->
        val action = withCameraAction
        withCameraAction = null
        if (allowed) action?.invoke() else Toast.makeText(this, R.string.video_needs_camera, Toast.LENGTH_LONG).show()
    }
    /** The proximity lock is held for an incoming call that hasn't been answered. */
    private var ringing = false

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(SystemBarStyle.dark(Color.TRANSPARENT), SystemBarStyle.dark(Color.TRANSPARENT))
        window.isNavigationBarContrastEnforced = false
        super.onCreate(savedInstanceState)
        preferFastestRefreshRate()
        if (savedInstanceState == null) handle(intent)
        addOnNewIntentListener(::handle)
        setContent {
            DialerTheme {
                val state by container.callState.state.collectAsStateWithLifecycle()
                var hadCall by rememberSaveable { mutableStateOf(false) }
                if (state !is CallState.Idle) hadCall = true
                LaunchedEffect(state) {
                    if (state is CallState.Idle) {
                        // Opened before Telecom has (re)connected, e.g. right after the app restarted
                        // mid-call: give it a moment to report the call before closing.
                        if (!hadCall) delay(2_000)
                        finish()
                    }
                }
                // Off near your face on earpiece calls, and in a pocket while it rings.
                val offWhenCovered = state.screenOffWhenCovered
                LifecycleStartEffect(offWhenCovered) {
                    setProximity(offWhenCovered)
                    onStopOrDispose { setProximity(false) }
                }
                // Also when a new call (and call service) arrives while this screen is still open.
                LifecycleStartEffect(state::class) {
                    container.callActions.videoScreen(true, display.rotation * 90)
                    onStopOrDispose { }
                }
                val video = (state as? CallState.Active)?.video?.on == true
                DisposableEffect(video) {
                    if (video) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                    onDispose { window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) }
                }
                // Runs after the effect above is disposed, so there it still says what just ended.
                SideEffect { ringing = state is CallState.Ringing }
                val settings by container.prefs.settings.collectAsStateWithLifecycle()
                LaunchedEffect(settings.portraitCalls) { keepPortrait(settings.portraitCalls) }
                val canBlock = container.inCall != null && remember { container.blocked.available() }
                val (recording, onRecording) = recordingRow(state)
                CompositionLocalProvider(LocalKeyVibration provides settings.keypadVibration) { CallRoot(
                    state, container.callActions,
                    tapToAnswer = settings.tapToAnswer,
                    onLeave = { moveTaskToBack(true) },
                    openUnlocked = ::openUnlocked,
                    withCamera = ::withCamera,
                    onBlocked = { Toast.makeText(this, R.string.number_blocked, Toast.LENGTH_SHORT).show() },
                    canBlock = canBlock,
                    recording = recording,
                    onRecording = onRecording,
                ) }
            }
        }
    }

    /**
     * The call recorder's row for the active call, and what its button does. Never offered on an
     * emergency call, or in the version without recording (no row at all).
     */
    @Composable
    private fun recordingRow(state: CallState): Pair<RecordingUi?, (() -> Unit)?> {
        if (!BuildConfig.RECORDING) return null to null
        val recorder = container.recorder
        val rec by recorder.state.collectAsStateWithLifecycle()
        val setup by recorder.setup.collectAsStateWithLifecycle()
        LifecycleResumeEffect(Unit) {
            recorder.refreshSetup()
            onPauseOrDispose { }
        }
        val number = (state as? CallState.Active)?.party?.number ?: return null to null
        val emergency = remember(number) { number.isNotEmpty() && isEmergency(number) }
        if (emergency) return null to null
        val res = LocalResources.current
        val ui = when (val r = rec) {
            is CallRecorder.State.Recording -> RecordingUi.On(r.startedAt, r.level)
            is CallRecorder.State.Failed -> RecordingUi.Failed(
                res.getString(
                    when (r.reason) {
                        CallRecorder.Reason.NoMicrophone -> R.string.recording_failed_mic
                        CallRecorder.Reason.Busy -> R.string.recording_failed_busy
                        CallRecorder.Reason.NotAllowed -> R.string.recording_failed_not_allowed
                    },
                ),
            )
            CallRecorder.State.Idle -> if (setup.ready) RecordingUi.Ready else RecordingUi.NotSetUp
        }
        val onClick: () -> Unit = when (ui) {
            RecordingUi.NotSetUp -> ({ openUnlocked(RecordingsActivity.intent(this)) })
            RecordingUi.Ready -> ({ recorder.start() })
            is RecordingUi.On -> recorder::stop
            is RecordingUi.Failed -> recorder::dismissFailure
        }
        return ui to onClick
    }

    /** "Answer" on the notification opens this screen and answers. */
    private fun handle(intent: Intent?) {
        if (intent?.action == ACTION_ANSWER) container.callActions.answer()
    }

    override fun onStart() {
        super.onStart()
        container.island.callScreenShowing.value = true
    }

    // The camera is only used while this screen shows.
    override fun onStop() {
        if (!isChangingConfigurations) container.island.callScreenShowing.value = false
        if (!isChangingConfigurations) container.callActions.videoScreen(false, 0)
        super.onStop()
    }

    /** Runs [action] once the camera is allowed, asking the first time (and to unlock, if locked). */
    private fun withCamera(action: () -> Unit) {
        if (checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) return action()
        withCameraAction = action
        unlocked { askCamera.launch(Manifest.permission.CAMERA) }
    }

    /** Opens another app (Messages, Contacts, the dialpad), asking to unlock first if needed. */
    private fun openUnlocked(intent: Intent) = unlocked { open(intent) }

    private fun unlocked(then: () -> Unit) {
        val keyguard = getSystemService(KeyguardManager::class.java)
        if (keyguard.isKeyguardLocked) {
            keyguard.requestDismissKeyguard(
                this,
                object : KeyguardManager.KeyguardDismissCallback() {
                    override fun onDismissSucceeded() = then()
                },
            )
        } else {
            then()
        }
    }

    private fun open(intent: Intent) {
        if (!SystemApps.open(this, intent)) Toast.makeText(this, R.string.no_app_for_this, Toast.LENGTH_SHORT).show()
    }

    /** Settings > Display options: the owner's own choice, so the lock is deliberate. */
    @SuppressLint("SourceLockedOrientationActivity")
    private fun keepPortrait(on: Boolean) {
        requestedOrientation = if (on) ActivityInfo.SCREEN_ORIENTATION_PORTRAIT else ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
    }

    private fun setProximity(on: Boolean) {
        val pm = getSystemService(PowerManager::class.java)
        if (on) {
            if (proximity?.isHeld == true || !pm.isWakeLockLevelSupported(PowerManager.PROXIMITY_SCREEN_OFF_WAKE_LOCK)) return
            proximity = pm.newWakeLock(PowerManager.PROXIMITY_SCREEN_OFF_WAKE_LOCK, "dialer:call-proximity").apply {
                setReferenceCounted(false)
                acquire(MAX_CALL_MILLIS)
            }
        } else {
            // After a call, stay dark until the phone leaves the ear. Not after a missed call: Android
            // stays awake while it waits, which in a pocket could be hours.
            proximity?.takeIf { it.isHeld }?.release(if (ringing) 0 else PowerManager.RELEASE_FLAG_WAIT_FOR_NO_PROXIMITY)
            proximity = null
        }
    }

    companion object {
        const val ACTION_ANSWER = "com.ayan.dialer.action.ANSWER"
        private const val MAX_CALL_MILLIS = 4 * 60 * 60 * 1000L

        fun intent(context: Context): Intent =
            Intent(context, CallActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

        fun start(context: Context) = context.startActivity(intent(context))
    }
}

/** One backdrop under all call screens, so its light glides from one to the next. */
@Composable
fun CallRoot(
    state: CallState,
    actions: CallActions,
    onLeave: () -> Unit,
    openUnlocked: (Intent) -> Unit,
    withCamera: (() -> Unit) -> Unit,
    onBlocked: () -> Unit,
    canBlock: Boolean,
    recording: RecordingUi? = null,
    onRecording: (() -> Unit)? = null,
    tapToAnswer: Boolean = false,
) {
    val reduced = LocalReducedMotion.current
    val context = LocalContext.current
    // Keep the last screen on show while the call ends.
    var shown by remember { mutableStateOf(state) }
    if (state !is CallState.Idle && state !is CallState.Ended) shown = state
    var showKeypad by rememberSaveable { mutableStateOf(false) }
    if ((shown as? CallState.Active)?.video?.on != false) showKeypad = false

    // "Green light handoff": when a call is picked up, the calling screen glows green for a moment.
    var lastShown by remember { mutableStateOf(shown) }
    var connecting by remember { mutableStateOf<CallState.Dialing?>(null) }
    if (shown !== lastShown) {
        val before = lastShown
        if (!reduced && before is CallState.Dialing && shown is CallState.Active) connecting = before
        lastShown = shown
    }
    LaunchedEffect(connecting) {
        if (connecting != null) {
            delay(900)
            connecting = null
        }
    }
    val screen: CallState = connecting ?: shown

    BackHandler {
        when {
            showKeypad -> showKeypad = false
            // Back never ends a call; it only leaves the screen. A ringing call needs an answer.
            screen !is CallState.Ringing -> onLeave()
        }
    }

    val light = when (val s = screen) {
        is CallState.Ringing -> incomingLight(s.party)
        is CallState.Dialing -> if (connecting != null) Light.Connected else Light.Calling
        is CallState.Active -> if (showKeypad) Light.InCallKeypad else Light.Active
        else -> Light.Active
    }
    Backdrop(light) {
        AnimatedContent(
            targetState = screen,
            modifier = Modifier.appear(),
            contentKey = { it::class },
            transitionSpec = { Motion.callScreen(reduced) },
            label = "call",
        ) { s ->
            when (s) {
                is CallState.Ringing -> {
                    val number = s.party.number
                    val widthPx = LocalWindowInfo.current.containerSize.width
                    IncomingCallScreen(
                        s.party,
                        IncomingHandlers(
                            answer = actions::answer,
                            decline = actions::decline,
                            silence = actions::silence,
                            quickReply = actions::declineWithMessage,
                            customReply = { actions.decline(); openUnlocked(SystemApps.messageIntent(number)) },
                            block = if (canBlock) ({ actions.blockAndDecline(); onBlocked() }) else null,
                            save = { openUnlocked(SystemApps.addContactIntent(number)) },
                            endAndAnswer = actions::endAndAnswer,
                            answerVideo = { withCamera(actions::answerWithVideo) },
                        ),
                        sim = s.sim,
                        photo = rememberContactPhoto(s.party.photoUri, widthPx),
                        other = s.other,
                        video = s.video,
                        tapToAnswer = tapToAnswer,
                    )
                }
                is CallState.Dialing -> OutgoingCallScreen(
                    s.party, actions::hangUp, s.simChoices, actions::chooseSim, s.sim, s.video,
                    // While the screen still glows green the call is already active: show its sound, not the old one.
                    shown.audio ?: s.audio, actions::toggleMute, actions::setRoute,
                )
                is CallState.Active -> {
                    val number = s.party.number
                    ActiveCallScreen(
                        s, showKeypad,
                        ActiveHandlers(
                            mute = actions::toggleMute,
                            keypad = { showKeypad = it },
                            route = actions::setRoute,
                            hold = actions::toggleHold,
                            digit = actions::playDtmf,
                            end = actions::hangUp,
                            // The dialpad places the second call; Telecom holds this one.
                            addCall = { openUnlocked(Intent(context, MainActivity::class.java).setAction(Intent.ACTION_DIAL)) },
                            swap = actions::swap,
                            merge = actions::merge,
                            message = { openUnlocked(SystemApps.messageIntent(number)) },
                            save = { openUnlocked(SystemApps.addContactIntent(number)) },
                            video = remember(actions) {
                                VideoHandlers(
                                    start = { withCamera(actions::startVideo) }, stop = actions::stopVideo,
                                    accept = { withCamera(actions::acceptVideo) }, refuse = actions::refuseVideo,
                                    flip = actions::switchCamera, surface = actions::videoSurface,
                                )
                            },
                        ),
                        recording = recording,
                        onRecording = onRecording,
                    )
                }
                else -> Box(Modifier.fillMaxSize())
            }
        }
    }
}
