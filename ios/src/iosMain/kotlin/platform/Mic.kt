@file:OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)

package com.kokomasoft.mongle.platform

import com.kokomasoft.mongle.port.data
import com.kokomasoft.mongle.ui.Ears
import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.get
import platform.AVFAudio.AVAudioEngine
import platform.AVFAudio.AVAudioPlayer
import platform.AVFAudio.AVAudioSession
import platform.AVFAudio.AVAudioSessionCategoryAmbient
import platform.AVFAudio.AVAudioSessionCategoryOptionDefaultToSpeaker
import platform.AVFAudio.AVAudioSessionCategoryPlayAndRecord
import platform.AVFAudio.AVAudioSessionCategoryPlayback
import platform.AVFAudio.inputAvailable
import platform.AVFAudio.setActive

/** 평소처럼 무음 스위치를 따르고 다른 앱의 소리와 어울린다. */
private fun calm() { AVAudioSession.sharedInstance().setCategory(AVAudioSessionCategoryAmbient, null) }

/** 흥얼거리는 소리를 듣는다. 들은 소리는 메모리에만 잠깐 있고 파일로 남기거나 보내지 않는다. 화면 스레드에서 부른다. */
class Mic {
    private var engine: AVAudioEngine? = null
    /** 허락을 기다리는 사이에 그만두면 바뀐다. */
    private var turn = 0

    fun listen(heard: (FloatArray, Int) -> Unit, ready: (Ears) -> Unit) {
        hush()
        val mine = turn
        AVAudioSession.sharedInstance().requestRecordPermission { ok ->
            onMain { if (mine == turn) ready(if (!ok) Ears.DENIED else if (open(heard)) Ears.OPEN else Ears.BROKEN) }
        }
    }

    private fun open(heard: (FloatArray, Int) -> Unit): Boolean {
        val session = AVAudioSession.sharedInstance()
        session.setCategory(AVAudioSessionCategoryPlayAndRecord, AVAudioSessionCategoryOptionDefaultToSpeaker, null)
        session.setActive(true, null)
        val e = AVAudioEngine()
        val format = e.inputNode.outputFormatForBus(0u)
        // 마이크가 없으면 빈 형식이 온다. 그대로 꽂으면 앱이 멈춘다.
        if (!session.inputAvailable || format.sampleRate <= 0.0 || format.channelCount == 0u) { calm(); return false }
        val rate = format.sampleRate.toInt()
        e.inputNode.installTapOnBus(0u, 2048u, format) { buffer, _ ->
            val from = buffer?.floatChannelData?.get(0)
            if (buffer != null && from != null) {
                val sound = FloatArray(buffer.frameLength.toInt()) { from[it] }
                onMain { if (engine === e) heard(sound, rate) }
            }
        }
        e.prepare()
        if (!e.startAndReturnError(null)) { e.inputNode.removeTapOnBus(0u); calm(); return false }
        engine = e
        return true
    }

    fun hush() {
        turn++
        val e = engine ?: return
        engine = null
        e.inputNode.removeTapOnBus(0u)
        e.stop()
        calm()
    }
}

/** 펫의 노래를 튼다. 화면 스레드에서 부른다. */
class Stage {
    private var player: AVAudioPlayer? = null

    fun play(wav: ByteArray, aloud: Boolean): Boolean {
        stop()
        if (aloud) AVAudioSession.sharedInstance().setCategory(AVAudioSessionCategoryPlayback, null)
        val p = AVAudioPlayer(data = wav.data(), error = null)
        if (!p.play()) { calm(); return false }
        player = p
        return true
    }

    /** 지금 어디까지 틀었는지(밀리초). 전화가 오거나 끝나서 멈췄으면 -1. */
    val at: Int get() {
        val p = player ?: return -1
        if (!p.isPlaying()) { stop(); return -1 }
        return (p.currentTime * 1000).toInt()
    }

    fun stop() {
        val p = player ?: return
        player = null
        p.stop()
        calm()
    }
}
