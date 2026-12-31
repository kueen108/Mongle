package com.kokomasoft.mongle.platform

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.widget.RemoteViews
import androidx.compose.ui.graphics.asAndroidBitmap
import com.kokomasoft.mongle.R
import com.kokomasoft.mongle.art.picture
import com.kokomasoft.mongle.core.PetEngine
import com.kokomasoft.mongle.core.PetState
import com.kokomasoft.mongle.core.RoomTheme
import com.kokomasoft.mongle.core.tr
import com.kokomasoft.mongle.ui.drawGlance
import com.kokomasoft.mongle.ui.glance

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

        private fun line(p: PetState) = glance(p, RoamService.live != null)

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

        private fun portrait(p: PetState): Bitmap = picture(480, 420) { drawGlance(p, RoamService.live != null) }.asAndroidBitmap()
    }
}
