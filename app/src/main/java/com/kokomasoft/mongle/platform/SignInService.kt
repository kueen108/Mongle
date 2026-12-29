package com.kokomasoft.mongle.platform

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import android.os.Build
import com.kokomasoft.mongle.R
import com.kokomasoft.mongle.core.tr

/**
 * 브라우저에서 로그인하는 동안 앱을 깨워 둔다.
 * 뒤로 간 앱은 몇 초 만에 얼려질 수 있어서, 그러면 로그인 결과를 받을 소켓이 응답하지 못한다.
 */
class SignInService : Service() {
    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        getSystemService(NotificationManager::class.java)
            .createNotificationChannel(NotificationChannel("signin", tr("로그인"), NotificationManager.IMPORTANCE_LOW))
        val note = NotificationCompat.Builder(this, "signin").setSmallIcon(R.drawable.ic_stat_pet)
            .setContentTitle(tr("ChatGPT 로그인을 기다리고 있어요")).setColor(0xFFE77B8E.toInt()).setOngoing(true).build()
        ServiceCompat.startForeground(this, 2, note, if (Build.VERSION.SDK_INT >= 34) ServiceInfo.FOREGROUND_SERVICE_TYPE_SHORT_SERVICE else 0)
        return START_NOT_STICKY
    }

    /** 3분이 지나면 시스템이 부른다. 그 뒤에는 앱으로 돌아왔을 때 이어서 받는다. */
    override fun onTimeout(startId: Int) = stopSelf()

    companion object {
        fun run(context: Context, on: Boolean) {
            val intent = Intent(context, SignInService::class.java)
            if (on) ContextCompat.startForegroundService(context, intent) else context.stopService(intent)
        }
    }
}
