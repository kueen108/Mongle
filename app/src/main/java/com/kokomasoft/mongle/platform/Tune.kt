package com.kokomasoft.mongle.platform

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.os.Handler
import android.os.Looper
import com.kokomasoft.mongle.ui.Synth
import java.io.File
import java.util.concurrent.Executors

/** 배경 음악. 다른 앱이 음악을 틀고 있으면 끼어들지 않는다. 메인 스레드에서 부른다. */
class Tune(private val context: Context) {
    private val audio = context.getSystemService(AudioManager::class.java)
    private val main = Handler(Looper.getMainLooper())
    private val maker = Executors.newSingleThreadExecutor()
    private var player: MediaPlayer? = null
    private var wanted = false
    private var making = false

    private val attributes = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build()
    private val focus = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN).setAudioAttributes(attributes).setOnAudioFocusChangeListener({ change ->
        when (change) {
            AudioManager.AUDIOFOCUS_GAIN -> if (wanted) player?.start()
            AudioManager.AUDIOFOCUS_LOSS, AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> player?.takeIf { it.isPlaying }?.pause()
        }
    }, main).build()

    fun start() {
        if (wanted || audio.isMusicActive) return
        wanted = true
        val ready = player
        if (ready != null) { begin(ready); return }
        if (making) return
        making = true
        maker.execute {
            val f = File(context.cacheDir, "lullaby_1.wav")
            if (!f.exists()) {
                val part = File(context.cacheDir, "lullaby.part")
                part.writeBytes(Synth.lullaby())
                part.renameTo(f)
            }
            val p = MediaPlayer().apply {
                setAudioAttributes(attributes)
                setDataSource(f.path)
                isLooping = true
                setVolume(0.35f, 0.35f)
                prepare()
            }
            main.post {
                making = false
                if (maker.isShutdown) { p.release(); return@post }
                player = p
                if (wanted) begin(p)
            }
        }
    }

    private fun begin(p: MediaPlayer) {
        if (audio.requestAudioFocus(focus) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED) p.start()
    }

    fun stop() {
        if (!wanted) return
        wanted = false
        player?.takeIf { it.isPlaying }?.pause()
        audio.abandonAudioFocusRequest(focus)
    }

    fun release() {
        stop()
        maker.shutdown()
        player?.release()
        player = null
    }
}
