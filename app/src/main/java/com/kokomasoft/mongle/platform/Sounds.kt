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
import com.kokomasoft.mongle.ui.Sfx
import com.kokomasoft.mongle.ui.Synth
import com.kokomasoft.mongle.ui.voice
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

    private fun pitch(sound: Sfx, s: PetState) = if (sound == Sfx.CHIRP) s.voice() else 1f

    private val vibrator: Vibrator =
        if (Build.VERSION.SDK_INT >= 31) context.getSystemService(VibratorManager::class.java).defaultVibrator
        else @Suppress("DEPRECATION") (context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator)

    private fun buzz(sound: Sfx) {
        if (sound == Sfx.WHEEZE) { vibrator.vibrate(VibrationEffect.createWaveform(LongArray(24) { if (it % 2 == 0) 14L + it * 3 else 18L }, -1)); return }
        if (sound == Sfx.HEART) {
            // Two beats the hand can feel. Motors without strength control just get two short ones.
            val fine = vibrator.hasAmplitudeControl()
            vibrator.vibrate(if (fine) VibrationEffect.createWaveform(longArrayOf(0, 34, 150, 30), intArrayOf(0, 190, 0, 105), -1) else VibrationEffect.createWaveform(longArrayOf(0, 24, 160, 14), -1))
            return
        }
        val ms = when (sound) {
            Sfx.POP, Sfx.CATCH, Sfx.BUBBLE, Sfx.STRETCH, Sfx.TAP, Sfx.BLOW, Sfx.TWINKLE, Sfx.LAUNCH -> 10L
            Sfx.COIN, Sfx.GROW, Sfx.LIFE, Sfx.SQUISH, Sfx.BOING, Sfx.SPLASH, Sfx.BOOM -> 28L
            Sfx.OUCH, Sfx.NOPE -> 45L
            Sfx.MUNCH, Sfx.CHIRP, Sfx.SLEEP, Sfx.DREAM, Sfx.SCRATCH, Sfx.HEART, Sfx.WHEEZE -> return
        }
        vibrator.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE))
    }

    fun release() = pool.release()
}
