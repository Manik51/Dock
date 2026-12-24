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
import android.os.SystemClock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileOutputStream
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Base64
import kotlin.math.sqrt

/**
 * Real-time offline voice & background loudspeaker engine using Android AudioRecord/AudioTrack
 * with hardware Acoustic Echo Cancellation (AEC) and Noise Suppression (NS).
 * Streams compact 16kHz mono audio frames over Nearby Connections with zero internet.
 * Also records and plays offline WAV voice notes.
 */
class OfflineAudioEngine(context: Context) {

    companion object {
        private const val SAMPLE_RATE = 16000
        private const val CHANNEL_IN = AudioFormat.CHANNEL_IN_MONO
        private const val CHANNEL_OUT = AudioFormat.CHANNEL_OUT_MONO
        private const val ENCODING = AudioFormat.ENCODING_PCM_16BIT
        private const val FRAME_BYTES = 1280 // 40ms frame at 16kHz 16-bit mono
        private const val MAX_NOTE_MS = 30_000L
    }

    private val appContext = context.applicationContext
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private var recordJob: Job? = null
    private var audioTrack: AudioTrack? = null

    @Volatile
    var isMuted: Boolean = false

    /** True when the user allowed friends to talk on the loudspeaker automatically. */
    @Volatile
    var loudspeakerAllowed: Boolean = false

    /** True while a live call overlay is open: audio from the peer must play. */
    @Volatile
    var activeCall: Boolean = false

    /** Latest microphone loudness (0..1) while transmitting; drives the live waveform. */
    @Volatile
    var lastLevel: Float = 0f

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
                    if (read > 0) {
                        if (isMuted) {
                            lastLevel = 0f
                        } else {
                            lastLevel = computeLevel(buffer, read)
                            val slice = if (read == buffer.size) buffer else buffer.copyOf(read)
                            val b64 = Base64.getEncoder().encodeToString(slice)
                            onEncodedFrame(b64)
                        }
                    }
                }
            } catch (_: Exception) {
            } finally {
                lastLevel = 0f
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

    private fun computeLevel(buffer: ByteArray, read: Int): Float {
        var sum = 0.0
        var i = 0
        var count = 0
        while (i + 1 < read) {
            val sample = ((buffer[i].toInt() and 0xFF) or (buffer[i + 1].toInt() shl 8)).toShort().toInt()
            sum += sample.toDouble() * sample.toDouble()
            count++
            i += 2
        }
        if (count == 0) return 0f
        val rms = sqrt(sum / count) / 32768.0
        return (rms * 6.0).toFloat().coerceIn(0f, 1f)
    }

    fun stopTransmitting() {
        recordJob?.cancel()
        recordJob = null
        lastLevel = 0f
    }

    fun playIncomingFrame(base64Frame: String, forceSpeaker: Boolean = false) {
        if (!loudspeakerAllowed && !activeCall && !forceSpeaker) return
        val pcm = try {
            Base64.getDecoder().decode(base64Frame)
        } catch (_: Exception) {
            return
        }
        if (!activeCall && loudspeakerAllowed) {
            // Walkie-talkie loudspeaker mode
            setSpeakerphone(true)
        }
        ensureAudioTrack()
        runCatching { audioTrack?.write(pcm, 0, pcm.size) }
    }

    fun setSpeakerphone(enabled: Boolean) {
        audioManager?.apply {
            mode = AudioManager.MODE_IN_COMMUNICATION
            @Suppress("DEPRECATION")
            isSpeakerphoneOn = enabled
        }
    }

    private fun ensureAudioTrack() {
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
    }

    /** Ends call audio: stops mic streaming, frees the playback track and resets routing. */
    fun exitCallAudio() {
        stopTransmitting()
        activeCall = false
        runCatching { audioTrack?.stop() }
        runCatching { audioTrack?.release() }
        audioTrack = null
        audioManager?.apply {
            @Suppress("DEPRECATION")
            isSpeakerphoneOn = false
            mode = AudioManager.MODE_NORMAL
        }
        isMuted = false
        lastLevel = 0f
        loudspeakerAllowed = appContext
            .getSharedPreferences("dock_prefs", Context.MODE_PRIVATE)
            .getBoolean("drop_in_allow", false)
    }

    // ---------- Offline voice notes (WAV record / play) ----------

    private var noteThread: Thread? = null
    private var noteFile: File? = null
    @Volatile
    private var noteRecording = false
    private var noteStartAt = 0L

    private var notePlayThread: Thread? = null
    private var notePlayTrack: AudioTrack? = null
    @Volatile
    private var notePlaying = false

    @SuppressLint("MissingPermission")
    fun startVoiceNoteRecording(): Boolean {
        if (noteRecording) return false
        val minBuf = AudioRecord.getMinBufferSize(SAMPLE_RATE, CHANNEL_IN, ENCODING)
            .coerceAtLeast(FRAME_BYTES * 2)
        val recorder = try {
            AudioRecord(
                MediaRecorder.AudioSource.MIC,
                SAMPLE_RATE,
                CHANNEL_IN,
                ENCODING,
                minBuf
            )
        } catch (_: Exception) {
            return false
        }
        if (recorder.state != AudioRecord.STATE_INITIALIZED) {
            recorder.release()
            return false
        }
        val dir = File(appContext.filesDir, "voice_notes").apply { mkdirs() }
        val file = File(dir, "voice_note_rec_${System.currentTimeMillis()}.wav")
        noteFile = file
        noteStartAt = SystemClock.elapsedRealtime()
        noteRecording = true
        noteThread = Thread {
            try {
                recorder.startRecording()
                FileOutputStream(file).use { out ->
                    out.write(ByteArray(44)) // WAV header placeholder
                    val buf = ByteArray(FRAME_BYTES)
                    while (noteRecording) {
                        val read = recorder.read(buf, 0, buf.size)
                        if (read > 0) out.write(buf, 0, read)
                        if (SystemClock.elapsedRealtime() - noteStartAt > MAX_NOTE_MS) noteRecording = false
                    }
                }
            } catch (_: Exception) {
            } finally {
                runCatching { recorder.stop() }
                runCatching { recorder.release() }
                writeWavHeader(file)
            }
        }.also { it.start() }
        return true
    }

    /** Stops recording and returns the finished WAV file with its duration in seconds. */
    fun stopVoiceNoteRecording(): Pair<File, Int>? {
        if (!noteRecording && noteThread == null) return null
        noteRecording = false
        runCatching { noteThread?.join(2000) }
        noteThread = null
        val file = noteFile ?: return null
        noteFile = null
        val secs = ((SystemClock.elapsedRealtime() - noteStartAt) / 1000L).toInt().coerceAtLeast(1)
        if (!file.exists() || file.length() <= 44L) {
            runCatching { file.delete() }
            return null
        }
        return file to secs
    }

    private fun writeWavHeader(file: File) {
        runCatching {
            val dataLen = (file.length() - 44L).toInt()
            if (dataLen <= 0) return
            val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN)
            header.put("RIFF".toByteArray(Charsets.US_ASCII))
            header.putInt(36 + dataLen)
            header.put("WAVE".toByteArray(Charsets.US_ASCII))
            header.put("fmt ".toByteArray(Charsets.US_ASCII))
            header.putInt(16)
            header.putShort(1.toShort()) // PCM
            header.putShort(1.toShort()) // mono
            header.putInt(SAMPLE_RATE)
            header.putInt(SAMPLE_RATE * 2)
            header.putShort(2.toShort()) // block align
            header.putShort(16.toShort()) // bits per sample
            header.put("data".toByteArray(Charsets.US_ASCII))
            header.putInt(dataLen)
            RandomAccessFile(file, "rw").use { raf ->
                raf.seek(0)
                raf.write(header.array())
            }
        }
    }

    fun playAudioFile(file: File) {
        stopPlayback()
        val bytes = runCatching { file.readBytes() }.getOrNull() ?: return
        if (bytes.size <= 44) return
        val isWav = bytes.size > 4 && String(bytes, 0, 4, Charsets.US_ASCII) == "RIFF"
        val pcm = if (isWav) bytes.copyOfRange(44, bytes.size) else bytes
        val minBuf = AudioTrack.getMinBufferSize(SAMPLE_RATE, CHANNEL_OUT, ENCODING)
            .coerceAtLeast(FRAME_BYTES * 4)
        val track = try {
            AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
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
        } catch (_: Exception) {
            return
        }
        notePlayTrack = track
        notePlaying = true
        notePlayThread = Thread {
            try {
                track.play()
                var offset = 0
                while (offset < pcm.size && notePlaying) {
                    val written = track.write(pcm, offset, minOf(2048, pcm.size - offset))
                    if (written <= 0) break
                    offset += written
                }
            } catch (_: Exception) {
            } finally {
                runCatching { track.stop() }
                runCatching { track.release() }
                if (notePlayTrack === track) notePlayTrack = null
            }
        }.also { it.start() }
    }

    fun stopPlayback() {
        notePlaying = false
        runCatching { notePlayThread?.join(300) }
        notePlayThread = null
        runCatching { notePlayTrack?.stop() }
        notePlayTrack = null
    }

    fun release() {
        stopVoiceNoteRecording()
        stopPlayback()
        exitCallAudio()
        runCatching { audioTrack?.stop() }
        runCatching { audioTrack?.release() }
        audioTrack = null
    }
}
