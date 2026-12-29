package com.ayan.dialer.recorder

import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import java.io.File
import java.nio.ByteOrder

/**
 * Writes 16-bit mono PCM to an .m4a file (AAC-LC), with Android's own encoder and muxer.
 * Not thread-safe: call [write] and [finish] from one thread at a time.
 */
internal class AacFileWriter(file: File, private val sampleRate: Int, bitRate: Int) {
    private val codec: MediaCodec
    private val muxer = MediaMuxer(file.path, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
    private val info = MediaCodec.BufferInfo()
    private var track = -1
    private var samples = 0L
    private var wroteAudio = false

    init {
        val format = MediaFormat.createAudioFormat(MediaFormat.MIMETYPE_AUDIO_AAC, sampleRate, 1).apply {
            setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
            setInteger(MediaFormat.KEY_BIT_RATE, bitRate)
            setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 16_384)
        }
        codec = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC)
        try {
            codec.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            codec.start()
        } catch (e: RuntimeException) {
            codec.release()
            muxer.release()
            throw e
        }
    }

    /** Encodes the first [count] samples of [pcm]. */
    fun write(pcm: ShortArray, count: Int) {
        var offset = 0
        while (offset < count) {
            val index = codec.dequeueInputBuffer(TIMEOUT_US)
            if (index < 0) {
                drain(false)
                continue
            }
            val buffer = codec.getInputBuffer(index) ?: continue
            buffer.clear()
            val n = min(count - offset, buffer.remaining() / 2)
            buffer.order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().put(pcm, offset, n)
            codec.queueInputBuffer(index, 0, n * 2, samples * 1_000_000 / sampleRate, 0)
            samples += n
            offset += n
            drain(false)
        }
    }

    /** Ends the file. False if no audio was written (the file should then be deleted). */
    fun finish(): Boolean {
        try {
            val index = codec.dequeueInputBuffer(FINISH_TIMEOUT_US)
            if (index >= 0) codec.queueInputBuffer(index, 0, 0, samples * 1_000_000 / sampleRate, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
            drain(true)
        } catch (_: RuntimeException) {
            // Keep what was written.
        }
        // The encoder writes a priming frame even for no input: only real sound counts.
        var ok = wroteAudio && samples > 0
        try { codec.stop() } catch (_: RuntimeException) { }
        codec.release()
        try {
            if (track >= 0) muxer.stop()
        } catch (_: RuntimeException) {
            ok = false
        }
        muxer.release()
        return ok
    }

    private fun drain(untilEnd: Boolean) {
        var waits = 0
        while (true) {
            val index = codec.dequeueOutputBuffer(info, if (untilEnd) TIMEOUT_US else 0)
            when {
                index == MediaCodec.INFO_TRY_AGAIN_LATER -> {
                    if (!untilEnd || ++waits > MAX_FINISH_WAITS) return
                }
                index == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                    if (track < 0) {
                        track = muxer.addTrack(codec.outputFormat)
                        muxer.start()
                    }
                }
                index >= 0 -> {
                    val out = codec.getOutputBuffer(index)
                    val config = info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG != 0
                    if (out != null && !config && info.size > 0 && track >= 0) {
                        out.position(info.offset).limit(info.offset + info.size)
                        muxer.writeSampleData(track, out, info)
                        wroteAudio = true
                    }
                    codec.releaseOutputBuffer(index, false)
                    if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) return
                }
            }
        }
    }

    private fun min(a: Int, b: Int) = if (a < b) a else b

    private companion object {
        const val TIMEOUT_US = 10_000L
        const val FINISH_TIMEOUT_US = 200_000L
        const val MAX_FINISH_WAITS = 200 // 2 s
    }
}
