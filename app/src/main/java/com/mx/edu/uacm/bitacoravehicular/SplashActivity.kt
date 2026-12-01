package com.mx.edu.uacm.bitacoravehicular

import android.content.Intent
import android.os.Bundle
import android.widget.ProgressBar
import androidx.appcompat.app.AppCompatActivity

class SplashActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_splash)

        val logoView = findViewById<SplashLogoView>(R.id.splashLogoView)
        val progressBar = findViewById<ProgressBar>(R.id.progressSplash)

        logoView.iniciarAnimacion(
            onCargaProgreso = { porcentaje ->
                progressBar.progress = porcentaje
            },
            onTerminar = {
                startActivity(Intent(this, LoginActivity::class.java))
                @Suppress("DEPRECATION")
                overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out)
                finish()
            }
        )
    }
}