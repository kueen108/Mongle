package com.kokomasoft.mongle.platform

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.widget.RemoteViews
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asAndroidBitmap
import com.kokomasoft.mongle.R
import com.kokomasoft.mongle.art.drawPlace
import com.kokomasoft.mongle.art.drawPortrait
import com.kokomasoft.mongle.art.drawStar
import com.kokomasoft.mongle.art.picture
import com.kokomasoft.mongle.core.PetEngine
import com.kokomasoft.mongle.core.PetState
import com.kokomasoft.mongle.core.RoomTheme
import com.kokomasoft.mongle.core.tr
import com.kokomasoft.mongle.ui.drawHomeDoor

/** 홈 화면에 사는 펫. 30분마다, 그리고 앱에서 모습이 바뀔 때 다시 그린다. */
class PetWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val wait = goAsync()
        Thread {
            try { show(context, manager, ids, PetStore(context).load()) } finally { wait.finish() }
        }.start()
    }

    companion object {
        @Volatile private var shown: Any? = null

        /** 위젯에 보이는 것이 달라졌을 때만 다시 그린다. */
        fun refresh(context: Context, saved: PetState?) {
            val manager = AppWidgetManager.getInstance(context) ?: return
            val ids = manager.getAppWidgetIds(ComponentName(context, PetWidget::class.java))
            if (ids.isEmpty()) return
            val look = saved?.let { listOf(it.name, it.species, it.stage, it.form, it.worn, it.mood, it.trip, it.room, line(it)) }
            if (look != null && look == shown) return
            shown = look
            show(context, manager, ids, saved)
        }

        private fun line(p: PetState) = when {
            RoamService.live != null -> tr("나 밖에 나왔어! 여기야!")
            p.trip != null -> tr("{0} 여행 중", p.trip.place.label)
            p.sleeping -> tr("쿨쿨… 음냐…")
            p.fullness < 25f -> tr("배에서 꼬르륵…")
            p.clean < 22f -> tr("씻고 싶어!")
            p.joy < 28f -> tr("나랑 놀자!")
            p.energy < 18f -> tr("하암, 졸려…")
            else -> listOf(tr("보고 싶었어!"), tr("히히, 여기야!"), tr("오늘도 힘내!"), tr("나 여기 있어"))[Math.floorMod(p.today.hashCode() + p.events.size, 4)]
        }

        private fun wall(r: RoomTheme) = when (r) {
            RoomTheme.PEACH -> R.drawable.widget_peach
            RoomTheme.MINT -> R.drawable.widget_mint
            RoomTheme.LAVENDER -> R.drawable.widget_lavender
            RoomTheme.OCEAN -> R.drawable.widget_ocean
            RoomTheme.COCOA -> R.drawable.widget_cocoa
        }

        private fun show(context: Context, manager: AppWidgetManager, ids: IntArray, saved: PetState?) {
            val views = RemoteViews(context.packageName, R.layout.pet_widget)
            val p = saved?.let {
                val now = System.currentTimeMillis()
                val t = PetEngine.settleForm(PetEngine.tick(it, now))
                if (t.trip != null && now >= t.trip.backAt) null to t else t to t
            }
            if (p == null) {
                views.setTextViewText(R.id.line, tr("알이 기다리고 있어요"))
                views.setImageViewResource(R.id.pet, R.drawable.ic_launcher_foreground)
            } else {
                val pet = p.second
                views.setTextViewText(R.id.line, if (p.first == null) tr("다녀왔어! 엽서 볼래?") else line(pet))
                views.setImageViewBitmap(R.id.pet, portrait(if (p.first == null) pet.copy(trip = null) else pet))
                views.setInt(R.id.root, "setBackgroundResource", wall(pet.room))
                views.setContentDescription(R.id.root, "${pet.name}. ${line(pet)}")
            }
            views.setOnClickPendingIntent(R.id.root, PendingIntent.getActivity(context, 0, Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE))
            manager.updateAppWidget(ids, views)
        }

        private fun portrait(p: PetState): Bitmap = picture(480, 420) {
            val trip = p.trip
            if (RoamService.live != null) { drawHomeDoor(Offset(240f, 392f), 3.2f, 1f); return@picture }
            if (trip != null) {
                val clip = androidx.compose.ui.graphics.Path().apply { addRoundRect(androidx.compose.ui.geometry.RoundRect(20f, 60f, 460f, 400f, androidx.compose.ui.geometry.CornerRadius(56f))) }
                drawContext.canvas.save()
                drawContext.canvas.clipPath(clip)
                drawPlace(trip.place)
                drawPortrait(p, Offset(240f, 366f), 1.0f)
                drawPlace(trip.place, front = true)
                drawContext.canvas.restore()
                drawStar(Offset(420f, 84f), 26f, androidx.compose.ui.graphics.Color(0xFFFFCB52))
            } else drawPortrait(p, Offset(228f, 396f), if (p.species == com.kokomasoft.mongle.core.Species.BUNNY) 1.75f else 2.05f)
        }.asAndroidBitmap()
    }
}
