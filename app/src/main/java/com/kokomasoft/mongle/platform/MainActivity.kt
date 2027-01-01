package com.kokomasoft.mongle.platform

import android.Manifest
import android.app.Application
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.browser.customtabs.CustomTabsIntent
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.systemBars
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.kokomasoft.mongle.R
import com.kokomasoft.mongle.core.Words
import com.kokomasoft.mongle.core.tr
import com.kokomasoft.mongle.ui.GameModel
import com.kokomasoft.mongle.ui.MongleApp

class MongleViewModel(app: Application) : AndroidViewModel(app) {
    val device = AndroidDevice(app)
    val game = GameModel(device, viewModelScope)

    override fun onCleared() = device.release()
}

class MainActivity : ComponentActivity() {
    private val vm: MongleViewModel by viewModels()

    private val notifications = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        val s = vm.game.pet?.settings
        if (!granted && s != null) vm.game.change(s.copy(notify = false))
    }

    private var micAnswer: (Boolean) -> Unit = {}
    private val mic = registerForActivityResult(ActivityResultContracts.RequestPermission()) { micAnswer(it) }

    private var chosen: (Uri) -> Unit = {}
    private val place = registerForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { it?.let(chosen) }
    private val file = registerForActivityResult(ActivityResultContracts.OpenDocument()) { it?.let(chosen) }

    private var snapped: (Uri?) -> Unit = {}
    private var target: Uri? = null
    private val camera = registerForActivityResult(ActivityResultContracts.TakePicture()) { ok -> snapped(target.takeIf { ok }) }
    private val gallery = registerForActivityResult(ActivityResultContracts.PickVisualMedia()) { snapped(it) }

    private fun pick(show: () -> Unit) = try { show() } catch (e: ActivityNotFoundException) { Toast.makeText(this, tr("파일을 고르는 앱이 없어요."), Toast.LENGTH_SHORT).show() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Tongue.settle(this)
        val bars = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        enableEdgeToEdge(bars, bars)
        vm.device.askNotifications = {
            if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                notifications.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        vm.device.showPage = { url ->
            // 같은 작업 안에서 열어야 로그인 뒤에 앱이 스스로 앞으로 돌아올 수 있다.
            try {
                CustomTabsIntent.Builder().setShowTitle(true).build().launchUrl(this, Uri.parse(url))
                true
            } catch (e: ActivityNotFoundException) {
                false
            }
        }
        vm.device.returnHere = {
            startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP))
        }
        vm.device.sendTo = { startActivity(it) }
        vm.device.askMic = { then ->
            if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) then(true)
            else { micAnswer = then; mic.launch(Manifest.permission.RECORD_AUDIO) }
        }
        vm.device.pickPlace = { name, then -> chosen = then; pick { place.launch(name) } }
        vm.device.pickFile = { then -> chosen = then; pick { file.launch(arrayOf("application/json", "application/octet-stream", "text/plain")) } }
        vm.device.takePhoto = { uri, then ->
            snapped = then; target = uri
            try { camera.launch(uri) } catch (e: ActivityNotFoundException) { Toast.makeText(this, tr("카메라 앱을 열 수 없어요."), Toast.LENGTH_SHORT).show(); then(null) }
        }
        vm.device.pickPhoto = { then -> snapped = then; pick { gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) } }
        if (savedInstanceState == null) vm.device.sendLeftReports()
        vm.device.stepAside = { moveTaskToBack(true) }
        vm.device.redraw = ::recreate
        val font = FontFamily(Font(fontFile(Words.lang)))
        setContent {
            val m = vm.game
            val busy = m.welcome || m.sketching || m.singing != null || m.drawingOpen || m.film != null || m.desk != null || m.dreaming != null || m.panel != null || m.playing != null || m.postcard != null || m.hatching || m.foam != null || m.grewTo != null
            BackHandler(busy) { m.back() }
            MongleApp(m, font, WindowInsets.systemBars.asPaddingValues(), WindowInsets.ime.asPaddingValues().calculateBottomPadding())
        }
    }

    override fun onStart() {
        super.onStart()
        vm.game.resume()
    }

    override fun onStop() {
        vm.game.pause()
        super.onStop()
    }

    override fun onDestroy() {
        vm.device.askNotifications = {}
        vm.device.showPage = { false }
        vm.device.returnHere = {}
        vm.device.sendTo = {}
        vm.device.askMic = { it(false) }
        vm.device.stepAside = {}
        vm.device.redraw = {}
        vm.device.pickPlace = { _, _ -> }
        vm.device.pickFile = {}
        vm.device.takePhoto = { _, done -> done(null) }
        vm.device.pickPhoto = { it(null) }
        super.onDestroy()
    }
}
