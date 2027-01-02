package com.kokomasoft.mongle.ui

import com.kokomasoft.mongle.ai.LocalBrain
import com.kokomasoft.mongle.art.Eyes
import com.kokomasoft.mongle.art.Mouth
import com.kokomasoft.mongle.art.PetPose
import com.kokomasoft.mongle.art.petShape
import com.kokomasoft.mongle.core.Accessory
import com.kokomasoft.mongle.core.Act
import com.kokomasoft.mongle.core.Doodle
import com.kokomasoft.mongle.core.DoodleReader
import com.kokomasoft.mongle.core.Food
import com.kokomasoft.mongle.core.Korean
import com.kokomasoft.mongle.core.Mood
import com.kokomasoft.mongle.core.PetEngine
import com.kokomasoft.mongle.core.PetState
import com.kokomasoft.mongle.core.Pt
import com.kokomasoft.mongle.core.Settings
import com.kokomasoft.mongle.core.Slot
import com.kokomasoft.mongle.core.tr
import com.kokomasoft.mongle.port.YARD
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sign
import kotlin.math.sin
import kotlin.random.Random

/** 펫이 서 있는 자리. (x, y)는 발바닥, unit은 펫 좌표 1의 길이. */
data class Spot(val x: Float, val y: Float, val unit: Float)

/**
 * 홈 화면으로 나온 펫의 세계. 길이는 dp, 원점은 화면 왼쪽 위.
 * 화면의 네 변이 바닥과 벽과 천장이고, 중력은 폰을 기울인 쪽을 따라간다.
 * Android를 모르므로 창을 띄우는 일은 RoamService가 맡는다.
 */
class Roam(start: PetState, private val host: Host, private val random: Random = Random.Default) {
    interface Host {
        fun save(p: PetState)
        fun sound(s: Sfx, p: PetState)
        fun now(): Long
        /** 펫이 집으로 들어가 화면에서 사라졌다. */
        fun gone()
    }

    enum class Mode { FREE, STAND, STUCK, PERCH, ROLL, HELD, LEAP, RIDE, FLOAT, BOXED, PEEK, SHOW }
    /** 세게 던졌을 때 벌어지는 일. 같은 일이 두 번 이어지지 않는다. */
    enum class Fling(val weight: Int) {
        /** 처음 닿은 벽에 철썩 붙는다. */
        STICK(3),
        /** 당구공처럼 사방에 튕기다가 힘이 빠지면 떨어진다. */
        BILLIARD(3),
        /** 몇 번 튕긴 다음 벽에 붙는다. */
        BANK(3),
        /** 벽을 딛고 웅크렸다가 공중제비를 돌아 맞은편 바닥에 선다. 벽에 붙는 일과 헷갈리지 않게 납작해지지 않는다. */
        KICK(2),
        /** 바닥에 떨어져 데굴데굴 구른다. */
        ROLL(2),
    }
    enum class Item(private val ko: String) {
        SEA("바다"), PUFF("커져라"), NIGHT("별밤"), CRAYON("크레용"), SNACK("간식"), HIDE("숨기"), HOME("집으로");

        val label get() = tr(ko)
    }
    enum class ToyKind { BALL, BALLOON, BOX, RICE, SNACK, STAR }

    class Toy(val kind: ToyKind, var x: Float, var y: Float, val r: Float, val color: Int, val food: Food? = null) {
        var vx = 0f; var vy = 0f; var spin = 0f; var age = 0f; var held = false; var life = 30f
        /** 처음 나타날 때 뿅 커진다. */
        val grow get() = min(1f, age / 0.25f).let { it * (1.6f - 0.6f * it) }
    }
    class Line(val points: List<Pt>, val color: Int) { var fade = -1f; val alpha get() = if (fade < 0f) 1f else (1f - fade).coerceIn(0f, 1f) }
    class Glint(var x: Float, var y: Float, var vx: Float, var vy: Float, val size: Float) { var age = 0f }

    /** 앱에서 튀어나오거나, 앱으로 돌아가거나, 유리창에 뽀뽀할 때 크게 그리는 펫. */
    class Big(val from: Spot, val to: Spot, val tilt: Float, val goIn: Float, val hold: Float, val goOut: Float, val arc: Float, val kiss: Boolean, val end: () -> Unit) {
        var t = 0f; var printed = false
        val done get() = t >= goIn + hold + goOut
        val p get() = when {
            t < goIn -> smooth(t / goIn)
            t < goIn + hold -> 1f
            else -> 1f - smooth(((t - goIn - hold) / max(goOut, 0.01f)).coerceIn(0f, 1f))
        }
        val spot get() = Spot(from.x + (to.x - from.x) * p, from.y + (to.y - from.y) * p - arc * 4f * p * (1f - p), from.unit * (to.unit / from.unit).pow(p))
        private fun smooth(v: Float) = v * v * (3f - 2f * v)
    }

    var pet = start; private set
    val anim = PetAnimator(random).apply { roaming = true }
    private val brain = LocalBrain(random)

    var width = 400f; private set
    var height = 800f; private set
    private var left = 0f; private var top = 0f; private var right = 400f; private var bottom = 800f
    /** 폰을 기울인 쪽. 기본은 화면 아래. */
    var downX = 0f; private set
    var downY = 1f; private set

    var mode = Mode.FREE; private set
    var x = 200f; private set
    var y = 300f; private set
    var angle = 0f; private set
    private var vx = 0f; private var vy = 0f
    private var thrown = false
    /** 이번에 던져서 벌어지는 일과 남은 튕기기. */
    var fling: Fling? = null; private set
    var bounces = 0; private set
    private var lastFling: Fling? = null
    private var flung = 0f
    private var spin = 0f
    private var stuckX = 0f; private var stuckY = 0f; private var stuckFor = 0f
    private var flat = 0f
    private var fingerX = 0f; private var fingerY = 0f; private var gripX = 0f; private var gripY = 0f
    private var shakes = 0; private var shakeAge = 0f; private var lastWay = 0f
    private var goal: Float? = null
    private var rest = 1.2f
    private var leap: Leap? = null
    private var rideAt = 0f; private var rideV = 0f; private var rideSide = 1f; private var turned = 0f
    private var peekX = 0f
    private var quiet = 40f
    private var taps = 0; private var tapAge = 9f
    private var hinted = false
    /** 처음 나왔을 때 "꾹 누르면 메뉴가 열린다"를 손가락 그림으로 보여 준다. 아래 앱을 막지 않고, 눌러 보거나 [GUIDE]초가 지나면 사라진다. */
    private var teaching = false
    var guideAge = 0f; private set
    val guide get() = teaching && bubble == null && !stageTouch && !leaving && mode == Mode.STAND
    private var untouched = 0f
    private var eatingToy: ToyKind? = null
    private var afterEat = 0f
    private var music = false; private var beat = 0f
    var dizzy = 0f; private set

    /** 따라 나온 그림 친구. 스케치북에서 가장 늦게 부른 친구가 온다. */
    val pal: Pal? = start.buddies.lastOrNull { it.out }?.let { Pal(it, random) }
    val palHidden get() = pal?.out != true || drawing || show != null || menu && big != null || big?.kiss == false || shrink <= 0f

    var big: Big? = null; private set
    /** What the pet is doing with the whole screen, if anything. */
    var show: Show? = null; private set
    /** Where gravity really points on the screen, as a unit vector. Unlike [downX] and [downY] it turns smoothly. */
    var leanX = 0f; private set
    var leanY = 1f; private set
    internal val floor get() = bottom
    internal val days get() = pet.ageDays(host.now())
    var toy: Toy? = null; private set
    var line: Line? = null; private set
    var stroke: List<Pt>? = null; private set
    val glints = ArrayList<Glint>()
    /** 유리창에 남은 뽀뽀 자국. 1에서 0으로 옅어진다. */
    var print = 0f; private set
    var door: Pt? = null; private set
    var doorT = 0f; private set
    private var leaving = false
    var shrink = 1f; private set
    var menu = false; private set
    var drawing = false; private set
    private var drawAge = 0f
    var bubble: String? = null; private set
    var bubbleAge = 0f; private set
    private var bubbleFor = 0f

    private class Leap(val x0: Float, val y0: Float, val x1: Float, val y1: Float, val a1: Float, val seconds: Float, val high: Float, val a0: Float = 0f, val flip: Float = 0f, val end: () -> Unit) { var t = 0f }

    val scale: Float get() = if (pet.stage == com.kokomasoft.mongle.core.Stage.ADULT) 0.50f else 0.56f
    /** 몸통 가운데에서 발바닥까지. */
    val half: Float get() = petShape(pet.stage).height * scale / 2f
    /** 몸통 가운데에서 옆구리까지. */
    internal val side: Float get() = petShape(pet.stage).halfWidth * scale
    val footX get() = x - sin(rad(angle)) * half * (1f - flat * 0.4f)
    val footY get() = y + cos(rad(angle)) * half * (1f - flat * 0.4f)
    private val rightX get() = downY
    private val rightY get() = -downX
    private val floorAngle get() = deg(atan2(-downX, downY))
    private fun rad(d: Float) = d * PI.toFloat() / 180f
    private fun deg(r: Float) = r * 180f / PI.toFloat()

    /** 크게 그리는 동안에는 작은 창의 펫을 숨긴다. */
    val bodyHidden get() = big != null || show != null || mode == Mode.BOXED && toy?.kind == ToyKind.BOX
    /** 화면 전체를 덮는 창이 필요한지. */
    val stageShown get() = stageTouch || guide || bubble != null || line != null || glints.isNotEmpty() || print > 0f || door != null || toy?.kind == ToyKind.BALLOON
    /** 이때만 화면의 터치를 받는다. 나머지는 아래 앱으로 그대로 지나간다. */
    val stageTouch get() = menu || drawing || big != null || show != null
    /** 가만히 있을 때는 천천히 그려서 배터리를 아낀다. */
    val calm get() = !stageTouch && !guide && toy == null && line == null && glints.isEmpty() && door == null && (mode == Mode.STAND && proud <= 0f && abs(vx) + abs(vy) < 4f || mode == Mode.PEEK) && anim.eating == null && pal?.still != false

    init { sync() }

    fun world(w: Float, h: Float, l: Float, t: Float, r: Float, b: Float) {
        val across = w / width; val down = h / height
        val folded = abs(w - width) > 1f || abs(h - height) > 1f
        width = w; height = h; left = l; top = t; right = r; bottom = b
        if (folded) refit(across, down)
        x = x.coerceIn(l, r); y = y.coerceIn(t, b)
    }

    /** 접거나 펼치거나 돌려서 화면 크기가 바뀌었다. 화면에서 차지하던 자리의 비율을 지켜 옮기고, 옛 화면에 맞춰 둔 목적지는 버린다. */
    private fun refit(across: Float, down: Float) {
        x *= across; y *= down
        toy?.let { it.x = (it.x * across).coerceIn(left + it.r, right - it.r); it.y = (it.y * down).coerceIn(top + it.r, bottom - it.r) }
        goal = null; line = null; stroke = null; menu = false; print = 0f; glints.clear()
        show = null
        when (mode) {
            Mode.PEEK -> { peekX = if (peekX > width / across / 2) right + half * 0.25f else left - half * 0.25f; x = peekX }
            Mode.LEAP, Mode.RIDE, Mode.STUCK, Mode.PERCH, Mode.ROLL, Mode.SHOW -> { leap = null; mode = Mode.FREE; calmDown(); vx = 0f; vy = 0f }
            else -> Unit
        }
        big?.let { if (it.kiss) { big = null; it.end() } }
        // 문 앞까지 가던 길이면 새 바닥에 문을 다시 놓는다. 이미 들어갔으면 그대로 닫힌다.
        if (door != null && doorT < 190f) { placeDoor(); doorT = 0f; shrink = 1f }
    }

    /** 앱 화면에 서 있던 자리에서 그대로 튀어나온다. */
    fun enter(from: Spot?) {
        val taught = pet.settings.menuTaught
        // 그림을 그려 본 보호자는 메뉴를 이미 안다. 못 보고 지나쳤을 수 있으니 두 번째 마실까지는 알려 준다.
        hinted = pet.doodles.isNotEmpty() || taught >= 2
        teaching = !hinted
        guideAge = 0f
        if (from == null) { x = width / 2; y = top + half + 10f; return }
        x = from.x; y = (from.y - half - 90f).coerceIn(top + half, bottom - half)
        big = Big(from, Spot(x, y + half, scale), 0f, 0.6f, 0f, 0f, 70f, false) {
            mode = Mode.FREE; vy = -260f
            say(if (hinted) listOf(tr("바깥이다!"), tr("바깥 공기 좋다!"), tr("여기 넓다!")).random(random) else tr("바깥이다! 나를 꾹 눌러 봐!"), if (hinted) 5f else 2.4f)
            sound(Sfx.CHIRP)
        }
        sound(Sfx.GROW)
        change(PetEngine.run { pet.log(if (YARD) tr("마당으로 마실을 나갔다") else tr("홈 화면으로 마실을 나갔다")) })
    }

    /** 앱이 열리면 방 안의 제자리로 날아간다. */
    fun goInside(to: Spot, end: () -> Unit) {
        drop()
        val here = Spot(x, y + half, scale)
        big = Big(here, to, angle, 0.5f, 0f, 0f, 60f, false, end)
        sound(Sfx.POP)
    }

    /** 문을 열고 집으로 들어간다. */
    fun leave() {
        if (leaving) return
        drop()
        leaving = true
        wakeUp()
        placeDoor()
        doorT = 0f
        say(tr("나 먼저 집에 가 있을게!"), 2f)
    }

    private fun placeDoor() {
        val way = if (dot(x, y) < (span().first + span().second) / 2) 1f else -1f
        val along = (dot(x, y) + way * 86f).coerceIn(span().first + 40f, span().second - 40f)
        val ground = edge(downX, downY) + x * downX + y * downY
        door = Pt(rightX * along + downX * ground, rightY * along + downY * ground)
    }

    // ---- 폰에서 일어나는 일 ----

    /** The raw pull on the phone, in screen directions. A phone lying flat keeps the last one. */
    fun lean(ax: Float, ay: Float) {
        val g = hypot(ax, ay)
        if (!pet.settings.tilt) { leanX = downX; leanY = downY } else if (g > 2.5f) { leanX = ax / g; leanY = ay / g }
    }

    fun gravity(dx: Float, dy: Float) {
        if (dx == downX && dy == downY || big != null || leaving) return
        downX = dx; downY = dy
        goal = null
        if (mode == Mode.STAND || mode == Mode.PEEK) { mode = Mode.FREE; calmDown(); anim.bump(-1.5f); if (dy < 0f && !pet.sleeping) say(tr("으악, 천장으로 떨어진다!"), 2.5f) }
    }

    fun shaken() {
        show?.let { it.shake(); return }
        if (big != null || leaving || dizzy > 1f || mode == Mode.BOXED) return
        drop()
        mode = Mode.FREE
        vx += (random.nextFloat() - 0.5f) * 900f - downX * 600f
        vy += (random.nextFloat() - 0.5f) * 300f - downY * 600f
        wakeUp()
        dizzy = 3.6f
        say(tr("어질어질… 지진이야?"), 3f)
        sound(Sfx.OUCH)
    }

    fun power(plugged: Boolean) {
        if (pet.sleeping || big != null) return
        if (plugged) { burst(Spark.STAR, 7); anim.feel(Mood.EXCITED, 4f); anim.act(Act.HOP); say(tr("찌릿찌릿! 전기 맛있다!"), 3.5f); sound(Sfx.COIN) }
        else say(tr("배터리 배불러!"), 2.5f)
    }

    fun lowBattery() { if (!pet.sleeping && big == null) { anim.feel(Mood.SAD, 5f); say(tr("폰이 배고프대. 밥 좀 꽂아 줘…"), 5f) } }

    fun music(on: Boolean) {
        if (on == music) return
        music = on
        if (on && !pet.sleeping && big == null) { say(tr("오, 이 노래 좋다!"), 3f); anim.feel(Mood.HAPPY, 4f) }
    }

    fun keyboard(up: Boolean) { if (up && mode == Mode.STAND && !pet.sleeping && random.nextInt(3) == 0) say(listOf(tr("누구한테 써?"), tr("키보드 폭신해!"), tr("나도 칠래! ㅁㄴㅇㄹ")).random(random), 2.5f) }

    /** 한밤중에 오래 가만히 두면 스스로 잔다. */
    fun night() { if (untouched > 240f && mode == Mode.STAND && !pet.sleeping) (PetEngine.sleep(pet) as? PetEngine.Result.Ok)?.let { change(it.state); say(tr("먼저 잘게… 너도 일찍 자…"), 5f) } }

    fun tick() = change(PetEngine.tick(pet, host.now()))

    // ---- 펫을 만질 때 ----

    fun grab(fx: Float, fy: Float) {
        if (big != null || leaving) return
        fingerX = fx; fingerY = fy; gripX = x - fx; gripY = y - fy
        untouched = 0f
    }

    fun drag(fx: Float, fy: Float) {
        if (big != null || leaving) return
        if (mode != Mode.HELD) {
            if (mode == Mode.BOXED) { toy = null; burst(Spark.STAR, 4) }
            drop()
            mode = Mode.HELD
            shakes = 0
            sound(Sfx.POP)
        }
        fingerX = fx; fingerY = fy
    }

    fun release() {
        if (mode != Mode.HELD) return
        mode = Mode.FREE
        val speed = hypot(vx, vy)
        val k = min(1f, 2600f / max(1f, speed))
        vx *= k; vy *= k
        thrown = speed > 900f
        if (thrown) { sound(Sfx.CHIRP); launch() }
    }

    fun tap() {
        if (big != null || leaving) return
        untouched = 0f
        if (menu) { menu = false; return }
        when (mode) {
            Mode.PEEK -> { mode = Mode.FREE; vx = (width / 2 - x).sign * 260f; vy = -300f; say(tr("까꿍!"), 2f); sound(Sfx.CHIRP); return }
            Mode.STUCK -> { stuckFor = 0f; return }
            Mode.FLOAT -> { popBalloon(); return }
            else -> Unit
        }
        if (pet.sleeping) { say(tr("음냐… 5분만…"), 2f); anim.poke(); return }
        taps = if (tapAge < 0.7f) taps + 1 else 1
        tapAge = 0f
        anim.poke()
        sound(Sfx.POP)
        change(PetEngine.stroke(pet, host.now()))
        if (taps >= 3 && mode == Mode.STAND) { taps = 0; kiss() }
    }

    fun press() {
        if (big != null || leaving) return
        if (mode == Mode.HELD) release()
        menu = true
        hinted = true
        teaching = false
        if (pet.settings.menuTaught != Settings.KNOWN) change(pet.copy(settings = pet.settings.copy(menuTaught = Settings.KNOWN)))
        bubble = null
        goal = null
        sound(Sfx.POP)
    }

    private fun kiss() {
        bubble = null
        val u = min(width, height * 0.6f) / 175f
        big = Big(Spot(footX, footY, scale), Spot(width / 2, height * 0.5f + petShape(pet.stage).height * u * 0.46f, u), angle, 0.4f, 1.0f, 0.45f, 0f, true) { mode = Mode.FREE; say(listOf(tr("히히. 자국 남았다!"), tr("좋아해!"), tr("유리창 차가워!")).random(random), 3f) }
        sound(Sfx.CHIRP)
    }

    // ---- 화면 전체를 덮는 창의 터치 ----

    /** 메뉴 단추의 가운데 자리. */
    fun menuSpot(i: Item): Pt {
        val step = min(82f, (width - 24f) / MENU_WIDE)
        val cx = x.coerceIn(step * MENU_WIDE / 2 + 6f, width - step * MENU_WIDE / 2 - 6f)
        val row = i.ordinal / MENU_WIDE; val rows = (Item.entries.size - 1) / MENU_WIDE
        val inRow = min(MENU_WIDE, Item.entries.size - row * MENU_WIDE)
        val cy = if (y - half - 96f - rows * MENU_ROW > top + 40f) y - half - 84f - (rows - row) * MENU_ROW else y + half + 84f + row * MENU_ROW
        return Pt(cx + (i.ordinal % MENU_WIDE - (inRow - 1) / 2f) * step, cy)
    }
    val closeSpot get() = Pt(width / 2, if (show != null) bottom - 44f else 240f)

    fun stageDown(px: Float, py: Float) {
        if (big != null) return
        show?.let { if (hypot(closeSpot.x - px, closeSpot.y - py) < 38f) { it.finish(); sound(Sfx.POP) } else it.press(px, py); return }
        if (menu) {
            val hit = Item.entries.firstOrNull { val s = menuSpot(it); hypot(s.x - px, s.y - py) < 42f }
            menu = false
            hit?.let(::choose)
        } else if (drawing) {
            if (hypot(closeSpot.x - px, closeSpot.y - py) < 40f) { drawing = false; stroke = null; sound(Sfx.POP) }
            else { stroke = listOf(Pt(px, py)); drawAge = 0f }
        }
    }

    fun stageMove(px: Float, py: Float) {
        show?.let { it.slide(px, py); return }
        val s = stroke ?: return
        if (hypot(s.last().x - px, s.last().y - py) > 3f) stroke = s + Pt(px, py)
    }

    fun stageUp() {
        show?.let { it.lift(); return }
        val s = stroke ?: return
        stroke = null
        val d = DoodleReader.read(s, 44f) ?: run { say(tr("조금만 더 크게 그려 줘!"), 2.5f); return }
        drawing = false
        make(d, s)
    }

    private fun choose(i: Item) {
        sound(Sfx.POP)
        when (i) {
            Item.HOME -> leave()
            Item.HIDE -> hide()
            Item.SEA -> put(::Sea)
            Item.PUFF -> put(::Puff)
            Item.NIGHT -> put(::Night)
            Item.CRAYON -> if (awake()) { drop(); if (mode != Mode.STAND) mode = Mode.FREE; line = null; toy = null; drawing = true; drawAge = 0f }
            Item.SNACK -> if (awake()) {
                val f = pet.favorite.takeIf { pet.favoriteFound && it.price <= pet.coins } ?: Food.entries.filter { it.price <= pet.coins }.random(random)
                when ((PetEngine.feed(pet, f) as? PetEngine.Result.No)?.why) {
                    null -> { drop(); toy = Toy(ToyKind.SNACK, clear(x), y, 20f, 0, f).also(::above); say(tr("간식이다!"), 1.6f) }
                    PetEngine.Refusal.FULL -> { say(tr("배가 빵빵해. 더는 못 먹어…"), 2.5f); anim.refuse() }
                    else -> say(tr("지금은 못 먹어…"), 2.5f)
                }
            }
        }
    }

    private fun awake(): Boolean { if (pet.sleeping) say(tr("쿨… 음냐… 내일 놀자…"), 2.5f); return !pet.sleeping }

    private fun put(make: (Roam, Random) -> Show) {
        if (!awake()) return
        drop()
        toy = null; line = null; bubble = null; dizzy = 0f
        mode = Mode.SHOW; vx = 0f; vy = 0f
        show = make(this, random)
    }

    private fun stepShow(s: Show, dt: Float) {
        s.step(dt)
        x = s.x; y = s.y; angle = s.angle
        if (!s.over) return
        show = null
        mode = Mode.FREE; calmDown(); vx = s.vx; vy = s.vy; rest = 1.5f
        s.after()
    }

    private fun hide() {
        drop()
        mode = Mode.PEEK
        goal = null
        peekX = if (x < width / 2) left - half * 0.25f else right + half * 0.25f
        say(tr("없다고 해 줘. 톡 치면 나올게!"), 2.2f)
    }

    // ---- 크레용 ----

    private fun make(d: Doodle, s: List<Pt>) {
        val first = d !in pet.doodles
        change(PetEngine.doodled(pet, d))
        val color = random.nextInt(4)
        val cx = (s.minOf { it.x } + s.maxOf { it.x }) / 2
        val cy = (s.minOf { it.y } + s.maxOf { it.y }) / 2
        val size = max(s.maxOf { it.x } - s.minOf { it.x }, s.maxOf { it.y } - s.minOf { it.y }) / 2
        sound(if (first) Sfx.GROW else Sfx.COIN)
        repeat(10) { glints += Glint(cx, cy, (random.nextFloat() - 0.5f) * 420f, (random.nextFloat() - 0.7f) * 420f, 7f + random.nextFloat() * 7f) }
        if (first) say(tr("{0} {1} 됐다! 코인 {2}개!", Korean.i(d.label), Korean.i(d.becomes), PetEngine.DOODLE_GIFT), 3.5f)
        when (d) {
            Doodle.LINE -> slide(s, color)
            Doodle.CIRCLE -> toy = Toy(ToyKind.BALL, cx, cy, size.coerceIn(20f, 40f), color)
            Doodle.HEART -> {
                val r = size.coerceIn(30f, 44f)
                toy = Toy(ToyKind.BALLOON, cx, cy, r, color)
                jump(cx + downX * (r + 34f + half), cy + downY * (r + 34f + half), floorAngle) { mode = Mode.FLOAT; sound(Sfx.CHIRP) }
            }
            Doodle.SQUARE -> toy = Toy(ToyKind.BOX, cx, cy, 46f, color)
            Doodle.STAR -> { toy = Toy(ToyKind.STAR, cx, cy, size.coerceIn(26f, 50f), color); anim.feel(Mood.EXCITED, 6f) }
            Doodle.TRIANGLE -> toy = Toy(ToyKind.RICE, cx, cy, 24f, color, Food.ONIGIRI)
        }
    }

    private fun slide(s: List<Pt>, color: Int) {
        val even = DoodleReader.resample(s, false, (DoodleReader.length(s) / 9f).toInt().coerceIn(6, 400))
        var p = even.indices.map { i -> val near = even.subList(max(0, i - 2), min(even.size, i + 3)); Pt(near.map { it.x }.average().toFloat(), near.map { it.y }.average().toFloat()) }
        fun deep(q: Pt) = q.x * downX + q.y * downY
        // 높은 쪽 끝에서 탄다. 높이가 비슷하면 가까운 쪽 끝에서.
        val rise = deep(p.last()) - deep(p.first())
        val flip = if (abs(rise) > 24f) rise < 0 else hypot(p.last().x - x, p.last().y - y) < hypot(p.first().x - x, p.first().y - y)
        if (flip) p = p.reversed()
        val l = Line(p, color)
        line = l
        val (tx, ty) = tangent(p, 0f)
        rideSide = if (ty * downX - tx * downY <= 0f) 1f else -1f
        rideAt = 0f; rideV = 120f; turned = 0f
        val nx = ty * rideSide; val ny = -tx * rideSide
        jump(p.first().x + nx * half, p.first().y + ny * half, deg(atan2(nx, -ny))) { mode = Mode.RIDE; if (l !== line) mode = Mode.FREE }
    }

    private fun tangent(p: List<Pt>, at: Float): Pt {
        val step = DoodleReader.length(p) / (p.size - 1)
        val i = (at / step).toInt().coerceIn(0, p.size - 2)
        val a = p[max(0, i - 1)]; val b = p[min(p.size - 1, i + 2)]
        val d = max(0.01f, hypot(b.x - a.x, b.y - a.y))
        return Pt((b.x - a.x) / d, (b.y - a.y) / d)
    }

    private fun jump(tx: Float, ty: Float, a: Float, end: () -> Unit) {
        goal = null
        mode = Mode.LEAP
        anim.bump(-2.4f)
        leap = Leap(x, y, tx, ty, a, 0.5f + hypot(tx - x, ty - y) / 2400f, 70f, end = end)
    }

    private fun popBalloon() {
        val t = toy
        if (t?.kind == ToyKind.BALLOON) { repeat(9) { glints += Glint(t.x, t.y, (random.nextFloat() - 0.5f) * 500f, (random.nextFloat() - 0.5f) * 500f, 9f) }; toy = null; sound(Sfx.OUCH) }
        if (mode == Mode.FLOAT) { mode = Mode.FREE; calmDown(); say(tr("앗!"), 1.2f) }
    }

    // ---- 장난감을 만질 때 ----

    fun toyDrag(px: Float, py: Float) { toy?.takeIf { it.kind == ToyKind.BALL || it.kind == ToyKind.BOX && mode != Mode.BOXED }?.let { it.held = true; fingerX = px; fingerY = py } }
    fun toyRelease() { toy?.let { it.held = false } }
    fun toyTap() {
        when (toy?.kind) {
            ToyKind.BALLOON -> popBalloon()
            ToyKind.BOX -> if (mode == Mode.BOXED) unbox()
            ToyKind.BALL -> toy?.let { it.vx -= downX * 700f; it.vy -= downY * 700f; sound(Sfx.POP) }
            else -> Unit
        }
    }

    private fun unbox() {
        val t = toy ?: return
        toy = null
        x = t.x - downX * 20f; y = t.y - downY * 20f
        mode = Mode.FREE; calmDown()
        vx = -downX * 820f; vy = -downY * 820f
        repeat(8) { glints += Glint(t.x, t.y, (random.nextFloat() - 0.5f) * 460f, (random.nextFloat() - 0.8f) * 460f, 8f) }
        say(tr("짜잔! 놀랐지?"), 2.5f)
        anim.feel(Mood.EXCITED, 3f)
        sound(Sfx.GROW)
    }

    // ---- 매 프레임 ----

    private fun stepPal(p: Pal, dt: Float) {
        val (lo, hi) = span()
        val ground = when { downX > 0 -> right; downX < 0 -> left; downY > 0 -> bottom; else -> top }
        val mid = (lo + hi) / 2
        // 바닥 위의 점 = 바닥 방향으로 mid만큼 + 바닥 변의 자리.
        val bx = if (downX != 0f) ground else rightX * mid; val by = if (downY != 0f) ground else rightY * mid
        p.floor(bx, by, rightX, rightY, -downX, -downY, hi - lo)
        if (!p.out && big == null && mode == Mode.STAND) p.appear((dot(x, y) - mid + if (dot(x, y) < mid) 80f else -80f).coerceIn(lo - mid + 40f, hi - mid - 40f))
        p.shrink = shrink
        val hat = if (pet.worn[com.kokomasoft.mongle.core.Slot.HAT] != null) 10f else 0f
        p.step(dt, dot(x, y) - mid, side, if (mode == Mode.STAND && big == null) (petShape(pet.stage).height - 6f + hat) * scale else null, pet.sleeping, door?.let { dot(it.x, it.y) - mid })
        if (p.sprite.thud) { p.sprite.thud = false; if (mode == Mode.STAND && abs(p.x - x) < 110f && !pet.sleeping) anim.bump(0.8f) }
        if (p.sprite.landedOnHead) { p.sprite.landedOnHead = false; anim.bump(2f); burst(Spark.HEART, 2); sound(Sfx.POP) }
    }

    fun palDrag(px: Float, py: Float) { if (big == null && !leaving) pal?.let { if (it.sprite.mode != Sprite.Mode.HELD) sound(Sfx.POP); it.drag(px, py) } }
    fun palRelease() { pal?.release() }
    fun palTap() {
        if (big != null || leaving) return
        pal?.tap(); sound(Sfx.POP)
        if (mode == Mode.STAND && !pet.sleeping && bubble == null && random.nextInt(3) == 0) say(tr("{0}! 같이 놀자!", pal!!.sprite.buddy.name), 2.5f)
    }

    fun step(dtRaw: Float) {
        val dt = dtRaw.coerceIn(0f, 0.034f)
        anim.step(dt)
        tapAge += dt; untouched += dt; quiet -= dt
        dizzy = max(0f, dizzy - dt)
        proud = if (mode == Mode.STAND) max(0f, proud - dt) else 0f
        print = max(0f, print - dt / 3.5f)
        if (bubble != null) { bubbleAge += dt; if (bubbleAge > bubbleFor) bubble = null }
        if (drawing && stroke == null) { drawAge += dt; if (drawAge > 20f) drawing = false }
        line?.let { if (it.fade >= 0f) { it.fade += dt / 1.1f; if (it.fade >= 1f) line = null } else if (mode != Mode.RIDE && mode != Mode.LEAP) it.fade = 0f }
        glints.forEach { it.age += dt; it.vy += downY * 700f * dt; it.vx += downX * 700f * dt; it.x += it.vx * dt; it.y += it.vy * dt }
        glints.removeAll { it.age > 1.1f }
        if (guide) {
            if (guideAge == 0f) change(pet.copy(settings = pet.settings.copy(menuTaught = pet.settings.menuTaught + 1)))
            guideAge += dt; quiet = max(quiet, 12f)
            if (guideAge > GUIDE) teaching = false
        }
        flat = ease(flat, if (mode == Mode.STUCK) 1f else 0f, 16f, dt)

        pal?.let { stepPal(it, dt) }
        big?.let { b ->
            b.t += dt
            if (b.kiss && !b.printed && b.t > b.goIn + 0.12f) { b.printed = true; print = 1f; anim.bump(3f); sound(Sfx.POP) }
            if (b.done) { big = null; x = b.spot.x; y = b.spot.y - half; angle = 0f; vx = 0f; vy = 0f; b.end() }
            return
        }
        show?.let { stepShow(it, dt); return }
        toy?.let { stepToy(it, dt) }
        if (afterEat > 0f) { afterEat -= dt; if (afterEat <= 0f) ate() }
        when (mode) {
            Mode.FREE -> free(dt)
            Mode.STAND -> stand(dt)
            Mode.STUCK -> stuck(dt)
            Mode.PERCH -> perch(dt)
            Mode.ROLL -> roll(dt)
            Mode.HELD -> held(dt)
            Mode.LEAP -> leap?.let { l ->
                l.t = min(1f, l.t + dt / l.seconds)
                val up = l.high * 4f * l.t * (1f - l.t)
                x = l.x0 + (l.x1 - l.x0) * l.t - downX * up; y = l.y0 + (l.y1 - l.y0) * l.t - downY * up
                // 공중제비는 내려서기 조금 전에 다 돌아 발부터 닿는다.
                angle = if (l.flip != 0f) (l.a0 + l.flip * min(1f, l.t / 0.9f) + 900f) % 360f - 180f else turnTo(angle, l.a1, 9f, dt)
                if (door != null) shrink = 1f - 0.7f * l.t
                if (l.t >= 1f) { leap = null; vx = 0f; vy = 0f; l.end() }
            }
            Mode.RIDE -> ride(dt)
            Mode.FLOAT -> {
                val t = toy
                if (t?.kind != ToyKind.BALLOON) mode = Mode.FREE
                else {
                    val sway = sin(t.age * 2.2f)
                    x = ease(x, t.x + downX * (t.r + 34f + half) - rightX * sway * 9f, 9f, dt); y = ease(y, t.y + downY * (t.r + 34f + half) - rightY * sway * 9f, 9f, dt)
                    angle = turnTo(angle, floorAngle + sway * 9f, 8f, dt)
                }
            }
            Mode.SHOW -> mode = Mode.FREE
            Mode.BOXED -> toy?.let { x = it.x; y = it.y } ?: run { mode = Mode.FREE }
            Mode.PEEK -> {
                x = ease(x, peekX, 7f, dt)
                angle = turnTo(angle, if (peekX < width / 2) 24f else -24f, 8f, dt)
                y = min(y, bottom - half); if (y < bottom - half) y = min(bottom - half, y + 900f * dt)
            }
        }
        door?.let { stepDoor(it, dt) }
    }

    private fun launch() {
        val f = generateSequence { Fling.entries.flatMap { k -> List(k.weight) { k } }.random(random) }.first { it != lastFling }
        fling = f; lastFling = f; flung = 0f
        bounces = when (f) { Fling.STICK -> 0; Fling.BILLIARD -> 5 + random.nextInt(4); Fling.BANK -> 2 + random.nextInt(3); Fling.KICK -> 0; Fling.ROLL -> 0 }
        spin = when (f) { Fling.BILLIARD, Fling.BANK -> 620f; Fling.ROLL -> 0f; else -> 200f } * (vx * rightX + vy * rightY).let { if (it < 0f) -1f else 1f }
        // 튕겨 다니려면 처음부터 기운이 넘쳐야 한다.
        if (f == Fling.BILLIARD || f == Fling.BANK) boost(1_700f)
    }

    private fun boost(least: Float) { val v = hypot(vx, vy); if (v in 1f..least) { vx *= least / v; vy *= least / v } }

    /** 던져서 벌어지던 일을 끝낸다. */
    private fun calmDown() { thrown = false; fling = null; bounces = 0; spin = 0f }

    private fun splat(nx: Float, ny: Float) {
        mode = Mode.STUCK; stuckX = nx; stuckY = ny; vx = 0f; vy = 0f; spin = 0f
        stuckFor = 1.5f
        sound(Sfx.OUCH); anim.bump(3.2f)
        when {
            fling == Fling.BANK -> say(listOf(tr("통, 통… 철썩!"), tr("계산대로야!"), tr("여기가 내 자리!")).random(random), 1.8f)
            else -> say(listOf(tr("철썩!"), tr("찰싹! 모찌라서 붙어!"), tr("꾸엑!")).random(random), 1.6f)
        }
    }

    /** 당구공처럼 벽에서 튕긴다. 바닥도 벽으로 친다. */
    private fun carom(nx: Float, ny: Float, into: Float) {
        bounces--
        vx -= nx * into * 1.94f; vy -= ny * into * 1.94f
        // 같은 두 벽 사이만 오가지 않게 살짝 비튼다.
        val bend = (random.nextFloat() - 0.5f) * 420f
        vx += ny * bend; vy += nx * bend
        boost(1_250f)
        spin = -spin * 0.9f
        anim.bump(2.2f); sound(Sfx.POP)
        repeat(3) { glints += Glint(x + nx * half, y + ny * half, -nx * 160f + (random.nextFloat() - 0.5f) * 260f, -ny * 160f + (random.nextFloat() - 0.5f) * 260f, 5f + random.nextFloat() * 5f) }
        if (fling == Fling.BILLIARD && bounces <= 0) { calmDown(); vx *= 0.45f; vy *= 0.45f; dizzy = max(dizzy, 2f); say(listOf(tr("띠용… 세상이 돌아…"), tr("나 공 아니야! 근데 재밌다!"), tr("몇 번 튕겼게?")).random(random), 2.4f) }
    }

    private fun free(dt: Float) {
        val f = fling
        if (f != null) { flung += dt; if (flung > 6f) calmDown() }
        val caroming = f == Fling.BILLIARD || f == Fling.BANK
        // 튕기는 동안에는 덜 가라앉아 화면을 넓게 돌아다닌다.
        val pull = if (caroming) 0.25f else 1f
        vx += downX * GRAVITY * pull * dt; vy += downY * GRAVITY * pull * dt
        x += vx * dt; y += vy * dt
        if (spin != 0f && fling != null) angle = (angle + spin * dt + 540f) % 360f - 180f else angle = turnTo(angle, floorAngle, if (thrown) 5f else 10f, dt)
        for ((nx, ny) in SIDES) {
            val gap = edge(nx, ny) - if (nx * downX + ny * downY == 0f) side else half
            if (gap >= 0f) continue
            x += nx * gap; y += ny * gap
            val into = vx * nx + vy * ny
            if (into <= 0f) continue
            val floor = nx == downX && ny == downY
            when (fling) {
                Fling.BILLIARD -> { carom(nx, ny, into); return }
                Fling.BANK -> if (bounces > 0 || floor) { carom(nx, ny, into); return } else { splat(nx, ny); return }
                Fling.KICK -> if (!floor && nx * downX + ny * downY != 0f) {
                    // 천장에서는 찰 데가 없으니 옆벽으로 튕겨 간다.
                    val way = if (vx * rightX + vy * rightY < 0f) -1f else 1f
                    vx = rightX * way * 1_200f + downX * 200f; vy = rightY * way * 1_200f + downY * 200f
                    anim.bump(1.8f); sound(Sfx.POP); return
                } else if (!floor && into > 250f) { land(nx, ny); return }
                Fling.STICK -> if (!floor && into > 700f) { splat(nx, ny); return }
                Fling.ROLL -> if (floor && into < 640f) {
                    val along = vx * rightX + vy * rightY
                    startRoll(if (along < 0f) -1f else 1f, abs(along)); return
                }
                null -> Unit
            }
            if (floor) {
                anim.bump((into / 420f).coerceIn(0.4f, 4.2f))
                if (into > 640f) { vx -= nx * into * 1.34f; vy -= ny * into * 1.34f; sound(Sfx.POP); if (into > 2300f) dizzy = max(dizzy, 1.6f) }
                else { vx -= nx * into; vy -= ny * into; mode = Mode.STAND; calmDown(); if (goal != null) { vx = 0f; vy = 0f } }
            } else { vx -= nx * into * 1.5f; vy -= ny * into * 1.5f; anim.bump(1.4f); goal = null }
        }
    }

    /** 벽을 딛고 힘을 모으는 정도. 0에서 1. */
    private var coil = 0f
    /** 멋지게 내려선 뒤 뽐내는 시간. */
    private var proud = 0f

    private fun land(nx: Float, ny: Float) {
        mode = Mode.PERCH; stuckX = nx; stuckY = ny; vx = 0f; vy = 0f; spin = 0f; coil = 0f
        sound(Sfx.POP)
        say(tr("하나, 둘…"), 0.75f)
    }

    /** 두 발로 벽을 딛고 버티며 웅크린다. 미끄러지지 않고, 힘이 다 모이면 뛰어오른다. */
    private fun perch(dt: Float) {
        coil = min(1f, coil + dt / PERCH)
        angle = turnTo(angle, deg(atan2(-stuckX, stuckY)), 30f, dt)
        val gap = edge(stuckX, stuckY) - half
        x += stuckX * gap; y += stuckY * gap
        if (coil < 1f) return
        val way = if (stuckX * rightX + stuckY * rightY > 0f) -1f else 1f
        val (lo, hi) = span()
        // 넓게 펼친 화면에서는 끝까지 가지 않고 적당한 데 내려선다.
        val along = (dot(x, y) + way * min((hi - lo) * 0.72f, 460f)).coerceIn(lo + side + 8f, max(lo + side + 8f, hi - side - 8f))
        val deep = edge(downX, downY) - half + x * downX + y * downY
        val a0 = deg(atan2(-stuckX, stuckY))
        val turn = ((floorAngle - a0) % 360f + 540f) % 360f - 180f
        goal = null; mode = Mode.LEAP; bubble = null
        anim.bump(-4f); sound(Sfx.CHIRP)
        repeat(6) { glints += Glint(footX, footY, -stuckX * (80f + random.nextFloat() * 240f), (random.nextFloat() - 0.5f) * 360f, 6f + random.nextFloat() * 6f) }
        leap = Leap(x, y, rightX * along + downX * deep, rightY * along + downY * deep, floorAngle, 0.85f, 130f, a0, turn + way * 360f) {
            mode = Mode.STAND; calmDown(); proud = 1.7f; rest = 2.2f
            anim.bump(3.4f); anim.feel(Mood.EXCITED, 2.5f); burst(Spark.STAR, 6); sound(Sfx.COIN)
            say(listOf(tr("짜잔! 벽 차기!"), tr("착지 성공! 봤지?"), tr("닌자 몽글!")).random(random), 2f)
        }
    }

    private var rollV = 0f

    private fun startRoll(way: Float, speed: Float) {
        mode = Mode.ROLL; vx = 0f; vy = 0f
        rollV = way * speed.coerceIn(700f, 1_300f)
        anim.bump(1.6f)
        say(listOf(tr("데굴데굴~"), tr("구른다아아!")).random(random), 1.6f)
    }

    /** 바닥을 구르다 벽에 닿으면 되돌아 구르고, 느려지면 일어난다. */
    private fun roll(dt: Float) {
        val gap = edge(downX, downY) - half
        if (gap > 5f) { mode = Mode.FREE; calmDown(); vx = rightX * rollV; vy = rightY * rollV; return }
        rollV *= exp(-0.75f * dt)
        x += downX * gap + rightX * rollV * dt; y += downY * gap + rightY * rollV * dt
        val (lo, hi) = span()
        val at = dot(x, y); val to = at.coerceIn(lo + half, max(lo + half, hi - half))
        if (at != to) { x += rightX * (to - at); y += rightY * (to - at); rollV *= -0.75f; anim.bump(1.6f); sound(Sfx.POP) }
        angle = (angle + deg(rollV / half) * dt + 540f) % 360f - 180f
        // 거의 멈췄고 발이 아래로 왔을 때 일어난다.
        val lean = ((angle - floorAngle) % 360f + 540f) % 360f - 180f
        if (abs(rollV) < 170f && abs(lean) < 40f || abs(rollV) < 40f) {
            mode = Mode.STAND; calmDown(); vx = 0f; vy = 0f; dizzy = max(dizzy, 1.6f); anim.bump(1.4f)
        }
    }

    private fun stand(dt: Float) {
        val gap = edge(downX, downY) - half
        if (gap > 5f) { mode = Mode.FREE; return }
        if (gap < -3f) {
            // 키보드가 올라오면 그 위로 폴짝 올라탄다.
            x += downX * gap; y += downY * gap; vx = -downX * 300f; vy = -downY * 300f; mode = Mode.FREE; return
        }
        x += downX * gap; y += downY * gap
        val slow = exp(-9f * dt); vx *= slow; vy *= slow
        x += vx * dt; y += vy * dt
        val (lo, hi) = span()
        val at = dot(x, y).coerceIn(lo + side, max(lo + side, hi - side))
        x += rightX * (at - dot(x, y)); y += rightY * (at - dot(x, y))
        angle = turnTo(angle, floorAngle, 14f, dt)
        if (pet.sleeping || menu || drawing || guide || dizzy > 0f || anim.eating != null) return
        if (music) { beat -= dt; if (beat <= 0f) { beat = 1.36f; anim.act(if (random.nextInt(4) == 0) Act.HOP else Act.WIGGLE); burst(Spark.NOTE, 1) } }
        val t = toy
        if (t != null && !t.held && !leaving) chase(t)
        rest -= dt
        val g = goal
        if (g != null) {
            if (rest > 0f) return
            val d = g - at
            if (abs(d) < 12f) { goal = null; rest = 1.5f + random.nextFloat() * 4f; return }
            val go = d.sign * min(abs(d), 46f) / HOP_AIR
            vx = rightX * go - downX * HOP; vy = rightY * go - downY * HOP
            anim.lookAt(d.sign, 0f); anim.bump(-1.6f)
            mode = Mode.FREE
            rest = 0.05f
            return
        }
        if (rest > 0f || leaving || t != null) return
        rest = 2.5f + random.nextFloat() * 5f
        idle(at)
    }

    private fun idle(at: Float) {
        val tired = pet.mood == Mood.SLEEPY
        if (quiet <= 0f && bubble == null) {
            quiet = 100f + random.nextFloat() * 80f
            // 다른 사람이 화면을 볼 수 있으므로 기억하는 이야기는 밖에서 꺼내지 않는다.
            val r = when (pet.mood) {
                Mood.SAD, Mood.SULKY -> if (pet.fullness < 20f) tr("배에서 꼬르륵…") to Act.NONE else tr("나랑 놀아 줘…") to Act.NONE
                else -> pet.lines.outside.firstOrNull()?.let { line ->
                    change(pet.copy(lines = pet.lines.copy(outside = pet.lines.outside.drop(1))))
                    line to Act.WIGGLE
                } ?: brain.smallTalk(pet.copy(memories = emptyList())).let { it.say to it.act }
            }
            anim.act(r.second); say(r.first, 4.5f)
            return
        }
        when (random.nextInt(if (tired) 4 else 10)) {
            0 -> anim.yawn()
            1 -> anim.act(Act.WIGGLE)
            2 -> { anim.lookAt(0f, -1f); anim.act(Act.WAVE) }
            3 -> anim.act(Act.NOD)
            4 -> { vx = -downX * 640f; vy = -downY * 640f; mode = Mode.FREE; anim.bump(-2.5f) }
            else -> { val (lo, hi) = span(); goal = (at + (random.nextFloat() - 0.5f) * 320f).coerceIn(lo + side, max(lo + side, hi - side)) }
        }
    }

    private fun chase(t: Toy) {
        val d = dot(t.x, t.y) - dot(x, y)
        val high = -((t.x - x) * downX + (t.y - y) * downY)
        anim.lookAt(d / 80f, -high / 120f)
        val near = hypot(t.x - x, t.y - y)
        when (t.kind) {
            ToyKind.BALL -> {
                goal = dot(t.x, t.y)
                if (near < half + t.r + 8f) {
                    goal = null
                    val away = if (d == 0f) 1f else d.sign
                    val way = if (random.nextInt(5) == 0) -away else away
                    t.vx = rightX * way * (180f + random.nextFloat() * 260f) - downX * (620f + random.nextFloat() * 380f)
                    t.vy = rightY * way * (180f + random.nextFloat() * 260f) - downY * (620f + random.nextFloat() * 380f)
                    vx = -downX * 260f; vy = -downY * 260f; mode = Mode.FREE
                    anim.bump(2f); anim.feel(Mood.EXCITED, 2f); sound(Sfx.POP)
                    rest = 0.3f
                }
            }
            ToyKind.RICE, ToyKind.SNACK -> {
                goal = dot(t.x, t.y)
                if (near < half + t.r + 10f) {
                    goal = null
                    val f = t.food!!
                    eatingToy = t.kind
                    if (t.kind == ToyKind.SNACK) (PetEngine.feed(pet, f) as? PetEngine.Result.Ok)?.let { change(it.state) }
                    toy = null
                    anim.eat(f); sound(Sfx.MUNCH); afterEat = 2.5f; rest = 3.5f
                }
            }
            ToyKind.BOX -> if (t.age > 0.9f && hypot(t.vx, t.vy) < 20f) {
                goal = null
                jump(t.x, t.y, floorAngle) { if (toy === t) { mode = Mode.BOXED; t.life = t.age + 14f; anim.bump(2f); sound(Sfx.POP) } else mode = Mode.FREE }
            }
            ToyKind.STAR, ToyKind.BALLOON -> goal = null
        }
    }

    private fun ate() {
        when (eatingToy) {
            ToyKind.RICE -> { say(tr("그림의 떡이었어… 크레용 맛이야!"), 3.5f); anim.feel(Mood.SULKY, 3f); anim.refuse() }
            else -> say(listOf(tr("냠! 맛있다!"), tr("바깥에서 먹으니까 더 맛있어!"), tr("볼이 행복해.")).random(random), 2.5f)
        }
        eatingToy = null
    }

    private fun stepToy(t: Toy, dt: Float) {
        t.age += dt
        when (t.kind) {
            ToyKind.BALLOON -> if (mode == Mode.FLOAT) {
                val up = edge(-downX, -downY, t.x, t.y) - t.r - 6f
                if (up > 0f) { t.x -= downX * min(up, 58f * dt); t.y -= downY * min(up, 58f * dt) } else if (t.life > t.age + 1.4f) t.life = t.age + 1.4f
                t.x += rightX * sin(t.age * 1.1f) * 16f * dt; t.y += rightY * sin(t.age * 1.1f) * 16f * dt
                if (t.age > t.life) popBalloon()
            } else if (mode != Mode.LEAP) popBalloon()
            ToyKind.STAR -> {
                t.y -= downY * 46f * dt; t.x -= downX * 46f * dt; t.spin += 90f * dt
                if (t.age > 1.3f) {
                    repeat(26) { val a = random.nextFloat() * 6.283f; val v = 160f + random.nextFloat() * 460f; glints += Glint(t.x, t.y, cos(a) * v, sin(a) * v - downY * 160f, 8f + random.nextFloat() * 12f) }
                    toy = null; anim.celebrate(); say(tr("소원 빌었어? 나는 빌었어!"), 3f); sound(Sfx.GROW)
                }
            }
            else -> {
                if (t.held) {
                    val k = 1f - exp(-24f * dt); val nx = t.x + (fingerX - t.x) * k; val ny = t.y + (fingerY - t.y) * k
                    if (dt > 0f) { t.vx = ((nx - t.x) / dt).coerceIn(-2200f, 2200f); t.vy = ((ny - t.y) / dt).coerceIn(-2200f, 2200f) }
                    t.x = nx; t.y = ny
                } else { t.vx += downX * GRAVITY * 0.8f * dt; t.vy += downY * GRAVITY * 0.8f * dt; t.x += t.vx * dt; t.y += t.vy * dt }
                val springy = if (t.kind == ToyKind.BALL) 0.72f else 0.2f
                for ((nx, ny) in SIDES) {
                    val gap = edge(nx, ny, t.x, t.y) - t.r
                    if (gap >= 0f) continue
                    t.x += nx * gap; t.y += ny * gap
                    val into = t.vx * nx + t.vy * ny
                    if (into <= 0f) continue
                    val back = if (into < 90f) 1f else 1f + springy
                    t.vx -= nx * into * back; t.vy -= ny * into * back
                    if (nx == downX && ny == downY) { val rub = exp(-(if (t.kind == ToyKind.BALL) 0.9f else 12f) * dt); t.vx *= rub; t.vy *= rub }
                }
                if (t.kind == ToyKind.BALL) t.spin += (t.vx * rightX + t.vy * rightY) / t.r * 57.3f * dt
                if (t.age > t.life && !t.held) {
                    if (t.kind == ToyKind.BOX && mode == Mode.BOXED) unbox()
                    else { repeat(6) { glints += Glint(t.x, t.y, (random.nextFloat() - 0.5f) * 300f, (random.nextFloat() - 0.5f) * 300f, 7f) }; toy = null; goal = null; sound(Sfx.POP) }
                }
            }
        }
    }

    private fun stuck(dt: Float) {
        stuckFor -= dt
        angle = turnTo(angle, deg(atan2(-stuckX, stuckY)), 26f, dt)
        val gap = edge(stuckX, stuckY) - half * 0.62f
        x += stuckX * gap; y += stuckY * gap
        // 천장에 붙으면 미끄러질 데가 없어 그대로 떨어진다.
        val slip = if (stuckX * downX + stuckY * downY < 0f) 0f else 24f + 150f * (1.5f - stuckFor)
        x += downX * slip * dt; y += downY * slip * dt
        if (stuckFor <= 0f || slip > 0f && edge(downX, downY) < half) {
            mode = Mode.FREE
            calmDown()
            vx = -stuckX * 150f; vy = -stuckY * 150f
            anim.bump(-2f); sound(Sfx.POP)
        }
    }

    private fun held(dt: Float) {
        if (dt <= 0f) return
        val k = 1f - exp(-26f * dt)
        val nx = x + (fingerX + gripX - x) * k; val ny = y + (fingerY + gripY - y) * k
        vx = ease(vx, (nx - x) / dt, 18f, dt); vy = ease(vy, (ny - y) / dt, 18f, dt)
        x = nx; y = ny
        val sideways = vx * rightX + vy * rightY
        angle = turnTo(angle, floorAngle + (sideways * 0.035f).coerceIn(-48f, 48f), 12f, dt)
        shakeAge += dt
        if (abs(sideways) > 420f && sideways.sign != lastWay) { lastWay = sideways.sign; if (shakeAge > 0.6f) shakes = 0; shakeAge = 0f; shakes++ }
        if (shakes == 4 && bubble == null) { say(tr("간지러워! 꺄하하!"), 2f); anim.feel(Mood.EXCITED, 2f) }
        if (shakes >= 9) { shakes = 0; dizzy = 3f; say(tr("그만, 어지러워…"), 2.5f); sound(Sfx.OUCH) }
    }

    private fun ride(dt: Float) {
        val l = line ?: run { mode = Mode.FREE; return }
        val whole = DoodleReader.length(l.points)
        val t = tangent(l.points, rideAt)
        rideV = (rideV + GRAVITY * 0.55f * (t.x * downX + t.y * downY) * dt).coerceIn(130f, 1150f)
        rideAt += rideV * dt
        val at = min(rideAt, whole)
        val step = whole / (l.points.size - 1)
        val i = (at / step).toInt().coerceIn(0, l.points.size - 2)
        val f = at / step - i
        val a = l.points[i]; val b = l.points[i + 1]
        val n = tangent(l.points, at)
        val nx = n.y * rideSide; val ny = -n.x * rideSide
        x = a.x + (b.x - a.x) * f + nx * half; y = a.y + (b.y - a.y) * f + ny * half
        val before = angle
        angle = turnTo(angle, deg(atan2(nx, -ny)), 24f, dt)
        turned += (angle - before + 540f) % 360f - 180f
        if (random.nextFloat() < rideV / 1150f * 0.5f) glints += Glint(a.x, a.y, (random.nextFloat() - 0.5f) * 80f, -40f, 6f)
        if (rideAt >= whole) {
            mode = Mode.FREE; calmDown()
            vx = n.x * rideV - downX * 120f; vy = n.y * rideV - downY * 120f
            l.fade = 0f
            sound(Sfx.CHIRP)
            if (abs(turned) > 300f) { say(tr("한 바퀴 돌았어! 봤어?"), 3f); dizzy = 1.2f } else if (bubble == null) say(if (rideV > 500f) tr("슈우웅! 또 그려 줘!") else tr("산책로 좋다!"), 2.5f)
        }
    }

    private fun stepDoor(d: Pt, dt: Float) {
        doorT += dt
        if (doorT < 0.7f || mode == Mode.LEAP) return
        if (shrink == 1f && mode != Mode.LEAP && doorT < 90f) {
            doorT = 100f
            jump(d.x - downX * half, d.y - downY * half, floorAngle) { shrink = 0f; sound(Sfx.POP); doorT = 200f; mode = Mode.STAND }
        } else if (doorT > 200.7f) { door = null; host.gone() }
    }

    // ---- 모습 ----

    val wearing: Map<Slot, Accessory> get() = when {
        pet.sleeping -> mapOf(Slot.HAT to Accessory.NIGHTCAP)
        music -> pet.worn + (Slot.HAT to Accessory.HEADPHONE)
        else -> pet.worn
    }

    fun pose(): PetPose {
        val p = anim.pose
        if (pet.sleeping && mode != Mode.HELD) return p
        val speed = hypot(vx, vy)
        val q = when (mode) {
            Mode.HELD -> p.copy(squash = -min(0.20f, 0.05f + speed * 0.0001f), eyes = if (shakes >= 4) Eyes.HAPPY else Eyes.OPEN, mouth = if (shakes >= 4) Mouth.OPEN else Mouth.SMALL_O, armL = 0.9f, armR = 0.9f, blink = 0f)
            Mode.STUCK -> p.copy(squash = 0.34f, eyes = Eyes.SQUEEZE, mouth = Mouth.PUFF, armL = 0.6f, armR = 0.6f)
            // 아래로 꾹 눌리며 부르르 떤다.
            Mode.PERCH -> p.copy(squash = 0.04f + 0.24f * coil + 0.012f * sin(anim.time * 46f) * coil, eyes = Eyes.OPEN, mouth = Mouth.OMEGA, armL = 0.15f, armR = 0.15f, blink = 0f)
            Mode.ROLL -> p.copy(eyes = Eyes.SQUEEZE, mouth = Mouth.OPEN, armL = 0.2f, armR = 0.2f, squash = p.squash - 0.05f, blink = 0f)
            Mode.RIDE -> p.copy(eyes = if (rideV > 420f) Eyes.SPARKLE else Eyes.HAPPY, mouth = Mouth.OPEN, armL = 1f, armR = 1f, squash = p.squash + 0.06f, blink = 0f)
            Mode.FLOAT -> p.copy(armL = 1f, armR = 1f, eyes = Eyes.SPARKLE, mouth = Mouth.OPEN, squash = p.squash - 0.06f)
            Mode.LEAP -> p.copy(armL = 1f, armR = 1f, eyes = Eyes.HAPPY, mouth = Mouth.OPEN)
            Mode.FREE -> if (thrown || speed > 620f) p.copy(armL = 1f, armR = 1f, eyes = if (thrown) Eyes.SPARKLE else p.eyes, mouth = Mouth.OPEN, squash = p.squash - min(0.12f, speed * 0.00006f)) else p
            Mode.PEEK -> p.copy(lookX = if (peekX < width / 2) 1f else -1f, mouth = Mouth.OMEGA)
            Mode.STAND -> if (proud > 0f) p.copy(armL = 1f, armR = 1f, eyes = Eyes.HAPPY, mouth = Mouth.OPEN) else p
            else -> p
        }
        return if (dizzy > 0f && mode != Mode.STUCK) q.copy(eyes = Eyes.DIZZY, blink = anim.time, mouth = Mouth.SMALL_O, tilt = q.tilt + 5f * sin(anim.time * 5f)) else q
    }

    fun say(text: String, seconds: Float) { bubble = text; bubbleAge = 0f; bubbleFor = seconds; quiet = max(quiet, 25f) }

    private fun burst(s: Spark, n: Int) = anim.burst(s, n, 0f, -80f)
    private fun sound(s: Sfx) = host.sound(s, pet)
    internal fun play(s: Sfx) = sound(s)

    private fun change(p: PetState) {
        if (p == pet) return
        val grew = p.stage != pet.stage
        pet = PetEngine.settleForm(p)
        sync()
        host.save(pet)
        if (grew) { anim.celebrate(); say(tr("나 방금 자랐어! 집에 가서 보여 줄게!"), 5f); sound(Sfx.GROW) }
    }

    private fun sync() {
        anim.mood = pet.mood; anim.sleeping = pet.sleeping
        anim.dirt = ((45f - pet.clean) / 40f).coerceIn(0f, 1f)
    }

    private fun wakeUp() { if (pet.sleeping) change(PetEngine.wake(pet)) }

    /** 하던 놀이를 멈추고 손이 빈 상태가 된다. */
    private fun drop() {
        menu = false; drawing = false; stroke = null; goal = null; leap = null; show = null
        if (mode == Mode.BOXED || mode == Mode.FLOAT) toy = null
        if (mode != Mode.STAND) mode = Mode.FREE
        calmDown()
    }

    // ---- 셈 ----

    private fun edge(nx: Float, ny: Float, px: Float = x, py: Float = y) = when { nx > 0 -> right - px; nx < 0 -> px - left; ny > 0 -> bottom - py; else -> py - top }
    private fun dot(px: Float, py: Float) = px * rightX + py * rightY
    /** 지금 바닥의 양 끝. */
    private fun span(): Pair<Float, Float> { val a = dot(left, top); val b = dot(right, bottom); return min(a, b) to max(a, b) }
    private fun clear(v: Float) = (v + if (v < width / 2) 90f else -90f).coerceIn(left + 30f, right - 30f)
    private fun above(t: Toy) { t.x -= downX * 260f; t.y -= downY * 260f; t.x = t.x.coerceIn(left + 24f, right - 24f); t.y = t.y.coerceIn(top + 24f, bottom - 24f) }
    private fun ease(a: Float, b: Float, speed: Float, dt: Float) = a + (b - a) * (1f - exp(-speed * dt))
    private fun turnTo(a: Float, b: Float, speed: Float, dt: Float): Float {
        val d = ((b - a) % 360f + 540f) % 360f - 180f
        // 몇 바퀴를 돌아도 -180..180 안에 둔다.
        return (a + d * (1f - exp(-speed * dt)) + 540f) % 360f - 180f
    }

    companion object {
        /** 꾹 누르기 안내를 보여 주는 시간과, 손가락이 한 번 눌렀다 떼는 시간. */
        const val GUIDE = 16f
        const val GUIDE_BEAT = 2.4f
        /** 펫을 그리는 창의 한 변. 어느 쪽으로 누워도 귀와 꼬리까지 들어간다. */
        const val BODY = 148f
        /** Buttons in one row of the menu, and the height of a row. */
        const val MENU_WIDE = 4
        private const val MENU_ROW = 84f
        private const val GRAVITY = 2400f
        private const val HOP = 300f
        private const val PERCH = 0.75f
        private const val HOP_AIR = 2 * HOP / GRAVITY
        private val SIDES = listOf(1f to 0f, -1f to 0f, 0f to 1f, 0f to -1f)
    }
}
