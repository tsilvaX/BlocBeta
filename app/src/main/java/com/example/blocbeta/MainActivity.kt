package com.example.blocbeta

import android.os.Bundle
import android.widget.FrameLayout
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        supportActionBar?.hide()

        val host = FrameLayout(this).apply {
            id = 41001
        }

        setContentView(host)
        applySystemInsets(host)

        if (savedInstanceState == null) {
            supportFragmentManager.beginTransaction()
                .replace(host.id, ProfileFragment())
                .commit()
        }
    }
}