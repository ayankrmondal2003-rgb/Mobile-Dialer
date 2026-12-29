package com.ayan.dialer.recorder

import android.Manifest
import android.app.ForegroundServiceStartNotAllowedException
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.graphics.drawable.Icon
import android.media.AudioFormat
import android.media.AudioRecord
import android.os.IBinder
import java.io.File
import java.io.IOException
import kotlin.math.abs

/**
 * Records the microphone while a call is being recorded, as a microphone foreground service with
 * a "Recording call" notification (so it's always visible that recording is on). The sound goes
 * through [VoiceLeveler] (unless turned off) and is saved as AAC in an .m4a file. Started and
 * stopped by [CallRecorder]; it stops by itself if anything goes wrong.
 */
class RecordingService : Service() {
    private val recorder get() = CallRecorder.get(this)
    private var worker: Thread? = null
    private var file: File? = null
    @Volatile private var running = false
    @Volatile private var saved = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> begin()
            ACTION_STOP -> finish(save = true)
        }
        return START_NOT_STICKY
    }

    private fun begin() {
        if (worker != null) return
        try {
            startForeground(NOTIFICATION_ID, notification(), ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE)
        } catch (_: ForegroundServiceStartNotAllowedException) {
            return fail(CallRecorder.Reason.NotAllowed)
        } catch (_: SecurityException) {
            return fail(CallRecorder.Reason.NoMicrophone)
        }
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            return fail(CallRecorder.Reason.NoMicrophone)
        }
        val out = recorder.newFile()
        val audio = try {
            AudioRecord(
                CallRecorder.SOURCE.audioSource, SAMPLE_RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT,
                maxOf(AudioRecord.getMinBufferSize(SAMPLE_RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT), SAMPLE_RATE / 5 * 2),
            )
        } catch (_: SecurityException) {
            return fail(CallRecorder.Reason.NoMicrophone)
        } catch (_: IllegalArgumentException) {
            return fail(CallRecorder.Reason.Busy)
        }
        val writer = try {
            if (audio.state != AudioRecord.STATE_INITIALIZED) throw IllegalStateException()
            AacFileWriter(out, SAMPLE_RATE, BIT_RATE).also {
                try {
                    audio.startRecording()
                } catch (e: IllegalStateException) {
                    it.finish()
                    throw e
                }
            }
        } catch (_: IOException) {
            null
        } catch (_: RuntimeException) {
            null
        }
        if (writer == null || audio.recordingState != AudioRecord.RECORDSTATE_RECORDING) {
            // The microphone is in use, or the input isn't available on this phone.
            writer?.finish()
            audio.release()
            out.delete()
            return fail(CallRecorder.Reason.Busy)
        }
        val leveler = if (recorder.evenOut) VoiceLeveler(SAMPLE_RATE) else null
        running = true
        file = out
        worker = Thread({ record(audio, writer, leveler) }, "call-recording").apply { start() }
    }

    /** Runs on the worker thread: microphone → leveller → AAC file, until [running] goes false. */
    private fun record(audio: AudioRecord, writer: AacFileWriter, leveler: VoiceLeveler?) {
        val buffer = ShortArray(SAMPLE_RATE / 50) // 20 ms
        var loudest = 0
        var blocks = 0
        try {
            while (running) {
                val n = audio.read(buffer, 0, buffer.size)
                if (n < 0) break
                if (n == 0) continue
                leveler?.process(buffer, n)
                for (i in 0 until n) loudest = maxOf(loudest, abs(buffer[i].toInt()))
                writer.write(buffer, n)
                if (++blocks % 10 == 0) { // the meter, five times a second
                    recorder.onLevel(loudest / 32_767f)
                    loudest = 0
                }
            }
        } catch (_: RuntimeException) {
            // Encoder or microphone gone: keep what was recorded.
        }
        try { audio.stop() } catch (_: IllegalStateException) { }
        audio.release()
        saved = writer.finish()
    }

    private fun finish(save: Boolean) {
        val w = worker
        val out = file
        worker = null
        file = null
        running = false
        var kept = false
        if (w != null) {
            w.join(JOIN_MILLIS)
            kept = save && saved && !w.isAlive
        }
        if (!kept) out?.delete()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
        recorder.onStopped(kept)
    }

    private fun fail(reason: CallRecorder.Reason) {
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
        recorder.onFailed(reason)
    }

    override fun onDestroy() {
        if (worker != null) finish(save = true)
        super.onDestroy()
    }

    private fun notification(): Notification {
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL, getString(R.string.recorder_channel), NotificationManager.IMPORTANCE_LOW).apply {
                description = getString(R.string.recorder_channel_body)
                setSound(null, null)
            },
        )
        val stop = PendingIntent.getService(
            this, 0, Intent(this, RecordingService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        return Notification.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.recorder_ic_recording)
            .setContentTitle(getString(R.string.recorder_notification_title))
            .setOngoing(true)
            .setUsesChronometer(true)
            .setShowWhen(true)
            .setWhen(System.currentTimeMillis())
            .setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE)
            .addAction(
                Notification.Action.Builder(
                    Icon.createWithResource(this, R.drawable.recorder_ic_recording),
                    getString(R.string.recorder_notification_stop), stop,
                ).build(),
            )
            .build()
    }

    internal companion object {
        const val ACTION_START = "com.ayan.dialer.recorder.START"
        const val ACTION_STOP = "com.ayan.dialer.recorder.STOP"
        private const val SAMPLE_RATE = 44_100
        private const val BIT_RATE = 96_000
        private const val JOIN_MILLIS = 3_000L
        private const val CHANNEL = "call_recording"
        private const val NOTIFICATION_ID = 7
    }
}
