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
    private var pendingEmail = ""
    private val apiUrl = BuildConfig.SUPABASE_URL
    private val apiKey = BuildConfig.SUPABASE_PUBLISHABLE_KEY
    private val accessToken get() = prefs.getString("access_token", null)
    private val userId get() = prefs.getString("user_id", null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        dark = prefs.getBoolean("dark", false)
        if (intent?.data != null) handleMagicLink(intent.data!!) else if (accessToken.isNullOrBlank()) showLogin() else showHome()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        intent.data?.let { handleMagicLink(it) }
    }

    private fun handleMagicLink(link: Uri) {
        val fragment = link.fragment ?: run { showLogin(); return }
        val params = Uri.parse("https://callback.invalid/?$fragment")
        val token = params.getQueryParameter("access_token")
        val refresh = params.getQueryParameter("refresh_token")
        if (token.isNullOrBlank()) { showLogin(); toast("Sign-in link is invalid or expired. Request a new email."); return }
        Thread {
            val userResult = apiRequest("/auth/v1/user", "GET", null, token)
            runOnUiThread {
                if (userResult.first in 200..299) {
                    val user = JSONObject(userResult.second)
                    val id = user.optString("id")
                    if (id.isNotBlank()) {
                        prefs.edit().putString("access_token", token).putString("refresh_token", refresh ?: "").putString("user_id", id).putString("email", user.optString("email")).apply()
                        showHome()
                        toast("Signed in successfully")
                    } else { showLogin(); toast("Could not read account details") }
                } else { showLogin(); toast("Sign-in link expired. Request a new one.") }
            }
        }.start()
    }

    private fun showLogin() {
        val panel = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_VERTICAL; setPadding(dp(24), dp(24), dp(24), dp(24)); setBackgroundColor(if (dark) Color.rgb(17,27,24) else Color.rgb(247,249,247)) }
        panel.addView(TextView(this).apply { text = "Mode WhatsApp"; textSize = 28f; typeface = android.graphics.Typeface.DEFAULT_BOLD; setTextColor(green) })
        panel.addView(TextView(this).apply { text = "Sign in with your email address"; textSize = 15f; setTextColor(if (dark) Color.WHITE else Color.DKGRAY); setPadding(0, dp(8), 0, dp(18)) })
        val emailInput = EditText(this).apply { hint = "Your email address"; inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS; setSingleLine(true) }
        panel.addView(emailInput, match())
        val otp = EditText(this).apply { hint = "6-digit email verification code"; inputType = android.text.InputType.TYPE_CLASS_NUMBER; filters = arrayOf(android.text.InputFilter.LengthFilter(6)); setSingleLine(true); visibility = View.GONE }
        panel.addView(otp, match())
        val send = Button(this).apply { text = "Send sign-in link" }
        val verify = Button(this).apply { text = "Verify and sign in"; visibility = View.GONE }
        panel.addView(send, match()); panel.addView(verify, match())
        val status = TextView(this).apply { text = "A sign-in link will be sent to your email. Open it on this phone to sign in."; textSize = 12f; setTextColor(Color.GRAY); setPadding(0, dp(16), 0, 0) }
        panel.addView(status, match())
        send.setOnClickListener {
            val address = emailInput.text.toString().trim().lowercase()
            if (!android.util.Patterns.EMAIL_ADDRESS.matcher(address).matches()) { emailInput.error = "Enter a valid email address"; return@setOnClickListener }
            pendingEmail = address; send.isEnabled = false; status.text = "Sending sign-in email…"
            Thread {
                val result = apiRequest("/auth/v1/otp?redirect_to=" + Uri.encode("modewhatsapp://login-callback"), "POST", JSONObject().put("email", address).put("create_user", true).toString(), null)
                runOnUiThread {
                    send.isEnabled = true
                    if (result.first in 200..299) { otp.visibility = View.GONE; verify.visibility = View.GONE; send.text = "Resend sign-in link"; status.text = "Email sent. Open the message on this phone and tap Sign in. The link should return to Mode WhatsApp." }
                    else status.text = "Could not send sign-in link: ${result.second}"
                }
            }.start()
        }
        verify.setOnClickListener {
            val code = otp.text.toString().trim()
            if (code.length != 6 || code.any { !it.isDigit() }) { otp.error = "Enter the 6-digit email code"; return@setOnClickListener }
            verify.isEnabled = false; status.text = "Verifying…"
            Thread {
                val result = apiRequest("/auth/v1/verify", "POST", JSONObject().put("email", pendingEmail).put("token", code).put("type", "email").toString(), null)
                runOnUiThread {
                    verify.isEnabled = true
                    if (result.first in 200..299) {
                        val data = JSONObject(result.second); val user = data.optJSONObject("user")
                        val token = data.optString("access_token"); val id = user?.optString("id").orEmpty()
                        if (token.isNotBlank() && id.isNotBlank()) {
                            prefs.edit().putString("access_token", token).putString("refresh_token", data.optString("refresh_token")).putString("user_id", id).putString("email", pendingEmail).apply()
                            Thread { apiRequest("/rest/v1/profiles?on_conflict=id", "POST", JSONArray().put(JSONObject().put("id", id).put("email", pendingEmail).put("display_name", "" )).toString(), token, "resolution=merge-duplicates,return=minimal") }.start()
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
        val brand = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        brand.addView(TextView(this).apply {
            text = "Mode WhatsApp"; textSize = 22f; typeface = android.graphics.Typeface.DEFAULT_BOLD
            setTextColor(green)
        })
        brand.addView(TextView(this).apply {
            text = "Private conversations"; textSize = 11f; setTextColor(Color.GRAY)
        })
        header.addView(brand, LinearLayout.LayoutParams(0, -2, 1f))
        header.addView(TextView(this).apply {
            text = "⌕"; textSize = 29f; setTextColor(fg); gravity = Gravity.CENTER
            setOnClickListener { showChatSearch() }
        }, LinearLayout.LayoutParams(dp(42), dp(42)))
        header.addView(TextView(this).apply {
            text = "⋮"; textSize = 27f; setTextColor(fg); gravity = Gravity.CENTER
            setOnClickListener { showSettings() }
        }, LinearLayout.LayoutParams(dp(34), dp(42)))
        root.addView(header)
        val tabs = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; setBackgroundColor(if (dark) Color.rgb(25,43,38) else Color.WHITE) }
        listOf("Chats", "Updates", "Communities", "Calls").forEach { name ->
            tabs.addView(TextView(this).apply {
                text = name; textSize = 13f; gravity = Gravity.CENTER; setTextColor(if (tab == name) green else fg)
                setPadding(dp(2), dp(12), dp(2), dp(12))
                setOnClickListener { tab = name; showHome() }
            }, LinearLayout.LayoutParams(0, dp(48), 1f))
        }
        root.addView(tabs)
        body = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(16), dp(12), dp(16), dp(12)) }
        root.addView(ScrollView(this).apply { addView(body) }, LinearLayout.LayoutParams(-1, 0, 1f))
        when (tab) {
            "Chats" -> showChats(fg)
            "Updates" -> showStatus(fg)
            "Communities" -> showCommunities(fg)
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
        section("Your chats", fg)
        val loading = TextView(this).apply { text = "Loading conversations…"; setTextColor(fg); setPadding(0, dp(20), 0, dp(20)) }
        body.addView(loading, match())
        Thread {
            val memberships = apiRequest("/rest/v1/conversation_members?user_id=eq.${userId}&select=conversation_id", "GET", null, accessToken)
            val ids = JSONArray(memberships.second)
            val uniqueIds = (0 until ids.length()).mapNotNull { ids.optJSONObject(it)?.optString("conversation_id")?.takeIf { id -> id.isNotBlank() } }.distinct()
            val conversations = if (uniqueIds.isEmpty()) JSONArray() else {
                val idFilter = uniqueIds.joinToString(",")
                val result = apiRequest("/rest/v1/conversations?id=in.($idFilter)&select=id,title,is_group,created_at", "GET", null, accessToken)
                try { JSONArray(result.second) } catch (_: Exception) { JSONArray() }
            }
            runOnUiThread {
                if (isFinishing) return@runOnUiThread
                body.removeView(loading)
                if (memberships.first !in 200..299) {
                    empty("Could not load chats", memberships.second, fg)
                } else if (conversations.length() == 0) {
                    empty("No chats yet", "Tap New chat to find someone by their registered email address.", fg)
                } else {
                    for (i in 0 until conversations.length()) {
                        val item = conversations.optJSONObject(i) ?: continue
                        val id = item.optString("id")
                        val title = item.optString("title").ifBlank { "Conversation" }
                        val row = TextView(this).apply {
                            text = "●   $title\n      Tap to open conversation"
                            textSize = 16f; setTextColor(fg); setPadding(dp(8), dp(16), dp(8), dp(16))
                            setOnClickListener { openThread(id, title) }
                        }
                        body.addView(row, match())
                        body.addView(View(this).apply { setBackgroundColor(if (dark) Color.DKGRAY else 0xFFE5EAE7.toInt()) }, LinearLayout.LayoutParams(-1, dp(1)))
                    }
                }
                action("＋  New internal chat") { showNewChat() }
                note("Messages in this section belong to Mode WhatsApp, not the official WhatsApp app.", fg)
            }
        }.start()
    }

    private fun showNewChat() {
        val fg = if (dark) Color.WHITE else Color.rgb(25,45,40)
        body.removeAllViews()
        section("Send to real WhatsApp", fg)
        val phoneField = edit("WhatsApp number with country code (e.g. 919876543210)", false)
        phoneField.inputType = android.text.InputType.TYPE_CLASS_PHONE
        val messageField = edit("Write your WhatsApp message", true)
        action("Continue in WhatsApp") {
            val number = phoneField.text.toString().filter { it.isDigit() }
            if (number.length !in 8..15) {
                phoneField.error = "Enter a valid number with country code"
                return@action
            }
            val message = messageField.text.toString().trim()
            try {
                openWhatsApp(number, message)
            } catch (_: Exception) {
                toast("WhatsApp is not installed. Install WhatsApp and try again.")
            }
        }
        note("This opens the official WhatsApp chat for the number. Review and tap Send inside WhatsApp.", fg)
        section("New Mode WhatsApp chat", fg)
        val emailField = edit("Registered email address", false)
        action("Find user and create chat") {
            val number = emailField.text.toString().trim().lowercase()
            if (!android.util.Patterns.EMAIL_ADDRESS.matcher(number).matches()) { emailField.error = "Enter a valid email address"; return@action }
            actionLoading(true)
            Thread {
                val encoded = java.net.URLEncoder.encode(number, "UTF-8")
                val found = apiRequest("/rest/v1/profiles?email=eq.$encoded&select=id,display_name,email&limit=1", "GET", null, accessToken)
                var resultMessage = ""
                var conversationId: String? = null
                var peerName = number
                if (found.first !in 200..299) {
                    resultMessage = "User lookup failed: ${found.second}"
                } else {
                    val rows = try { JSONArray(found.second) } catch (_: Exception) { JSONArray() }
                    if (rows.length() == 0) {
                        resultMessage = "This email is not registered in Mode WhatsApp yet."
                    } else {
                        val peer = rows.getJSONObject(0)
                        val peerId = peer.optString("id")
                        peerName = peer.optString("display_name").ifBlank { number }
                        if (peerId == userId) {
                            resultMessage = "You cannot start a chat with your own email address."
                        } else {
                            // Reuse an existing one-to-one conversation instead of creating duplicates.
                            val mine = apiRequest("/rest/v1/conversation_members?user_id=eq.${userId}&select=conversation_id", "GET", null, accessToken)
                            val theirs = apiRequest("/rest/v1/conversation_members?user_id=eq.${peerId}&select=conversation_id", "GET", null, accessToken)
                            if (mine.first !in 200..299 || theirs.first !in 200..299) {
                                resultMessage = "Could not check existing chats. Please try again."
                            } else {
                                val myIds = try {
                                    val arr = JSONArray(mine.second)
                                    (0 until arr.length()).mapNotNull { arr.optJSONObject(it)?.optString("conversation_id") }.toSet()
                                } catch (_: Exception) { emptySet<String>() }
                                val theirIds = try {
                                    val arr = JSONArray(theirs.second)
                                    (0 until arr.length()).mapNotNull { arr.optJSONObject(it)?.optString("conversation_id") }.toSet()
                                } catch (_: Exception) { emptySet<String>() }
                                val shared = myIds.intersect(theirIds)
                                if (shared.isNotEmpty()) {
                                    val filter = shared.joinToString(",")
                                    val existing = apiRequest("/rest/v1/conversations?id=in.($filter)&is_group=eq.false&select=id&limit=1", "GET", null, accessToken)
                                    val existingRows = try { JSONArray(existing.second) } catch (_: Exception) { JSONArray() }
                                    conversationId = existingRows.optJSONObject(0)?.optString("id")
                                }
                                if (conversationId.isNullOrBlank()) {
                                    val created = apiRequest("/rest/v1/conversations", "POST",
                                        JSONArray().put(JSONObject().put("created_by", userId).put("title", peerName).put("is_group", false)).toString(),
                                        accessToken, "return=representation")
                                    if (created.first !in 200..299) {
                                        resultMessage = "Could not create conversation: ${created.second}"
                                    } else {
                                        val convRows = JSONArray(created.second)
                                        conversationId = convRows.optJSONObject(0)?.optString("id")
                                        if (!conversationId.isNullOrBlank()) {
                                            val members = JSONArray()
                                                .put(JSONObject().put("conversation_id", conversationId).put("user_id", userId))
                                                .put(JSONObject().put("conversation_id", conversationId).put("user_id", peerId))
                                            val added = apiRequest("/rest/v1/conversation_members", "POST", members.toString(), accessToken, "return=minimal")
                                            if (added.first !in 200..299) {
                                                resultMessage = "Conversation created, but adding members failed: ${added.second}"
                                                conversationId = null
                                            }
                                        } else resultMessage = "Conversation response was incomplete."
                                    }
                                }
                            }
                        }
                    }
                }
                val finalId = conversationId
                runOnUiThread {
                    actionLoading(false)
                    if (finalId != null) openThread(finalId, peerName) else {
                        toast(resultMessage)
                        showNewChat()
                    }
                }
            }.start()
        }
        action("Back to chats") { tab = "Chats"; showHome() }
        note("Both people must register in this app using their own email addresses.", fg)
    }

    private fun actionLoading(loading: Boolean) {
        for (i in 0 until body.childCount) {
            val child = body.getChildAt(i)
            if (child is Button) child.isEnabled = !loading
        }
    }

    private fun openThread(conversationId: String, title: String) {
        body.removeAllViews()
        val fg = if (dark) Color.WHITE else Color.rgb(25,45,40)
        section(title, fg)
        val messagesBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        body.addView(messagesBox, match())
        val input = EditText(this).apply {
            hint = "Write a message"; textSize = 15f; setTextColor(fg)
            setHintTextColor(Color.GRAY); minLines = 1; maxLines = 4
        }
        body.addView(input, match())
        val controls = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val send = Button(this).apply { text = "Send" }
        val refresh = Button(this).apply { text = "Refresh" }
        controls.addView(send, LinearLayout.LayoutParams(0, -2, 1f))
        controls.addView(refresh, LinearLayout.LayoutParams(0, -2, 1f))
        body.addView(controls, match())
        action("Back to chats") { tab = "Chats"; showHome() }

        fun loadMessages() {
            send.isEnabled = false
            Thread {
                val result = apiRequest("/rest/v1/messages?conversation_id=eq.$conversationId&select=id,sender_id,body,created_at&order=created_at.asc&limit=200", "GET", null, accessToken)
                val rows = try { JSONArray(result.second) } catch (_: Exception) { JSONArray() }
                runOnUiThread {
                    if (result.first !in 200..299) {
                        toast("Messages could not load: ${result.second}")
                    } else {
                        messagesBox.removeAllViews()
                        if (rows.length() == 0) {
                            messagesBox.addView(TextView(this).apply { text = "No messages yet. Say hello!"; setTextColor(fg); setPadding(0, dp(12), 0, dp(12)) })
                        }
                        for (i in 0 until rows.length()) {
                            val msg = rows.optJSONObject(i) ?: continue
                            val mine = msg.optString("sender_id") == userId
                            messagesBox.addView(TextView(this).apply {
                                text = (if (mine) "You: " else "$title: ") + msg.optString("body")
                                textSize = 15f; setTextColor(fg)
                                gravity = if (mine) Gravity.END else Gravity.START
                                setPadding(dp(10), dp(8), dp(10), dp(8))
                            }, match())
                        }
                    }
                    send.isEnabled = true
                }
            }.start()
        }
        send.setOnClickListener {
            val message = input.text.toString().trim()
            if (message.isEmpty()) { input.error = "Write a message"; return@setOnClickListener }
            send.isEnabled = false
            Thread {
                val payload = JSONArray().put(JSONObject().put("conversation_id", conversationId).put("sender_id", userId).put("body", message))
                val result = apiRequest("/rest/v1/messages", "POST", payload.toString(), accessToken, "return=minimal")
                runOnUiThread {
                    send.isEnabled = true
                    if (result.first in 200..299) { input.text.clear(); loadMessages() }
                    else toast("Message not sent: ${result.second}")
                }
            }.start()
        }
        refresh.setOnClickListener { loadMessages() }
        loadMessages()
    }

    private fun showStatus(fg: Int) {
        section("Updates", fg)
        val saved = prefs.getString("my_status", "") ?: ""
        if (saved.isNotBlank()) {
            card("My text status", saved, fg)
        } else {
            empty("Share an update", "Post a text update for your Mode WhatsApp contacts.", fg)
        }
        val status = edit("What's on your mind?", true)
        action("Save text status") {
            val value = status.text.toString().trim()
            if (value.isEmpty()) { status.error = "Write a status first"; return@action }
            prefs.edit().putString("my_status", value).apply()
            showHome()
        }
        if (saved.isNotBlank()) action("Delete my status") { prefs.edit().remove("my_status").apply(); showHome() }
        note("Updates are currently saved on this device only; server publishing and media status are not connected yet.", fg)
    }

    private fun showCommunities(fg: Int) {
        section("Communities", fg)
        card("Stay connected", "Bring groups together under one community.", fg)
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(12), dp(14), dp(12), dp(14))
            setBackgroundColor(if (dark) Color.rgb(35,55,49) else Color.WHITE)
        }
        panel.addView(TextView(this).apply {
            text = "＋"; textSize = 30f; setTextColor(green); gravity = Gravity.CENTER
        }, LinearLayout.LayoutParams(dp(54), dp(54)))
        panel.addView(TextView(this).apply {
            text = "New community\\nCreate a space for your groups"; textSize = 15f
            setTextColor(fg); setPadding(dp(10), 0, 0, 0)
        })
        body.addView(panel, match())
        panel.setOnClickListener {
            AlertDialog.Builder(this)
                .setTitle("Communities")
                .setMessage("Community creation and group linking are not connected to the server yet. This screen is part of the app interface.")
                .setPositiveButton("OK", null).show()
        }
        note("Community interface preview. Server-side community and group features are still to be built.", fg)
    }

    private fun showChatSearch() {
        val field = EditText(this).apply { hint = "Search by registered email" }
        AlertDialog.Builder(this)
            .setTitle("Search chats")
            .setView(field)
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Find") { _, _ ->
                val email = field.text.toString().trim()
                if (email.isNotBlank()) { showNewChat(); toast("Enter the email in New chat to find this user.") }
            }.show()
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
        action("Sign out of Mode WhatsApp") { prefs.edit().remove("access_token").remove("refresh_token").remove("user_id").remove("email").apply(); showLogin() }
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