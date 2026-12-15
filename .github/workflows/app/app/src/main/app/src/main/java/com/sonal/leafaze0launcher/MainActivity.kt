package com.sonal.leafaze0launcher

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import android.provider.Settings
import android.speech.tts.TextToSpeech
import android.view.View
import android.webkit.JavascriptInterface
import android.webkit.WebSettings
import android.webkit.WebView
import java.util.Locale
import kotlin.math.roundToInt

class MainActivity : Activity(), TextToSpeech.OnInitListener, LocationListener {
    private lateinit var webView: WebView
    private var tts: TextToSpeech? = null
    private var locationManager: LocationManager? = null
    private var hasSpokenBoot = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.decorView.systemUiVisibility = (View.SYSTEM_UI_FLAG_FULLSCREEN
                or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY)

        tts = TextToSpeech(this, this)
        startGpsSpeedTracker()

        webView = WebView(this).apply {
            setLayerType(View.LAYER_TYPE_HARDWARE, null)
            settings.apply {
                javaScriptEnabled = true
                domStorageEnabled = true
                allowFileAccess = true
                mediaPlaybackRequiresUserGesture = false
                cacheMode = WebSettings.LOAD_NO_CACHE
            }
            addJavascriptInterface(LowRamCarBridge(this@MainActivity), "AndroidCar")
            loadUrl("file:///android_asset/index.html")
        }
        setContentView(webView)
    }

    private fun startGpsSpeedTracker() {
        locationManager = getSystemService(Context.LOCATION_SERVICE) as LocationManager
        if (checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) {
            locationManager?.requestLocationUpdates(LocationManager.GPS_PROVIDER, 1000L, 1f, this)
        } else {
            requestPermissions(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION), 101)
        }
    }

    override fun onLocationChanged(location: Location) {
        val kmh = if (location.hasSpeed()) (location.speed * 3.6f).roundToInt() else 0
        runOnUiThread {
            webView.evaluateJavascript("updateGpsSpeed($kmh);", null)
        }
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS && !hasSpokenBoot) {
            hasSpokenBoot = true
            try {
                val toneGen = android.media.ToneGenerator(android.media.AudioManager.STREAM_MUSIC, 95)
                toneGen.startTone(android.media.ToneGenerator.TONE_PROP_BEEP2, 350)
            } catch (e: Exception) {}
            android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
                tts?.language = Locale.US
                tts?.setSpeechRate(0.95f)
                tts?.speak("Welcome to Sonal's Nissan Leaf. Please fasten your seatbelt.", TextToSpeech.QUEUE_FLUSH, null, "BOOT_WELCOME")
            }, 650)
        }
    }

    override fun onDestroy() {
        tts?.stop()
        tts?.shutdown()
        super.onDestroy()
    }

    override fun onBackPressed() { }

    inner class LowRamCarBridge(private val ctx: Context) {
        @JavascriptInterface
        fun speak(text: String) {
            tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "MANUAL_WELCOME")
        }

        @JavascriptInterface
        fun openApp(packageName: String) {
            val intent = ctx.packageManager.getLaunchIntentForPackage(packageName)
            if (intent != null) {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                ctx.startActivity(intent)
                return
            }
            when {
                packageName.contains("WIFI_SETTINGS") -> {
                    ctx.startActivity(Intent(Settings.ACTION_WIFI_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                }
                packageName.contains("bluetooth") -> {
                    ctx.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                }
                else -> {
                    ctx.startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                }
            }
        }
    }
}
