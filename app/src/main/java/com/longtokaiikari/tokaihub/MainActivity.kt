package com.longtokaiikari.tokaihub

import android.content.ClipboardManager
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.view.View
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import kotlinx.coroutines.*
import okhttp3.*
import org.json.JSONObject
import java.io.File

class MainActivity : AppCompatActivity() {

    private val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    private val http  = OkHttpClient.Builder()
        .connectTimeout(10, java.util.concurrent.TimeUnit.SECONDS)
        .readTimeout(10, java.util.concurrent.TimeUnit.SECONDS)
        .build()

    private val configFile by lazy { File(filesDir, "tokaihub_config.json") }

    // ── views ─────────────────────────────────────────────────────────────────
    private lateinit var rootBadge     : TextView
    private lateinit var accountBadge  : TextView
    private lateinit var tabCookie     : Button
    private lateinit var tabGame       : Button
    private lateinit var tabLog        : Button
    private lateinit var pageCookie    : View
    private lateinit var pageGame      : View
    private lateinit var pageLog       : View
    private lateinit var cookieInput   : EditText
    private lateinit var btnPaste      : Button
    private lateinit var progressBar   : ProgressBar
    private lateinit var btnInject     : Button
    private lateinit var btnDiscord    : Button
    private lateinit var btnDiscordCard: Button
    private lateinit var placeInput    : EditText
    private lateinit var btnOpen       : Button
    private lateinit var btnClearLog   : Button
    private lateinit var logText       : TextView
    private lateinit var logScroll     : ScrollView
    private lateinit var overlay       : View
    private lateinit var overlayMsg    : TextView
    private lateinit var btnRetry      : Button

    // retry debounce
    private var rootCheckJob: Job? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        bindViews()
        checkRootAndInit()
    }

    private fun bindViews() {
        rootBadge      = findViewById(R.id.rootBadge)
        accountBadge   = findViewById(R.id.accountBadge)
        tabCookie      = findViewById(R.id.tabCookie)
        tabGame        = findViewById(R.id.tabGame)
        tabLog         = findViewById(R.id.tabLog)
        pageCookie     = findViewById(R.id.pageCookie)
        pageGame       = findViewById(R.id.pageGame)
        pageLog        = findViewById(R.id.pageLog)
        cookieInput    = findViewById(R.id.cookieInput)
        btnPaste       = findViewById(R.id.btnPaste)
        progressBar    = findViewById(R.id.progressBar)
        btnInject      = findViewById(R.id.btnInject)
        btnDiscord     = findViewById(R.id.btnDiscord)
        btnDiscordCard = findViewById(R.id.btnDiscordCard)
        placeInput     = findViewById(R.id.placeInput)
        btnOpen        = findViewById(R.id.btnOpen)
        btnClearLog    = findViewById(R.id.btnClearLog)
        logText        = findViewById(R.id.logText)
        logScroll      = findViewById(R.id.logScroll)
        overlay        = findViewById(R.id.rootOverlay)
        overlayMsg     = findViewById(R.id.overlayMsg)
        btnRetry       = findViewById(R.id.btnRetry)
    }

    // ── root check (debounced) ────────────────────────────────────────────────

    private fun checkRootAndInit() {
        // cancel any pending check → prevents UI race when tapping retry fast
        rootCheckJob?.cancel()
        btnRetry.isEnabled = false
        rootBadge.text = "⏳  Checking…"
        rootBadge.setTextColor(Color.parseColor("#252545"))

        rootCheckJob = scope.launch {
            val rooted = withContext(Dispatchers.IO) { isRooted() }

            if (!rooted) {
                overlay.visibility = View.VISIBLE
                overlayMsg.text =
                    "Thiết bị chưa root.\n\n" +
                    "TokaiHub cần quyền root để inject cookie vào Roblox.\n\n" +
                    "Vui lòng root thiết bị (Magisk / KernelSU) rồi thử lại."
                btnRetry.isEnabled = true
                return@launch
            }

            overlay.visibility = View.GONE
            rootBadge.text = "✓  Rooted"
            rootBadge.setTextColor(Color.parseColor("#40C057"))
            loadAccountStatus()
            setupButtons()
            selectTab(0)
            log("● Sẵn sàng.")
        }
    }

    private fun isRooted(): Boolean {
        return try {
            val p = Runtime.getRuntime().exec(arrayOf("su", "-c", "echo ok"))
            val out = p.inputStream.bufferedReader().readText().trim()
            p.waitFor()
            out == "ok"
        } catch (e: Exception) { false }
    }

    private fun loadAccountStatus() {
        val uname = loadConfig().optString("username", "")
        if (uname.isNotEmpty()) {
            accountBadge.text = "●  $uname"
            accountBadge.setTextColor(Color.parseColor("#40C057"))
        } else {
            accountBadge.text = "●  Chưa đăng nhập"
            accountBadge.setTextColor(Color.parseColor("#1E1E3A"))
        }
    }

    // ── tabs ──────────────────────────────────────────────────────────────────

    private fun selectTab(idx: Int) {
        pageCookie.visibility = if (idx == 0) View.VISIBLE else View.GONE
        pageGame.visibility   = if (idx == 1) View.VISIBLE else View.GONE
        pageLog.visibility    = if (idx == 2) View.VISIBLE else View.GONE

        val tabs   = listOf(tabCookie, tabGame, tabLog)
        val active = Color.parseColor("#6B7EF5")
        val idle   = Color.parseColor("#252545")
        tabs.forEachIndexed { i, btn ->
            btn.setTextColor(if (i == idx) active else idle)
            btn.setBackgroundResource(if (i == idx) R.drawable.tab_active else android.R.color.transparent)
        }
    }

    // ── buttons ───────────────────────────────────────────────────────────────

    private fun setupButtons() {
        tabCookie.setOnClickListener      { selectTab(0) }
        tabGame.setOnClickListener        { selectTab(1) }
        tabLog.setOnClickListener         { selectTab(2) }
        btnPaste.setOnClickListener       { pasteClipboard() }
        btnInject.setOnClickListener      { doInject() }
        btnOpen.setOnClickListener        { doOpenGame() }
        btnClearLog.setOnClickListener    { clearLog() }
        btnRetry.setOnClickListener       { checkRootAndInit() }
        btnDiscord.setOnClickListener     { openDiscord() }
        btnDiscordCard.setOnClickListener { openDiscord() }
    }

    private fun openDiscord() {
        startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://discord.gg/deVVQEVybd")))
    }

    // ── clipboard ─────────────────────────────────────────────────────────────

    private fun pasteClipboard() {
        val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val text = cm.primaryClip?.getItemAt(0)?.coerceToText(this)?.toString()
        if (text.isNullOrBlank()) { log("⚠  Clipboard trống."); return }
        cookieInput.setText(text)
        log("📋  Đã paste từ clipboard.")
    }

    // ── inject ────────────────────────────────────────────────────────────────

    private fun doInject() {
        val cookie = cleanCookie(cookieInput.text.toString())
        if (cookie.isEmpty()) { log("⚠  Cookie rỗng."); selectTab(2); return }
        setLoading(true)
        selectTab(2)

        scope.launch {
            log("🔐  Đang xác thực cookie…")
            val user = withContext(Dispatchers.IO) { verifyCookie(cookie) }
            if (user == null) {
                log("✗  Cookie không hợp lệ hoặc hết hạn.")
                setLoading(false); return@launch
            }
            val name = user.optString("name", "?")
            val uid  = user.optLong("id", 0)
            log("✓  $name  (uid $uid)")

            val cfg = loadConfig()
            cfg.put("cookie", cookie); cfg.put("username", name); cfg.put("user_id", uid)
            saveConfig(cfg); loadAccountStatus()

            log("⚙  Đang inject vào Roblox…")
            val ok = withContext(Dispatchers.IO) { injectCookie(cookie) }
            if (ok) log("✓  Inject thành công! Mở Roblox lên nhé.")
            else    log("✗  Inject thất bại — kiểm tra root và mở Roblox 1 lần trước.")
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
                .header("User-Agent", "Roblox/WinInet")
                .build()
            val body = http.newCall(req).execute().body?.string() ?: return null
            JSONObject(body).takeIf { it.has("id") }
        } catch (e: Exception) { null }
    }

    private fun injectCookie(cookie: String): Boolean {
        val pkg   = "com.roblox.client"
        val dbSrc = "/data/data/$pkg/app_webview/Default/Cookies"
        val tmp   = File(cacheDir, "th_cookies_tmp")
        return try {
            su("am force-stop $pkg"); Thread.sleep(1000)
            val cp = suOutput("cp -f $dbSrc ${tmp.absolutePath} && chmod 666 ${tmp.absolutePath} && echo ok")
            if (cp.trim() != "ok") return false

            val db = android.database.sqlite.SQLiteDatabase.openDatabase(
                tmp.absolutePath, null,
                android.database.sqlite.SQLiteDatabase.OPEN_READWRITE
            )
            val cur = db.rawQuery("PRAGMA table_info(cookies)", null)
            val cols = mutableSetOf<String>()
            while (cur.moveToNext()) cols.add(cur.getString(1))
            cur.close()

            db.execSQL("DELETE FROM cookies WHERE name='.ROBLOSECURITY' AND host_key LIKE '%roblox.com'")
            val now = System.currentTimeMillis() * 1000L + 11_644_473_600_000_000L
            val base = mutableMapOf<String, Any>(
                "creation_utc"    to now,
                "host_key"        to ".roblox.com",
                "name"            to ".ROBLOSECURITY",
                "value"           to cookie,
                "encrypted_value" to ByteArray(0),
                "path"            to "/",
                "expires_utc"     to now + 60L * 24 * 3600 * 1_000_000,
                "is_secure"       to 1L, "is_httponly" to 1L,
                "last_access_utc" to now, "has_expires" to 1L,
                "is_persistent"   to 1L, "priority" to 1L,
                "samesite"        to -1L, "source_scheme" to 2L,
                "source_port"     to 443L, "last_update_utc" to now,
            )
            mapOf("top_frame_site_key" to "", "is_same_party" to 0L,
                  "source_type" to 0L, "has_cross_site_ancestor" to 0L)
                .forEach { (k, v) -> if (k in cols) base[k] = v }
            val cv = ContentValues()
            base.forEach { (k, v) ->
                if (k !in cols) return@forEach
                when (v) {
                    is Long -> cv.put(k, v); is String -> cv.put(k, v)
                    is ByteArray -> cv.put(k, v)
                }
            }
            db.insert("cookies", null, cv); db.close()
            suOutput("cp -f ${tmp.absolutePath} $dbSrc && chmod 600 $dbSrc && echo ok").trim() == "ok"
        } catch (e: Exception) { log("✗  ${e.message}"); false }
        finally { tmp.delete() }
    }

    // ── open game ─────────────────────────────────────────────────────────────

    private fun doOpenGame() {
        val (pid, lc) = parsePlaceTarget(placeInput.text.toString().trim())
        if (pid == null) { log("⚠  Không nhận ra PlaceID / link."); selectTab(2); return }
        log("🎮  Đang mở PlaceID $pid…"); selectTab(2)
        val uri = if (lc != null) "roblox://placeId=$pid&privateServerLinkCode=$lc"
                  else "roblox://placeId=$pid"
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(uri)).apply { setPackage("com.roblox.client") })
            log("✓  Đã mở game.")
        } catch (e: Exception) { log("✗  Roblox chưa cài: ${e.message}") }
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

    // ── log (color-coded) ─────────────────────────────────────────────────────

    private fun log(msg: String) {
        val color = when {
            msg.startsWith("✓")  -> Color.parseColor("#40C057")
            msg.startsWith("✗")  -> Color.parseColor("#FA5252")
            msg.startsWith("⚠")  -> Color.parseColor("#FCC419")
            msg.startsWith("🔐") || msg.startsWith("⚙") || msg.startsWith("🎮")
                                 -> Color.parseColor("#748FFC")
            msg.startsWith("📋") -> Color.parseColor("#74C0FC")
            else                 -> Color.parseColor("#2A2A50")
        }
        val sb = SpannableStringBuilder(logText.text)
        val s  = sb.length
        sb.append("$msg\n")
        sb.setSpan(ForegroundColorSpan(color), s, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        logText.text = sb
        logScroll.post { logScroll.fullScroll(View.FOCUS_DOWN) }
    }

    private fun clearLog() { logText.text = "" }

    // ── loading ───────────────────────────────────────────────────────────────

    private fun setLoading(on: Boolean) {
        btnInject.isEnabled = !on; btnOpen.isEnabled = !on; btnPaste.isEnabled = !on
        progressBar.visibility = if (on) View.VISIBLE else View.GONE
    }

    // ── helpers ───────────────────────────────────────────────────────────────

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
