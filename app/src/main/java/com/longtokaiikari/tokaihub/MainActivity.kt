package com.longtokaiikari.tokaihub

import android.animation.ValueAnimator
import android.content.ContentValues
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.view.animation.DecelerateInterpolator
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import com.google.gson.Gson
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
    private lateinit var rootBadge   : TextView
    private lateinit var accountBadge: TextView
    private lateinit var cookieInput : EditText
    private lateinit var btnInject   : Button
    private lateinit var placeInput  : EditText
    private lateinit var btnOpen     : Button
    private lateinit var logText     : TextView
    private lateinit var logScroll   : ScrollView
    private lateinit var overlay     : View
    private lateinit var overlayMsg  : TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        bindViews()
        checkRootAndInit()
    }

    private fun bindViews() {
        rootBadge    = findViewById(R.id.rootBadge)
        accountBadge = findViewById(R.id.accountBadge)
        cookieInput  = findViewById(R.id.cookieInput)
        btnInject    = findViewById(R.id.btnInject)
        placeInput   = findViewById(R.id.placeInput)
        btnOpen      = findViewById(R.id.btnOpen)
        logText      = findViewById(R.id.logText)
        logScroll    = findViewById(R.id.logScroll)
        overlay      = findViewById(R.id.rootOverlay)
        overlayMsg   = findViewById(R.id.overlayMsg)
    }

    // ── root check ────────────────────────────────────────────────────────────

    private fun checkRootAndInit() {
        scope.launch {
            val rooted = withContext(Dispatchers.IO) { isRooted() }
            if (!rooted) {
                overlay.visibility = View.VISIBLE
                overlayMsg.text    = "❌  Thiết bị chưa root\n\nTokaiHub cần root để inject cookie vào Roblox.\n\nVui lòng root thiết bị (Magisk / KernelSU) rồi thử lại."
                return@launch
            }
            rootBadge.text            = "✓ Rooted"
            rootBadge.setTextColor(Color.parseColor("#44DD88"))
            loadAccountStatus()
            setupButtons()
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
        val cfg = loadConfig()
        val uname = cfg.optString("username", "")
        if (uname.isNotEmpty()) {
            accountBadge.text = "● $uname"
            accountBadge.setTextColor(Color.parseColor("#44DD88"))
        } else {
            accountBadge.text = "● Chưa đăng nhập"
            accountBadge.setTextColor(Color.parseColor("#888888"))
        }
    }

    // ── buttons ───────────────────────────────────────────────────────────────

    private fun setupButtons() {
        btnInject.setOnClickListener { doInject() }
        btnOpen.setOnClickListener   { doOpenGame() }
    }

    // ── inject cookie ─────────────────────────────────────────────────────────

    private fun doInject() {
        val raw = cookieInput.text.toString().trim()
        val cookie = cleanCookie(raw)
        if (cookie.isEmpty()) { log("⚠  Cookie rỗng."); return }
        setLoading(true)
        clearLog()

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
        val m = Regex("""\\.ROBLOSECURITY\\s*=\\s*([^\\s'"]+)""").find(raw)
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
                "is_secure"       to 1L,
                "is_httponly"     to 1L,
                "last_access_utc" to now,
                "has_expires"     to 1L,
                "is_persistent"   to 1L,
                "priority"        to 1L,
                "samesite"        to -1L,
                "source_scheme"   to 2L,
                "source_port"     to 443L,
                "last_update_utc" to now,
            )
            mapOf("top_frame_site_key" to "", "is_same_party" to 0L,
                  "source_type" to 0L, "has_cross_site_ancestor" to 0L)
                .forEach { (k, v) -> if (k in cols) base[k] = v }

            val cv = ContentValues()
            base.forEach { (k, v) ->
                if (k !in cols) return@forEach
                when (v) {
                    is Long      -> cv.put(k, v)
                    is String    -> cv.put(k, v)
                    is ByteArray -> cv.put(k, v)
                }
            }
            db.insert("cookies", null, cv)
            db.close()

            val cpBack = suOutput("cp -f ${tmp.absolutePath} $dbSrc && chmod 600 $dbSrc && echo ok")
            cpBack.trim() == "ok"
        } catch (e: Exception) {
            log("✗  ${e.message}")
            false
        } finally { tmp.delete() }
    }

    // ── open game ─────────────────────────────────────────────────────────────

    private fun doOpenGame() {
        val raw = placeInput.text.toString().trim()
        val (pid, lc) = parsePlaceTarget(raw)
        if (pid == null) { log("⚠  Không nhận ra PlaceID / link."); return }
        clearLog()
        log("🎮  Đang mở PlaceID $pid…")
        val uri = if (lc != null) "roblox://placeId=$pid&privateServerLinkCode=$lc"
                  else "roblox://placeId=$pid"
        try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(uri)).apply {
                setPackage("com.roblox.client")
            }
            startActivity(intent)
            log("✓  Đã mở game.")
        } catch (e: Exception) { log("✗  Roblox chưa cài: ${e.message}") }
    }

    private fun parsePlaceTarget(raw: String): Pair<String?, String?> {
        val linkMatch = Regex("""roblox\.com/games/(\d+)""").find(raw)
        if (linkMatch != null) {
            val lc = Regex("""privateServerLinkCode=([^&\s]+)""").find(raw)?.groupValues?.get(1)
            return Pair(linkMatch.groupValues[1], lc)
        }
        if (raw.matches(Regex("""\d+"""))) return Pair(raw, null)
        return Pair(null, null)
    }

    // ── helpers ───────────────────────────────────────────────────────────────

    private fun su(cmd: String) =
        Runtime.getRuntime().exec(arrayOf("su", "-c", cmd)).waitFor()

    private fun suOutput(cmd: String): String {
        val p = Runtime.getRuntime().exec(arrayOf("su", "-c", cmd))
        p.waitFor()
        return p.inputStream.bufferedReader().readText()
    }

    private fun loadConfig(): JSONObject =
        try { JSONObject(configFile.readText()) } catch (e: Exception) { JSONObject() }

    private fun saveConfig(cfg: JSONObject) = configFile.writeText(cfg.toString(2))

    private fun log(msg: String) {
        logText.append("$msg\n")
        logScroll.post { logScroll.fullScroll(View.FOCUS_DOWN) }
    }

    private fun clearLog() { logText.text = "" }

    private fun setLoading(on: Boolean) {
        btnInject.isEnabled = !on
        btnOpen.isEnabled   = !on
        btnInject.alpha = if (on) 0.5f else 1f
    }

    override fun onDestroy() { super.onDestroy(); scope.cancel() }
}
