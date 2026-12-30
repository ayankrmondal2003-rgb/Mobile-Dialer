package com.ayan.dialer.ui.island

import android.annotation.SuppressLint
import android.content.ComponentCallbacks
import android.content.Context
import android.content.res.Configuration
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.provider.Settings
import android.view.Display
import android.view.Gravity
import android.view.MotionEvent
import android.view.WindowInsets
import android.view.WindowManager
import android.view.WindowManager.LayoutParams as WindowParams
import android.widget.FrameLayout
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.ayan.dialer.call.CallActions
import com.ayan.dialer.call.CallState
import com.ayan.dialer.call.IslandPlace
import com.ayan.dialer.call.IslandRule
import com.ayan.dialer.call.audio
import com.ayan.dialer.data.AppSettings
import com.ayan.dialer.data.IslandStyle
import com.ayan.dialer.ui.call.CallActivity
import com.ayan.dialer.ui.theme.DialerTheme
import com.ayan.dialer.ui.theme.Dimens
import com.ayan.dialer.ui.theme.LocalReducedMotion
import com.ayan.dialer.ui.theme.Motion
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

/**
 * Keeps the call island ([IslandContent]) over whatever app is open during a call, while the call
 * screen itself isn't showing. Off until the owner turns it on in Settings, because Android wants
 * "Display over other apps" allowed for it. It only reads the call state and sends the same
 * [CallActions] as the call screen.
 *
 * Android draws the status bar above such a window and keeps the touches there, so the pill stays
 * in the column of the camera hole, away from the icons, with its timer below the bar, where taps land.
 * It is hidden over the lock screen (by Android) and in landscape, where the hole is at the side.
 */
class CallIsland(
    private val context: Context,
    private val callState: StateFlow<CallState>,
    private val settings: StateFlow<AppSettings>,
    private val actions: CallActions,
    private val scope: CoroutineScope,
) {
    /** Set by the call screen: the island makes way for it. */
    val callScreenShowing = MutableStateFlow(false)
    private val portrait = MutableStateFlow(context.resources.configuration.isPortrait)
    private var window: IslandWindow? = null

    fun start() {
        context.registerComponentCallbacks(object : ComponentCallbacks {
            override fun onConfigurationChanged(newConfig: Configuration) { portrait.value = newConfig.isPortrait }
            @Deprecated("Required by the interface.")
            override fun onLowMemory() = Unit
        })
        scope.launch {
            combine(callState, callScreenShowing, settings, portrait) { call, screen, set, upright ->
                set.island == IslandStyle.Pill && upright && !screen && IslandRule.shows(call)
            }.distinctUntilChanged().collectLatest { wanted ->
                if (wanted) {
                    // A new call opens its own screen first; no flash of the island before it.
                    delay(SHOW_AFTER_MILLIS)
                    if (isAllowed(context)) show()
                } else {
                    window?.let {
                        it.visible.targetState = false
                        delay(HIDE_MILLIS)
                        it.remove()
                    }
                    window = null
                }
            }
        }
    }

    private fun show() {
        window?.let {
            it.visible.targetState = true
            return
        }
        val display = context.getSystemService(DisplayManager::class.java).getDisplay(Display.DEFAULT_DISPLAY) ?: return
        val windowContext = context.createDisplayContext(display).createWindowContext(WindowParams.TYPE_APPLICATION_OVERLAY, null)
        val new = IslandWindow(windowContext, display)
        if (new.add()) window = new
    }

    /** One showing of the island. */
    @SuppressLint("ViewConstructor") // Never inflated from XML.
    private inner class IslandWindow(context: Context, display: Display) : FrameLayout(context), LifecycleOwner, SavedStateRegistryOwner {
        val visible = MutableTransitionState(false)
        private var opened by mutableStateOf(false)
        private var lastTouch by mutableIntStateOf(0)

        private val lifecycleRegistry = LifecycleRegistry(this)
        private val savedState = SavedStateRegistryController.create(this)
        override val lifecycle: Lifecycle get() = lifecycleRegistry
        override val savedStateRegistry get() = savedState.savedStateRegistry

        private val manager = context.getSystemService(WindowManager::class.java)
        private val metrics = manager.currentWindowMetrics
        private val density = context.resources.displayMetrics.density
        private val screen = metrics.bounds
        private val hole = display.cutout?.boundingRectTop
        private val place: IslandPlace = IslandRule.place(screen.width(), hole?.left ?: 0, hole?.right ?: 0)
        private val statusBar = metrics.windowInsets.getInsetsIgnoringVisibility(WindowInsets.Type.statusBars() or WindowInsets.Type.displayCutout()).top
            .coerceAtLeast(px(MIN_BAR_DP))
        private val pillTop = IslandRule.pillTop(if (place.gap > 0) hole?.centerY() ?: 0 else statusBar / 2, px(Dimens.IslandHole.value))
        private val pillWidth = px(Dimens.IslandWidth.value)
        private val pillHeight = statusBar + px(Dimens.IslandTouchBelow.value)
        private val cardWidth = IslandRule.cardWidth(screen.width(), place.centerX, px(Dimens.IslandMargin.value), px(Dimens.IslandMaxWidth.value))

        private val params = WindowParams(
            pillWidth, pillHeight, WindowParams.TYPE_APPLICATION_OVERLAY,
            WindowParams.FLAG_NOT_FOCUSABLE or WindowParams.FLAG_NOT_TOUCH_MODAL or WindowParams.FLAG_LAYOUT_IN_SCREEN or
                WindowParams.FLAG_LAYOUT_NO_LIMITS or WindowParams.FLAG_WATCH_OUTSIDE_TOUCH or WindowParams.FLAG_HARDWARE_ACCELERATED,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            // From the middle, so the pill and the card share one centre and nothing jumps between them.
            x = place.centerX - screen.width() / 2
            layoutInDisplayCutoutMode = WindowParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
            fitInsetsTypes = 0
            title = "Call island"
        }

        private fun px(dp: Float) = (dp * density + 0.5f).toInt()

        fun add(): Boolean {
            savedState.performRestore(null)
            setViewTreeLifecycleOwner(this)
            setViewTreeSavedStateRegistryOwner(this)
            addView(ComposeView(context).apply { setContent { DialerTheme { Island() } } })
            lifecycleRegistry.currentState = Lifecycle.State.RESUMED
            return try {
                manager.addView(this, params)
                visible.targetState = true
                true
            } catch (_: WindowManager.BadTokenException) {
                // "Display over other apps" was taken back just now.
                lifecycleRegistry.currentState = Lifecycle.State.DESTROYED
                false
            }
        }

        fun remove() {
            lifecycleRegistry.currentState = Lifecycle.State.DESTROYED
            if (isAttachedToWindow) manager.removeViewImmediate(this)
        }

        private fun resize(width: Int, height: Int) {
            if (!isAttachedToWindow || (params.width == width && params.height == height)) return
            params.width = width
            params.height = height
            manager.updateViewLayout(this, params)
        }

        /** A touch anywhere else closes the card; the touch still reaches the app below. */
        override fun dispatchTouchEvent(event: MotionEvent): Boolean {
            if (event.actionMasked == MotionEvent.ACTION_OUTSIDE) opened = false
            if (event.actionMasked == MotionEvent.ACTION_DOWN) lastTouch++
            return super.dispatchTouchEvent(event)
        }

        private fun returnToCall() {
            opened = false
            CallActivity.start(this@CallIsland.context)
        }

        private fun open() {
            // Room to grow into first; the window fits the card once it has stopped moving.
            resize(cardWidth, screen.height() / 2)
            opened = true
        }

        @Composable
        private fun Island() {
            val state by callState.collectAsStateWithLifecycle()
            // Keeps what it said while it goes away.
            var call by remember { mutableStateOf(state) }
            if (IslandRule.shows(state)) call = state
            val reduced = LocalReducedMotion.current
            var cardHeight by remember { mutableIntStateOf(0) }
            LaunchedEffect(opened, cardHeight) {
                delay(if (reduced) 50L else Motion.STANDARD + 80L)
                if (!opened) resize(pillWidth, pillHeight) else if (cardHeight > 0) resize(cardWidth, cardHeight + px(Dimens.IslandTop.value))
            }
            LaunchedEffect(opened, lastTouch) {
                if (!opened) return@LaunchedEffect
                delay(CLOSE_AFTER_MILLIS)
                opened = false
            }
            val system = LocalDensity.current
            // The room beside the hole can't grow: very large text is capped here (the call screen isn't).
            val density = remember(system) { Density(system.density, system.fontScale.coerceAtMost(MAX_FONT_SCALE)) }
            CompositionLocalProvider(LocalDensity provides density) {
                Box(
                    // Taps just below the pill, or beside the card while it closes.
                    Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures(
                        onTap = { if (opened) opened = false else returnToCall() },
                        onLongPress = { if (!opened) open() },
                    ) },
                    contentAlignment = Alignment.TopCenter,
                ) {
                    AnimatedVisibility(visible, enter = Motion.popIn(reduced), exit = Motion.popOut(reduced)) {
                        with(density) {
                            IslandContent(
                                call, opened, pillTop.toDp(), statusBar.toDp(), cardWidth.toDp(),
                                IslandHandlers(
                                    open = ::open,
                                    returnToCall = ::returnToCall,
                                    mute = actions::toggleMute,
                                    speaker = { callState.value.audio?.let { actions.setRoute(IslandRule.speakerTarget(it.route, it.routes)) } },
                                    end = actions::hangUp,
                                ),
                                Modifier.onSizeChanged { if (opened) cardHeight = it.height },
                            )
                        }
                    }
                }
            }
        }
    }

    companion object {
        private const val SHOW_AFTER_MILLIS = 600L
        private const val HIDE_MILLIS = 200L
        private const val CLOSE_AFTER_MILLIS = 6_000L
        private const val MIN_BAR_DP = 24f
        private const val MAX_FONT_SCALE = 1.3f

        fun isAllowed(context: Context): Boolean = Settings.canDrawOverlays(context)

        private val Configuration.isPortrait get() = orientation != Configuration.ORIENTATION_LANDSCAPE
    }
}
