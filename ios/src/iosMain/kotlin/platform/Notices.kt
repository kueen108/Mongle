package com.kokomasoft.mongle.platform

import com.kokomasoft.mongle.core.Letters
import com.kokomasoft.mongle.core.Moment
import com.kokomasoft.mongle.core.PetEngine
import com.kokomasoft.mongle.core.PetState
import com.kokomasoft.mongle.core.tr
import com.kokomasoft.mongle.port.nowMillis
import platform.UserNotifications.UNAuthorizationOptionAlert
import platform.UserNotifications.UNAuthorizationOptionSound
import platform.UserNotifications.UNMutableNotificationContent
import platform.UserNotifications.UNNotificationRequest
import platform.UserNotifications.UNNotificationSound
import platform.UserNotifications.UNTimeIntervalNotificationTrigger
import platform.UserNotifications.UNUserNotificationCenter

/** iOS에서는 앱이 꺼져 있을 때 셈을 할 수 없으므로, 앱을 나갈 때 앞으로의 상태를 미리 셈해 알림을 걸어 둔다. */
object Notices {
    private const val HOUR = 3_600_000L
    private val center get() = UNUserNotificationCenter.currentNotificationCenter()

    fun ask(answer: (Boolean) -> Unit) = center.requestAuthorizationWithOptions(UNAuthorizationOptionAlert or UNAuthorizationOptionSound) { ok, _ -> onMain { answer(ok) } }

    fun clear() = center.removeAllPendingNotificationRequests()

    fun plan(p: PetState?, now: Long = nowMillis()) {
        clear()
        if (p == null || !p.settings.notify) return
        for ((i, n) in (letters(p, now) + notices(p, now)).withIndex()) {
            val note = UNMutableNotificationContent().apply { setTitle(p.name); setBody(n.second); setSound(UNNotificationSound.defaultSound) }
            val trigger = UNTimeIntervalNotificationTrigger.triggerWithTimeInterval(maxOf(1.0, (n.first - now) / 1000.0), false)
            center.addNotificationRequest(UNNotificationRequest.requestWithIdentifier("care_$i", note, trigger), null)
        }
    }

    /** Letters come back on their day, however far away it is. The system keeps at most 64 notices, so only the nearest ones are set. */
    internal fun letters(p: PetState, now: Long): List<Pair<Long, String>> = p.letters.filter { !it.read }.mapNotNull { Letters.hour(it) }.filter { it > now }.distinct().sorted().take(20)
        .map { it to tr("맡아 둔 편지를 돌려줄 날이에요. 예전의 내가 보낸 편지예요.") }

    /** 밤에는 보내지 않고, 한 번 보내면 6시간은 쉰다. 사흘 넘게 앱을 열지 않으면 더 조르지 않는다. */
    internal fun notices(p: PetState, now: Long): List<Pair<Long, String>> {
        val out = ArrayList<Pair<Long, String>>()
        val trip = p.trip
        if (trip != null) {
            // 한밤중에 돌아오면 아침 9시에 알린다.
            var at = trip.backAt
            while (Moment(at).hour !in 9..21) at += HOUR / 4
            out += at to tr("{0}에서 돌아왔어요. 엽서를 써 왔대요!", trip.place.label)
            return out
        }
        var last = 0L
        for (h in 1..72) {
            val at = now + h * HOUR
            if (Moment(at).hour !in 9..21 || at - last < 6 * HOUR) continue
            val then = PetEngine.tick(p, at)
            val text = when {
                then.sleeping -> null
                then.fullness < 25f -> tr("배에서 꼬르륵 소리가 나요. 맘마…")
                then.clean < 22f -> tr("조금 꼬질꼬질해졌어요. 씻겨 주세요!")
                then.joy < 28f -> tr("심심해서 데굴데굴 구르고 있어요.")
                else -> null
            } ?: continue
            out += at to text
            last = at
        }
        return out
    }
}
