package com.example.sacheck

import android.app.Activity
import android.app.Dialog
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.*
import android.graphics.drawable.*
import android.graphics.drawable.shapes.PathShape
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.*
import android.provider.Settings
import android.telephony.*
import android.view.Gravity
import android.view.View
import android.view.Window
import android.widget.*
import java.time.LocalDate

private const val PERM = "android.permission.READ_PHONE_STATE"
private const val BG = 0xFFF2F6F7.toInt()
private const val INK = 0xFF10232B.toInt()
private const val GRAY = 0xFF5B6B72.toInt()
private const val SOFT = 0xFFC5D5DA.toInt()
private const val MINT = 0xFF72F2CB.toInt()
private const val TEAL = 0xFF087A66.toInt()
private const val WHITE = -1
private val NAMES = arrayOf("SA", "NSA 추정", "LTE")
private val COLORS = intArrayOf(0xFF0B9A7F.toInt(), 0xFF7B73E8.toInt(), 0xFFF0A83C.toInt())

class MainActivity : Activity() {
    private val handler = Handler(Looper.getMainLooper())
    private lateinit var live: TextView
    private lateinit var sim: TextView
    private lateinit var big: TextView
    private lateinit var desc: TextView
    private lateinit var duration: TextView
    private lateinit var wifiLabel: TextView
    private lateinit var info: TextView
    private lateinit var codeView: TextView
    private lateinit var ratioView: TextView
    private lateinit var totalView: TextView
    private lateinit var radar: HeroBackground
    private lateinit var bar: StackBar
    private val times = ArrayList<TextView>()
    private val percents = ArrayList<TextView>()

    private var tm: TelephonyManager? = null
    private var watcher: Watcher? = null
    private var subId = 0
    private var netType = 0
    private var overrideType = 0
    private var state = -1
    private var since = 0L
    private var last = 0L

    private inner class Watcher : TelephonyCallback(), TelephonyCallback.DisplayInfoListener {
        override fun onDisplayInfoChanged(info: TelephonyDisplayInfo) {
            overrideType = info.overrideNetworkType
        }
    }

    private val loop = object : Runnable {
        override fun run() {
            tick()
            handler.postDelayed(this, 1000)
        }
    }

    override fun onCreate(saved: Bundle?) {
        super.onCreate(saved)
        window.statusBarColor = BG
        window.navigationBarColor = BG
        window.decorView.systemUiVisibility =
            View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(20), dp(20), dp(20))
        }

        val head = row(root)
        text(head, "SA 체크", 26f, INK, true).grow().leftIcon(icon(TEAL, 30, Path().apply {
            addCircle(5f, 12f, 1f, Path.Direction.CW)
            addArc(-1f, 6f, 11f, 18f, -50f, 100f)
            addArc(-5f, 2f, 15f, 22f, -50f, 100f)
        }), 6)
        live = text(head, "● 대기 중", 13f, GRAY, true)

        val hero = card(root)
        radar = HeroBackground(resources.displayMetrics.density)
        hero.background = radar
        hero.setPadding(dp(22), dp(18), dp(22), dp(20))
        sim = text(hero, "", 18f, SOFT).apply { setPadding(0, 0, 0, 0) }
        big = text(hero, "—", 64f, MINT, true).apply {
            includeFontPadding = false
            setPadding(0, dp(10), 0, dp(2))
        }
        desc = text(hero, "전화 권한을 허용하면 확인할 수 있어요", 20f, WHITE, true).apply { setPadding(0, 0, 0, 0) }
        duration = text(hero, "현재 상태  —", 16f, SOFT).apply { setPadding(0, dp(18), 0, 0) }
        duration.leftIcon(icon(SOFT, 18, Path().apply {
            addCircle(12f, 12f, 10f, Path.Direction.CW)
            moveTo(12f, 6.5f)
            lineTo(12f, 12f)
            lineTo(16f, 14.5f)
        }), 10)

        val button = row(root).apply {
            gravity = Gravity.CENTER
            minimumHeight = dp(62)
            (layoutParams as LinearLayout.LayoutParams).topMargin = dp(12)
            background = ripple(round(WHITE, 24))
            setOnClickListener { startActivity(Intent(Settings.ACTION_DATA_ROAMING_SETTINGS)) }
        }
        text(button, "데이터 설정", 17f, TEAL, true).leftIcon(icon(TEAL, 22, Path().apply {
            moveTo(3f, 7f); lineTo(11f, 7f)
            addCircle(14f, 7f, 3f, Path.Direction.CW)
            moveTo(17f, 7f); lineTo(21f, 7f)
            moveTo(3f, 17f); lineTo(7f, 17f)
            addCircle(10f, 17f, 3f, Path.Direction.CW)
            moveTo(13f, 17f); lineTo(21f, 17f)
        }), 10)

        val conn = card(root)
        val connHead = row(conn)
        text(connHead, "연결 정보", 18f, INK, true).grow()
        wifiLabel = text(connHead, "", 14f, TEAL, true)
        info = text(conn, "권한을 허용하면 연결 정보를 보여드려요.", 15f, GRAY)
        val chip = row(conn).apply {
            (layoutParams as LinearLayout.LayoutParams).topMargin = dp(8)
            setPadding(dp(14), dp(8), dp(14), dp(8))
            background = ripple(round(BG, 16))
            setOnClickListener { showCodes() }
        }
        codeView = text(chip, "망 — · 표시 —", 14f, INK, true).grow()
        text(chip, "ⓘ", 13f, TEAL, true)

        val today = card(root)
        text(today, "오늘의 연결", 18f, INK, true)
        val summary = row(today)
        text(summary, "SA 비율  ", 15f, GRAY)
        ratioView = text(summary, "0%", 36f, TEAL, true).grow()
        totalView = text(summary, "0초", 14f, GRAY)
        bar = StackBar(this, COLORS)
        today.addView(bar, LinearLayout.LayoutParams(-1, dp(14)).apply { setMargins(0, dp(6), 0, dp(10)) })
        for (i in 0..2) {
            val line = row(today)
            text(line, "●  ", 13f, COLORS[i])
            text(line, NAMES[i], 16f, INK).grow()
            times += text(line, "0초", 15f, GRAY)
            percents += text(line, "0%", 15f, INK, true).apply {
                gravity = Gravity.END
                minWidth = dp(76)
            }
        }
        text(today, "앱을 켜 둔 동안의 SA·NSA·LTE만 집계해요.", 12f, GRAY)

        setContentView(ScrollView(this).apply {
            setBackgroundColor(BG)
            addView(root)
        })
        if (!granted()) requestPermissions(arrayOf(PERM), 1)
    }

    private fun granted() = checkSelfPermission(PERM) == 0

    override fun onResume() {
        super.onResume()
        state = -1
        last = 0
        if (granted()) handler.post(loop)
    }

    override fun onPause() {
        super.onPause()
        handler.removeCallbacks(loop)
        radar.period = 0
        disconnect()
    }

    private fun disconnect() {
        watcher?.let { tm?.unregisterTelephonyCallback(it) }
        watcher = null
        overrideType = 0
    }

    private fun tick() {
        val id = SubscriptionManager.getDefaultDataSubscriptionId()
        if (watcher == null || id != subId) {
            disconnect()
            subId = id
            val manager = getSystemService(TelephonyManager::class.java).createForSubscriptionId(id)
            watcher = Watcher().also { manager.registerTelephonyCallback(mainExecutor, it) }
            tm = manager
        }
        val type = tm!!.dataNetworkType
        netType = type
        val cm = getSystemService(ConnectivityManager::class.java)
        val wifi = cm.getNetworkCapabilities(cm.activeNetwork)
            ?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
        val off = !tm!!.isDataEnabled || (!wifi && tm!!.dataState != TelephonyManager.DATA_CONNECTED)
        val s = when {
            off -> 4
            type == TelephonyManager.NETWORK_TYPE_NR -> 0
            type == TelephonyManager.NETWORK_TYPE_LTE ->
                if (overrideType >= TelephonyDisplayInfo.OVERRIDE_NETWORK_TYPE_NR_NSA) 1 else 2
            type == 3 || type in 5..6 || type in 8..10 || type == 12 || type in 14..15 || type == 17 -> 3
            else -> 4
        }

        val now = SystemClock.elapsedRealtime()
        val day = LocalDate.now().toString()
        val prefs = getPreferences(MODE_PRIVATE)
        if (last > 0 && state in 0..2) {
            val key = "$day$state"
            prefs.edit().putLong(key, prefs.getLong(key, 0) + now - last).apply()
        }
        if (s != state) {
            state = s
            since = now
        }
        last = now

        val card = getSystemService(SubscriptionManager::class.java).getActiveSubscriptionInfo(id)
        sim.text = if (card == null) "데이터 SIM 없음" else "SIM ${card.simSlotIndex + 1} · ${card.carrierName}"
        big.text = arrayOf("SA", "NSA", "LTE", "3G", "—")[s]
        val accent = when (s) {
            0 -> MINT
            1, 2 -> COLORS[s]
            3 -> 0xFF5CC8FF.toInt()
            else -> 0xFFAFC2C7.toInt()
        }
        big.setTextColor(accent)
        radar.accent = accent
        val saving = getSystemService(PowerManager::class.java).isPowerSaveMode
        radar.frame = if (saving) 33L else 16L
        radar.period = when (s) {
            0, 1 -> 5000L
            2 -> 10000L
            3 -> 16000L
            else -> 0L
        }
        desc.text = arrayOf("5G 단독 모드", "LTE 기반 5G (추정)", "LTE 연결", "3G 연결", "LTE·5G 연결 없음")[s]
        duration.text = "현재 상태  ${time(now - since)}"

        wifiLabel.text = if (wifi) "Wi-Fi 사용 중" else "Wi-Fi 미사용"
        info.text = if (s == 4) "지금은 LTE·5G 데이터 망이 확인되지 않아요."
        else "안드로이드가 데이터 망을 ${arrayOf("5G NR", "LTE", "LTE", "3G")[s]}로 보고했어요." + when (s) {
            1 -> " 5G 표시도 함께 감지됐어요."
            3 -> " 통계에는 넣지 않아요."
            else -> ""
        }
        codeView.text = "망 $type · 표시 $overrideType"
        live.text = "● 실시간 감지 중"
        live.setTextColor(TEAL)

        val v = LongArray(3) { prefs.getLong("$day$it", 0) }
        val sum = v[0] + v[1] + v[2]
        for (i in 0..2) {
            times[i].text = time(v[i])
            percents[i].text = percent(v[i], sum)
        }
        ratioView.text = percent(v[0], sum)
        totalView.text = time(sum)
        bar.set(v)
    }

    private fun showCodes() {
        val dialog = Dialog(this)
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(22), dp(18), dp(22), dp(12))
            background = round(WHITE, 24)
        }
        fun line(value: String, on: Boolean) = text(box, value, 14f, if (on) TEAL else GRAY, on)

        text(box, "보고 번호 안내", 20f, INK, true)
        text(box, "지금 값은 초록색 굵은 글씨예요.", 13f, GRAY)
        text(box, "망 번호 · 데이터 망 종류", 15f, INK, true)
        val nets = arrayOf("20 : 5G NR (SA)", "13 : LTE", "3, 8, 9, 10, 15 : 3G (WCDMA·HSPA)", "5, 6, 12, 14 : 3G (CDMA 계열)", "17 : 3G (TD-SCDMA)", "1, 2, 4, 7, 11, 16 : 2G", "18 : Wi-Fi 통화망 (IWLAN)", "0 : 알 수 없음")
        val codes = arrayOf(intArrayOf(20), intArrayOf(13), intArrayOf(3, 8, 9, 10, 15), intArrayOf(5, 6, 12, 14), intArrayOf(17), intArrayOf(1, 2, 4, 7, 11, 16), intArrayOf(18), intArrayOf(0))
        for (i in 0 until nets.size) {
            var on = false
            for (code in codes[i]) if (code == netType) on = true
            line(nets[i], on)
        }

        text(box, "표시 번호 · 상태바용 추가 표시", 15f, INK, true)
        val marks = arrayOf("0 : 추가 표시 없음", "1 : LTE CA (주파수 묶음)", "2 : LTE Advanced Pro", "3 : 5G NSA (LTE 기반 5G)", "4 : 5G NSA 초고주파 (구버전용)", "5 : 5G 고급 (5G+)")
        for (i in 0 until marks.size) line(marks[i], i == overrideType)

        text(box, "닫기", 16f, TEAL, true).apply {
            gravity = Gravity.CENTER
            setPadding(0, dp(14), 0, dp(10))
            setOnClickListener { dialog.dismiss() }
        }
        dialog.setContentView(ScrollView(this).apply { addView(box) })
        dialog.window?.setBackgroundDrawable(ColorDrawable(0))
        dialog.show()
        dialog.window?.setLayout((resources.displayMetrics.widthPixels * 0.9).toInt(), -2)
    }

    private fun time(ms: Long): String {
        val s = ms / 1000
        return when {
            s >= 3600 -> "${s / 3600}시간 ${s / 60 % 60}분"
            s >= 60 -> "${s / 60}분 ${s % 60}초"
            else -> "${s}초"
        }
    }

    private fun percent(part: Long, sum: Long) = if (sum == 0L) "0%" else "${part * 1000 / sum / 10.0}%"

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun text(into: LinearLayout, value: String, size: Float, color: Int, bold: Boolean = false) =
        TextView(this).apply {
            text = value
            textSize = size
            setTextColor(color)
            setPadding(0, dp(4), 0, dp(4))
            if (bold) typeface = Typeface.DEFAULT_BOLD
            into.addView(this)
        }

    private fun TextView.grow() = apply { layoutParams = LinearLayout.LayoutParams(0, -2, 1f) }

    private fun TextView.leftIcon(drawable: Drawable, gap: Int) {
        setCompoundDrawables(drawable, null, null, null)
        compoundDrawablePadding = dp(gap)
    }

    private fun row(into: LinearLayout) = LinearLayout(this).apply {
        gravity = Gravity.CENTER_VERTICAL
        into.addView(this, LinearLayout.LayoutParams(-1, -2))
    }

    private fun card(into: LinearLayout) = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(22), dp(18), dp(22), dp(18))
        background = round(WHITE, 24)
        into.addView(this, LinearLayout.LayoutParams(-1, -2).apply { setMargins(0, dp(12), 0, 0) })
    }

    private fun round(color: Int, radius: Int) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = dp(radius).toFloat()
    }

    private fun ripple(content: Drawable) = RippleDrawable(ColorStateList.valueOf(0x22087A66), content, null)

    private fun icon(color: Int, size: Int, path: Path) =
        ShapeDrawable(PathShape(path, 24f, 24f)).apply {
            paint.isAntiAlias = true
            paint.style = Paint.Style.STROKE
            paint.strokeCap = Paint.Cap.ROUND
            paint.strokeWidth = 2f
            paint.color = color
            setBounds(0, 0, dp(size), dp(size))
        }
}
