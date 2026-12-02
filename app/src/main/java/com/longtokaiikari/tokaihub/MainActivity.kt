package com.longtokaiikari.tokaihub

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.isVisible
import com.google.gson.Gson
import kotlinx.coroutines.*
import okhttp3.*
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.File

class MainActivity : AppCompatActivity() {

    private val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    private val http = OkHttpClient()
    private val gson = Gson()
    private val configFile by lazy { File(filesDir, "tokaihub_config.json") }

    // ── UI refs ──────────────────────────────────────────────────────────────
    private lateinit var tabGroup: RadioGroup
    private lateinit var panelCookie: LinearLayout
    private lateinit var panelGame: LinearLayout
    private lateinit var panelWebhook: LinearLayout
    private lateinit var logText: TextView
    private lateinit var cookieInput: EditText
    private lateinit var placeInput: EditText
    private lateinit var webhookInput: EditText
    private lateinit var intervalInput: EditText
    private lateinit var statusLabel: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        bindViews()
        loadStatus()
        setupTabs()
        setupButtons()
    }

    private fun bindViews() {
        tabGroup     = findViewById(R.id.tabGroup)
        panelCookie  = findViewById(R.id.panelCookie)
        panelGame    = findViewById(R.id.panelGame)
        panelWebhook = findViewById(R.id.panelWebhook)
        logText      = findViewById(R.id.logText)
        cookieInput  = findViewById(R.id.cookieInput)
        placeInput   = findViewById(R.id.placeInput)
        webhookInput = findViewById(R.id.webhookInput)
        intervalInput= findViewById(R.id.intervalInput)
        statusLabel  = findViewById(R.id.statusLabel)
    }

    private fun loadStatus() {
        val cfg = loadConfig()
        val uname = cfg.optString("username", "")
        statusLabel.text = if (uname.isNotEmpty()) "✓ $uname" else "Chưa đăng nhập"
    }

    private fun setupTabs() {
        tabGroup.setOnCheckedChangeListener { _, id ->
            panelCookie.isVisible  = id == R.id.tabCookie
            panelGame.isVisible    = id == R.id.tabGame
            panelWebhook.isVisible = id == R.id.tabWebhook
        }
        tabGroup.check(R.id.tabCookie)
    }

    private fun setupButtons() {
        // Cookie tab
        findViewById<Button>(R.id.btnInject).setOnClickListener { doInjectCookie(openAfter = false) }
        findViewById<Button>(R.id.btnInjectGame).setOnClickListener { doInjectCookie(openAfter = true) }

        // Game tab
        findViewById<Button>(R.id.btnOpenGame).setOnClickListener { doOpenGame() }

        // Webhook tab
        findViewById<Button>(R.id.btnWebhookTest).setOnClickListener { doWebhookTest() }
    }

    // ── cookie ───────────────────────────────────────────────────────────────

    private fun cleanCookie(raw: String): String {
        val stripped = raw.trim()
        val m = Regex("""\\.ROBLOSECURITY\\s*=\\s*([^\\s'"]+)""").find(stripped)
        return m?.groupValues?.get(1)?.trim() ?: stripped
    }

    private fun doInjectCookie(openAfter: Boolean) {
        val raw = cookieInput.text.toString()
        val cookie = cleanCookie(raw)
        if (cookie.isEmpty()) { log("Cookie rỗng."); return }

        log("[*] Đang xác thực cookie…")
        scope.launch {
            val user = withContext(Dispatchers.IO) { verifyCookie(cookie) }
            if (user == null) { log("[!] Cookie không hợp lệ."); return@launch }
            log("[+] OK — ${user.optString("name")} (uid ${user.optLong("id")})")

            val cfg = loadConfig()
            cfg.put("cookie", cookie)
            cfg.put("username", user.optString("name"))
            cfg.put("user_id", user.optLong("id"))
            saveConfig(cfg)
            loadStatus()

            log("[*] Đang inject cookie (cần root)…")
            val ok = withContext(Dispatchers.IO) { injectCookie(cookie) }
            if (ok) {
                log("[+] Inject thành công!")
                if (openAfter) launchRoblox()
            } else {
                log("[!] Inject thất bại — kiểm tra root.")
            }
        }
    }

    private fun verifyCookie(cookie: String): JSONObject? {
        return try {
            val req = Request.Builder()
                .url("https://users.roblox.com/v1/users/authenticated")
                .header("Cookie", ".ROBLOSECURITY=$cookie")
                .header("User-Agent", "Roblox/WinInet")
                .build()
            val body = http.newCall(req).execute().body?.string() ?: return null
            JSONObject(body)
        } catch (e: Exception) { null }
    }

    private fun injectCookie(cookie: String): Boolean {
        val pkg = "com.roblox.client"
        val dbPath = "/data/data/$pkg/app_webview/Default/Cookies"
        val tmpPath = "${cacheDir}/tokaihub_cookies_tmp"

        return try {
            // kill app first
            su("am force-stop $pkg")
            Thread.sleep(800)

            // copy DB out
            su("cp -f $dbPath $tmpPath && chmod 666 $tmpPath")
            Thread.sleep(300)

            // write cookie via Python one-liner (Termux python if available, else skip)
            val py = """
import sqlite3, time, shutil
db='$tmpPath'
now=int(time.time()*1_000_000)+11_644_473_600_000_000
con=sqlite3.connect(db)
cur=con.cursor()
cur.execute("SELECT name FROM sqlite_master WHERE type='table' AND name='cookies'")
if cur.fetchone():
    cur.execute("PRAGMA table_info(cookies)")
    cols={r[1] for r in cur.fetchall()}
    cur.execute("DELETE FROM cookies WHERE name='.ROBLOSECURITY' AND host_key LIKE '%roblox.com'")
    base={'creation_utc':now,'host_key':'.roblox.com','name':'.ROBLOSECURITY','value':'$cookie','encrypted_value':b'','path':'/','expires_utc':now+60*24*3600*1_000_000,'is_secure':1,'is_httponly':1,'last_access_utc':now,'has_expires':1,'is_persistent':1,'priority':1,'samesite':-1,'source_scheme':2,'source_port':443,'last_update_utc':now}
    opt={'top_frame_site_key':'','is_same_party':0,'source_type':0,'has_cross_site_ancestor':0}
    for k,v in opt.items():
        if k in cols: base[k]=v
    ins=[c for c in base if c in cols]
    cur.execute(f"INSERT INTO cookies ({','.join(ins)}) VALUES ({','.join(['?']*len(ins))})",[base[c] for c in ins])
    con.commit()
con.close()
print('ok')
""".trimIndent()

            val pyFile = File(cacheDir, "inject_cookie.py")
            pyFile.writeText(py)

            // try termux python, then system python3
            val pythonPaths = listOf(
                "/data/data/com.termux/files/usr/bin/python",
                "/data/data/com.termux/files/usr/bin/python3",
                "/usr/bin/python3"
            )
            var injected = false
            for (pyPath in pythonPaths) {
                val result = suOutput("test -f $pyPath && $pyPath ${pyFile.absolutePath}")
                if (result.trim() == "ok") { injected = true; break }
            }

            if (!injected) {
                log("[!] Python không tìm thấy — cần Termux cài python.")
                return false
            }

            // copy back
            su("cp -f $tmpPath $dbPath && chmod 600 $dbPath")
            true
        } catch (e: Exception) {
            log("[!] Lỗi: ${e.message}")
            false
        } finally {
            File(tmpPath).delete()
        }
    }

    // ── game ─────────────────────────────────────────────────────────────────

    private fun parsePlaceTarget(raw: String): Pair<String?, String?> {
        val stripped = raw.trim()
        val linkMatch = Regex("""roblox\.com/games/(\d+)""").find(stripped)
        if (linkMatch != null) {
            val pid = linkMatch.groupValues[1]
            val lc  = Regex("""privateServerLinkCode=([^&\s]+)""").find(stripped)?.groupValues?.get(1)
            return Pair(pid, lc)
        }
        if (stripped.matches(Regex("""\d+"""))) return Pair(stripped, null)
        return Pair(null, null)
    }

    private fun doOpenGame() {
        val (pid, lc) = parsePlaceTarget(placeInput.text.toString())
        if (pid == null) { log("[!] Không nhận ra PlaceID / link."); return }
        log("[*] Đang mở PlaceID $pid…")
        openGame(pid, lc)
    }

    private fun openGame(placeId: String, linkCode: String?) {
        val uri = if (linkCode != null)
            "roblox://placeId=$placeId&privateServerLinkCode=$linkCode"
        else "roblox://placeId=$placeId"
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(uri))
        intent.setPackage("com.roblox.client")
        try {
            startActivity(intent)
            log("[+] Đã mở game.")
        } catch (e: Exception) {
            log("[!] Không mở được: ${e.message}")
        }
    }

    private fun launchRoblox() {
        val intent = packageManager.getLaunchIntentForPackage("com.roblox.client")
        if (intent != null) startActivity(intent)
    }

    // ── webhook ───────────────────────────────────────────────────────────────

    private fun doWebhookTest() {
        val url = webhookInput.text.toString().trim()
        if (!url.matches(Regex("""https://discord(?:app)?\.com/api/webhooks/\d+/[\w\-]+"""))) {
            log("[!] Webhook URL không hợp lệ.")
            return
        }
        val cfg = loadConfig()
        cfg.put("webhook_url", url)
        saveConfig(cfg)

        scope.launch {
            val ok = withContext(Dispatchers.IO) { sendWebhook(url, "TokaiHub Tool", "Test webhook ✅") }
            log(if (ok) "[+] Webhook gửi thành công." else "[!] Webhook gửi thất bại.")
        }
    }

    private fun sendWebhook(url: String, title: String, description: String): Boolean {
        return try {
            val body = JSONObject().apply {
                put("embeds", org.json.JSONArray().apply {
                    put(JSONObject().apply {
                        put("title", title)
                        put("description", description)
                        put("color", 0x5865f2)
                        put("footer", JSONObject().put("text", "TokaiHub Tool"))
                    })
                })
            }.toString()
            val req = Request.Builder()
                .url(url)
                .post(body.toRequestBody("application/json".toMediaType()))
                .build()
            http.newCall(req).execute().isSuccessful
        } catch (e: Exception) { false }
    }

    // ── root helpers ─────────────────────────────────────────────────────────

    private fun su(cmd: String) {
        Runtime.getRuntime().exec(arrayOf("su", "-c", cmd)).waitFor()
    }

    private fun suOutput(cmd: String): String {
        val p = Runtime.getRuntime().exec(arrayOf("su", "-c", cmd))
        p.waitFor()
        return p.inputStream.bufferedReader().readText()
    }

    // ── config ───────────────────────────────────────────────────────────────

    private fun loadConfig(): JSONObject {
        return try { JSONObject(configFile.readText()) } catch (e: Exception) { JSONObject() }
    }

    private fun saveConfig(cfg: JSONObject) {
        configFile.writeText(cfg.toString(2))
    }

    // ── log ──────────────────────────────────────────────────────────────────

    private fun log(msg: String) {
        logText.append("$msg\n")
    }

    override fun onDestroy() {
        super.onDestroy()
        scope.cancel()
    }
}
