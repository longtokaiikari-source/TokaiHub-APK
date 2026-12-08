package com.longtokaiikari.tokaihub

import android.animation.ObjectAnimator
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.VibrationEffect
import android.os.Vibrator
import android.text.InputType
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.view.MotionEvent
import android.view.View
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import kotlinx.coroutines.*
import okhttp3.*
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.*

class MainActivity : AppCompatActivity() {

    private val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    private val http  = OkHttpClient.Builder()
        .connectTimeout(10, java.util.concurrent.TimeUnit.SECONDS)
        .readTimeout(10, java.util.concurrent.TimeUnit.SECONDS).build()

    private val configFile by lazy { File(filesDir, "tokaihub_config.json") }
    private var cookieVisible = false
    private var rootCheckJob: Job? = null
    private val timeFmt = SimpleDateFormat("HH:mm:ss", Locale.getDefault())

    // ── views ──────────────────────────────────────────────────────────────────
    private lateinit var splashOverlay     : View
    private lateinit var splashLogo        : View
    private lateinit var splashTitle       : View
    private lateinit var splashSub         : View
    private lateinit var rootIcon          : ImageView
    private lateinit var rootBadge         : TextView
    private lateinit var accountDot        : View
    private lateinit var accountBadge      : TextView
    // tabs — now LinearLayout containing icon + text
    private lateinit var tabCookie         : LinearLayout
    private lateinit var tabGame           : LinearLayout
    private lateinit var tabLog            : LinearLayout
    private lateinit var tabSettings       : LinearLayout
    private lateinit var tabCookieIcon     : ImageView
    private lateinit var tabGameIcon       : ImageView
    private lateinit var tabLogIcon        : ImageView
    private lateinit var tabSettingsIcon   : ImageView
    private lateinit var tabCookieText     : TextView
    private lateinit var tabGameText       : TextView
    private lateinit var tabLogText        : TextView
    private lateinit var tabSettingsText   : TextView
    // pages
    private lateinit var pageCookie        : View
    private lateinit var pageGame          : View
    private lateinit var pageLog           : View
    private lateinit var pageSettings      : View
    // cookie page
    private lateinit var cookieInput       : EditText
    private lateinit var btnPaste          : ImageButton
    private lateinit var btnToggleShow     : ImageButton
    private lateinit var progressBar       : ProgressBar
    private lateinit var btnInject         : Button
    private lateinit var btnDiscord        : ImageButton
    private lateinit var btnDiscordCard    : Button
    private lateinit var btnDiscordLog     : Button
    private lateinit var btnDiscordSettings: Button
    private lateinit var accountCard       : View
    private lateinit var avatarText        : TextView
    private lateinit var tvAccountName     : TextView
    private lateinit var tvAccountUid      : TextView
    private lateinit var btnCopyCookie     : ImageButton
    private lateinit var btnQuickOpen      : Button
    // game page
    private lateinit var placeInput        : EditText
    private lateinit var btnOpen           : Button
    private lateinit var historyContainer  : View
    private lateinit var historyRow        : LinearLayout
    // log page
    private lateinit var btnClearLog       : ImageButton
    private lateinit var logText           : TextView
    private lateinit var logScroll         : ScrollView
    // settings page
    private lateinit var packageInput      : EditText
    private lateinit var btnSavePackage    : Button
    private lateinit var tvSavedAccount    : TextView
    private lateinit var btnVerifyCookie   : Button
    private lateinit var btnClearData      : Button
    // overlay
    private lateinit var overlay           : View
    private lateinit var overlayMsg        : TextView
    private lateinit var btnRetry          : Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        bindViews()
        runSplash()
    }

    private fun bindViews() {
        splashOverlay      = findViewById(R.id.splashOverlay)
        splashLogo         = findViewById(R.id.splashLogo)
        splashTitle        = findViewById(R.id.splashTitle)
        splashSub          = findViewById(R.id.splashSub)
        rootIcon           = findViewById(R.id.rootIcon)
        rootBadge          = findViewById(R.id.rootBadge)
        accountDot         = findViewById(R.id.accountDot)
        accountBadge       = findViewById(R.id.accountBadge)
        tabCookie          = findViewById(R.id.tabCookie)
        tabGame            = findViewById(R.id.tabGame)
        tabLog             = findViewById(R.id.tabLog)
        tabSettings        = findViewById(R.id.tabSettings)
        tabCookieIcon      = findViewById(R.id.tabCookieIcon)
        tabGameIcon        = findViewById(R.id.tabGameIcon)
        tabLogIcon         = findViewById(R.id.tabLogIcon)
        tabSettingsIcon    = findViewById(R.id.tabSettingsIcon)
        tabCookieText      = findViewById(R.id.tabCookieText)
        tabGameText        = findViewById(R.id.tabGameText)
        tabLogText         = findViewById(R.id.tabLogText)
        tabSettingsText    = findViewById(R.id.tabSettingsText)
        pageCookie         = findViewById(R.id.pageCookie)
        pageGame           = findViewById(R.id.pageGame)
        pageLog            = findViewById(R.id.pageLog)
        pageSettings       = findViewById(R.id.pageSettings)
        cookieInput        = findViewById(R.id.cookieInput)
        btnPaste           = findViewById(R.id.btnPaste)
        btnToggleShow      = findViewById(R.id.btnToggleShow)
        progressBar        = findViewById(R.id.progressBar)
        btnInject          = findViewById(R.id.btnInject)
        btnDiscord         = findViewById(R.id.btnDiscord)
        btnDiscordCard     = findViewById(R.id.btnDiscordCard)
        btnDiscordLog      = findViewById(R.id.btnDiscordLog)
        btnDiscordSettings = findViewById(R.id.btnDiscordSettings)
        accountCard        = findViewById(R.id.accountCard)
        avatarText         = findViewById(R.id.avatarText)
        tvAccountName      = findViewById(R.id.tvAccountName)
        tvAccountUid       = findViewById(R.id.tvAccountUid)
        btnCopyCookie      = findViewById(R.id.btnCopyCookie)
        btnQuickOpen       = findViewById(R.id.btnQuickOpen)
        placeInput         = findViewById(R.id.placeInput)
        btnOpen            = findViewById(R.id.btnOpen)
        historyContainer   = findViewById(R.id.historyContainer)
        historyRow         = findViewById(R.id.historyRow)
        btnClearLog        = findViewById(R.id.btnClearLog)
        logText            = findViewById(R.id.logText)
        logScroll          = findViewById(R.id.logScroll)
        packageInput       = findViewById(R.id.packageInput)
        btnSavePackage     = findViewById(R.id.btnSavePackage)
        tvSavedAccount     = findViewById(R.id.tvSavedAccount)
        btnVerifyCookie    = findViewById(R.id.btnVerifyCookie)
        btnClearData       = findViewById(R.id.btnClearData)
        overlay            = findViewById(R.id.rootOverlay)
        overlayMsg         = findViewById(R.id.overlayMsg)
        btnRetry           = findViewById(R.id.btnRetry)
    }

    // ── splash ──────────────────────────────────────────────────────────────────

    private fun runSplash() {
        splashLogo.scaleX = 0.7f; splashLogo.scaleY = 0.7f
        splashLogo.animate().alpha(1f).scaleX(1f).scaleY(1f)
            .setDuration(600).setInterpolator(OvershootInterpolator(1.2f)).start()
        splashTitle.animate().alpha(1f).setStartDelay(300).setDuration(400).start()
        splashSub.animate().alpha(1f).setStartDelay(500).setDuration(400).start()

        splashOverlay.postDelayed({
            splashOverlay.animate().alpha(0f).setDuration(400)
                .withEndAction { splashOverlay.visibility = View.GONE }.start()
            checkRootAndInit()
        }, 1600)
    }

    // ── root check ──────────────────────────────────────────────────────────────

    private fun checkRootAndInit() {
        rootCheckJob?.cancel()
        btnRetry.isEnabled = false
        rootBadge.text = "Checking…"
        rootIcon.imageTintList = ColorStateList.valueOf(Color.parseColor("#252545"))

        rootCheckJob = scope.launch {
            val rooted = withContext(Dispatchers.IO) { isRooted() }
            if (!rooted) {
                overlay.visibility = View.VISIBLE
                overlayMsg.text = "Thiết bị chưa root.\n\nTokaiHub cần quyền root để inject cookie.\n\nVui lòng root (Magisk / KernelSU) rồi thử lại."
                btnRetry.isEnabled = true
                return@launch
            }
            overlay.visibility = View.GONE
            rootBadge.text = "Rooted"
            rootBadge.setTextColor(Color.parseColor("#40C057"))
            rootIcon.imageTintList = ColorStateList.valueOf(Color.parseColor("#40C057"))
            loadAccountStatus()
            setupButtons()
            selectTab(0)

            val saved = loadConfig().optString("cookie", "")
            if (saved.isNotEmpty()) {
                log("Đang kiểm tra cookie đã lưu…")
                val user = withContext(Dispatchers.IO) { verifyCookie(saved) }
                if (user != null) log("[OK] Cookie còn hiệu lực — ${user.optString("name")}")
                else {
                    log("[WARN] Cookie đã hết hạn — vui lòng nhập lại.")
                    accountBadge.text = "Cookie hết hạn"
                    accountBadge.setTextColor(Color.parseColor("#FA5252"))
                    accountDot.setBackgroundResource(R.drawable.dot_error)
                }
                selectTab(2)
            } else {
                log("Sẵn sàng.")
            }
        }
    }

    private fun isRooted(): Boolean {
        return try {
            val p = Runtime.getRuntime().exec(arrayOf("su", "-c", "echo ok"))
            p.inputStream.bufferedReader().readText().trim() == "ok".also { p.waitFor() }
        } catch (e: Exception) { false }
    }

    // ── account ─────────────────────────────────────────────────────────────────

    private fun loadAccountStatus() {
        val cfg   = loadConfig()
        val uname = cfg.optString("username", "")
        val uid   = cfg.optLong("user_id", 0)
        if (uname.isNotEmpty()) {
            accountBadge.text = uname
            accountBadge.setTextColor(Color.parseColor("#40C057"))
            accountDot.setBackgroundResource(R.drawable.dot_active)
            showAccountCard(uname, uid)
        } else {
            accountBadge.text = "Chưa đăng nhập"
            accountBadge.setTextColor(Color.parseColor("#1E1E3A"))
            accountDot.setBackgroundResource(R.drawable.dot_inactive)
            accountCard.visibility = View.GONE
        }
        tvSavedAccount.text = if (uname.isNotEmpty()) "$uname  (uid $uid)" else "(chưa đăng nhập)"
        packageInput.setText(cfg.optString("package", "com.roblox.client"))
    }

    private fun showAccountCard(name: String, uid: Long) {
        avatarText.text    = name.take(1).uppercase()
        tvAccountName.text = name
        tvAccountUid.text  = "uid: $uid"
        if (accountCard.visibility != View.VISIBLE) {
            accountCard.alpha = 0f
            accountCard.translationY = 16f
            accountCard.visibility = View.VISIBLE
            accountCard.animate().alpha(1f).translationY(0f)
                .setDuration(280).setInterpolator(DecelerateInterpolator()).start()
        }
    }

    private fun getPackage() = loadConfig().optString("package", "com.roblox.client")

    // ── tabs ─────────────────────────────────────────────────────────────────────

    private fun selectTab(idx: Int) {
        // hide ALL pages immediately (fix overlap bug)
        listOf(pageCookie, pageGame, pageLog, pageSettings).forEach { it.visibility = View.GONE }
        // show active page with slide-up animation
        val active = listOf(pageCookie, pageGame, pageLog, pageSettings)[idx]
        active.translationY = 20f; active.alpha = 0f; active.visibility = View.VISIBLE
        active.animate().translationY(0f).alpha(1f)
            .setDuration(200).setInterpolator(DecelerateInterpolator(1.5f)).start()

        val aC = Color.parseColor("#6B7EF5")
        val iC = Color.parseColor("#252545")
        val at = ColorStateList.valueOf(aC)
        val it = ColorStateList.valueOf(iC)

        data class TabGroup(val container: LinearLayout, val icon: ImageView, val label: TextView)
        listOf(
            TabGroup(tabCookie,   tabCookieIcon,   tabCookieText),
            TabGroup(tabGame,     tabGameIcon,     tabGameText),
            TabGroup(tabLog,      tabLogIcon,      tabLogText),
            TabGroup(tabSettings, tabSettingsIcon, tabSettingsText)
        ).forEachIndexed { i, t ->
            val on = i == idx
            t.container.setBackgroundResource(if (on) R.drawable.tab_active else android.R.color.transparent)
            t.icon.imageTintList = if (on) at else it
            t.label.setTextColor(if (on) aC else iC)
            if (on) t.container.animate().scaleX(1f).scaleY(1f).setDuration(80).start()
        }
        if (idx == 1) renderHistoryChips()
    }

    // ── animations ───────────────────────────────────────────────────────────────

    private fun View.pressAnim() {
        setOnTouchListener { v, e ->
            when (e.action) {
                MotionEvent.ACTION_DOWN ->
                    v.animate().scaleX(0.93f).scaleY(0.93f).setDuration(60).start()
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL ->
                    v.animate().scaleX(1f).scaleY(1f).setDuration(80)
                        .setInterpolator(OvershootInterpolator(2f)).start()
            }
            false
        }
    }

    private fun View.shake() {
        ObjectAnimator.ofFloat(this, "translationX",
            0f, -14f, 14f, -10f, 10f, -6f, 6f, 0f).apply {
            duration = 420; start()
        }
    }

    private fun View.pulse(color: Int? = null) {
        animate().scaleX(1.06f).scaleY(1.06f).setDuration(100).withEndAction {
            animate().scaleX(1f).scaleY(1f).setDuration(120)
                .setInterpolator(OvershootInterpolator(3f)).start()
        }.start()
    }

    // ── buttons ──────────────────────────────────────────────────────────────────

    private fun setupButtons() {
        // tabs
        tabCookie.setOnClickListener   { haptic(); selectTab(0) }
        tabGame.setOnClickListener     { haptic(); selectTab(1) }
        tabLog.setOnClickListener      { haptic(); selectTab(2) }
        tabSettings.setOnClickListener { haptic(); selectTab(3) }
        // actions
        btnPaste.setOnClickListener        { haptic(); pasteClipboard() }
        btnToggleShow.setOnClickListener   { haptic(); toggleCookieVisibility() }
        btnInject.setOnClickListener       { haptic(); doInject() }
        btnOpen.setOnClickListener         { haptic(); doOpenGame() }
        btnClearLog.setOnClickListener     { haptic(); clearLog() }
        btnRetry.setOnClickListener        { haptic(); checkRootAndInit() }
        btnQuickOpen.setOnClickListener    { haptic(); launchRoblox() }
        btnCopyCookie.setOnClickListener   { haptic(); copyCurrentCookie() }
        btnSavePackage.setOnClickListener  { haptic(); savePackage() }
        btnVerifyCookie.setOnClickListener { haptic(); manualVerify() }
        btnClearData.setOnClickListener    { haptic(); clearAllData() }
        listOf(btnDiscord, btnDiscordCard, btnDiscordLog, btnDiscordSettings).forEach {
            it.setOnClickListener { haptic(); openDiscord() }
        }
        // press animations on main buttons
        listOf(btnInject, btnOpen, btnSavePackage, btnVerifyCookie, btnClearData,
               btnDiscordCard, btnDiscordLog, btnDiscordSettings, btnQuickOpen,
               btnPaste, btnToggleShow, btnCopyCookie, btnClearLog).forEach { it.pressAnim() }
        listOf(tabCookie, tabGame, tabLog, tabSettings).forEach { it.pressAnim() }
    }

    private fun openDiscord() =
        startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://discord.gg/deVVQEVybd")))

    private fun launchRoblox() {
        val i = packageManager.getLaunchIntentForPackage(getPackage())
        if (i != null) startActivity(i) else log("[ERR] Roblox chưa cài.")
    }

    @Suppress("DEPRECATION")
    private fun haptic() {
        try {
            val v = getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
                v.vibrate(VibrationEffect.createOneShot(22, VibrationEffect.DEFAULT_AMPLITUDE))
            else v.vibrate(22)
        } catch (e: Exception) {}
    }

    // ── cookie visibility ────────────────────────────────────────────────────────

    private fun toggleCookieVisibility() {
        cookieVisible = !cookieVisible
        val cur = cookieInput.selectionEnd
        cookieInput.inputType = if (cookieVisible)
            InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
        else
            InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE or
            InputType.TYPE_TEXT_VARIATION_PASSWORD
        cookieInput.setSelection(cur.coerceIn(0, cookieInput.text.length))
        btnToggleShow.setImageResource(if (cookieVisible) R.drawable.ic_eye_off else R.drawable.ic_eye)
        btnToggleShow.pulse()
    }

    // ── clipboard ────────────────────────────────────────────────────────────────

    private fun pasteClipboard() {
        val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val text = cm.primaryClip?.getItemAt(0)?.coerceToText(this)?.toString()
        if (text.isNullOrBlank()) { log("[ERR] Clipboard trống."); return }
        cookieInput.setText(text); log("Đã paste từ clipboard.")
    }

    private fun copyCurrentCookie() {
        val cookie = loadConfig().optString("cookie", "")
        if (cookie.isEmpty()) { log("[ERR] Không có cookie đã lưu."); return }
        val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("cookie", cookie))
        log("[OK] Cookie đã copy vào clipboard."); selectTab(2)
    }

    // ── settings ─────────────────────────────────────────────────────────────────

    private fun savePackage() {
        val pkg = packageInput.text.toString().trim()
        if (pkg.isEmpty()) return
        val cfg = loadConfig(); cfg.put("package", pkg); saveConfig(cfg)
        log("[OK] Đã lưu package: $pkg"); selectTab(2)
    }

    private fun manualVerify() {
        val cookie = loadConfig().optString("cookie", "")
        if (cookie.isEmpty()) { log("[ERR] Chưa có cookie."); selectTab(2); return }
        log("Đang kiểm tra cookie…"); selectTab(2)
        scope.launch {
            val user = withContext(Dispatchers.IO) { verifyCookie(cookie) }
            if (user != null) {
                log("[OK] Cookie còn hiệu lực — ${user.optString("name")}")
                accountBadge.setTextColor(Color.parseColor("#40C057"))
                accountDot.setBackgroundResource(R.drawable.dot_active)
            } else {
                log("[WARN] Cookie đã hết hạn.")
                accountBadge.text = "Cookie hết hạn"
                accountBadge.setTextColor(Color.parseColor("#FA5252"))
                accountDot.setBackgroundResource(R.drawable.dot_error)
            }
        }
    }

    private fun clearAllData() {
        saveConfig(JSONObject()); loadAccountStatus()
        renderHistoryChips(); cookieInput.text.clear(); placeInput.text.clear()
        log("[OK] Đã xóa toàn bộ dữ liệu."); selectTab(2)
    }

    // ── inject ───────────────────────────────────────────────────────────────────

    private fun doInject() {
        val cookie = cleanCookie(cookieInput.text.toString())
        if (cookie.isEmpty()) { log("[ERR] Cookie rỗng."); btnInject.shake(); selectTab(2); return }
        setLoading(true); selectTab(2)

        scope.launch {
            log("Đang xác thực cookie…")
            val user = withContext(Dispatchers.IO) { verifyCookie(cookie) }
            if (user == null) {
                log("[ERR] Cookie không hợp lệ.")
                withContext(Dispatchers.Main) { btnInject.shake() }
                setLoading(false); return@launch
            }
            val name = user.optString("name", "?"); val uid = user.optLong("id", 0)
            log("[OK] $name  (uid $uid)")
            val cfg = loadConfig(); cfg.put("cookie", cookie)
            cfg.put("username", name); cfg.put("user_id", uid)
            saveConfig(cfg); loadAccountStatus()

            log("Đang inject vào Roblox…")
            val ok = withContext(Dispatchers.IO) { injectCookie(cookie) }
            if (ok) {
                log("[OK] Inject thành công!")
                withContext(Dispatchers.Main) { accountCard.pulse(); haptic() }
            } else {
                log("[ERR] Inject thất bại — mở Roblox 1 lần trước.")
                withContext(Dispatchers.Main) { btnInject.shake() }
            }
            setLoading(false)
        }
    }

    private fun cleanCookie(raw: String): String {
        val m = Regex("""\\.ROBLOSECURITY\\s*=\\s*([^\\s'"]+)""").find(raw.trim())
        return m?.groupValues?.get(1)?.trim() ?: raw.trim()
    }

    private fun verifyCookie(cookie: String): JSONObject? {
        return try {
            val req = Request.Builder()
                .url("https://users.roblox.com/v1/users/authenticated")
                .header("Cookie", ".ROBLOSECURITY=$cookie")
                .header("User-Agent", "Roblox/WinInet").build()
            val body = http.newCall(req).execute().body?.string() ?: return null
            JSONObject(body).takeIf { it.has("id") }
        } catch (e: Exception) { null }
    }

    private fun injectCookie(cookie: String): Boolean {
        val pkg = getPackage()
        val dbSrc = "/data/data/$pkg/app_webview/Default/Cookies"
        val tmp = File(cacheDir, "th_cookies_tmp")
        return try {
            su("am force-stop $pkg"); Thread.sleep(1000)
            if (suOutput("cp -f $dbSrc ${tmp.absolutePath} && chmod 666 ${tmp.absolutePath} && echo ok").trim() != "ok") return false
            val db = android.database.sqlite.SQLiteDatabase.openDatabase(
                tmp.absolutePath, null, android.database.sqlite.SQLiteDatabase.OPEN_READWRITE)
            val cur = db.rawQuery("PRAGMA table_info(cookies)", null)
            val cols = mutableSetOf<String>()
            while (cur.moveToNext()) cols.add(cur.getString(1)); cur.close()
            db.execSQL("DELETE FROM cookies WHERE name='.ROBLOSECURITY' AND host_key LIKE '%roblox.com'")
            val now = System.currentTimeMillis() * 1000L + 11_644_473_600_000_000L
            val base = mutableMapOf<String, Any>(
                "creation_utc" to now, "host_key" to ".roblox.com",
                "name" to ".ROBLOSECURITY", "value" to cookie,
                "encrypted_value" to ByteArray(0), "path" to "/",
                "expires_utc" to now + 60L * 24 * 3600 * 1_000_000,
                "is_secure" to 1L, "is_httponly" to 1L, "last_access_utc" to now,
                "has_expires" to 1L, "is_persistent" to 1L, "priority" to 1L,
                "samesite" to -1L, "source_scheme" to 2L,
                "source_port" to 443L, "last_update_utc" to now)
            mapOf("top_frame_site_key" to "", "is_same_party" to 0L,
                "source_type" to 0L, "has_cross_site_ancestor" to 0L)
                .forEach { (k, v) -> if (k in cols) base[k] = v }
            val cv = ContentValues()
            base.forEach { (k, v) ->
                if (k !in cols) return@forEach
                when (v) { is Long -> cv.put(k, v); is String -> cv.put(k, v); is ByteArray -> cv.put(k, v) }
            }
            db.insert("cookies", null, cv); db.close()
            suOutput("cp -f ${tmp.absolutePath} $dbSrc && chmod 600 $dbSrc && echo ok").trim() == "ok"
        } catch (e: Exception) { log("[ERR] ${e.message}"); false }
        finally { tmp.delete() }
    }

    // ── game + history ────────────────────────────────────────────────────────────

    private fun doOpenGame() {
        val (pid, lc) = parsePlaceTarget(placeInput.text.toString().trim())
        if (pid == null) { log("[ERR] Không nhận ra PlaceID / link."); btnOpen.shake(); selectTab(2); return }
        saveHistory(pid); log("Đang mở PlaceID $pid…"); selectTab(2)
        val uri = if (lc != null) "roblox://placeId=$pid&privateServerLinkCode=$lc"
                  else "roblox://placeId=$pid"
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(uri)).apply { setPackage(getPackage()) })
            log("[OK] Đã mở game.")
        } catch (e: Exception) { log("[ERR] Roblox chưa cài: ${e.message}") }
    }

    private fun parsePlaceTarget(raw: String): Pair<String?, String?> {
        val m = Regex("""roblox\.com/games/(\d+)""").find(raw)
        if (m != null) {
            val lc = Regex("""privateServerLinkCode=([^&\s]+)""").find(raw)?.groupValues?.get(1)
            return Pair(m.groupValues[1], lc)
        }
        if (raw.matches(Regex("""\d+"""))) return Pair(raw, null)
        return Pair(null, null)
    }

    private fun saveHistory(pid: String) {
        val cfg = loadConfig(); val hist = cfg.optJSONArray("history") ?: JSONArray()
        val next = JSONArray().apply { put(pid) }
        for (i in 0 until hist.length()) { val p = hist.getString(i); if (p != pid && next.length() < 5) next.put(p) }
        cfg.put("history", next); saveConfig(cfg)
    }

    private fun renderHistoryChips() {
        val hist = (loadConfig().optJSONArray("history") ?: JSONArray()).let { h ->
            (0 until h.length()).map { h.getString(it) }
        }
        historyContainer.visibility = if (hist.isEmpty()) View.GONE else View.VISIBLE
        historyRow.removeAllViews()
        hist.forEach { pid ->
            val chip = Button(this).apply {
                text = pid; textSize = 10f
                setTextColor(Color.parseColor("#2A2A55"))
                setBackgroundResource(R.drawable.chip_bg)
                stateListAnimator = null
                val lp = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, 32.dp)
                lp.marginEnd = 8.dp; layoutParams = lp
                setPadding(24.dp, 0, 24.dp, 0)
                setOnClickListener { haptic(); placeInput.setText(pid); pressAnim() }
            }
            chip.pressAnim()
            historyRow.addView(chip)
        }
    }

    // ── log ──────────────────────────────────────────────────────────────────────

    private fun log(msg: String) {
        val ts    = timeFmt.format(Date())
        val full  = "[$ts] $msg"
        val color = when {
            msg.startsWith("[OK]")   -> Color.parseColor("#40C057")
            msg.startsWith("[ERR]")  -> Color.parseColor("#FA5252")
            msg.startsWith("[WARN]") -> Color.parseColor("#FCC419")
            msg.contains("…")       -> Color.parseColor("#748FFC")
            else -> Color.parseColor("#252545")
        }
        val tsColor = Color.parseColor("#1A1A35")
        val sb = SpannableStringBuilder(logText.text)
        val s  = sb.length
        sb.append("$full\n")
        sb.setSpan(ForegroundColorSpan(tsColor), s, s + ts.length + 2, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        sb.setSpan(ForegroundColorSpan(color), s + ts.length + 2, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        logText.text = sb
        logScroll.post { logScroll.fullScroll(View.FOCUS_DOWN) }
    }

    private fun clearLog() { logText.text = "" }

    // ── loading ───────────────────────────────────────────────────────────────────

    private fun setLoading(on: Boolean) {
        btnInject.isEnabled = !on; btnOpen.isEnabled = !on
        btnPaste.isEnabled = !on; btnToggleShow.isEnabled = !on
        progressBar.visibility = if (on) View.VISIBLE else View.GONE
        btnInject.text = if (on) "Đang xử lý…" else "Xác thực  +  Inject Cookie"
    }

    private val Int.dp get() = (this * resources.displayMetrics.density).toInt()

    // ── helpers ───────────────────────────────────────────────────────────────────

    private fun su(cmd: String) = Runtime.getRuntime().exec(arrayOf("su", "-c", cmd)).waitFor()
    private fun suOutput(cmd: String): String {
        val p = Runtime.getRuntime().exec(arrayOf("su", "-c", cmd)); p.waitFor()
        return p.inputStream.bufferedReader().readText()
    }
    private fun loadConfig(): JSONObject =
        try { JSONObject(configFile.readText()) } catch (e: Exception) { JSONObject() }
    private fun saveConfig(cfg: JSONObject) = configFile.writeText(cfg.toString(2))

    override fun onDestroy() { super.onDestroy(); scope.cancel() }
}
