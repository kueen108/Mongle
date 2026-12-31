@file:OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)

package com.kokomasoft.mongle.platform

import com.kokomasoft.mongle.core.PetState
import com.kokomasoft.mongle.core.Species
import com.kokomasoft.mongle.core.Stage
import com.kokomasoft.mongle.port.data
import com.kokomasoft.mongle.ui.Sfx
import com.kokomasoft.mongle.ui.Synth
import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import platform.AVFAudio.AVAudioPlayer
import platform.AVFAudio.AVAudioSession
import platform.AVFAudio.AVAudioSessionCategoryAmbient
import platform.AVFAudio.secondaryAudioShouldBeSilencedHint
import platform.AVFAudio.setActive
import platform.UIKit.UIImpactFeedbackGenerator
import platform.UIKit.UIImpactFeedbackStyle

/** 효과음과 진동. 화면 스레드에서만 부른다. */
class Sounds {
    private val players = HashMap<Pair<Sfx, Float>, AVAudioPlayer>()

    init {
        // 무음 스위치를 따르고, 다른 앱의 음악을 끊지 않는다.
        AVAudioSession.sharedInstance().run { setCategory(AVAudioSessionCategoryAmbient, null); setActive(true, null) }
        aside {
            val ready = Sfx.entries.filter { it != Sfx.CHIRP }.mapNotNull { s -> player(Synth.wav(s))?.let { (s to 1f) to it } }
            onMain { ready.forEach { (k, p) -> if (k !in players) players[k] = p } }
        }
    }

    fun play(sound: Sfx, state: PetState, volume: Float = 0.7f) {
        if (state.settings.sound && volume > 0f) {
            val pitch = pitch(sound, state)
            val key = sound to pitch
            (players[key] ?: player(Synth.wav(sound, pitch))?.also { players[key] = it })?.let {
                it.volume = volume
                it.currentTime = 0.0
                it.play()
            }
        }
        if (state.settings.haptic) buzz(sound)
    }

    private fun player(wav: ByteArray) = AVAudioPlayer(data = wav.data(), error = null).takeIf { it.prepareToPlay() }

    /** 목소리는 종과 나이에 따라 높낮이가 다르다. Android의 Sounds와 같은 값이어야 한다. */
    private fun pitch(sound: Sfx, s: PetState): Float {
        if (sound != Sfx.CHIRP) return 1f
        val kind = when (s.species) { Species.CAT -> 1.05f; Species.BUNNY -> 1.18f; Species.BEAR -> 0.78f; Species.DINO -> 0.9f }
        return kind * when (s.stage) { Stage.EGG, Stage.BABY -> 1.22f; Stage.CHILD -> 1.08f; Stage.ADULT -> 0.96f }
    }

    private val light = UIImpactFeedbackGenerator(UIImpactFeedbackStyle.UIImpactFeedbackStyleLight)
    private val soft = UIImpactFeedbackGenerator(UIImpactFeedbackStyle.UIImpactFeedbackStyleSoft)
    private val firm = UIImpactFeedbackGenerator(UIImpactFeedbackStyle.UIImpactFeedbackStyleMedium)

    private fun buzz(sound: Sfx) = when (sound) {
        Sfx.POP, Sfx.CATCH, Sfx.BUBBLE -> light.impactOccurred()
        Sfx.COIN, Sfx.GROW, Sfx.LIFE, Sfx.SQUISH -> soft.impactOccurred()
        Sfx.OUCH, Sfx.NOPE -> firm.impactOccurred()
        Sfx.MUNCH, Sfx.CHIRP, Sfx.SLEEP, Sfx.DREAM -> Unit
    }
}

/** 배경 음악. 다른 앱이 음악을 틀고 있으면 끼어들지 않는다. */
class Tune {
    private var player: AVAudioPlayer? = null
    private var wanted = false
    private var making = false

    fun start() {
        if (wanted || AVAudioSession.sharedInstance().secondaryAudioShouldBeSilencedHint) return
        wanted = true
        player?.let { it.play(); return }
        if (making) return
        making = true
        aside {
            val made = AVAudioPlayer(data = Synth.lullaby().data(), error = null).apply { numberOfLoops = -1; volume = 0.35f; prepareToPlay() }
            onMain { making = false; player = made; if (wanted) made.play() }
        }
    }

    fun stop() { wanted = false; player?.pause() }
}
