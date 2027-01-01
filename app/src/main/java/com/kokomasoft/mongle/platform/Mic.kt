package com.kokomasoft.mongle.platform

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Handler
import android.os.Looper
import java.io.File
import java.io.IOException
import kotlin.concurrent.thread

/** 흥얼거리는 소리를 듣는다. 들은 소리는 메모리에만 잠깐 있고 파일로 남기거나 보내지 않는다. 메인 스레드에서 부른다. */
class Mic {
    private val main = Handler(Looper.getMainLooper())
    /** 지금 듣고 있는 일. 바뀌면 전에 듣던 것은 그만둔다. */
    @Volatile private var turn: Any? = null

    /** 마이크를 열지 못하면 false. 권한은 미리 받아 두어야 한다. */
    @SuppressLint("MissingPermission")
    fun listen(heard: (FloatArray, Int) -> Unit): Boolean {
        hush()
        val rate = 44_100
        val least = AudioRecord.getMinBufferSize(rate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
        if (least <= 0) return false
        // 말소리에 맞춘 잡음 제거가 콧노래를 지우지 않도록 덜 손댄 소리를 받는다.
        val r = try {
            AudioRecord(MediaRecorder.AudioSource.VOICE_RECOGNITION, rate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, maxOf(least, rate / 5))
        } catch (e: IllegalArgumentException) {
            return false
        }
        if (r.state != AudioRecord.STATE_INITIALIZED) { r.release(); return false }
        r.startRecording()
        if (r.recordingState != AudioRecord.RECORDSTATE_RECORDING) { r.release(); return false }
        val mine = Any()
        turn = mine
        thread(name = "mic") {
            val b = ShortArray(rate / 40)
            try {
                while (turn === mine) {
                    val n = r.read(b, 0, b.size)
                    if (n <= 0) break
                    val sound = FloatArray(n) { b[it] / 32_768f }
                    main.post { if (turn === mine) heard(sound, rate) }
                }
                r.stop()
            } finally {
                r.release()
            }
        }
        return true
    }

    fun hush() { turn = null }
}

/** 펫의 노래를 튼다. 메인 스레드에서 부른다. */
class Stage(private val context: Context) {
    private val audio = context.getSystemService(AudioManager::class.java)
    private var player: MediaPlayer? = null
    private val attributes = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build()
    private val focus = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT).setAudioAttributes(attributes).setOnAudioFocusChangeListener({ if (it < 0) stop() }, Handler(Looper.getMainLooper())).build()

    fun play(wav: ByteArray): Boolean {
        stop()
        val f = File(context.cacheDir, "song.wav")
        val p = MediaPlayer()
        try {
            f.writeBytes(wav)
            p.setAudioAttributes(attributes)
            p.setDataSource(f.path)
            p.prepare()
        } catch (e: IOException) {
            p.release()
            return false
        } finally {
            // 열린 채로 지워도 끝까지 틀 수 있다.
            f.delete()
        }
        player = p
        p.setOnCompletionListener { if (player === p) stop() }
        audio.requestAudioFocus(focus)
        p.start()
        return true
    }

    /** 지금 어디까지 틀었는지(밀리초). 멈췄으면 -1. */
    val at get() = player?.currentPosition ?: -1

    fun stop() {
        val p = player ?: return
        player = null
        p.release()
        audio.abandonAudioFocusRequest(focus)
    }
}
