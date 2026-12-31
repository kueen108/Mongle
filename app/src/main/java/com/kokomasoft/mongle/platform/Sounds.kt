package com.kokomasoft.mongle.platform

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import android.os.Build
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.kokomasoft.mongle.core.PetState
import com.kokomasoft.mongle.core.Species
import com.kokomasoft.mongle.core.Stage
import com.kokomasoft.mongle.ui.Sfx
import com.kokomasoft.mongle.ui.Synth
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import kotlin.concurrent.thread

/** 효과음과 진동. 앱 안과 홈 화면에서 같이 쓴다. */
class Sounds(private val context: Context) {
    private val pool = SoundPool.Builder().setMaxStreams(4).setAudioAttributes(
        AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build(),
    ).build()
    private val sounds = ConcurrentHashMap<Sfx, Int>()

    init {
        thread {
            Sfx.entries.forEach { s ->
                val f = File(context.cacheDir, "sfx_${s.name}.wav")
                f.writeBytes(Synth.wav(s))
                sounds[s] = pool.load(f.path, 1)
            }
        }
    }

    /** 마지막으로 소리를 낸 때(uptime). 다른 앱의 음악과 헷갈리지 않으려고 적어 둔다. */
    @Volatile
    var playedAt = 0L
        private set

    fun play(sound: Sfx, state: PetState, volume: Float = 0.7f) {
        if (state.settings.sound && volume > 0f) sounds[sound]?.let { playedAt = SystemClock.uptimeMillis(); pool.play(it, volume, volume, 1, 0, pitch(sound, state)) }
        if (state.settings.haptic) buzz(sound)
    }

    /** 목소리는 종과 나이에 따라 높낮이가 다르다. */
    private fun pitch(sound: Sfx, s: PetState): Float {
        if (sound != Sfx.CHIRP) return 1f
        val kind = when (s.species) { Species.CAT -> 1.05f; Species.BUNNY -> 1.18f; Species.BEAR -> 0.78f; Species.DINO -> 0.9f }
        return kind * when (s.stage) { Stage.EGG, Stage.BABY -> 1.22f; Stage.CHILD -> 1.08f; Stage.ADULT -> 0.96f }
    }

    private val vibrator: Vibrator =
        if (Build.VERSION.SDK_INT >= 31) context.getSystemService(VibratorManager::class.java).defaultVibrator
        else @Suppress("DEPRECATION") (context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator)

    private fun buzz(sound: Sfx) {
        val ms = when (sound) {
            Sfx.POP, Sfx.CATCH, Sfx.BUBBLE -> 10L
            Sfx.COIN, Sfx.GROW, Sfx.LIFE, Sfx.SQUISH -> 28L
            Sfx.OUCH, Sfx.NOPE -> 45L
            Sfx.MUNCH, Sfx.CHIRP, Sfx.SLEEP, Sfx.DREAM -> return
        }
        vibrator.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE))
    }

    fun release() = pool.release()
}
