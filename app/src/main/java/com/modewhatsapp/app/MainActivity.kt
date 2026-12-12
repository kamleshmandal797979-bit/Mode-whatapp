package com.modewhatsapp.app

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.*
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.io.OutputStreamWriter

class MainActivity : Activity() {
    private val prefs by lazy { getSharedPreferences("mode_whatsapp", MODE_PRIVATE) }
    private val green = Color.rgb(0, 150, 120)
    private var dark = false
    private lateinit var root: LinearLayout
    private lateinit var body: LinearLayout
    private var tab = "Chats"
    private var pendingPhone = ""
    private val apiUrl = BuildConfig.SUPABASE_URL
    private val apiKey = BuildConfig.SUPABASE_PUBLISHABLE_KEY
    private val accessToken get() = prefs.getString("access_token", null)
    private val userId get() = prefs.getString("user_id", null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        dark = prefs.getBoolean("dark", false)
        if (accessToken.isNullOrBlank()) showLogin() else showHome()
    }

    private fun showLogin() {
        val panel = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_VERTICAL; setPadding(dp(24), dp(24), dp(24), dp(24)); setBackgroundColor(if (dark) Color.rgb(17,27,24) else Color.rgb(247,249,247)) }
        panel.addView(TextView(this).apply { text = "Mode WhatsApp"; textSize = 28f; typeface = android.graphics.Typeface.DEFAULT_BOLD; setTextColor(green) })
        panel.addView(TextView(this).apply { text = "Sign in with your own phone number"; textSize = 15f; setTextColor(if (dark) Color.WHITE else Color.DKGRAY); setPadding(0, dp(8), 0, dp(18)) })
        val phone = EditText(this).apply { hint = "Phone number with country code, e.g. +919876543210"; inputType = 3; setSingleLine(true) }
        panel.addView(phone, match())
        val otp = EditText(this).apply { hint = "SMS verification code"; inputType = 2; setSingleLine(true); visibility = View.GONE }
        panel.addView(otp, match())
        val send = Button(this).apply { text = "Send SMS code" }
        val verify = Button(this).apply { text = "Verify and sign in"; visibility = View.GONE }
        panel.addView(send, match()); panel.addView(verify, match())
        val status = TextView(this).apply { text = "This is a separate account. It does not log into WhatsApp."; textSize = 12f; setTextColor(Color.GRAY); setPadding(0, dp(16), 0, 0) }
        panel.addView(status, match())
        send.setOnClickListener {
            val number = phone.text.toString().trim().replace(" ", "")
            if (!number.matches(Regex("^\\+[1-9][0-9]{7,14}$"))) { phone.error = "Include country code, e.g. +91"; return@setOnClickListener }
            pendingPhone = number; send.isEnabled = false; status.text = "Sending code…"
            Thread {
                val result = apiRequest("/auth/v1/otp", "POST", JSONObject().put("phone", number).put("create_user", true).toString(), null)
                runOnUiThread {
                    send.isEnabled = true
                    if (result.first in 200..299) { otp.visibility = View.VISIBLE; verify.visibility = View.VISIBLE; status.text = "Code requested. Check SMS. SMS delivery depends on Supabase phone provider setup." }
                    else status.text = "Could not send code: ${result.second}"
                }
            }.start()
        }
        verify.setOnClickListener {
            val code = otp.text.toString().trim()
            if (code.length !in 4..10) { otp.error = "Enter the SMS code"; return@setOnClickListener }
            verify.isEnabled = false; status.text = "Verifying…"
            Thread {
                val result = apiRequest("/auth/v1/verify", "POST", JSONObject().put("phone", pendingPhone).put("token", code).put("type", "sms").toString(), null)
                runOnUiThread {
                    verify.isEnabled = true
                    if (result.first in 200..299) {
                        val data = JSONObject(result.second); val user = data.optJSONObject("user")
                        val token = data.optString("access_token"); val id = user?.optString("id").orEmpty()
                        if (token.isNotBlank() && id.isNotBlank()) {
                            prefs.edit().putString("access_token", token).putString("user_id", id).putString("phone", pendingPhone).apply()
                            Thread { apiRequest("/rest/v1/profiles?on_conflict=id", "POST", JSONArray().put(JSONObject().put("id", id).put("phone", pendingPhone).put("display_name", "" )).toString(), token, "resolution=merge-duplicates,return=minimal") }.start()
                            showHome()
                        } else status.text = "Sign-in response was incomplete."
                    } else status.text = "Code verification failed: ${result.second}"
                }
            }.start()
        }
        setContentView(ScrollView(this).apply { addView(panel) })
    }

    private fun apiRequest(path: String, method: String, payload: String?, token: String?, prefer: String? = null): Pair<Int, String> {
        return try {
            val connection = (URL(apiUrl + path).openConnection() as HttpURLConnection).apply {
                requestMethod = method; connectTimeout = 15000; readTimeout = 20000
                setRequestProperty("apikey", apiKey); setRequestProperty("Accept", "application/json")
                if (!token.isNullOrBlank()) setRequestProperty("Authorization", "Bearer $token") else setRequestProperty("Authorization", "Bearer $apiKey")
                if (payload != null) { doOutput = true; setRequestProperty("Content-Type", "application/json"); if (prefer != null) setRequestProperty("Prefer", prefer) }
            }
            if (payload != null) OutputStreamWriter(connection.outputStream, Charsets.UTF_8).use { it.write(payload) }
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val body = stream?.bufferedReader()?.use { it.readText() } ?: ""
            connection.disconnect(); code to body
        } catch (e: Exception) { -1 to (e.message ?: "Network error") }
    }

    private fun showHome() {
        val bg = if (dark) Color.rgb(17, 27, 24) else Color.rgb(247, 249, 247)
        val fg = if (dark) Color.WHITE else Color.rgb(25, 45, 40)
        root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(bg) }
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(18), dp(16), dp(12), dp(14)); setBackgroundColor(if (dark) Color.rgb(25, 43, 38) else Color.WHITE)
        }
        header.addView(TextView(this).apply {
            text = "Mode WhatsApp"; textSize = 23f; typeface = android.graphics.Typeface.DEFAULT_BOLD
            setTextColor(green)
        }, LinearLayout.LayoutParams(0, -2, 1f))
        header.addView(TextView(this).apply {
            text = "⋮"; textSize = 28f; setTextColor(fg); gravity = Gravity.CENTER
            setOnClickListener { showSettings() }
        }, LinearLayout.LayoutParams(dp(36), dp(42)))
        root.addView(header)
        val tabs = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; setBackgroundColor(if (dark) Color.rgb(25,43,38) else Color.WHITE) }
        listOf("Chats", "Status", "Calls").forEach { name ->
            tabs.addView(TextView(this).apply {
                text = name; textSize = 15f; gravity = Gravity.CENTER; setTextColor(if (tab == name) green else fg)
                setPadding(0, dp(12), 0, dp(12))
                setOnClickListener { tab = name; showHome() }
            }, LinearLayout.LayoutParams(0, dp(48), 1f))
        }
        root.addView(tabs)
        body = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(16), dp(12), dp(16), dp(12)) }
        root.addView(ScrollView(this).apply { addView(body) }, LinearLayout.LayoutParams(-1, 0, 1f))
        when (tab) {
            "Chats" -> showChats(fg)
            "Status" -> showStatus(fg)
            else -> showCalls(fg)
        }
        val bottom = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER
            setPadding(dp(8), dp(8), dp(8), dp(8)); setBackgroundColor(if (dark) Color.rgb(25,43,38) else Color.WHITE)
        }
        bottom.addView(navButton("＋\nNew chat", fg) { showNewChat() }, LinearLayout.LayoutParams(0, dp(58), 1f))
        bottom.addView(navButton("⚙\nSettings", fg) { showSettings() }, LinearLayout.LayoutParams(0, dp(58), 1f))
        root.addView(bottom)
        setContentView(root)
    }

    private fun showChats(fg: Int) {
        section("Recent chats", fg)
        val chats = readChats()
        if (chats.length() == 0) {
            empty("No chats saved yet", "Start a chat by entering a phone number. Messages are sent in the official WhatsApp app.", fg)
        } else {
            for (i in chats.length() - 1 downTo 0) {
                val item = chats.optJSONObject(i) ?: continue
                val number = item.optString("phone")
                val preview = item.optString("message")
                val row = TextView(this).apply {
                    text = "●   $number\n      $preview"; textSize = 15f; setTextColor(fg)
                    setPadding(dp(8), dp(14), dp(8), dp(14))
                    setOnClickListener { openWhatsApp(number, preview) }
                }
                body.addView(row, match())
                body.addView(View(this).apply { setBackgroundColor(if (dark) Color.DKGRAY else 0xFFE5EAE7.toInt()) }, LinearLayout.LayoutParams(-1, dp(1)))
            }
        }
        action("＋  Start new chat") { showNewChat() }
        note("Chats open in official WhatsApp. This app does not read WhatsApp conversations.", fg)
    }

    private fun showNewChat() {
        val fg = if (dark) Color.WHITE else Color.rgb(25,45,40)
        body.removeAllViews()
        section("Start a chat", fg)
        val phone = edit("Country code + number (example: 919876543210)", false)
        val message = edit("Write your message", true)
        action("Open chat in WhatsApp") {
            val n = phone.text.toString().filter { it.isDigit() }
            if (n.length !in 8..15) { phone.error = "Enter a valid number with country code"; return@action }
            val m = message.text.toString().trim()
            saveChat(n, m)
            openWhatsApp(n, m)
        }
        action("Share message with another app") {
            val m = message.text.toString().trim()
            if (m.isEmpty()) { message.error = "Write a message first"; return@action }
            startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"; putExtra(Intent.EXTRA_TEXT, m)
            }, "Share message"))
        }
        action("Back to chats") { tab = "Chats"; showHome() }
    }

    private fun showStatus(fg: Int) {
        section("Status", fg)
        val saved = prefs.getString("my_status", "") ?: ""
        if (saved.isNotBlank()) {
            card("My text status", saved, fg)
        } else {
            empty("Share an update", "Write a text update and keep it saved in this app.", fg)
        }
        val status = edit("What's on your mind?", true)
        action("Save text status") {
            val value = status.text.toString().trim()
            if (value.isEmpty()) { status.error = "Write a status first"; return@action }
            prefs.edit().putString("my_status", value).apply()
            showHome()
        }
        if (saved.isNotBlank()) action("Delete my status") { prefs.edit().remove("my_status").apply(); showHome() }
        note("This is a local status draft. It is not published to WhatsApp Status.", fg)
    }

    private fun showCalls(fg: Int) {
        section("Calls", fg)
        empty("WhatsApp calls", "Open an existing WhatsApp chat to place voice or video calls using the official app.", fg)
        action("Choose contact for WhatsApp call") { showNewChat() }
    }

    private fun showSettings() {
        val fg = if (dark) Color.WHITE else Color.rgb(25,45,40)
        body.removeAllViews()
        section("Settings", fg)
        action("Sign out of Mode WhatsApp") { prefs.edit().remove("access_token").remove("user_id").remove("phone").apply(); showLogin() }
        val name = edit("Your display name", false)
        name.setText(prefs.getString("display_name", ""))
        action("Save profile name") { prefs.edit().putString("display_name", name.text.toString().trim()).apply(); toast("Profile name saved") }
        action(if (dark) "Switch to light theme" else "Switch to dark theme") {
            dark = !dark; prefs.edit().putBoolean("dark", dark).apply(); showHome()
        }
        action("Privacy information") {
            AlertDialog.Builder(this).setTitle("Your privacy")
                .setMessage("Mode WhatsApp does not ask for WhatsApp passwords or OTPs and cannot access private WhatsApp chats. Account login, messaging and calls are handled by official WhatsApp.")
                .setPositiveButton("OK", null).show()
        }
        action("Back") { showHome() }
    }

    private fun openWhatsApp(number: String, message: String) {
        val url = "https://wa.me/$number" + if (message.isNotBlank()) "?text=" + Uri.encode(message) else ""
        startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    }

    private fun readChats(): JSONArray = try { JSONArray(prefs.getString("chats", "[]")) } catch (_: Exception) { JSONArray() }
    private fun saveChat(phone: String, message: String) {
        val old = readChats()
        val updated = JSONArray()
        for (i in 0 until old.length()) {
            val obj = old.optJSONObject(i) ?: continue
            if (obj.optString("phone") != phone) updated.put(obj)
        }
        updated.put(JSONObject().put("phone", phone).put("message", message.ifBlank { "Tap to open chat" }))
        while (updated.length() > 50) updated.remove(0)
        prefs.edit().putString("chats", updated.toString()).apply()
    }

    private fun section(text: String, fg: Int) {
        body.addView(TextView(this).apply {
            this.text = text; textSize = 19f; typeface = android.graphics.Typeface.DEFAULT_BOLD
            setTextColor(fg); setPadding(0, dp(8), 0, dp(12))
        }, match())
    }
    private fun empty(title: String, desc: String, fg: Int) {
        body.addView(TextView(this).apply {
            text = "$title\n\n$desc"; textSize = 15f; setTextColor(fg); gravity = Gravity.CENTER
            setPadding(dp(18), dp(36), dp(18), dp(36))
        }, match())
    }
    private fun card(title: String, desc: String, fg: Int) {
        body.addView(TextView(this).apply {
            text = "$title\n$desc"; textSize = 15f; setTextColor(fg)
            setPadding(dp(14), dp(14), dp(14), dp(14)); setBackgroundColor(if (dark) Color.rgb(35,55,49) else Color.WHITE)
        }, match())
    }
    private fun note(text: String, fg: Int) {
        body.addView(TextView(this).apply { this.text = text; textSize = 12f; setTextColor(fg); setPadding(0, dp(18), 0, dp(10)) }, match())
    }
    private fun edit(hintText: String, multi: Boolean): EditText {
        val e = EditText(this).apply {
            hint = hintText; textSize = 15f; setTextColor(if (dark) Color.WHITE else Color.BLACK)
            setHintTextColor(Color.GRAY); setPadding(dp(12), dp(10), dp(12), dp(10))
            setBackgroundColor(if (dark) Color.rgb(35,55,49) else Color.WHITE)
            if (multi) { minLines = 3; maxLines = 5 } else setSingleLine(true)
        }
        body.addView(e, match().apply { bottomMargin = dp(10) })
        return e
    }
    private fun action(label: String, callback: () -> Unit) {
        body.addView(Button(this).apply { text = label; setOnClickListener { callback() } },
            match().apply { topMargin = dp(4); bottomMargin = dp(4) })
    }
    private fun navButton(label: String, fg: Int, callback: () -> Unit) = TextView(this).apply {
        text = label; gravity = Gravity.CENTER; textSize = 14f; setTextColor(fg); setOnClickListener { callback() }
    }
    private fun match() = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_SHORT).show()
}