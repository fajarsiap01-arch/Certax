package com.khds.tools

import android.app.Activity
import android.os.Bundle
import android.graphics.Color
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

class MainActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.rgb(15, 15, 25))
            setPadding(32, 48, 32, 32)
        }

        val title = TextView(this).apply {
            text = "KHDS Game Tools"
            textSize = 28f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, 32)
        }

        layout.addView(title)

        Features.list.forEach { feature ->
            val item = TextView(this).apply {
                text = "${feature.name}\n${feature.description}"
                textSize = 18f
                setTextColor(Color.WHITE)
                setBackgroundColor(Color.rgb(30, 30, 45))
                setPadding(24, 24, 24, 24)
            }

            layout.addView(item)
        }

        val scroll = ScrollView(this)
        scroll.addView(layout)
        setContentView(scroll)
    }
}
