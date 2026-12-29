package com.ayan.dialer.recorder

import android.Manifest
import android.accessibilityservice.AccessibilityServiceInfo
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.MediaMetadataRetriever
import android.view.accessibility.AccessibilityManager
import androidx.core.content.FileProvider
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.time.ZoneId

/**
 * Call recording. Android keeps the call's own audio for system apps; an app with an accessibility
 * service turned on may still record the microphone during a call, which is what this does. On the
 * Galaxy F62 the voice-recognition input picks up both voices (tested 2026-12-28), so that is the
 * only one used.
 *
 * Recordings are .m4a files in the app's private storage, named by time and input only
 * ([RecordingNames]). Nothing is uploaded, shared or logged. Recording only starts when the user
 * presses Record ([start], from a visible screen, as Android requires for the microphone).
 */
class CallRecorder(private val app: Context) {

    sealed interface State {
        data object Idle : State
        /** [startedAt] is SystemClock.elapsedRealtime(); [level] is 0..1, the loudest sound lately. */
        data class Recording(val startedAt: Long, val level: Float = 0f) : State
        data class Failed(val reason: Reason) : State
    }

    enum class Reason { NoMicrophone, NotAllowed, Busy }

    /** What still has to be done before recording can work. */
    data class Setup(val microphone: Boolean, val accessibility: Boolean) {
        val ready: Boolean get() = microphone && accessibility
    }

    /** A saved recording; [startMillis] is when it started (epoch), [file]'s name says only that. */
    data class Recording(val file: File, val startMillis: Long, val durationMillis: Long)

    private val prefs = app.getSharedPreferences("recorder", Context.MODE_PRIVATE)
    private val _state = MutableStateFlow<State>(State.Idle)
    val state: StateFlow<State> = _state.asStateFlow()
    private val _setup = MutableStateFlow(readSetup())
    val setup: StateFlow<Setup> = _setup.asStateFlow()
    private val _saved = MutableStateFlow(0)
    /** Goes up each time a recording is saved or deleted, so lists know to reload. */
    val changes: StateFlow<Int> = _saved.asStateFlow()

    val isRecording: Boolean get() = _state.value is State.Recording

    /** "Even out voices": the next recording goes through [VoiceLeveler]. On unless turned off. */
    var evenOut: Boolean
        get() = prefs.getBoolean(KEY_EVEN_OUT, true)
        set(value) = prefs.edit { putBoolean(KEY_EVEN_OUT, value) }

    /** "Keep recordings": older ones are deleted by [deleteExpired]. Forever unless changed. */
    var keepRecordings: KeepRecordings
        get() = KeepRecordings.fromDays(prefs.getInt(KEY_KEEP_DAYS, KeepRecordings.Forever.days))
        set(value) = prefs.edit { putInt(KEY_KEEP_DAYS, value.days) }

    /** Reads the microphone permission and accessibility service again (call on resume). */
    fun refreshSetup() {
        _setup.value = readSetup()
    }

    private fun readSetup() = Setup(
        microphone = app.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED,
        accessibility = RecorderAccessibilityService.connected || accessibilityEnabled(),
    )

    private fun accessibilityEnabled(): Boolean {
        val manager = app.getSystemService(AccessibilityManager::class.java) ?: return false
        return manager.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK).any {
            val info = it.resolveInfo?.serviceInfo ?: return@any false
            info.packageName == app.packageName && info.name == RecorderAccessibilityService::class.java.name
        }
    }

    /**
     * Starts recording. Call it from a visible screen (the call screen's Record button): Android
     * only lets a microphone service start while the app is on screen.
     */
    fun start(): Boolean {
        refreshSetup()
        if (!_setup.value.ready || isRecording) return false
        _state.value = State.Recording(android.os.SystemClock.elapsedRealtime())
        return try {
            app.startForegroundService(Intent(app, RecordingService::class.java).setAction(RecordingService.ACTION_START))
            true
        } catch (_: IllegalStateException) {
            // ForegroundServiceStartNotAllowedException: Dialer wasn't on screen.
            _state.value = State.Failed(Reason.NotAllowed)
            false
        }
    }

    fun stop() {
        if (!isRecording) return
        app.startService(Intent(app, RecordingService::class.java).setAction(RecordingService.ACTION_STOP))
    }

    /** Clears a failure, so the call screen offers Record again. */
    fun dismissFailure() {
        if (_state.value is State.Failed) _state.value = State.Idle
    }

    // Called by RecordingService.
    internal fun onLevel(level: Float) {
        // From the recording thread: only while still recording, never over "stopped".
        val s = _state.value
        if (s is State.Recording) _state.compareAndSet(s, s.copy(level = level))
    }
    internal fun onStopped(saved: Boolean) {
        _state.value = State.Idle
        if (saved) _saved.value++
    }
    internal fun onFailed(reason: Reason) {
        _state.value = State.Failed(reason)
    }

    internal fun newFile(source: RecordingSource = SOURCE): File {
        folder.mkdirs()
        return File(folder, RecordingNames.fileName(System.currentTimeMillis(), ZoneId.systemDefault(), source))
    }

    private val folder get() = File(app.filesDir, "recordings")

    /** Saved recordings, newest first. Reads each file's length, so call it off the main thread. */
    fun recordings(): List<Recording> {
        val zone = ZoneId.systemDefault()
        return (folder.listFiles() ?: emptyArray()).mapNotNull { file ->
            val (at, _) = RecordingNames.parse(file.name) ?: return@mapNotNull null
            Recording(file, at.atZone(zone).toInstant().toEpochMilli(), durationOf(file))
        }.sortedByDescending { it.startMillis }
    }

    /**
     * The recording files [keep] would delete at [nowMillis]. Reads only the names (quick). The one
     * being recorded is never among them: it started just now.
     */
    fun expired(keep: KeepRecordings = keepRecordings, nowMillis: Long = System.currentTimeMillis()): List<File> {
        if (keep == KeepRecordings.Forever) return emptyList()
        val zone = ZoneId.systemDefault()
        return (folder.listFiles() ?: emptyArray()).filter { file ->
            val (at, _) = RecordingNames.parse(file.name) ?: return@filter false
            keep.expired(at.atZone(zone).toInstant().toEpochMilli(), nowMillis)
        }
    }

    /** Deletes the recordings older than [keepRecordings]; returns how many. Off the main thread. */
    fun deleteExpired(nowMillis: Long = System.currentTimeMillis()): Int {
        val deleted = expired(keepRecordings, nowMillis).count { it.delete() }
        if (deleted > 0) _saved.value++
        return deleted
    }

    fun delete(recording: Recording) {
        if (recording.file.parentFile == folder && recording.file.delete()) _saved.value++
    }

    /**
     * The share sheet for one recording: only the audio file (named by time, never by number or
     * name), read-only for the app the owner picks. Nothing about the call is added.
     */
    fun shareIntent(recording: Recording, title: CharSequence): Intent {
        require(recording.file.parentFile == folder) { "Not a recording" }
        val uri = FileProvider.getUriForFile(app, app.packageName + ".recordings", recording.file)
        val send = Intent(Intent.ACTION_SEND)
            .setType(MIME_TYPE)
            .putExtra(Intent.EXTRA_STREAM, uri)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        send.clipData = ClipData.newRawUri(null, uri)
        return Intent.createChooser(send, title)
    }

    private fun durationOf(file: File): Long = try {
        MediaMetadataRetriever().use { it.setDataSource(file.path); it.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L }
    } catch (_: RuntimeException) {
        0L
    }

    /** The app's Application holds the one CallRecorder; the services find it through this. */
    interface Owner {
        val callRecorder: CallRecorder
    }

    companion object {
        /** The input every recording uses (see the class comment). */
        internal val SOURCE = RecordingSource.VoiceRecognition
        private const val KEY_EVEN_OUT = "even_out"
        private const val KEY_KEEP_DAYS = "keep_days"
        /** .m4a files: AAC in an MPEG-4 container. */
        private const val MIME_TYPE = "audio/mp4"

        fun get(context: Context): CallRecorder = (context.applicationContext as Owner).callRecorder
    }
}
