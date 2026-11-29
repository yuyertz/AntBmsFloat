package com.antbms.floatmonitor.service

import android.annotation.SuppressLint
import android.app.*
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.view.*
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import androidx.core.app.NotificationCompat
import com.antbms.floatmonitor.MainActivity
import com.antbms.floatmonitor.R
import com.antbms.floatmonitor.model.BmsData
import com.antbms.floatmonitor.model.FloatStyle
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.collectLatest
import java.util.Locale

class FloatingMonitorService : Service() {

    private lateinit var windowManager: WindowManager
    private var floatView: View? = null
    private lateinit var layoutParams: WindowManager.LayoutParams
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    companion object {
        private const val CHANNEL_ID = "ant_bms_float_channel"
        private const val NOTIF_ID = 1001

        fun start(context: Context) {
            val intent = Intent(context, FloatingMonitorService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, FloatingMonitorService::class.java))
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        createNotificationChannel()
        startForeground(NOTIF_ID, buildNotification())
        setupFloatingWindow()
        observeBmsData()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "蚂蚁保护板 Liquid Glass 悬浮窗",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "保持骑行期间电池参数实时液态玻璃悬浮显示"
            }
            val nm = getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("蚂蚁 BMS 骑行浮窗运行中")
            .setContentText("点击返回 Liquid Glass 主仪表盘")
            .setSmallIcon(android.R.drawable.ic_menu_compass)
            .setContentIntent(openIntent)
            .setOngoing(true)
            .build()
    }

    @SuppressLint("ClickableViewAccessibility", "InflateParams")
    private fun setupFloatingWindow() {
        val inflater = LayoutInflater.from(this)
        val view = inflater.inflate(R.layout.floating_bms_view, null)
        floatView = view

        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                WindowManager.LayoutParams.FLAG_BLUR_BEHIND
            } else 0

        layoutParams = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            type,
            flags,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 32
            y = 160
            // Android 12+ 原生窗口实时背景模糊，让悬浮窗在地图上方呈现真实毛玻璃质感
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                blurBehindRadius = 36
            }
        }

        val pillContainer = view.findViewById<LinearLayout>(R.id.pillContainer)
        val cardContainer = view.findViewById<LinearLayout>(R.id.cardContainer)
        val btnCollapse = view.findViewById<TextView>(R.id.btnCollapse)
        val btnClose = view.findViewById<TextView>(R.id.btnCloseFloat)

        pillContainer.setOnClickListener {
            BmsRepository.setFloatStyle(FloatStyle.CARD)
        }

        btnCollapse.setOnClickListener {
            BmsRepository.setFloatStyle(FloatStyle.PILL)
        }

        btnClose.setOnClickListener {
            stopSelf()
        }

        var initialX = 0
        var initialY = 0
        var initialTouchX = 0f
        var initialTouchY = 0f
        var moved = false

        val dragListener = View.OnTouchListener { v, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    initialX = layoutParams.x
                    initialY = layoutParams.y
                    initialTouchX = event.rawX
                    initialTouchY = event.rawY
                    moved = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - initialTouchX).toInt()
                    val dy = (event.rawY - initialTouchY).toInt()
                    if (kotlin.math.abs(dx) > 8 || kotlin.math.abs(dy) > 8) {
                        moved = true
                        layoutParams.x = initialX + dx
                        layoutParams.y = initialY + dy
                        windowManager.updateViewLayout(floatView, layoutParams)
                    }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (!moved && v.id == R.id.pillContainer) {
                        v.performClick()
                    }
                    true
                }
                else -> false
            }
        }

        pillContainer.setOnTouchListener(dragListener)
        cardContainer.setOnTouchListener(dragListener)

        windowManager.addView(view, layoutParams)
        BmsRepository.setFloatingVisible(true)
    }

    private fun observeBmsData() {
        val bleManager = BmsRepository.getBleManager(this)

        serviceScope.launch {
            bleManager.bmsData.collectLatest { data ->
                updateUi(data)
            }
        }

        serviceScope.launch {
            BmsRepository.floatStyle.collectLatest { style ->
                val view = floatView ?: return@collectLatest
                val pill = view.findViewById<LinearLayout>(R.id.pillContainer)
                val card = view.findViewById<LinearLayout>(R.id.cardContainer)
                if (style == FloatStyle.PILL) {
                    pill.visibility = View.VISIBLE
                    card.visibility = View.GONE
                } else {
                    pill.visibility = View.GONE
                    card.visibility = View.VISIBLE
                }
            }
        }

        serviceScope.launch {
            BmsRepository.isDarkFloat.collectLatest { dark ->
                applyTheme(dark)
            }
        }
    }

    private fun applyTheme(dark: Boolean) {
        val view = floatView ?: return
        val pill = view.findViewById<LinearLayout>(R.id.pillContainer)
        val card = view.findViewById<LinearLayout>(R.id.cardContainer)
        val tvPillVoltage = view.findViewById<TextView>(R.id.tvPillVoltage)
        val tvCardVoltage = view.findViewById<TextView>(R.id.tvCardVoltage)
        val tvCardPower = view.findViewById<TextView>(R.id.tvCardPower)

        if (dark) {
            pill.setBackgroundResource(R.drawable.bg_apple_pill_dark)
            card.setBackgroundResource(R.drawable.bg_apple_card_dark)
            tvPillVoltage.setTextColor(Color.WHITE)
            tvCardVoltage.setTextColor(Color.WHITE)
            tvCardPower.setTextColor(Color.WHITE)
        } else {
            pill.setBackgroundResource(R.drawable.bg_apple_pill_light)
            card.setBackgroundResource(R.drawable.bg_apple_card_light)
            tvPillVoltage.setTextColor(Color.parseColor("#1C1C1E"))
            tvCardVoltage.setTextColor(Color.parseColor("#1C1C1E"))
            tvCardPower.setTextColor(Color.parseColor("#1C1C1E"))
        }
    }

    private fun updateUi(data: BmsData) {
        val view = floatView ?: return

        val socColor = when {
            data.soc <= 20 -> Color.parseColor("#FF3B30")
            data.soc <= 40 -> Color.parseColor("#FF9500")
            else -> Color.parseColor("#34C759")
        }
        val currentColor = when {
            data.isCharging -> Color.parseColor("#34C759")
            data.isDischarging -> Color.parseColor("#0A84FF")
            else -> Color.parseColor("#8E8E93")
        }

        view.findViewById<TextView>(R.id.tvPillSoc).apply {
            text = "${data.soc}%"
            setTextColor(socColor)
        }
        view.findViewById<TextView>(R.id.tvPillVoltage).text =
            String.format(Locale.US, "%.1fV", data.totalVoltage)
        view.findViewById<TextView>(R.id.tvPillCurrent).apply {
            text = String.format(Locale.US, "%+.1fA", data.current)
            setTextColor(currentColor)
        }
        view.findViewById<TextView>(R.id.tvPillPower).text = "${data.absPower}W"

        view.findViewById<TextView>(R.id.tvCardTitle).text = data.protocolLabel
        view.findViewById<TextView>(R.id.tvCardSoc).apply {
            text = "${data.soc}%"
            setTextColor(socColor)
        }
        view.findViewById<TextView>(R.id.tvCardVoltage).text =
            String.format(Locale.US, "%.2f V", data.totalVoltage)
        view.findViewById<ProgressBar>(R.id.pbCardSoc).progress = data.soc
        view.findViewById<TextView>(R.id.tvCardCurrent).apply {
            text = String.format(Locale.US, "%+.1f A", data.current)
            setTextColor(currentColor)
        }
        view.findViewById<TextView>(R.id.tvCardPower).text = "${data.absPower} W"
        view.findViewById<TextView>(R.id.tvCardDelta).text = "压差 ${data.deltaMv}mV"
        view.findViewById<TextView>(R.id.tvCardTemp).text = "MOS ${data.mosTempC}°C"

        val chgText = if (data.chargeMosOn) "充电开" else "充电关"
        val disText = if (data.dischargeMosOn) "放电开" else "放电关"
        val balText = if (data.balanceOn) " · 均衡中" else ""
        view.findViewById<TextView>(R.id.tvCardMos).text = "$chgText · $disText$balText"
    }

    override fun onDestroy() {
        super.onDestroy()
        serviceScope.cancel()
        floatView?.let { runCatching { windowManager.removeView(it) } }
        floatView = null
        BmsRepository.setFloatingVisible(false)
    }
}
