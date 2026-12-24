package com.pulsemesh.app.voice

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import android.media.audiofx.AcousticEchoCanceler
import android.media.audiofx.NoiseSuppressor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.Base64

/**
 * Real-time offline voice & background loudspeaker engine using Android AudioRecord/AudioTrack
 * with hardware Acoustic Echo Cancellation (AEC) and Noise Suppression (NS).
 * Streams compact 16kHz mono audio frames over Nearby Connections with zero internet.
 */
class OfflineAudioEngine(private val context: Context) {

    companion object {
        private const val SAMPLE_RATE = 16000
        private const val CHANNEL_IN = AudioFormat.CHANNEL_IN_MONO
        private const val CHANNEL_OUT = AudioFormat.CHANNEL_OUT_MONO
        private const val ENCODING = AudioFormat.ENCODING_PCM_16BIT
        private const val FRAME_BYTES = 1280 // 40ms frame at 16kHz 16-bit mono
    }

    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private var recordJob: Job? = null
    private var audioTrack: AudioTrack? = null

    @Volatile
    var isMuted: Boolean = false

    @Volatile
    var loudspeakerAllowed: Boolean = true

    @SuppressLint("MissingPermission")
    fun startTransmitting(
        scope: CoroutineScope,
        onEncodedFrame: (String) -> Unit
    ) {
        if (recordJob?.isActive == true) return
        val minBuf = AudioRecord.getMinBufferSize(SAMPLE_RATE, CHANNEL_IN, ENCODING)
            .coerceAtLeast(FRAME_BYTES * 2)

        val recorder = try {
            AudioRecord(
                MediaRecorder.AudioSource.VOICE_COMMUNICATION,
                SAMPLE_RATE,
                CHANNEL_IN,
                ENCODING,
                minBuf
            )
        } catch (_: Exception) {
            return
        }

        if (recorder.state != AudioRecord.STATE_INITIALIZED) {
            recorder.release()
            return
        }

        val aec = if (AcousticEchoCanceler.isAvailable()) {
            AcousticEchoCanceler.create(recorder.audioSessionId)?.apply { enabled = true }
        } else null
        val ns = if (NoiseSuppressor.isAvailable()) {
            NoiseSuppressor.create(recorder.audioSessionId)?.apply { enabled = true }
        } else null

        recordJob = scope.launch(Dispatchers.IO) {
            val buffer = ByteArray(FRAME_BYTES)
            try {
                recorder.startRecording()
                while (isActive) {
                    val read = recorder.read(buffer, 0, buffer.size)
                    if (read > 0 && !isMuted) {
                        val slice = if (read == buffer.size) buffer else buffer.copyOf(read)
                        val b64 = Base64.getEncoder().encodeToString(slice)
                        onEncodedFrame(b64)
                    }
                }
            } catch (_: Exception) {
            } finally {
                try {
                    recorder.stop()
                } catch (_: Exception) {
                }
                aec?.release()
                ns?.release()
                recorder.release()
            }
        }
    }

    fun stopTransmitting() {
        recordJob?.cancel()
        recordJob = null
    }

    fun playIncomingFrame(base64Frame: String, forceSpeaker: Boolean = true) {
        if (!loudspeakerAllowed && !forceSpeaker) return
        val pcm = try {
            Base64.getDecoder().decode(base64Frame)
        } catch (_: Exception) {
            return
        }
        ensureAudioTrack(forceSpeaker)
        audioTrack?.write(pcm, 0, pcm.size)
    }

    fun setSpeakerphone(enabled: Boolean) {
        audioManager?.apply {
            mode = AudioManager.MODE_IN_COMMUNICATION
            @Suppress("DEPRECATION")
            isSpeakerphoneOn = enabled
        }
    }

    private fun ensureAudioTrack(forceSpeaker: Boolean) {
        if (audioTrack == null) {
            val minBuf = AudioTrack.getMinBufferSize(SAMPLE_RATE, CHANNEL_OUT, ENCODING)
                .coerceAtLeast(FRAME_BYTES * 2)
            audioTrack = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(ENCODING)
                        .setSampleRate(SAMPLE_RATE)
                        .setChannelMask(CHANNEL_OUT)
                        .build()
                )
                .setBufferSizeInBytes(minBuf)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()
            audioTrack?.play()
        }
        if (forceSpeaker) {
            setSpeakerphone(true)
        }
    }

    fun release() {
        stopTransmitting()
        try {
            audioTrack?.stop()
            audioTrack?.release()
        } catch (_: Exception) {
        }
        audioTrack = null
    }
}
