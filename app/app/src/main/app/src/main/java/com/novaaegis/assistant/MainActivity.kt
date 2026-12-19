package com.novaaegis.assistant

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import java.util.Locale

class MainActivity : AppCompatActivity(), TextToSpeech.OnInitListener {

    private var webView: WebView? = null
    private var tts: TextToSpeech? = null
    private var ttsReady = false

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        try {
            try {
                tts = TextToSpeech(this, this)
            } catch (_: Exception) {}

            webView = WebView(this)
            val settings: WebSettings = webView!!.settings
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.mediaPlaybackRequiresUserGesture = false

            webView!!.webChromeClient = WebChromeClient()
            webView!!.addJavascriptInterface(AegisBridge(this), "AegisAndroid")
            webView!!.loadUrl("file:///android_asset/aegis.html")

            setContentView(webView)
            requestAegisPermissions()
        } catch (e: Exception) {
            val tv = TextView(this)
            tv.text = "Erro ao iniciar Nova AEGIS:\n${e.message}\n\n${e.stackTraceToString()}"
            tv.textSize = 12f
            tv.setPadding(32, 64, 32, 32)
            setContentView(tv)
        }
    }

    private fun requestAegisPermissions() {
        try {
            val perms = arrayOf(
                Manifest.permission.CAMERA,
                Manifest.permission.RECORD_AUDIO
            )
            val missing = perms.filter {
                ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED
            }
            if (missing.isNotEmpty()) {
                ActivityCompat.requestPermissions(this, missing.toTypedArray(), 101)
            }
        } catch (_: Exception) {}
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            try {
                tts?.language = Locale("pt", "BR")
                tts?.setPitch(0.82f)
                tts?.setSpeechRate(1.05f)
                ttsReady = true
            } catch (_: Exception) {}
        }
    }

    override fun onDestroy() {
        try {
            tts?.stop()
            tts?.shutdown()
        } catch (_: Exception) {}
        super.onDestroy()
    }

    inner class AegisBridge(private val context: Context) {

        @JavascriptInterface
        fun speak(text: String) {
            runOnUiThread {
                if (ttsReady) {
                    tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "aegis_utterance")
                }
            }
        }

        @JavascriptInterface
        fun setFlashlight(state: Boolean) {
            try {
                val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
                val cameraId = cameraManager.cameraIdList.firstOrNull() ?: return
                cameraManager.setTorchMode(cameraId, state)
            } catch (e: Exception) {
                runOnUiThread {
                    Toast.makeText(context, "Erro na lanterna: ${e.message}", Toast.LENGTH_SHORT).show()
                }
            }
        }

        @JavascriptInterface
        fun setVolume(percent: Int) {
            try {
                val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
                val max = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
                val target = (max * percent.coerceIn(0, 100)) / 100
                audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, target, 0)
            } catch (_: Exception) {}
        }

        @JavascriptInterface
        fun openApp(packageName: String): Boolean {
            return try {
                val intent: Intent? = context.packageManager.getLaunchIntentForPackage(packageName)
                if (intent != null) {
                    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    context.startActivity(intent)
                    true
                } else {
                    runOnUiThread {
                        Toast.makeText(context, "App não encontrado: $packageName", Toast.LENGTH_SHORT).show()
                    }
                    false
                }
            } catch (_: Exception) {
                false
            }
        }
    }
}
