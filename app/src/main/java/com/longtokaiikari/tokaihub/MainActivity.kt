package com.longtokaiikari.tokaihub

import android.animation.ArgbEvaluator
import android.animation.ObjectAnimator
import android.animation.TimeInterpolator
import android.animation.ValueAnimator
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.text.InputType
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.animation.AccelerateDecelerateInterpolator
import android.view.animation.AccelerateInterpolator
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator
import android.widget.Button
import android.widget.EditText
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

class MainActivity : AppCompatActivity() {

    private enum class RootState { CHECKING, OK, DENIED }

    private val cBlue = Color.parseColor("#6E7FF7")
    private val cGreen = Color.parseColor("#3DDC97")
    private val cRed = Color.parseColor("#FF6B6B")
    private val cAmber = Color.parseColor("#FFC24B")
    private val cIdle = Color.parseColor("#4B5378")
    private val cText2 = Color.parseColor("#A6AFD3")
    private val cText3 = Color.parseColor("#6B7399")

    private val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    private val http = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .build()
    private val handler = Handler(Looper.getMainLooper())
    private val timeFmt = SimpleDateFormat("HH:mm:ss", Locale.getDefault())
    private val configFile by lazy { File(filesDir, "tokaihub_config.json") }
    private val density by lazy { resources.displayMetrics.density }
    private val screenW by lazy { resources.displayMetrics.widthPixels.toFloat() }

    private var currentTab = -1
    private var cookieVisible = false
    private var isBusy = false
    private var clearArmed = false
    private var rootJob: Job? = null
    private var dotAnim: ObjectAnimator? = null
    private val loops = mutableListOf<ObjectAnimator>()

    private lateinit var orbA: View
    private lateinit var orbB: View
    private lateinit var header: View
    private lateinit var rootIcon: ImageView
    private lateinit var rootBadge: TextView
    private lateinit var accountDot: View
    private lateinit var accountBadge: TextView
    private lateinit var btnDiscord: ImageButton
    private lateinit var tabFrame: View
    private lateinit var indicator: View
    private lateinit var tabs: List<LinearLayout>
    private lateinit var tabIcons: List<ImageView>
    private lateinit var tabLabels: List<TextView>
    private lateinit var pages: List<View>
    private lateinit var cookieInput: EditText
    private lateinit var btnPaste: ImageButton
    private lateinit var btnToggleShow: ImageButton
    private lateinit var progressBar: ProgressBar
    private lateinit var btnInject: Button
    private lateinit var accountCard: View
    private lateinit var avatarText: TextView
    private lateinit var tvAccountName: TextView
    private lateinit var tvAccountUid: TextView
    private lateinit var btnCopyCookie: ImageButton
    private lateinit var btnQuickOpen: Button
    private lateinit var btnDiscordCard: Button
    private lateinit var placeInput: EditText
    private lateinit var btnOpen: Button
    private lateinit var historyContainer: View
    private lateinit var historyRow: LinearLayout
    private lateinit var btnDiscordLog: Button
    private lateinit var btnClearLog: ImageButton
    private lateinit var logScroll: ScrollView
    private lateinit var logText: TextView
    private lateinit var packageInput: EditText
    private lateinit var btnSavePackage: Button
    private lateinit var tvSavedAccount: TextView
    private lateinit var btnVerifyCookie: Button
    private lateinit var btnClearData: Button
    private lateinit var btnDiscordSettings: Button
    private lateinit var toast: TextView
    private lateinit var overlay: View
    private lateinit var overlayMsg: TextView
    private lateinit var btnRetry: Button
    private lateinit var splash: View
    private lateinit var splashGlow: View
    private lateinit var splashLogo: View
    private lateinit var splashTitle: View
    private lateinit var splashSub: View
    private lateinit var splashVersion: View

    private val hideToast = Runnable {
        toast.animate().cancel()
        toast.animate().alpha(0f).translationY(12f).setDuration(220).start()
    }

    private val disarmClear = Runnable {
        clearArmed = false
        btnClearData.text = "Xóa toàn bộ dữ liệu"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        bindViews()
        wireButtons()
        startAmbient()
        runSplash()
    }

    private fun bindViews() {
        orbA = findViewById(R.id.orbA)
        orbB = findViewById(R.id.orbB)
        header = findViewById(R.id.header)
        rootIcon = findViewById(R.id.rootIcon)
        rootBadge = findViewById(R.id.rootBadge)
        accountDot = findViewById(R.id.accountDot)
        accountBadge = findViewById(R.id.accountBadge)
        btnDiscord = findViewById(R.id.btnDiscord)
        tabFrame = findViewById(R.id.tabFrame)
        indicator = findViewById(R.id.indicator)
        tabs = listOf<LinearLayout>(
            findViewById<LinearLayout>(R.id.tabCookie),
            findViewById<LinearLayout>(R.id.tabGame),
            findViewById<LinearLayout>(R.id.tabLog),
            findViewById<LinearLayout>(R.id.tabSettings)
        )
        tabIcons = listOf<ImageView>(
            findViewById<ImageView>(R.id.tabCookieIcon),
            findViewById<ImageView>(R.id.tabGameIcon),
            findViewById<ImageView>(R.id.tabLogIcon),
            findViewById<ImageView>(R.id.tabSettingsIcon)
        )
        tabLabels = listOf<TextView>(
            findViewById<TextView>(R.id.tabCookieLabel),
            findViewById<TextView>(R.id.tabGameLabel),
            findViewById<TextView>(R.id.tabLogLabel),
            findViewById<TextView>(R.id.tabSettingsLabel)
        )
        pages = listOf<View>(
            findViewById<View>(R.id.pageCookie),
            findViewById<View>(R.id.pageGame),
            findViewById<View>(R.id.pageLog),
            findViewById<View>(R.id.pageSettings)
        )
        cookieInput = findViewById(R.id.cookieInput)
        btnPaste = findViewById(R.id.btnPaste)
        btnToggleShow = findViewById(R.id.btnToggleShow)
        progressBar = findViewById(R.id.progressBar)
        btnInject = findViewById(R.id.btnInject)
        accountCard = findViewById(R.id.accountCard)
        avatarText = findViewById(R.id.avatarText)
        tvAccountName = findViewById(R.id.tvAccountName)
        tvAccountUid = findViewById(R.id.tvAccountUid)
        btnCopyCookie = findViewById(R.id.btnCopyCookie)
        btnQuickOpen = findViewById(R.id.btnQuickOpen)
        btnDiscordCard = findViewById(R.id.btnDiscordCard)
        placeInput = findViewById(R.id.placeInput)
        btnOpen = findViewById(R.id.btnOpen)
        historyContainer = findViewById(R.id.historyContainer)
        historyRow = findViewById(R.id.historyRow)
        btnDiscordLog = findViewById(R.id.btnDiscordLog)
        btnClearLog = findViewById(R.id.btnClearLog)
        logScroll = findViewById(R.id.logScroll)
        logText = findViewById(R.id.logText)
        packageInput = findViewById(R.id.packageInput)
        btnSavePackage = findViewById(R.id.btnSavePackage)
        tvSavedAccount = findViewById(R.id.tvSavedAccount)
        btnVerifyCookie = findViewById(R.id.btnVerifyCookie)
        btnClearData = findViewById(R.id.btnClearData)
        btnDiscordSettings = findViewById(R.id.btnDiscordSettings)
        toast = findViewById(R.id.toast)
        overlay = findViewById(R.id.rootOverlay)
        overlayMsg = findViewById(R.id.overlayMsg)
        btnRetry = findViewById(R.id.btnRetry)
        splash = findViewById(R.id.splash)
        splashGlow = findViewById(R.id.splashGlow)
        splashLogo = findViewById(R.id.splashLogo)
        splashTitle = findViewById(R.id.splashTitle)
        splashSub = findViewById(R.id.splashSub)
        splashVersion = findViewById(R.id.splashVersion)
    }

    private fun wireButtons() {
        tabs.forEachIndexed { i, tab -> tab.onTap { selectTab(i) } }
        btnPaste.onTap { pasteClipboard() }
        btnToggleShow.onTap { toggleCookieVisibility() }
        btnInject.onTap { doInject() }
        btnCopyCookie.onTap { copyCookie() }
        btnQuickOpen.onTap { launchRoblox() }
        btnOpen.onTap { doOpenGame() }
        btnSavePackage.onTap { savePackage() }
        btnVerifyCookie.onTap { manualVerify() }
        btnClearData.onTap { requestClearData() }
        btnClearLog.onTap { clearLog() }
        btnRetry.onTap { checkRoot() }
        listOf<View>(btnDiscord, btnDiscordCard, btnDiscordLog, btnDiscordSettings)
            .forEach { it.onTap { openDiscord() } }
    }

    // mọi nút: scale khi chạm, bật nhẹ khi nhả, rồi chạy action
    private fun View.onTap(action: () -> Unit) {
        setOnTouchListener { v, e ->
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> v.animate().scaleX(0.93f).scaleY(0.93f).setDuration(90).start()
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> v.animate().scaleX(1f).scaleY(1f).setDuration(260).setInterpolator(OvershootInterpolator(2.4f)).start()
            }
            false
        }
        setOnClickListener {
            haptic()
            action()
        }
    }

    // ── splash + nền động ──

    private fun runSplash() {
        splashGlow.background = radialDrawable(Color.argb(150, 110, 127, 247), 150f)
        splashGlow.scaleX = 0.3f
        splashGlow.scaleY = 0.3f
        splashGlow.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(900)
            .setInterpolator(DecelerateInterpolator())
            .withEndAction { pulseScale(splashGlow, 1f, 1.18f, 1400L) }
            .start()

        splashLogo.scaleX = 0.4f
        splashLogo.scaleY = 0.4f
        splashLogo.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(760)
            .setInterpolator(OvershootInterpolator(1.3f)).start()

        listOf<View>(splashTitle, splashSub, splashVersion).forEachIndexed { i, v ->
            v.translationY = dp(20).toFloat()
            v.animate().alpha(1f).translationY(0f).setStartDelay(340L + 110L * i)
                .setDuration(520).setInterpolator(DecelerateInterpolator()).start()
        }
        handler.postDelayed({ dismissSplash() }, 2000L)
    }

    private fun dismissSplash() {
        loops.filter { it.target === splashGlow }.forEach { it.cancel() }
        loops.removeAll { it.target === splashGlow }
        splash.animate().alpha(0f).scaleX(1.08f).scaleY(1.08f).setDuration(520)
            .setInterpolator(AccelerateInterpolator())
            .withEndAction { splash.visibility = View.GONE }
            .start()
        header.translationY = -dp(28).toFloat()
        header.alpha = 0f
        header.animate().alpha(1f).translationY(0f).setStartDelay(80L)
            .setDuration(560).setInterpolator(DecelerateInterpolator()).start()
        checkRoot()
    }

    private fun startAmbient() {
        orbA.background = radialDrawable(Color.argb(72, 110, 127, 247), 190f)
        orbB.background = radialDrawable(Color.argb(60, 155, 108, 255), 170f)
        floatLoop(orbA, 52f * density, 40f * density, 9000L)
        floatLoop(orbB, -46f * density, -34f * density, 12000L)
    }

    private fun radialDrawable(color: Int, radiusDp: Float): GradientDrawable = GradientDrawable().apply {
        setShape(GradientDrawable.OVAL)
        setGradientType(GradientDrawable.RADIAL_GRADIENT)
        setGradientRadius(radiusDp * density)
        setColors(intArrayOf(color, Color.TRANSPARENT))
    }

    private fun floatLoop(v: View, dx: Float, dy: Float, ms: Long) {
        listOf(
            ObjectAnimator.ofFloat(v, View.TRANSLATION_X, 0f, dx),
            ObjectAnimator.ofFloat(v, View.TRANSLATION_Y, 0f, dy)
        ).forEach { a -> loop(a, ms, AccelerateDecelerateInterpolator()) }
    }

    private fun pulseScale(v: View, from: Float, to: Float, ms: Long) {
        listOf(
            ObjectAnimator.ofFloat(v, View.SCALE_X, from, to),
            ObjectAnimator.ofFloat(v, View.SCALE_Y, from, to)
        ).forEach { a -> loop(a, ms, AccelerateDecelerateInterpolator()) }
    }

    private fun pulseAlpha(v: View, from: Float, to: Float, ms: Long): ObjectAnimator {
        val a = ObjectAnimator.ofFloat(v, View.ALPHA, from, to)
        loop(a, ms, AccelerateDecelerateInterpolator())
        return a
    }

    private fun loop(a: ObjectAnimator, ms: Long, interp: TimeInterpolator) {
        a.duration = ms
        a.repeatCount = ObjectAnimator.INFINITE
        a.repeatMode = ObjectAnimator.REVERSE
        a.interpolator = interp
        a.start()
        loops.add(a)
    }

    // ── root check ──

    private fun checkRoot() {
        rootJob?.cancel()
        btnRetry.isEnabled = false
        setRootState(RootState.CHECKING)
        rootJob = scope.launch {
            val rooted = withContext(Dispatchers.IO) { isRooted() }
            btnRetry.isEnabled = true
            if (rooted) {
                setRootState(RootState.OK)
                showOverlay(false)
                onReady()
            } else {
                setRootState(RootState.DENIED)
                showOverlay(true)
            }
        }
    }

    private fun setRootState(s: RootState) {
        val (text, color) = when (s) {
            RootState.CHECKING -> Pair("Đang kiểm tra…", cText3)
            RootState.OK -> Pair("Rooted", cGreen)
            RootState.DENIED -> Pair("Chưa root", cRed)
        }
        rootBadge.text = text
        rootBadge.setTextColor(color)
        rootIcon.imageTintList = ColorStateList.valueOf(color)
        rootBadge.animate().cancel()
        rootBadge.alpha = 0.2f
        rootBadge.animate().alpha(1f).setDuration(320).start()
    }

    private fun showOverlay(show: Boolean) {
        if (show) {
            overlayMsg.text = "Thiết bị chưa root.\n\nTokaiHub cần quyền root để inject cookie vào Roblox.\n\nCài Magisk hoặc KernelSU, cấp quyền root cho app rồi bấm Thử lại."
            overlay.visibility = View.VISIBLE
            overlay.alpha = 0f
            overlay.animate().alpha(1f).setDuration(340).setInterpolator(DecelerateInterpolator()).start()
            staggerChildren(overlay)
        } else if (overlay.visibility == View.VISIBLE) {
            overlay.animate().alpha(0f).setDuration(260)
                .withEndAction { overlay.visibility = View.GONE }
                .start()
        }
    }

    private fun onReady() {
        loadAccountStatus()
        packageInput.setText(loadConfig().optString("package", "com.roblox.client"))
        selectTab(0, force = true)
        val saved = loadConfig().optString("cookie", "")
        if (saved.isEmpty()) {
            log("Sẵn sàng. Dán cookie để bắt đầu.")
            return
        }
        log("Đang kiểm tra cookie đã lưu…")
        scope.launch {
            val user = withContext(Dispatchers.IO) { verifyCookie(saved) }
            if (user != null) {
                log("[OK] Cookie còn hiệu lực — ${user.optString("name")}")
                setAccountState(valid = true)
            } else {
                log("[WARN] Cookie đã hết hạn — dán cookie mới.")
                setAccountState(valid = false)
            }
        }
    }

    // ── trạng thái tài khoản ──

    private fun loadAccountStatus() {
        val cfg = loadConfig()
        val name = cfg.optString("username", "")
        val uid = cfg.optLong("user_id", 0L)
        setAccountState(valid = true)
        if (name.isNotEmpty()) showAccountCard(name, uid) else hideAccountCard()
        tvSavedAccount.text = if (name.isNotEmpty()) "$name  ·  uid $uid" else "Chưa đăng nhập"
    }

    private fun setAccountState(valid: Boolean) {
        val name = loadConfig().optString("username", "")
        when {
            name.isEmpty() -> {
                accountBadge.text = "Chưa đăng nhập"
                accountBadge.setTextColor(cText3)
                accountDot.setBackgroundResource(R.drawable.dot_inactive)
                stopDotPulse()
            }
            valid -> {
                accountBadge.text = name
                accountBadge.setTextColor(cGreen)
                accountDot.setBackgroundResource(R.drawable.dot_active)
                startDotPulse()
            }
            else -> {
                accountBadge.text = "Cookie hết hạn"
                accountBadge.setTextColor(cRed)
                accountDot.setBackgroundResource(R.drawable.dot_error)
                stopDotPulse()
            }
        }
        accountBadge.animate().cancel()
        accountBadge.alpha = 0.2f
        accountBadge.animate().alpha(1f).setDuration(300).start()
    }

    private fun startDotPulse() {
        if (dotAnim == null) dotAnim = pulseAlpha(accountDot, 1f, 0.3f, 1300L)
    }

    private fun stopDotPulse() {
        dotAnim?.cancel()
        dotAnim = null
        accountDot.alpha = 1f
    }

    private fun showAccountCard(name: String, uid: Long) {
        avatarText.text = name.take(1).uppercase()
        tvAccountName.text = name
        tvAccountUid.text = "uid $uid"
        if (accountCard.visibility != View.VISIBLE) {
            accountCard.visibility = View.VISIBLE
            accountCard.alpha = 0f
            accountCard.translationY = dp(24).toFloat()
            accountCard.animate().alpha(1f).translationY(0f).setDuration(420)
                .setInterpolator(OvershootInterpolator(1.2f)).start()
        }
    }

    private fun hideAccountCard() {
        if (accountCard.visibility == View.VISIBLE) {
            accountCard.animate().alpha(0f).translationY(dp(16).toFloat()).setDuration(200)
                .withEndAction { accountCard.visibility = View.GONE }
                .start()
        }
    }

    // ── tab, indicator, chuyển trang ──

    private fun selectTab(idx: Int, force: Boolean = false) {
        if (idx == currentTab && !force) return
        val prev = currentTab
        currentTab = idx
        val dir = if (prev < 0 || idx > prev) 1f else -1f
        val offset = screenW * 0.16f * dir

        if (prev >= 0 && prev != idx) {
            val out = pages[prev]
            out.animate().cancel()
            out.animate().translationX(-offset).alpha(0f).setDuration(180)
                .setInterpolator(AccelerateInterpolator())
                .withEndAction {
                    if (currentTab != prev) {
                        out.visibility = View.GONE
                        out.translationX = 0f
                    }
                }
                .start()
        }

        val inc = pages[idx]
        inc.animate().cancel()
        inc.visibility = View.VISIBLE
        inc.translationX = offset
        inc.alpha = 0f
        inc.animate().translationX(0f).alpha(1f).setDuration(320)
            .setInterpolator(DecelerateInterpolator(1.6f)).start()
        staggerChildren(inc)

        for (i in tabs.indices) {
            val on = i == idx
            animateTabColors(i, on)
            val s = if (on) 1.14f else 1f
            tabIcons[i].animate().scaleX(s).scaleY(s).setDuration(300)
                .setInterpolator(OvershootInterpolator(2f)).start()
        }
        moveIndicator(idx, animate = prev >= 0)
        if (idx == 1) renderHistoryChips()
    }

    private fun animateTabColors(i: Int, on: Boolean) {
        val label = tabLabels[i]
        val icon = tabIcons[i]
        val from = label.currentTextColor
        val to = if (on) cBlue else cIdle
        val argb = ArgbEvaluator()
        ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 280
            addUpdateListener { a ->
                val c = argb.evaluate(a.animatedFraction, from, to) as Int
                label.setTextColor(c)
                icon.imageTintList = ColorStateList.valueOf(c)
            }
            start()
        }
    }

    private fun moveIndicator(idx: Int, animate: Boolean) {
        tabFrame.post {
            val tab = tabs[idx]
            val lp = indicator.layoutParams
            if (lp.width != tab.width) {
                lp.width = tab.width
                indicator.layoutParams = lp
            }
            val target = tab.left.toFloat()
            if (!animate) {
                indicator.translationX = target
                return@post
            }
            val a = ObjectAnimator.ofFloat(indicator, View.TRANSLATION_X, indicator.translationX, target)
            a.duration = 420
            a.interpolator = OvershootInterpolator(0.85f)
            a.start()
        }
    }

    private fun staggerChildren(root: View) {
        val container = (if (root is ScrollView) root.getChildAt(0) else root) as? ViewGroup ?: return
        for (i in 0 until container.childCount) {
            val child = container.getChildAt(i)
            child.animate().cancel()
            child.alpha = 0f
            child.translationY = dp(22).toFloat()
            child.animate().alpha(1f).translationY(0f)
                .setStartDelay(70L + 55L * i)
                .setDuration(420)
                .setInterpolator(DecelerateInterpolator(1.5f))
                .start()
        }
    }

    // ── hiệu ứng dùng chung ──

    private fun View.shake() {
        val a = ObjectAnimator.ofFloat(this, View.TRANSLATION_X, 0f, -14f, 14f, -10f, 10f, -5f, 5f, 0f)
        a.duration = 460
        a.start()
    }

    private fun View.bounce() {
        animate().cancel()
        animate().scaleX(1.06f).scaleY(1.06f).setDuration(120)
            .setInterpolator(DecelerateInterpolator())
            .withEndAction {
                animate().scaleX(1f).scaleY(1f).setDuration(320)
                    .setInterpolator(OvershootInterpolator(2.2f)).start()
            }
            .start()
    }

    private fun Button.setTextFade(t: String) {
        if (text.toString() == t) return
        animate().cancel()
        animate().alpha(0.35f).setDuration(110).withEndAction {
            text = t
            animate().alpha(1f).setDuration(180).start()
        }.start()
    }

    // ── cookie ──

    private fun toggleCookieVisibility() {
        cookieVisible = !cookieVisible
        val pos = cookieInput.selectionEnd.coerceAtLeast(0)
        cookieInput.inputType = if (cookieVisible) {
            InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
        } else {
            InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE or
                InputType.TYPE_TEXT_VARIATION_PASSWORD
        }
        cookieInput.setSelection(pos.coerceAtMost(cookieInput.text.length))
        btnToggleShow.animate().cancel()
        btnToggleShow.animate().alpha(0f).setDuration(100).withEndAction {
            btnToggleShow.setImageResource(if (cookieVisible) R.drawable.ic_eye_off else R.drawable.ic_eye)
            btnToggleShow.animate().alpha(1f).setDuration(160).start()
        }.start()
    }

    private fun pasteClipboard() {
        val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val text = cm.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(this)?.toString()
        if (text.isNullOrBlank()) {
            log("[WARN] Clipboard trống.")
            return
        }
        cookieInput.setText(text.trim())
        cookieInput.bounce()
        log("Đã dán từ clipboard.")
    }

    private fun copyCookie() {
        val cookie = loadConfig().optString("cookie", "")
        if (cookie.isEmpty()) {
            log("[ERR] Chưa có cookie đã lưu.")
            return
        }
        val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("cookie", cookie))
        log("[OK] Đã copy cookie vào clipboard.")
    }

    private fun launchRoblox() {
        val pkg = getPackage()
        val intent = packageManager.getLaunchIntentForPackage(pkg)
        if (intent == null) {
            log("[ERR] Không tìm thấy app $pkg.")
        } else {
            startActivity(intent)
            log("Đang mở Roblox…")
        }
    }

    private fun getPackage(): String = loadConfig().optString("package", "com.roblox.client")

    private fun openDiscord() {
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://discord.gg/deVVQEVybd")))
        } catch (e: Exception) {
            log("[ERR] Không mở được trình duyệt.")
        }
    }

    private fun doInject() {
        if (isBusy) return
        val cookie = cleanCookie(cookieInput.text.toString())
        if (cookie.isEmpty()) {
            log("[ERR] Cookie rỗng.")
            cookieInput.shake()
            return
        }
        val pkg = getPackage()
        setBusy(true)
        scope.launch {
            try {
                log("Đang xác thực cookie…")
                val user = withContext(Dispatchers.IO) { verifyCookie(cookie) }
                if (user == null) {
                    log("[ERR] Cookie không hợp lệ hoặc đã hết hạn.")
                    btnInject.shake()
                    return@launch
                }
                val name = user.optString("name", "?")
                val uid = user.optLong("id", 0L)
                log("[OK] $name (uid $uid)")
                saveAccount(cookie, name, uid)
                loadAccountStatus()
                log("Đang inject vào Roblox…")
                val err = withContext(Dispatchers.IO) { injectCookie(cookie, pkg) }
                if (err == null) {
                    log("[OK] Inject thành công, mở Roblox lên nhé.")
                    accountCard.bounce()
                    haptic()
                } else {
                    log("[ERR] $err")
                    btnInject.shake()
                }
            } finally {
                setBusy(false)
            }
        }
    }

    private fun saveAccount(cookie: String, name: String, uid: Long) {
        val cfg = loadConfig()
        cfg.put("cookie", cookie)
        cfg.put("username", name)
        cfg.put("user_id", uid)
        saveConfig(cfg)
    }

    private fun cleanCookie(raw: String): String {
        val t = raw.trim()
        val m = Regex("""\.ROBLOSECURITY\s*=\s*([^\s'";]+)""").find(t)
        return m?.let { it.groupValues[1] }?.trim() ?: t
    }

    private fun verifyCookie(cookie: String): JSONObject? = try {
        val req = Request.Builder()
            .url("https://users.roblox.com/v1/users/authenticated")
            .header("Cookie", ".ROBLOSECURITY=$cookie")
            .header("User-Agent", "Roblox/WinInet")
            .build()
        http.newCall(req).execute().use { resp ->
            val body = resp.body?.string()
            if (body == null) null else JSONObject(body).takeIf { it.has("id") }
        }
    } catch (e: Exception) {
        null
    }

    private fun isRooted(): Boolean = try {
        suRun("id -u").lines().any { it.trim() == "0" }
    } catch (e: Exception) {
        false
    }

    private fun suRun(cmd: String): String {
        val p = ProcessBuilder("su", "-c", cmd).redirectErrorStream(true).start()
        val out = p.inputStream.bufferedReader().use { it.readText() }
        p.waitFor()
        return out
    }

    // trả về null nếu thành công, ngược lại là thông báo lỗi
    private fun injectCookie(cookie: String, pkg: String): String? {
        val dbSrc = "/data/data/$pkg/app_webview/Default/Cookies"
        val tmp = File(cacheDir, "th_cookies_tmp")
        return try {
            suRun("am force-stop $pkg")
            Thread.sleep(900)
            val copied = suRun("cp -f $dbSrc ${tmp.absolutePath} && chmod 666 ${tmp.absolutePath} && echo ok")
            if (!copied.contains("ok")) {
                return "Không đọc được Cookies DB. Mở Roblox 1 lần rồi thử lại."
            }
            android.database.sqlite.SQLiteDatabase.openDatabase(
                tmp.absolutePath, null,
                android.database.sqlite.SQLiteDatabase.OPEN_READWRITE
            ).use { db ->
                val cols = mutableSetOf<String>()
                db.rawQuery("PRAGMA table_info(cookies)", null).use { c ->
                    while (c.moveToNext()) cols.add(c.getString(1))
                }
                db.execSQL("DELETE FROM cookies WHERE name='.ROBLOSECURITY' AND host_key LIKE '%roblox.com'")
                val now = System.currentTimeMillis() * 1000L + 11_644_473_600_000_000L
                val row = linkedMapOf<String, Any>(
                    "creation_utc" to now,
                    "host_key" to ".roblox.com",
                    "name" to ".ROBLOSECURITY",
                    "value" to cookie,
                    "encrypted_value" to ByteArray(0),
                    "path" to "/",
                    "expires_utc" to now + 60L * 24 * 3600 * 1_000_000,
                    "is_secure" to 1L,
                    "is_httponly" to 1L,
                    "last_access_utc" to now,
                    "has_expires" to 1L,
                    "is_persistent" to 1L,
                    "priority" to 1L,
                    "samesite" to -1L,
                    "source_scheme" to 2L,
                    "source_port" to 443L,
                    "last_update_utc" to now,
                    "top_frame_site_key" to "",
                    "is_same_party" to 0L,
                    "source_type" to 0L,
                    "has_cross_site_ancestor" to 0L
                )
                val cv = ContentValues()
                for ((k, v) in row) {
                    if (k !in cols) continue
                    when (v) {
                        is Long -> cv.put(k, v)
                        is String -> cv.put(k, v)
                        is ByteArray -> cv.put(k, v)
                    }
                }
                db.insert("cookies", null, cv)
            }
            val back = suRun("cp -f ${tmp.absolutePath} $dbSrc && chmod 600 $dbSrc && echo ok")
            if (back.contains("ok")) null else "Không ghi lại được Cookies DB."
        } catch (e: Exception) {
            "Lỗi inject: ${e.message ?: e.javaClass.simpleName}"
        } finally {
            tmp.delete()
        }
    }

    // ── vào game + lịch sử ──

    private fun doOpenGame() {
        val raw = placeInput.text.toString().trim()
        val target = parsePlaceTarget(raw)
        val pid = target.first
        if (pid == null) {
            log("[ERR] Không nhận ra PlaceID hoặc link.")
            placeInput.shake()
            return
        }
        val lc = target.second
        saveHistory(pid)
        renderHistoryChips()
        val uri = if (lc != null) {
            "roblox://placeId=$pid&privateServerLinkCode=$lc"
        } else {
            "roblox://placeId=$pid"
        }
        log("Đang mở PlaceID $pid…")
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(uri)).setPackage(getPackage()))
        } catch (e: Exception) {
            log("[ERR] Không mở được Roblox. Kiểm tra app đã cài chưa.")
        }
    }

    private fun parsePlaceTarget(raw: String): Pair<String?, String?> {
        val m = Regex("""roblox\.com/games/(\d+)""").find(raw)
        if (m != null) {
            val lc = Regex("""privateServerLinkCode=([^&\s]+)""").find(raw)?.let { it.groupValues[1] }
            return Pair(m.groupValues[1], lc)
        }
        return if (Regex("""\d+""").matches(raw)) Pair(raw, null) else Pair(null, null)
    }

    private fun saveHistory(pid: String) {
        val cfg = loadConfig()
        val old = cfg.optJSONArray("history") ?: JSONArray()
        val next = JSONArray().put(pid)
        for (i in 0 until old.length()) {
            val p = old.optString(i)
            if (p != pid && next.length() < 6) next.put(p)
        }
        cfg.put("history", next)
        saveConfig(cfg)
    }

    private fun renderHistoryChips() {
        val arr = loadConfig().optJSONArray("history") ?: JSONArray()
        val items = (0 until arr.length()).map { arr.optString(it) }.filter { it.isNotEmpty() }
        historyContainer.visibility = if (items.isEmpty()) View.GONE else View.VISIBLE
        historyRow.removeAllViews()
        items.forEachIndexed { i, pid ->
            val chip = TextView(this)
            chip.text = pid
            chip.textSize = 12f
            chip.setTextColor(cText2)
            chip.typeface = Typeface.MONOSPACE
            chip.gravity = Gravity.CENTER
            chip.setPadding(dp(14), 0, dp(14), 0)
            chip.setBackgroundResource(R.drawable.chip_bg)
            val lp = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, dp(34))
            lp.marginEnd = dp(8)
            chip.layoutParams = lp
            chip.onTap { placeInput.setText(pid) }
            chip.alpha = 0f
            chip.translationX = dp(16).toFloat()
            chip.animate().alpha(1f).translationX(0f).setStartDelay(60L * i)
                .setDuration(320).setInterpolator(DecelerateInterpolator()).start()
            historyRow.addView(chip)
        }
    }

    // ── cài đặt ──

    private fun savePackage() {
        val pkg = packageInput.text.toString().trim()
        if (!Regex("""[A-Za-z0-9_]+(\.[A-Za-z0-9_]+)+""").matches(pkg)) {
            log("[ERR] Package không hợp lệ, ví dụ: com.roblox.client")
            packageInput.shake()
            return
        }
        val cfg = loadConfig()
        cfg.put("package", pkg)
        saveConfig(cfg)
        btnSavePackage.bounce()
        log("[OK] Đã lưu package: $pkg")
    }

    private fun manualVerify() {
        val cookie = loadConfig().optString("cookie", "")
        if (cookie.isEmpty()) {
            log("[ERR] Chưa có cookie đã lưu.")
            return
        }
        if (isBusy) return
        setBusy(true)
        log("Đang kiểm tra cookie…")
        scope.launch {
            try {
                val user = withContext(Dispatchers.IO) { verifyCookie(cookie) }
                if (user != null) {
                    log("[OK] Cookie còn hiệu lực — ${user.optString("name")}")
                    setAccountState(valid = true)
                } else {
                    log("[WARN] Cookie đã hết hạn — dán cookie mới.")
                    setAccountState(valid = false)
                }
            } finally {
                setBusy(false)
            }
        }
    }

    // bấm 2 lần để xóa, lần đầu chỉ đổi chữ nút
    private fun requestClearData() {
        if (!clearArmed) {
            clearArmed = true
            btnClearData.text = "Nhấn lần nữa để xác nhận"
            handler.removeCallbacks(disarmClear)
            handler.postDelayed(disarmClear, 2600L)
            return
        }
        handler.removeCallbacks(disarmClear)
        disarmClear.run()
        saveConfig(JSONObject())
        cookieInput.setText("")
        placeInput.setText("")
        loadAccountStatus()
        renderHistoryChips()
        log("[OK] Đã xóa toàn bộ dữ liệu.")
    }

    // ── nhật ký + toast ──

    private fun log(msg: String) {
        val accent = when {
            msg.startsWith("[OK]") -> cGreen
            msg.startsWith("[ERR]") -> cRed
            msg.startsWith("[WARN]") -> cAmber
            msg.endsWith("…") -> cBlue
            else -> cText2
        }
        val stamp = timeFmt.format(Date()) + "  "
        val sb = SpannableStringBuilder(logText.text)
        val start = sb.length
        sb.append(stamp).append(msg).append('\n')
        sb.setSpan(ForegroundColorSpan(cIdle), start, start + stamp.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        sb.setSpan(ForegroundColorSpan(accent), start + stamp.length, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        logText.text = sb
        logScroll.post { logScroll.fullScroll(View.FOCUS_DOWN) }
        showToast(msg, accent)
    }

    private fun clearLog() {
        logText.animate().cancel()
        logText.animate().alpha(0f).setDuration(150).withEndAction {
            logText.text = ""
            logText.alpha = 1f
        }.start()
    }

    private fun showToast(msg: String, color: Int) {
        handler.removeCallbacks(hideToast)
        toast.text = msg
        toast.setTextColor(color)
        toast.animate().cancel()
        toast.alpha = 0f
        toast.translationY = dp(24).toFloat()
        toast.animate().alpha(1f).translationY(0f).setDuration(280)
            .setInterpolator(OvershootInterpolator(1.1f)).start()
        handler.postDelayed(hideToast, 2000L)
    }

    // ── busy + helper ──

    private fun setBusy(on: Boolean) {
        isBusy = on
        listOf<View>(btnInject, btnOpen, btnPaste, btnToggleShow, btnVerifyCookie, btnSavePackage)
            .forEach { it.isEnabled = !on }
        progressBar.visibility = if (on) View.VISIBLE else View.GONE
        btnInject.setTextFade(if (on) "Đang xử lý…" else "Xác thực & Inject")
    }

    @Suppress("DEPRECATION")
    private fun haptic() {
        try {
            val v = getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator ?: return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                v.vibrate(VibrationEffect.createOneShot(18, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                v.vibrate(18)
            }
        } catch (e: Exception) {
            // rung chỉ là hiệu ứng phụ, lỗi thì bỏ qua
        }
    }

    private fun dp(v: Int): Int = (v * density).toInt()

    private fun loadConfig(): JSONObject =
        try {
            JSONObject(configFile.readText())
        } catch (e: Exception) {
            JSONObject()
        }

    private fun saveConfig(cfg: JSONObject) {
        configFile.writeText(cfg.toString(2))
    }

    override fun onDestroy() {
        loops.forEach { it.cancel() }
        loops.clear()
        handler.removeCallbacksAndMessages(null)
        scope.cancel()
        super.onDestroy()
    }
}
