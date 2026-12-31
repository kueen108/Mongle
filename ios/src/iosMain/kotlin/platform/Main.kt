@file:OptIn(ExperimentalForeignApi::class)

package com.kokomasoft.mongle.platform

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.systemBars
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.window.ComposeUIViewController
import com.kokomasoft.mongle.core.Words
import com.kokomasoft.mongle.ui.GameModel
import com.kokomasoft.mongle.ui.MongleApp
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.launch
import platform.Foundation.NSNotificationCenter
import platform.Foundation.NSOperationQueue
import platform.UIKit.UIApplicationDidEnterBackgroundNotification
import platform.UIKit.UIApplicationWillEnterForegroundNotification
import platform.UIKit.UIViewController

/** Swift가 만들어 쓰는 앱의 몸통. */
class Mongle(private val island: Island) {
    private val scope = MainScope()
    private val device = IosDevice(island)
    private val game: GameModel
    private var lang by mutableStateOf(Words.lang)

    init {
        device.settle()
        lang = Words.lang
        game = GameModel(device, scope)
        device.onHome = { game.resume() }
        device.onNoNotices = { game.pet?.settings?.let { game.change(it.copy(notify = false)) } }
        device.onSignInClosed = { if (game.linking) game.linkGpt() }
        device.redraw = { device.settle(); if (Words.lang != lang) { game.pause(); game.resume(); lang = Words.lang } }
        // 지난번에 앱이 꺼지면서 남은 라이브 액티비티를 거둔다.
        island.comeHome()
        Notices.clear()
        game.resume()
        scope.launch { device.sendReports() }
        on(UIApplicationDidEnterBackgroundNotification) {
            val y = device.yard
            if (y == null) game.pause() else { device.music(false); device.save(y.roam.pet) }
            device.leaving(y?.roam?.pet ?: game.pet)
        }
        on(UIApplicationWillEnterForegroundNotification) {
            Notices.clear()
            device.redraw()
            val y = device.yard
            if (y == null) game.resume() else { y.roam.tick(); device.music(y.roam.pet.settings.music) }
        }
    }

    private fun on(name: String?, work: () -> Unit) = NSNotificationCenter.defaultCenter.addObserverForName(name, null, NSOperationQueue.mainQueue) { work() }

    /** 마당에 나간 펫을 방으로 부른다. 잠금 화면의 "집으로 보내기"를 눌러도 여기로 온다. */
    fun callHome() { if (device.yard != null) game.resume() }

    fun screen(): UIViewController = ComposeUIViewController {
        key(lang) {
            val font = remember { cuteFont(Words.lang) }
            val bars = WindowInsets.systemBars.asPaddingValues()
            Box(Modifier.fillMaxSize()) {
                MongleApp(game, font, bars, WindowInsets.ime.asPaddingValues().calculateBottomPadding(), running = device.yard == null)
                device.yard?.let { YardScreen(it, device, font, bars, ::callHome) }
            }
        }
    }
}
