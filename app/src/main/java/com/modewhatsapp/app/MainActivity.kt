package com.modewhatsapp.app

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {
    private val green = Color.rgb(18, 140, 126)
    private val dark = Color.rgb(28, 45, 42)
    private lateinit var phoneInput: EditText
    private lateinit var messageInput: EditText

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(22, 28, 22, 28)
            setBackgroundColor(Color.rgb(244, 248, 246))
        }

        val heading = TextView(this).apply {
            text = "Mode WhatsApp"
            textSize = 28f
            setTextColor(green)
            gravity = Gravity.CENTER
            setPadding(0, 8, 0, 4)
        }
        content.addView(heading, matchWrap())

        val intro = TextView(this).apply {
            text = "Simple tools for your WhatsApp"
            textSize = 15f
            setTextColor(dark)
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, 22)
        }
        content.addView(intro, matchWrap())

        addSection(content, "Open WhatsApp")
        addAction(content, "Open WhatsApp", "com.whatsapp")
        addAction(content, "Open WhatsApp Business", "com.whatsapp.w4b")

        addSection(content, "Start a chat without saving the number")
        phoneInput = EditText(this).apply {
            hint = "Phone number with country code (e.g. 919876543210)"
            inputType = 3
            singleLine = true
            setPadding(14, 10, 14, 10)
            setBackgroundColor(Color.WHITE)
        }
        content.addView(phoneInput, matchWrap())

        messageInput = EditText(this).apply {
            hint = "Message (optional)"
            minLines = 2
            maxLines = 4
            setPadding(14, 10, 14, 10)
            setBackgroundColor(Color.WHITE)
        }
        val messageParams = matchWrap().apply { topMargin = dp(10) }
        content.addView(messageInput, messageParams)

        val chatButton = Button(this).apply {
            text = "Start WhatsApp chat"
            setOnClickListener { startChat() }
        }
        content.addView(chatButton, matchWrap())

        addSection(content, "Share a message")
        val shareButton = Button(this).apply {
            text = "Share text to WhatsApp"
            setOnClickListener { shareText() }
        }
        content.addView(shareButton, matchWrap())

        val note = TextView(this).apply {
            text = "Your phone number and message stay on your device until you choose to open or share them. This app does not ask for WhatsApp passwords or OTPs."
            textSize = 13f
            setTextColor(Color.DKGRAY)
            setPadding(4, 22, 4, 10)
        }
        content.addView(note, matchWrap())

        val footer = TextView(this).apply {
            text = "Independent companion app. Not affiliated with WhatsApp or Meta."
            textSize = 11f
            setTextColor(Color.GRAY)
            gravity = Gravity.CENTER
            setPadding(0, 8, 0, 0)
        }
        content.addView(footer, matchWrap())

        val scroll = ScrollView(this).apply { addView(content) }
        setContentView(scroll)
    }

    private fun addSection(parent: LinearLayout, label: String) {
        val title = TextView(this).apply {
            text = label
            textSize = 17f
            setTextColor(dark)
            setPadding(0, 18, 0, 8)
        }
        parent.addView(title, matchWrap())
    }

    private fun addAction(parent: LinearLayout, label: String, packageName: String) {
        val button = Button(this).apply {
            text = label
            setOnClickListener {
                val launch = packageManager.getLaunchIntentForPackage(packageName)
                if (launch != null) {
                    startActivity(launch)
                } else {
                    Toast.makeText(this@MainActivity, "$label is not installed.", Toast.LENGTH_LONG).show()
                    startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/apps/details?id=$packageName")))
                }
            }
        }
        parent.addView(button, matchWrap())
    }

    private fun startChat() {
        val phone = phoneInput.text.toString().filter { it.isDigit() }
        if (phone.length !in 8..15) {
            phoneInput.error = "Enter a valid number with country code"
            return
        }
        val message = messageInput.text.toString().trim()
        val url = "https://wa.me/$phone" + if (message.isNotEmpty()) "?text=" + Uri.encode(message) else ""
        startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    }

    private fun shareText() {
        val message = messageInput.text.toString().trim()
        if (message.isEmpty()) {
            messageInput.error = "Type a message first"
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
