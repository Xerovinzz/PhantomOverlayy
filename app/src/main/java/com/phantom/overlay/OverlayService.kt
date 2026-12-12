package com.phantom.overlay

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import kotlin.math.roundToInt

class OverlayService : Service() {
    private lateinit var wm: WindowManager
    private var panel: View? = null
    private var crosshair: TextView? = null
    private var crosshairOn = false
    private val handler = Handler(Looper.getMainLooper())
    private var infoText: TextView? = null

    override fun onCreate() {
        super.onCreate()
        createNotification()
        if (!Settings.canDrawOverlays(this)) { stopSelf(); return }
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        showPanel()
        updateInfo()
    }

    private fun createNotification() {
        val id = "phantom_overlay"
        if (Build.VERSION.SDK_INT >= 26) {
            getSystemService(NotificationManager::class.java).createNotificationChannel(
                NotificationChannel(id, "Phantom Overlay", NotificationManager.IMPORTANCE_LOW)
            )
        }
        val builder = if (Build.VERSION.SDK_INT >= 26) Notification.Builder(this, id) else Notification.Builder(this)
        startForeground(7, builder.setContentTitle("Phantom Overlay")
            .setContentText("Floating utility is running")
            .setSmallIcon(android.R.drawable.ic_menu_view).build())
    }

    private fun params(w: Int, h: Int, gravity: Int) = WindowManager.LayoutParams(
        w, h,
        if (Build.VERSION.SDK_INT >= 26) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY else WindowManager.LayoutParams.TYPE_PHONE,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
        PixelFormat.TRANSLUCENT
    ).apply { this.gravity = gravity }

    private fun showPanel() {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(18, 14, 18, 14)
            setBackgroundColor(0xEE151923.toInt())
        }
        box.addView(TextView(this).apply {
            text = "PHANTOM  •  FLOATING"
            textSize = 14f
            setTextColor(Color.WHITE)
            setPadding(0, 0, 0, 10)
        })
        infoText = TextView(this).apply { textSize = 12f; setTextColor(0xFFB9C4D3.toInt()); text = "Device info loading..." }
        box.addView(infoText)
        box.addView(Button(this).apply { text = "Toggle crosshair"; setOnClickListener { toggleCrosshair() } })
        box.addView(Button(this).apply { text = "Hide panel"; setOnClickListener { panel?.visibility = View.GONE } })
        box.addView(Button(this).apply { text = "Close overlay"; setOnClickListener { stopSelf() } })
        panel = box
        wm.addView(box, params(WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT, Gravity.TOP or Gravity.END).apply { x = 16; y = 120 })
        box.setOnTouchListener(object : View.OnTouchListener {
            var sx = 0; var sy = 0; var tx = 0f; var ty = 0f
            override fun onTouch(v: View, e: MotionEvent): Boolean {
                val lp = v.layoutParams as WindowManager.LayoutParams
                when (e.action) {
                    MotionEvent.ACTION_DOWN -> { sx = lp.x; sy = lp.y; tx = e.rawX; ty = e.rawY; return false }
                    MotionEvent.ACTION_MOVE -> { lp.x = sx - (e.rawX - tx).roundToInt(); lp.y = sy + (e.rawY - ty).roundToInt(); wm.updateViewLayout(v, lp); return true }
                }
                return false
            }
        })
    }

    private fun toggleCrosshair() {
        if (crosshairOn) {
            crosshair?.let { wm.removeView(it) }; crosshair = null; crosshairOn = false; return
        }
        val mark = TextView(this).apply { text = "+"; textSize = 30f; setTextColor(0xFFFF5252.toInt()); gravity = Gravity.CENTER }
        val p = params(64, 64, Gravity.CENTER)
        p.flags = p.flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
        wm.addView(mark, p); crosshair = mark; crosshairOn = true
    }

    private fun updateInfo() {
        val d = if (Build.VERSION.SDK_INT >= 30) display else null
        val hz = d?.refreshRate ?: 0f
        infoText?.text = "Model: ${Build.MODEL}\nAndroid: ${Build.VERSION.RELEASE}\nDisplay refresh: ${hz.roundToInt()} Hz\nNot a game FPS reading"
        handler.postDelayed({ updateInfo() }, 3000)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int) = START_NOT_STICKY
    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        crosshair?.let { runCatching { wm.removeView(it) } }
        panel?.let { runCatching { wm.removeView(it) } }
        stopForeground(STOP_FOREGROUND_REMOVE)
        super.onDestroy()
    }
    override fun onBind(intent: Intent?): IBinder? = null
}
