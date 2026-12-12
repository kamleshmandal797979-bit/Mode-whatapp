package com.modewhatsapp.app

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val green = Color.rgb(18, 140, 126)
        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(28, 48, 28, 28)
            setBackgroundColor(Color.rgb(245, 249, 248))
        }

        val title = TextView(this).apply {
            text = "Mode WhatsApp"
            textSize = 30f
            setTextColor(green)
            gravity = Gravity.CENTER
        }
        page.addView(title, matchWrap())

        val subtitle = TextView(this).apply {
            text = "Your simple WhatsApp companion"
            textSize = 16f
            setTextColor(Color.DKGRAY)
            gravity = Gravity.CENTER
            setPadding(0, 12, 0, 32)
        }
        page.addView(subtitle, matchWrap())

        val openButton = Button(this).apply {
            text = "Open official WhatsApp"
            setOnClickListener { openWhatsApp() }
        }
        page.addView(openButton, matchWrap())

        val info = TextView(this).apply {
            text = "More tools and features can be added here. This app does not collect WhatsApp passwords or OTPs."
            textSize = 15f
            setTextColor(Color.DKGRAY)
            gravity = Gravity.CENTER
            setPadding(8, 28, 8, 0)
        }
        page.addView(info, matchWrap())

        val footer = TextView(this).apply {
            text = "Independent companion app — not affiliated with WhatsApp or Meta."
            textSize = 12f
            setTextColor(Color.GRAY)
            gravity = Gravity.CENTER
            setPadding(8, 24, 8, 0)
        }
        page.addView(footer, matchWrap())

        setContentView(page)
    }

    private fun openWhatsApp() {
        val launchIntent = packageManager.getLaunchIntentForPackage("com.whatsapp")
        if (launchIntent != null) {
            startActivity(launchIntent)
        } else {
            Toast.makeText(this, "WhatsApp is not installed. Opening Play Store.", Toast.LENGTH_LONG).show()
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/apps/details?id=com.whatsapp")))
        }
    }

    private fun matchWrap() = LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT,
        ViewGroup.LayoutParams.WRAP_CONTENT
    )
}
