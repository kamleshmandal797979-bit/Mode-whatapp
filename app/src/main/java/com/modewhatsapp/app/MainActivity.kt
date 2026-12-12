package com.modewhatsapp.app

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {
    private val green = Color.rgb(18, 140, 126)
    private val ink = Color.rgb(32, 48, 45)
    private lateinit var phoneInput: EditText
    private lateinit var messageInput: EditText
    private lateinit var root: LinearLayout
    private var darkMode = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        darkMode = getPreferences(0).getBoolean("dark_mode", false)
        buildScreen()
    }

    private fun buildScreen() {
        val bg = if (darkMode) Color.rgb(18, 27, 25) else Color.rgb(244, 248, 246)
        val fg = if (darkMode) Color.WHITE else ink
        root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(22), dp(20), dp(28))
            setBackgroundColor(bg)
        }

        val top = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val title = TextView(this).apply {
            text = "Mode WhatsApp"
            textSize = 27f
            setTextColor(if (darkMode) Color.rgb(75, 205, 174) else green)
            typeface = android.graphics.Typeface.DEFAULT_BOLD
        }
        top.addView(title, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        val themeButton = Button(this).apply {
            text = if (darkMode) "Light" else "Dark"
            setOnClickListener {
                darkMode = !darkMode
                getPreferences(0).edit().putBoolean("dark_mode", darkMode).apply()
                buildScreen()
            }
        }
        top.addView(themeButton)
        root.addView(top, matchWrap())

        val intro = TextView(this).apply {
            text = "Quick tools that work with the official WhatsApp app"
            textSize = 14f
            setTextColor(fg)
            setPadding(0, dp(5), 0, dp(18))
        }
        root.addView(intro, matchWrap())

        addSection("YOUR APPS", fg)
        addAction("Open WhatsApp", "com.whatsapp", fg)
        addAction("Open WhatsApp Business", "com.whatsapp.w4b", fg)

        addSection("NEW CHAT", fg)
        phoneInput = EditText(this).apply {
            hint = "Country code + phone number (e.g. 919876543210)"
            inputType = 3
            singleLine = true
            setTextColor(fg)
            setHintTextColor(if (darkMode) Color.LTGRAY else Color.GRAY)
            setPadding(dp(12), dp(10), dp(12), dp(10))
            setBackgroundColor(if (darkMode) Color.rgb(39, 52, 49) else Color.WHITE)
        }
        root.addView(phoneInput, matchWrap())

        messageInput = EditText(this).apply {
            hint = "Write a message (optional)"
            minLines = 2
            maxLines = 4
            setTextColor(fg)
            setHintTextColor(if (darkMode) Color.LTGRAY else Color.GRAY)
            setPadding(dp(12), dp(10), dp(12), dp(10))
            setBackgroundColor(if (darkMode) Color.rgb(39, 52, 49) else Color.WHITE)
        }
        root.addView(messageInput, matchWrap().apply { topMargin = dp(9) })
        addButton("Open chat in WhatsApp", fg) { startChat() }

        addSection("SHARE", fg)
        addButton("Send message to WhatsApp", fg) { shareToWhatsApp() }
        addButton("Share using any app", fg) { shareTextAnywhere() }

        val note = TextView(this).apply {
            text = "Privacy: this companion app does not collect your WhatsApp password, OTP, or messages. Chatting and account access happen in the official WhatsApp app."
            textSize = 12f
            setTextColor(if (darkMode) Color.LTGRAY else Color.DKGRAY)
            setPadding(0, dp(20), 0, dp(12))
        }
        root.addView(note, matchWrap())

        val footer = TextView(this).apply {
            text = "Independent app • Not affiliated with WhatsApp or Meta"
            textSize = 11f
            setTextColor(if (darkMode) Color.GRAY else Color.DKGRAY)
            gravity = Gravity.CENTER
        }
        root.addView(footer, matchWrap())

        setContentView(ScrollView(this).apply { addView(root) })
    }

    private fun addSection(label: String, fg: Int) {
        root.addView(TextView(this).apply {
            text = label
            textSize = 12f
            typeface = android.graphics.Typeface.DEFAULT_BOLD
            setTextColor(if (darkMode) Color.rgb(100, 210, 180) else green)
            setPadding(0, dp(16), 0, dp(7))
        }, matchWrap())
    }

    private fun addAction(label: String, packageName: String, fg: Int) {
        addButton(label, fg) {
            val launch = packageManager.getLaunchIntentForPackage(packageName)
            if (launch != null) startActivity(launch) else {
                Toast.makeText(this, "$label is not installed.", Toast.LENGTH_LONG).show()
                startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/apps/details?id=$packageName")))
            }
        }
    }

    private fun addButton(label: String, fg: Int, action: () -> Unit) {
        val button = Button(this).apply {
            text = label
            setOnClickListener { action() }
        }
        root.addView(button, matchWrap().apply { topMargin = dp(5) })
    }

    private fun startChat() {
        val phone = phoneInput.text.toString().filter { it.isDigit() }
        if (phone.length !in 8..15) {
            phoneInput.error = "Enter a valid number with country code"
            return
        }
        val message = messageInput.text.toString().trim()
        val link = "https://wa.me/$phone" + if (message.isNotEmpty()) "?text=" + Uri.encode(message) else ""
        startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(link)))
    }

    private fun shareToWhatsApp() {
        val message = messageInput.text.toString().trim()
        if (message.isEmpty()) {
            messageInput.error = "Write a message first"
            return
        }
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, message)
            setPackage("com.whatsapp")
        }
        try {
            startActivity(intent)
        } catch (_: Exception) {
            Toast.makeText(this, "WhatsApp is not installed.", Toast.LENGTH_LONG).show()
        }
    }

    private fun shareTextAnywhere() {
        val message = messageInput.text.toString().trim()
        if (message.isEmpty()) {
            messageInput.error = "Write a message first"
            return
        }
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, message)
        }
        startActivity(Intent.createChooser(send, "Share message"))
    }

    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()

    private fun matchWrap() = LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT,
        ViewGroup.LayoutParams.WRAP_CONTENT
    )
}
