package com.kdm.tools

import android.app.ActivityManager
import android.app.Service
import android.content.Intent
import android.content.IntentFilter
import android.graphics.PixelFormat
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.view.Gravity
import android.view.WindowManager
import android.widget.TextView
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Overlay monitor: jam, baterai, suhu, RAM. */
class MonitorService : Service() {
    private var wm: WindowManager? = null
    private var tv: TextView? = null
    private val h = Handler(Looper.getMainLooper())
    private val tick = object : Runnable {
        override fun run() {
            val mi = ActivityManager.MemoryInfo()
            (getSystemService(ACTIVITY_SERVICE) as ActivityManager).getMemoryInfo(mi)
            val b = registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            val t = (b?.getIntExtra("temperature", 0) ?: 0) / 10f
            val lvl = b?.getIntExtra("level", 0) ?: 0
            val ram = 100 - mi.availMem * 100 / mi.totalMem
            val clock = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
            tv?.text = "$clock  BAT $lvl%  $t°C\nRAM $ram%"
            h.postDelayed(this, 1000)
        }
    }

    override fun onBind(i: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        tv = TextView(this).apply {
            setTextColor(0xFFFF2B4A.toInt()); textSize = 11f
            setBackgroundColor(0xAA000000.toInt()); setPadding(18, 8, 18, 8)
        }
        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
            PixelFormat.TRANSLUCENT
        ).apply { gravity = Gravity.TOP or Gravity.START; x = 24; y = 24 }
        wm?.addView(tv, lp)
        h.post(tick)
    }

    override fun onDestroy() {
        h.removeCallbacks(tick)
        tv?.let { wm?.removeView(it) }
        super.onDestroy()
    }
}
