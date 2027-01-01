package com.kokomasoft.mongle.platform

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.net.Uri
import android.widget.Toast
import android.provider.Settings
import androidx.compose.ui.graphics.ImageBitmap
import com.kokomasoft.mongle.BuildConfig
import com.kokomasoft.mongle.core.Lang
import com.kokomasoft.mongle.core.PetState
import com.kokomasoft.mongle.core.Postcard
import com.kokomasoft.mongle.core.Reports
import com.kokomasoft.mongle.core.Words
import com.kokomasoft.mongle.ui.Device
import com.kokomasoft.mongle.ui.Ears
import com.kokomasoft.mongle.core.tr
import com.kokomasoft.mongle.ui.Photo
import com.kokomasoft.mongle.ui.Sfx
import com.kokomasoft.mongle.ui.Spot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.io.File
import java.io.IOException
import java.util.concurrent.Executors

class AndroidDevice(private val context: Context) : Device {
    private val store = PetStore(context)
    private val vault = KeyVault(context)
    private val io = Executors.newSingleThreadExecutor()

    /** 알림 권한이 필요할 때 화면 쪽에서 물어본다. */
    var askNotifications: () -> Unit = {}

    /** 브라우저를 띄우고 돌아오는 일은 화면이 있어야 할 수 있다. */
    var showPage: (String) -> Boolean = { false }
    var returnHere: () -> Unit = {}
    var sendTo: (Intent) -> Unit = {}
    /** 펫이 밖으로 나가면 앱이 물러나 홈 화면이 보이게 한다. */
    var stepAside: () -> Unit = {}
    /** 고른 언어로 화면을 다시 그린다. */
    var redraw: () -> Unit = {}
    private val main = Handler(Looper.getMainLooper())
    private val tune = Tune(context)

    private val sounds = Sounds(context)

    override val picked get() = Tongue.picked(context)
    override fun pick(lang: Lang?) { if (Tongue.pick(context, lang)) redraw() }

    override fun load(): PetState? = store.load()

    override fun save(state: PetState?) = PetStore.later(context, state)

    override var apiKey: String?
        get() = vault.read("key")
        set(value) = vault.write("key", value)

    override var chatGptLink: String?
        get() = vault.read("chatgpt")
        set(value) = vault.write("chatgpt", value)

    override fun openPage(url: String) = showPage(url)

    override fun signingIn(on: Boolean) = SignInService.run(context, on)

    override fun comeBack() = returnHere()

    override fun play(sound: Sfx, state: PetState) = sounds.play(sound, state)

    override fun setReminders(on: Boolean) {
        Reminders.schedule(context, on)
        if (on) askNotifications()
    }

    override fun tripAlarm(at: Long?) = Reminders.trip(context, at)

    override fun music(on: Boolean) = if (on) tune.start() else tune.stop()

    override fun share(pet: PetState, card: Postcard?) = io.execute {
        val send = SharePicture.make(context, pet, card)
        main.post { sendTo(send) }
    }

    override fun shareDrawing(pet: PetState, art: ImageBitmap) = io.execute {
        val send = SharePicture.make(context, pet, null, art)
        main.post { sendTo(send) }
    }

    override val canPin get() = AppWidgetManager.getInstance(context).isRequestPinAppWidgetSupported

    override fun pinWidget() {
        AppWidgetManager.getInstance(context).requestPinAppWidget(ComponentName(context, PetWidget::class.java), null, null)
    }

    override val canRoam get() = Settings.canDrawOverlays(context)

    override fun askRoam() = sendTo(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}")))

    override fun roam(pet: PetState, from: Spot, out: () -> Unit) = RoamService.start(context, pet, from) { out(); stepAside() }

    override fun roaming() = RoamService.live?.pet

    override fun callIn(to: Spot?, back: (PetState) -> Unit) { RoamService.live?.callIn(to, back) ?: (cameHome() ?: load())?.let(back) }

    override fun cameHome() = RoamService.takeLast()

    override val privacyPage get() = BuildConfig.PRIVACY_URL.ifBlank { null }?.let { if (Words.korean) it else it.replace("PRIVACY.md", "PRIVACY.en.md") }

    override val sourcePage get() = BuildConfig.SOURCE_URL.ifBlank { null }

    /** 파일을 고르는 창은 화면이 있어야 띄울 수 있다. */
    var pickPlace: (name: String, chosen: (Uri) -> Unit) -> Unit = { _, _ -> }
    var pickFile: (chosen: (Uri) -> Unit) -> Unit = {}

    override fun savePet(done: (Boolean) -> Unit) = pickPlace("mongle-pet.json") { uri ->
        // 고르는 사이에 바뀐 것까지 담기도록 저장이 끝난 파일을 읽어 옮긴다.
        PetStore.then {
            val ok = try {
                context.contentResolver.openOutputStream(uri, "wt")?.use { it.write(store.bytes()); true } ?: false
            } catch (e: IOException) {
                false
            } catch (e: SecurityException) {
                false
            }
            main.post { done(ok) }
        }
    }

    override fun openPet(done: (PetState?) -> Unit) = pickFile { uri ->
        io.execute {
            val pet = try {
                context.contentResolver.openInputStream(uri)?.use(store::read)
            } catch (e: IOException) {
                null
            } catch (e: SecurityException) {
                null
            }
            main.post { done(pet) }
        }
    }

    private val motion = Motion(context)
    override fun motion(on: Boolean, gravity: (Float, Float) -> Unit, fold: (Float) -> Unit) = if (on) motion.listen(gravity, fold) else motion.stop()

    /** 카메라 앱이나 사진 고르는 창을 띄운다. 권한은 필요 없다. 그만두면 null을 돌려받는다. */
    var takePhoto: (Uri, (Uri?) -> Unit) -> Unit = { _, done -> done(null) }
    var pickPhoto: ((Uri?) -> Unit) -> Unit = { it(null) }

    override fun photo(camera: Boolean, done: (Photo?) -> Unit) {
        fun read(uri: Uri?) {
            if (uri == null) { Snap.clear(context); done(null); return }
            io.execute {
                val p = Snap.read(context, uri)
                // 보여 준 사진은 파일로 남기지 않는다.
                Snap.clear(context)
                main.post { if (p == null) Toast.makeText(context, tr("사진을 열 수 없어요."), Toast.LENGTH_SHORT).show(); done(p) }
            }
        }
        if (camera) takePhoto(Snap.place(context), ::read) else pickPhoto(::read)
    }

    override fun jpeg(image: ImageBitmap) = Snap.jpeg(image)

    private val mic = Mic()
    private val stage = Stage(context)
    /** 마이크를 써도 되는지 물어본다. 이미 허락했으면 바로 true. */
    var askMic: ((Boolean) -> Unit) -> Unit = { it(false) }

    override fun listen(heard: (FloatArray, Int) -> Unit, ready: (Ears) -> Unit) = askMic { ok -> ready(if (!ok) Ears.DENIED else if (mic.listen(heard)) Ears.OPEN else Ears.BROKEN) }
    override fun hush() = mic.hush()
    override fun perform(wav: ByteArray, aloud: Boolean) = stage.play(wav)
    override val songAt get() = stage.at
    override fun endSong() = stage.stop()

    private val reports = File(context.filesDir, "reports.jsonl")

    /** 먼저 적어 두고 보낸다. 못 보낸 것은 다음에 앱을 열 때 다시 보낸다. */
    override suspend fun report(text: String, reason: String): Boolean = withContext(Dispatchers.IO) {
        val note = buildJsonObject { put("text", text); put("reason", reason); put("version", BuildConfig.VERSION_NAME); put("at", now()) }.toString()
        synchronized(reports) { reports.appendText(note + "\n") }
        sendReports()
    }

    /** 밀린 신고를 모두 보냈으면 true. */
    fun sendReports(): Boolean = synchronized(reports) {
        if (!reports.exists()) return true
        if (BuildConfig.REPORT_URL.isBlank()) return false
        val left = reports.readLines().filter { it.isNotBlank() }.dropWhile { Reports.send(BuildConfig.REPORT_URL, it) }
        if (left.isEmpty()) reports.delete() else reports.writeText(left.joinToString("\n", postfix = "\n"))
        left.isEmpty()
    }

    fun sendLeftReports() = io.execute { sendReports() }

    fun release() {
        mic.hush()
        stage.stop()
        motion.stop()
        tune.release()
        io.shutdown()
        sounds.release()
    }
}
