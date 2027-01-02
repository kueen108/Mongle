package com.kokomasoft.mongle.platform

import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.content.res.Configuration
import android.graphics.PixelFormat
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.hardware.display.DisplayManager
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.provider.Settings
import android.util.DisplayMetrics
import android.util.Log
import android.view.Choreographer
import android.view.Display
import android.view.Gravity
import android.view.MotionEvent
import android.view.Surface
import android.view.View
import android.view.WindowInsets
import android.view.WindowManager
import android.view.WindowManager.LayoutParams
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.createFontFamilyResolver
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.kokomasoft.mongle.R
import com.kokomasoft.mongle.core.Korean
import com.kokomasoft.mongle.core.Lang
import com.kokomasoft.mongle.core.PetState
import com.kokomasoft.mongle.core.Words
import com.kokomasoft.mongle.core.tr
import com.kokomasoft.mongle.ui.Pal
import com.kokomasoft.mongle.ui.Roam
import com.kokomasoft.mongle.ui.Sfx
import com.kokomasoft.mongle.ui.Spot
import com.kokomasoft.mongle.ui.drawRoamer
import com.kokomasoft.mongle.ui.drawStageLayer
import com.kokomasoft.mongle.ui.drawToy
import java.time.LocalTime
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * 홈 화면으로 나온 펫. 규칙은 [Roam]에 있고 여기서는 창과 센서만 다룬다.
 *
 * 아래 앱을 가리지 않도록 창을 셋으로 나눈다. 펫과 장난감은 제 크기만큼만 터치를 받고,
 * 그림과 말풍선을 그리는 큰 창은 메뉴나 크레용을 쓸 때만 터치를 받는다.
 */
class RoamService : Service(), Roam.Host {
    private lateinit var windows: WindowManager
    private lateinit var sounds: Sounds
    private var roam: Roam? = null
    private val main = Handler(Looper.getMainLooper())
    private var density = 1f

    private lateinit var stage: Pane
    private lateinit var toy: Pane
    private lateinit var body: Pane
    private lateinit var pal: Pane
    private lateinit var ruler: Pane
    private var added = false

    private var screenOn = true
    private var covered = false
    private var keyboard = 0
    private var looping = false
    private var last = 0L
    private var playing = false
    private var quietMode = false
    private var onOut: (() -> Unit)? = null

    val pet: PetState? get() = roam?.pet

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val ask = pending.also { pending = null }
        val state = ask?.pet ?: roam?.pet ?: PetStore(this).load()
        // 메모리가 모자라 꺼졌다가 되살아날 때는 앞으로 나올 수 없다고 막힐 수 있다. 그러면 펫은 집에 있는 것으로 한다.
        try {
            ServiceCompat.startForeground(this, NOTE, note(state?.name ?: getString(R.string.app_name)), if (Build.VERSION.SDK_INT >= 34) ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE else 0)
        } catch (e: IllegalStateException) {
            Log.w("RoamService", "홈 화면에 다시 나오지 못함", e)
            stopSelf()
            return START_NOT_STICKY
        }
        when {
            state == null || !Settings.canDrawOverlays(this) -> stopSelf()
            intent?.action == HOME -> roam?.leave() ?: stopSelf()
            roam == null -> open(state, ask)
        }
        return START_STICKY
    }

    private fun note(name: String): android.app.Notification {
        getSystemService(NotificationManager::class.java).createNotificationChannel(NotificationChannel("roam", tr("홈 화면 마실"), NotificationManager.IMPORTANCE_LOW))
        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val home = PendingIntent.getService(this, 1, Intent(this, RoamService::class.java).setAction(HOME), PendingIntent.FLAG_IMMUTABLE)
        return NotificationCompat.Builder(this, "roam").setSmallIcon(R.drawable.ic_stat_pet).setColor(0xFFE77B8E.toInt())
            .setContentTitle(tr("{0} 홈 화면에서 놀고 있어요", Korean.i(name))).setContentText(tr("눌러서 앱을 열면 방으로 돌아와요."))
            .setContentIntent(open).addAction(0, tr("집으로 보내기"), home).setOngoing(true).setShowWhen(false).build()
    }

    // ---- 창 ----

    private fun open(state: PetState, ask: Ask?) {
        val display = displays.getDisplay(Display.DEFAULT_DISPLAY)
        val ui = if (Build.VERSION.SDK_INT >= 31) createWindowContext(display, LayoutParams.TYPE_APPLICATION_OVERLAY, null)
        else if (Build.VERSION.SDK_INT == 30) createDisplayContext(display).createWindowContext(LayoutParams.TYPE_APPLICATION_OVERLAY, null)
        else this
        windows = ui.getSystemService(WindowManager::class.java)
        density = resources.displayMetrics.density
        sounds = Sounds(this)
        val r = Roam(state, this)
        roam = r
        live = this
        val text = TextMeasurer(createFontFamilyResolver(ui), Density(1f), LayoutDirection.Ltr, 24)
        val fonts = HashMap<Lang, FontFamily>()
        stage = Pane(ui, LayoutParams.MATCH_PARENT) { drawStageLayer(r, text, fonts.getOrPut(Words.lang) { FontFamily(Font(fontFile(Words.lang))) }) }
        toy = Pane(ui, 1) { drawToy(r) }
        body = Pane(ui, (Roam.BODY * density).roundToInt()) { drawRoamer(r) }
        pal = Pane(ui, (Pal.BOX * density).roundToInt()) { r.pal?.draw(this) }
        ruler = Pane(ui, 1) {}
        measure()
        r.pal?.let { pal.contentDescription = it.sprite.buddy.name }
        r.enter(ask?.from?.let { Spot(it.x / density, it.y / density, it.unit / density) })
        body.contentDescription = tr("{0}. 톡 치면 대답하고, 길게 누르면 메뉴가 열려요.", state.name)
        touches(r)
        rule()
        place()
        for (p in listOf(ruler, stage, toy, body, pal)) windows.addView(p, p.at)
        added = true
        onOut = ask?.out
        listen()
        PetStore.later(this, state)
        run()
        main.postDelayed(::minute, 60_000)
        main.postDelayed(::hear, 1_500)
    }

    /** 화면 좌표(dp)로 그리는 창 하나. */
    @SuppressLint("ViewConstructor")
    private inner class Pane(context: Context, side: Int, private val paint: DrawScope.() -> Unit) : View(context) {
        val at = LayoutParams(side, side, LayoutParams.TYPE_APPLICATION_OVERLAY, BASE, PixelFormat.TRANSLUCENT).apply {
            gravity = Gravity.TOP or Gravity.LEFT
            if (Build.VERSION.SDK_INT >= 30) { layoutInDisplayCutoutMode = LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS; fitInsetsTypes = 0 }
            else if (Build.VERSION.SDK_INT >= 28) layoutInDisplayCutoutMode = LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }
        private val scope = CanvasDrawScope()

        override fun onDraw(canvas: android.graphics.Canvas) {
            scope.draw(Density(1f), LayoutDirection.Ltr, Canvas(canvas), Size(width.toFloat(), height.toFloat())) {
                withTransform({ translate(-at.x.toFloat(), -at.y.toFloat()); scale(this@RoamService.density, this@RoamService.density, Offset.Zero) }) { paint() }
            }
        }

        fun put(x: Int = at.x, y: Int = at.y, side: Int = at.width, touch: Boolean, shown: Boolean) {
            val flags = if (touch) BASE else BASE or LayoutParams.FLAG_NOT_TOUCHABLE
            // Android 12부터 터치를 흘려보내는 창은 이만큼 비쳐야 아래 앱이 눌린다.
            val alpha = if (touch || Build.VERSION.SDK_INT < 31) 1f else 0.8f
            if (at.x != x || at.y != y || at.width != side || at.flags != flags || at.alpha != alpha) {
                at.x = x; at.y = y; at.width = side; at.height = side; at.flags = flags; at.alpha = alpha
                if (added) windows.updateViewLayout(this, at)
            }
            val v = if (shown) VISIBLE else INVISIBLE
            if (visibility != v) visibility = v
            if (shown) invalidate()
        }
    }

    private fun place() {
        val r = roam ?: return
        val shown = !covered
        val half = Roam.BODY / 2
        fun px(v: Float) = (v * density).roundToInt()
        body.put(px(r.x - half), px(r.y - half), px(Roam.BODY), touch = !r.drawing, shown = shown && !r.bodyHidden)
        val p = r.pal
        if (p != null && !r.palHidden) pal.put(px(p.x - Pal.BOX / 2), px(p.y - Pal.BOX / 2), px(Pal.BOX), touch = !r.stageTouch, shown = shown) else if (pal.visibility == View.VISIBLE) pal.put(touch = false, shown = false)
        val t = r.toy
        if (t != null) { val m = t.r * 1.5f; toy.put(px(t.x - m), px(t.y - m), px(m * 2), touch = !r.stageTouch, shown = shown) } else if (toy.visibility == View.VISIBLE) toy.put(touch = false, shown = false)
        stage.put(touch = r.stageTouch, shown = shown && r.stageShown)
    }

    /** 보이지 않는 가느다란 창으로 키보드 높이와 전체 화면 여부를 잰다. */
    private fun rule() {
        ruler.at.apply {
            width = 1; height = LayoutParams.MATCH_PARENT
            flags = LayoutParams.FLAG_NOT_FOCUSABLE or LayoutParams.FLAG_NOT_TOUCHABLE or LayoutParams.FLAG_ALT_FOCUSABLE_IM or LayoutParams.FLAG_LAYOUT_IN_SCREEN
            @Suppress("DEPRECATION") run { softInputMode = LayoutParams.SOFT_INPUT_ADJUST_RESIZE }
            alpha = 0f
        }
        if (Build.VERSION.SDK_INT < 30) return
        ruler.setOnApplyWindowInsetsListener { _, i ->
            val up = i.getInsets(WindowInsets.Type.ime()).bottom
            if (up != keyboard) { keyboard = up; measure(); roam?.keyboard(up > 0) }
            fullScreen = !i.isVisible(WindowInsets.Type.statusBars())
            cover()
            i
        }
    }
    private var fullScreen = false
    /** 폰을 가로로 눕혔다. 거의 정사각형인 펼친 화면은 여기 들지 않는다. */
    private var wide = false
    private val displays by lazy { getSystemService(DisplayManager::class.java) }

    /** 화면이 바뀌는 동안에는 크기와 여백이 따로따로 바뀌므로, 알림을 받고 나서도 몇 번 더 잰다. */
    private val refit = object : DisplayManager.DisplayListener {
        override fun onDisplayAdded(id: Int) = Unit
        override fun onDisplayRemoved(id: Int) = Unit
        override fun onDisplayChanged(id: Int) { if (id == Display.DEFAULT_DISPLAY) remeasure() }
    }
    private val again = Runnable { remeasureNow() }

    private fun remeasure() {
        main.removeCallbacks(again)
        remeasureNow()
        for (wait in longArrayOf(150, 500, 1_200)) main.postDelayed(again, wait)
    }

    private fun remeasureNow() { if (added) { measure(); place() } }

    private fun measure() {
        val r = roam ?: return
        // 접히는 폰은 접고 펼 때 화면이 통째로 바뀐다. 창이나 서비스가 기억하는 크기는 늦게 따라오므로 디스플레이에 직접 묻는다.
        val m = DisplayMetrics().also { @Suppress("DEPRECATION") displays.getDisplay(Display.DEFAULT_DISPLAY)?.getRealMetrics(it) }
        val w = m.widthPixels; val h = m.heightPixels
        if (w <= 0 || h <= 0) return
        density = m.density
        val bar = if (Build.VERSION.SDK_INT >= 30) windows.currentWindowMetrics.windowInsets.getInsetsIgnoringVisibility(WindowInsets.Type.navigationBars()).bottom else (24 * density).toInt()
        wide = w > h * 1.4f && h / density < 600f
        r.world(w / density, h / density, 0f, 0f, w / density, (h - maxOf(bar, keyboard)) / density)
        cover()
    }

    /** 영상이나 게임을 볼 때는 비켜 준다. */
    private fun cover() {
        val now = fullScreen || wide
        if (now == covered) return
        covered = now
        if (!added) return
        place()
        if (!covered) run()
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        remeasure()
    }

    // ---- 움직임 ----

    private fun run() {
        if (looping || !screenOn || covered) return
        looping = true
        last = 0L
        Choreographer.getInstance().postFrameCallback(::frame)
    }

    private fun frame(now: Long) {
        val r = roam
        if (r == null || !screenOn || covered) { looping = false; return }
        var dt = if (last == 0L) 0.016f else ((now - last) / 1e9f).coerceAtMost(0.1f)
        last = now
        while (dt > 0f) { r.step(minOf(dt, 0.03f)); dt -= 0.03f }
        if (roam == null) { looping = false; return }
        place()
        onOut?.let { out -> onOut = null; main.postDelayed(out, 60) }
        // 가만히 있을 때는 1초에 열다섯 번만 그린다.
        if (r.calm) main.postDelayed({ Choreographer.getInstance().postFrameCallback(::frame) }, 50) else Choreographer.getInstance().postFrameCallback(::frame)
    }

    private fun minute() {
        val r = roam ?: return
        r.tick()
        if (LocalTime.now().hour < 6) r.night()
        main.postDelayed(::minute, 60_000)
    }

    private fun hear() {
        val r = roam ?: return
        val audio = getSystemService(AudioManager::class.java)
        // 방금 낸 내 소리도 음악으로 잡히므로, 조용해진 뒤에만 새로 판단한다.
        if (SystemClock.uptimeMillis() - sounds.playedAt > 2_500) playing = audio.isMusicActive
        quietMode = audio.ringerMode != AudioManager.RINGER_MODE_NORMAL || playing
        if (screenOn) r.music(playing)
        // 화면이 바뀐 것을 알려 주지 않는 폰에서도 곧 제자리를 찾는다.
        remeasureNow()
        main.postDelayed(::hear, 2_000)
    }

    // ---- 손가락 ----

    @SuppressLint("ClickableViewAccessibility")
    private fun touches(r: Roam) {
        var downX = 0f; var downY = 0f; var moved = false; var pressed = false
        val slop = 9f
        val hold = Runnable { if (!moved) { pressed = true; r.press(); place() } }
        body.setOnTouchListener { _, e ->
            val x = e.rawX / density; val y = e.rawY / density
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> { downX = x; downY = y; moved = false; pressed = false; r.grab(x, y); main.postDelayed(hold, 420) }
                MotionEvent.ACTION_MOVE -> {
                    if (!moved && hypot(x - downX, y - downY) > slop) { moved = true; main.removeCallbacks(hold) }
                    if (moved && !pressed) r.drag(x, y)
                }
                MotionEvent.ACTION_UP -> { main.removeCallbacks(hold); if (moved) r.release() else if (!pressed) r.tap() }
                MotionEvent.ACTION_CANCEL -> { main.removeCallbacks(hold); r.release() }
            }
            true
        }
        var toyMoved = false
        toy.setOnTouchListener { _, e ->
            val x = e.rawX / density; val y = e.rawY / density
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> { downX = x; downY = y; toyMoved = false }
                MotionEvent.ACTION_MOVE -> { if (hypot(x - downX, y - downY) > slop) toyMoved = true; if (toyMoved) r.toyDrag(x, y) }
                MotionEvent.ACTION_UP -> if (toyMoved) r.toyRelease() else r.toyTap()
                MotionEvent.ACTION_CANCEL -> r.toyRelease()
            }
            true
        }
        var palMoved = false
        pal.setOnTouchListener { _, e ->
            val x = e.rawX / density; val y = e.rawY / density
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> { downX = x; downY = y; palMoved = false }
                MotionEvent.ACTION_MOVE -> { if (hypot(x - downX, y - downY) > slop) palMoved = true; if (palMoved) r.palDrag(x, y) }
                MotionEvent.ACTION_UP -> if (palMoved) r.palRelease() else r.palTap()
                MotionEvent.ACTION_CANCEL -> r.palRelease()
            }
            true
        }
        stage.setOnTouchListener { _, e ->
            val x = e.rawX / density; val y = e.rawY / density
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> r.stageDown(x, y)
                MotionEvent.ACTION_MOVE -> { for (i in 0 until e.historySize) r.stageMove(e.getHistoricalX(i) / density, e.getHistoricalY(i) / density); r.stageMove(x, y) }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> r.stageUp()
            }
            true
        }
    }

    // ---- 폰에서 일어나는 일 ----

    private val events = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            val r = roam ?: return
            when (intent.action) {
                Intent.ACTION_SCREEN_OFF -> { screenOn = false; feelTilt(false) }
                Intent.ACTION_SCREEN_ON -> { screenOn = true; remeasure(); feelTilt(true); run() }
                Intent.ACTION_POWER_CONNECTED -> r.power(true)
                Intent.ACTION_POWER_DISCONNECTED -> r.power(false)
                Intent.ACTION_BATTERY_LOW -> r.lowBattery()
            }
        }
    }

    private val tilt = object : SensorEventListener {
        private var candidate = 0 to 1
        private var since = 0L
        private var jolts = 0
        private var joltAt = 0L

        override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

        override fun onSensorChanged(e: SensorEvent) {
            val r = roam ?: return
            val t = SystemClock.elapsedRealtime()
            val (ax, ay, az) = e.values
            if (abs(sqrt(ax * ax + ay * ay + az * az) - SensorManager.GRAVITY_EARTH) > 14f) {
                jolts = if (t - joltAt < 500) jolts + 1 else 1
                joltAt = t
                if (jolts >= 4) { jolts = 0; r.shaken() }
                return
            }
            val (sx, sy) = when (turn()) {
                Surface.ROTATION_90 -> -ay to ax
                Surface.ROTATION_180 -> -ax to -ay
                Surface.ROTATION_270 -> ay to -ax
                else -> ax to ay
            }
            r.lean(-sx, sy)
            val way = when {
                r.pet.settings.tilt.not() -> 0 to 1
                abs(sy) > 5f && abs(sy) > abs(sx) * 1.5f -> 0 to if (sy > 0) 1 else -1
                abs(sx) > 6f && abs(sx) > abs(sy) * 1.5f -> (if (sx < 0) 1 else -1) to 0
                else -> return // 눕혀 놓은 폰은 지금 바닥을 그대로 둔다.
            }
            if (way != candidate) { candidate = way; since = t }
            if (t - since > 300) r.gravity(way.first.toFloat(), way.second.toFloat())
        }
    }

    @Suppress("DEPRECATION")
    private fun turn() = windows.defaultDisplay.rotation

    private fun feelTilt(on: Boolean) {
        val m = getSystemService(SensorManager::class.java)
        if (!on) m.unregisterListener(tilt)
        else m.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)?.let { m.registerListener(tilt, it, SensorManager.SENSOR_DELAY_UI) }
    }

    private fun listen() {
        val f = IntentFilter().apply { for (a in listOf(Intent.ACTION_SCREEN_OFF, Intent.ACTION_SCREEN_ON, Intent.ACTION_POWER_CONNECTED, Intent.ACTION_POWER_DISCONNECTED, Intent.ACTION_BATTERY_LOW)) addAction(a) }
        ContextCompat.registerReceiver(this, events, f, ContextCompat.RECEIVER_NOT_EXPORTED)
        screenOn = getSystemService(PowerManager::class.java).isInteractive
        feelTilt(true)
        displays.registerDisplayListener(refit, main)
    }

    // ---- 드나들기 ----

    fun callIn(to: Spot?, back: (PetState) -> Unit) {
        val r = roam ?: return
        fun home() {
            val p = r.pet
            back(p)
            // 방 안의 펫이 그려진 다음에 걷어야 깜빡이지 않는다.
            main.postDelayed({ last(p); lastState = null }, 50)
        }
        if (to == null || covered) { home(); return }
        r.goInside(Spot(to.x / density, to.y / density, to.unit / density), ::home)
        run()
    }

    private fun last(p: PetState) {
        lastState = p
        close()
        stopSelf()
    }

    private fun close() {
        roam ?: return
        roam = null
        live = null
        main.removeCallbacksAndMessages(null)
        feelTilt(false)
        displays.unregisterDisplayListener(refit)
        unregisterReceiver(events)
        for (p in listOf(ruler, stage, toy, body, pal)) windows.removeViewImmediate(p)
        added = false
        sounds.release()
    }

    override fun onDestroy() {
        roam?.let { lastState = it.pet }
        close()
        super.onDestroy()
    }

    override fun save(p: PetState) = PetStore.later(this, p)
    override fun sound(s: Sfx, p: PetState) = sounds.play(s, p, if (quietMode) 0f else 0.35f)
    override fun now() = System.currentTimeMillis()
    override fun gone() { roam?.pet?.let { p -> main.post { last(p); PetStore.later(this, p) } } }

    class Ask(val pet: PetState, val from: Spot, val out: () -> Unit)

    companion object {
        private const val NOTE = 4
        private const val HOME = "home"
        private const val BASE = LayoutParams.FLAG_NOT_FOCUSABLE or LayoutParams.FLAG_LAYOUT_IN_SCREEN or LayoutParams.FLAG_LAYOUT_NO_LIMITS or LayoutParams.FLAG_HARDWARE_ACCELERATED
        private var pending: Ask? = null
        private var lastState: PetState? = null

        /** 지금 밖에 나가 있는 펫. 화면 스레드에서만 다룬다. */
        @Volatile var live: RoamService? = null; private set

        fun start(context: Context, pet: PetState, from: Spot, out: () -> Unit) {
            pending = Ask(pet, from, out)
            ContextCompat.startForegroundService(context, Intent(context, RoamService::class.java))
        }

        fun takeLast(): PetState? = lastState.also { lastState = null }
    }
}
