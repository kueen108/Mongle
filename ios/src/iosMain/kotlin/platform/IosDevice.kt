@file:OptIn(ExperimentalForeignApi::class)

package com.kokomasoft.mongle.platform

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import com.kokomasoft.mongle.core.Lang
import com.kokomasoft.mongle.core.PetState
import com.kokomasoft.mongle.core.Postcard
import com.kokomasoft.mongle.core.Reports
import com.kokomasoft.mongle.core.Words
import com.kokomasoft.mongle.core.tr
import com.kokomasoft.mongle.port.Io
import com.kokomasoft.mongle.port.data
import com.kokomasoft.mongle.port.toBytes
import com.kokomasoft.mongle.ui.Device
import com.kokomasoft.mongle.ui.Ears
import com.kokomasoft.mongle.ui.Photo
import com.kokomasoft.mongle.ui.Sfx
import com.kokomasoft.mongle.ui.Spot
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.useContents
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import platform.AuthenticationServices.ASPresentationAnchor
import platform.AuthenticationServices.ASWebAuthenticationPresentationContextProvidingProtocol
import platform.AuthenticationServices.ASWebAuthenticationSession
import platform.CoreGraphics.CGRectMake
import platform.CoreMotion.CMMotionManager
import platform.Foundation.NSBundle
import platform.Foundation.NSData
import platform.Foundation.NSOperationQueue
import platform.Foundation.NSURL
import platform.Foundation.NSUserDefaults
import platform.Foundation.dataWithContentsOfURL
import platform.PhotosUI.PHPickerConfiguration
import platform.PhotosUI.PHPickerFilter
import platform.PhotosUI.PHPickerResult
import platform.PhotosUI.PHPickerViewController
import platform.PhotosUI.PHPickerViewControllerDelegateProtocol
import platform.SafariServices.SFSafariViewController
import platform.UIKit.UIActivityViewController
import platform.UIKit.UIAdaptivePresentationControllerDelegateProtocol
import platform.UIKit.UIAlertAction
import platform.UIKit.UIAlertActionStyleDefault
import platform.UIKit.UIAlertController
import platform.UIKit.UIAlertControllerStyleAlert
import platform.UIKit.UIApplication
import platform.UIKit.UIBackgroundTaskInvalid
import platform.UIKit.UIDocumentPickerDelegateProtocol
import platform.UIKit.UIDocumentPickerViewController
import platform.UIKit.UIImage
import platform.UIKit.UIImagePickerController
import platform.UIKit.UIImagePickerControllerDelegateProtocol
import platform.UIKit.UIImagePickerControllerOriginalImage
import platform.UIKit.UIImagePickerControllerSourceType
import platform.UIKit.UIInterfaceOrientationLandscapeLeft
import platform.UIKit.UIInterfaceOrientationLandscapeRight
import platform.UIKit.UIInterfaceOrientationPortraitUpsideDown
import platform.UIKit.UINavigationControllerDelegateProtocol
import platform.UIKit.UIPresentationController
import platform.UIKit.UIViewController
import platform.UIKit.UIWindow
import platform.UIKit.UIWindowScene
import platform.UIKit.popoverPresentationController
import platform.UIKit.presentationController
import platform.UniformTypeIdentifiers.UTTypeData
import platform.UniformTypeIdentifiers.UTTypeJSON
import platform.UniformTypeIdentifiers.UTTypePlainText
import platform.darwin.NSObject

/** 라이브 액티비티와 위젯은 Swift로만 다룰 수 있어 Swift 쪽이 구현해 넘겨준다. */
interface Island {
    /** 펫이 마실을 나갔다. 앱을 나가면 잠금 화면과 다이내믹 아일랜드에 나타난다. */
    fun follow()
    fun comeHome()
    /** 위젯이 새로 적어 둔 그림을 읽게 한다. */
    fun refresh()
}

class IosDevice(private val island: Island) : Device {
    private val sounds = Sounds()
    private val tune = Tune()

    /** 마당에 나가 있는 펫. */
    var yard by mutableStateOf<Yard?>(null); private set
    /** 스스로 문으로 들어와 집에 돌아온 펫. */
    private var last: PetState? = null
    /** 펫이 스스로 집에 왔을 때와 알림을 거절당했을 때 화면 쪽에서 할 일. */
    var onHome: () -> Unit = {}
    var onNoNotices: () -> Unit = {}
    /** 로그인 창을 사용자가 닫았다. */
    var onSignInClosed: () -> Unit = {}
    /** 고른 언어로 화면을 다시 그린다. */
    var redraw: () -> Unit = {}

    override fun load(): PetState? = PetStore.load()
    override fun save(state: PetState?) = PetStore.later(state)
    override var apiKey: String?
        get() = Vault.read("key")
        set(value) = Vault.write("key", value)
    override var chatGptLink: String?
        get() = Vault.read("chatgpt")
        set(value) = Vault.write("chatgpt", value)

    // ---- 노래 ----

    private val mic = Mic()
    private val stage = Stage()
    override fun listen(heard: (FloatArray, Int) -> Unit, ready: (Ears) -> Unit) = mic.listen(heard, ready)
    override fun hush() = mic.hush()
    override fun perform(wav: ByteArray, aloud: Boolean) = stage.play(wav, aloud)
    override val songAt get() = stage.at
    override fun endSong() = stage.stop()

    // ---- 브라우저 ----

    private var signing = false
    private var session: ASWebAuthenticationSession? = null
    private var awake = UIBackgroundTaskInvalid
    private val anchor = object : NSObject(), ASWebAuthenticationPresentationContextProvidingProtocol {
        override fun presentationAnchorForWebAuthenticationSession(session: ASWebAuthenticationSession): ASPresentationAnchor = window()
    }

    override fun openPage(url: String): Boolean {
        val to = NSURL.URLWithString(url) ?: return false
        if (!signing) { val top = top() ?: return false; top.presentViewController(SFSafariViewController(uRL = to), true, null); return true }
        // 로그인은 사용자가 이미 로그인해 둔 Safari의 창에서 한다. 앱이 앞에 남아 있어 기기 안의 주소로 답을 받을 수 있다.
        val s = ASWebAuthenticationSession(uRL = to, callbackURLScheme = null) { _, _ -> onMain { if (session != null) { session = null; onSignInClosed() } } }
        s.presentationContextProvider = anchor
        session = s
        return s.start().also { if (!it) session = null }
    }

    override fun signingIn(on: Boolean) {
        signing = on
        val app = UIApplication.sharedApplication
        // 인증 코드를 보러 다른 앱에 잠깐 다녀와도 기다린다.
        if (on) awake = app.beginBackgroundTaskWithName("sign-in") { rest() } else { comeBack(); rest() }
    }

    private fun rest() {
        if (awake != UIBackgroundTaskInvalid) UIApplication.sharedApplication.endBackgroundTask(awake)
        awake = UIBackgroundTaskInvalid
    }

    override fun comeBack() { session.also { session = null }?.cancel() }

    // ---- 소리와 알림 ----

    override fun play(sound: Sfx, state: PetState) = sounds.play(sound, state)
    fun playOutside(sound: Sfx, state: PetState) = sounds.play(sound, state, 0.35f)
    override fun music(on: Boolean) = if (on) tune.start() else tune.stop()
    override fun setReminders(on: Boolean) = if (on) Notices.ask { if (!it) onNoNotices() } else Notices.clear()
    /** 돌아오는 때는 앱을 나갈 때 [Notices.plan]이 함께 셈한다. */
    override fun tripAlarm(at: Long?) = Unit

    /** 앱을 나갈 때 부른다. */
    fun leaving(pet: PetState?) {
        val app = UIApplication.sharedApplication
        var task = UIBackgroundTaskInvalid
        fun done() { if (task != UIBackgroundTaskInvalid) { app.endBackgroundTask(task); task = UIBackgroundTaskInvalid } }
        task = app.beginBackgroundTaskWithName("glance") { done() }
        val out = yard != null
        Notices.plan(pet)
        aside { Glances.write(pet, out); onMain { island.refresh(); done() } }
    }

    // ---- 공유와 파일 ----

    private fun window(): UIWindow {
        val scenes = UIApplication.sharedApplication.connectedScenes.filterIsInstance<UIWindowScene>()
        val all = scenes.flatMap { it.windows.filterIsInstance<UIWindow>() }
        return all.firstOrNull { it.isKeyWindow() } ?: all.first()
    }

    private fun top(): UIViewController? {
        var c = window().rootViewController ?: return null
        while (true) c = c.presentedViewController?.takeIf { !it.isBeingDismissed() } ?: return c
    }

    private fun show(c: UIViewController) {
        val from = top() ?: return
        // 아이패드에서는 어디에서 펼칠지 알려 줘야 한다.
        c.popoverPresentationController?.run {
            sourceView = from.view
            from.view.bounds.useContents { sourceRect = CGRectMake(size.width / 2, size.height * 0.6, 1.0, 1.0) }
        }
        from.presentViewController(c, true, null)
    }

    private fun tell(text: String) = show(UIAlertController.alertControllerWithTitle(null, text, UIAlertControllerStyleAlert).apply {
        addAction(UIAlertAction.actionWithTitle(tr("알겠어요"), UIAlertActionStyleDefault, null))
    })

    override fun share(pet: PetState, card: Postcard?) = send { sharePicture(pet, card) }
    override fun shareDrawing(pet: PetState, art: ImageBitmap) = send { sharePicture(pet, null, art) }

    private fun send(make: () -> ByteArray) = aside {
        val image = make().image()
        onMain { if (image != null) show(UIActivityViewController(listOf(image), null)) }
    }

    /** 창이 떠 있는 동안 붙들어 둔다. UIKit은 대리인을 붙들지 않는다. */
    private var clerk: NSObject? = null

    private inner class FileClerk(val chosen: (NSURL) -> Unit) : NSObject(), UIDocumentPickerDelegateProtocol {
        override fun documentPicker(controller: UIDocumentPickerViewController, didPickDocumentsAtURLs: List<*>) { clerk = null; (didPickDocumentsAtURLs.firstOrNull() as? NSURL)?.let(chosen) }
        override fun documentPickerWasCancelled(controller: UIDocumentPickerViewController) { clerk = null }
    }

    override fun savePet(done: (Boolean) -> Unit) = PetStore.then {
        // 저장이 끝난 파일을 읽어 옮긴다.
        val path = Files.temp + "/mongle-pet.json"
        val ok = PetStore.bytes()?.let { Files.write(path, it) } ?: false
        onMain {
            if (!ok) { done(false); return@onMain }
            val pick = UIDocumentPickerViewController(forExportingURLs = listOf(NSURL.fileURLWithPath(path)), asCopy = true)
            pick.delegate = FileClerk { Files.delete(path); done(true) }.also { clerk = it }
            show(pick)
        }
    }

    override fun openPet(done: (PetState?) -> Unit) {
        val pick = UIDocumentPickerViewController(forOpeningContentTypes = listOf(UTTypeJSON, UTTypePlainText, UTTypeData), asCopy = true)
        pick.delegate = FileClerk { url -> aside { val pet = NSData.dataWithContentsOfURL(url)?.toBytes()?.let(PetStore::read); onMain { done(pet) } } }.also { clerk = it }
        show(pick)
    }

    // ---- 사진 ----

    private inner class Camera(val done: (UIImage?) -> Unit) : NSObject(), UIImagePickerControllerDelegateProtocol, UINavigationControllerDelegateProtocol {
        override fun imagePickerController(picker: UIImagePickerController, didFinishPickingMediaWithInfo: Map<Any?, *>) = end(picker, didFinishPickingMediaWithInfo[UIImagePickerControllerOriginalImage] as? UIImage)
        override fun imagePickerControllerDidCancel(picker: UIImagePickerController) = end(picker, null)
        private fun end(picker: UIImagePickerController, image: UIImage?) { clerk = null; picker.dismissViewControllerAnimated(true) { done(image) } }
    }

    private inner class Album(val done: (PHPickerResult?) -> Unit) : NSObject(), PHPickerViewControllerDelegateProtocol, UIAdaptivePresentationControllerDelegateProtocol {
        override fun picker(picker: PHPickerViewController, didFinishPicking: List<*>) { clerk = null; picker.dismissViewControllerAnimated(true) { done(didFinishPicking.firstOrNull() as? PHPickerResult) } }
        // 아래로 쓸어내려 닫았을 때.
        override fun presentationControllerDidDismiss(presentationController: UIPresentationController) { clerk = null; done(null) }
    }

    override fun photo(camera: Boolean, done: (Photo?) -> Unit) {
        fun read(image: UIImage?) = aside {
            val p = image?.let(Snap::read)
            onMain { if (p == null) tell(tr("사진을 열 수 없어요.")); done(p) }
        }
        if (camera) {
            val source = UIImagePickerControllerSourceType.UIImagePickerControllerSourceTypeCamera
            if (!UIImagePickerController.isSourceTypeAvailable(source)) { tell(tr("카메라 앱을 열 수 없어요.")); done(null); return }
            val c = UIImagePickerController()
            c.sourceType = source
            c.delegate = Camera { if (it == null) done(null) else read(it) }.also { clerk = it }
            show(c)
            return
        }
        // 사진 고르는 창은 앱 밖에서 돌고 고른 한 장만 넘겨주므로 권한이 필요 없다.
        val c = PHPickerViewController(PHPickerConfiguration().apply { filter = PHPickerFilter.imagesFilter; selectionLimit = 1 })
        val album = Album { r ->
            if (r == null) done(null)
            else r.itemProvider.loadDataRepresentationForTypeIdentifier("public.image") { bytes, _ -> read(bytes?.let { UIImage.imageWithData(it) }) }
        }
        clerk = album
        c.delegate = album
        c.presentationController?.delegate = album
        show(c)
    }

    override fun jpeg(image: ImageBitmap) = Snap.jpeg(image)

    // ---- 마실 ----

    override val canPin get() = false
    override fun pinWidget() = Unit
    override val canRoam get() = true
    override fun askRoam() = Unit

    override fun roam(pet: PetState, from: Spot, out: () -> Unit) {
        last = null
        val y = Yard(pet, from, this)
        yard = y
        save(pet)
        out()
        aside { Glances.write(pet, true); onMain { if (yard === y) island.follow() } }
    }

    override fun roaming() = yard?.roam?.pet

    override fun callIn(to: Spot?, back: (PetState) -> Unit) {
        val y = yard ?: return
        y.callIn(to) { p -> yard = null; island.comeHome(); back(p) }
    }

    /** 펫이 문을 열고 스스로 집에 들어왔다. */
    fun cameIn(p: PetState) { last = p; yard = null; island.comeHome(); save(p); onHome() }

    override fun cameHome() = last.also { last = null }

    // ---- 기울기 ----

    private val sensor = CMMotionManager()
    private var gravityTo: ((Float, Float) -> Unit)? = null
    private var walker: ((Float, Float, Float) -> Unit)? = null

    /** Android와 같은 기준으로 바꾼다. 똑바로 세우면 y가 9.8, 왼쪽으로 기울이면 x가 양수다. */
    private fun listen() {
        if (gravityTo == null && walker == null) { sensor.stopDeviceMotionUpdates(); return }
        if (sensor.isDeviceMotionActive() || !sensor.isDeviceMotionAvailable()) return
        sensor.deviceMotionUpdateInterval = 1.0 / 50
        sensor.startDeviceMotionUpdatesToQueue(NSOperationQueue.mainQueue) { m, _ ->
            if (m == null) return@startDeviceMotionUpdatesToQueue
            val (ax, ay) = m.gravity.useContents { (-x * 9.81).toFloat() to (-y * 9.81).toFloat() }
            val jolt = m.userAcceleration.useContents { kotlin.math.sqrt(x * x + y * y + z * z) * 9.81 }.toFloat()
            val (sx, sy) = when (window().windowScene?.interfaceOrientation) {
                UIInterfaceOrientationLandscapeRight -> -ay to ax
                UIInterfaceOrientationPortraitUpsideDown -> -ax to -ay
                UIInterfaceOrientationLandscapeLeft -> ay to -ax
                else -> ax to ay
            }
            gravityTo?.invoke(sx, sy)
            walker?.invoke(sx, sy, jolt)
        }
    }

    override fun motion(on: Boolean, gravity: (Float, Float) -> Unit, fold: (Float) -> Unit) { gravityTo = gravity.takeIf { on }; listen() }
    fun feel(to: ((Float, Float, Float) -> Unit)?) { walker = to; listen() }

    // ---- 언어 ----

    private val notes get() = NSUserDefaults.standardUserDefaults
    /** 설정 앱에서 이 앱의 언어를 따로 골라도 같은 자리에 적힌다. */
    override val picked: Lang? get() = (notes.persistentDomainForName(NSBundle.mainBundle.bundleIdentifier!!)?.get("AppleLanguages") as? List<*>)?.firstOrNull()?.let { Lang.of(listOf(it as String)) }

    override fun pick(lang: Lang?) {
        if (lang == null) notes.removeObjectForKey("AppleLanguages") else notes.setObject(listOf(lang.tag), "AppleLanguages")
        redraw()
    }

    fun settle() { Words.lang = Lang.of(notes.stringArrayForKey("AppleLanguages").orEmpty().map { it as String }) }

    // ---- 신고와 안내 ----

    override val privacyPage get() = Config.PRIVACY_URL.ifBlank { null }?.let { if (Words.korean) it else it.replace("PRIVACY.md", "PRIVACY.en.md") }
    override val sourcePage get() = Config.SOURCE_URL.ifBlank { null }

    private val reports get() = Files.home + "/reports.jsonl"
    private val turn = Mutex()

    /** 먼저 적어 두고 보낸다. 못 보낸 것은 다음에 앱을 열 때 다시 보낸다. */
    override suspend fun report(text: String, reason: String): Boolean {
        val version = NSBundle.mainBundle.objectForInfoDictionaryKey("CFBundleShortVersionString") as? String
        val note = buildJsonObject { put("text", text); put("reason", reason); put("version", "$version iOS"); put("at", now()) }.toString()
        withContext(Io) { turn.withLock { Files.write(reports, (Files.read(reports) ?: ByteArray(0)) + "$note\n".encodeToByteArray()) } }
        return sendReports()
    }

    /** 밀린 신고를 모두 보냈으면 true. */
    suspend fun sendReports(): Boolean = withContext(Io) { turn.withLock {
        val waiting = Files.read(reports)?.decodeToString()?.lines()?.filter { it.isNotBlank() } ?: return@withLock true
        if (Config.REPORT_URL.isBlank()) return@withLock false
        val left = waiting.dropWhile { Reports.send(Config.REPORT_URL, it) }
        if (left.isEmpty()) Files.delete(reports) else Files.write(reports, left.joinToString("\n", postfix = "\n").encodeToByteArray())
        left.isEmpty()
    } }
}
