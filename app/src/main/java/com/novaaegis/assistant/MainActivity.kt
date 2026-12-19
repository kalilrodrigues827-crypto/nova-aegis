package com.novaaegis.assistant

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.os.Bundle
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.widget.TextView
import android.widget.Toast
import java.util.Locale

class MainActivity : Activity(), TextToSpeech.OnInitListener {

    private var webView: WebView? = null
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private val VOICE_REQUEST_CODE = 1001

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        try {
            if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
                requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO, Manifest.permission.CAMERA), 101)
            }

            try {
                tts = TextToSpeech(this, this)
            } catch (_: Exception) {}

            webView = WebView(this)
            webView!!.settings.javaScriptEnabled = true
            webView!!.settings.domStorageEnabled = true
            webView!!.webChromeClient = WebChromeClient()
            webView!!.addJavascriptInterface(AegisBridge(this), "AegisAndroid")
            webView!!.loadUrl("file:///android_asset/aegis.html")

            setContentView(webView)
        } catch (e: Exception) {
            val tv = TextView(this)
            tv.text = "ERRO:\n${e.message}"
            setContentView(tv)
        }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == VOICE_REQUEST_CODE && resultCode == RESULT_OK && data != null) {
            val results = data.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            val spoken = results?.firstOrNull() ?: ""
            val safeText = spoken.replace("'", "\\'").replace("\n", " ")
            webView?.post {
                webView?.evaluateJavascript("onVoiceResult('$safeText')", null)
            }
        } else if (requestCode == VOICE_REQUEST_CODE) {
            webView?.post {
                webView?.evaluateJavascript("onVoiceCancel()", null)
            }
        }
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            try {
                tts?.language = Locale("pt", "BR")
                tts?.setPitch(0.82f)
                tts?.setSpeechRate(1.02f)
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
        fun startListening() {
            runOnUiThread {
                try {
                    val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                        putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                        putExtra(RecognizerIntent.EXTRA_LANGUAGE, "pt-BR")
                        putExtra(RecognizerIntent.EXTRA_PROMPT, "Nova AEGIS ouvindo...")
                    }
                    startActivityForResult(intent, VOICE_REQUEST_CODE)
                } catch (e: Exception) {
                    Toast.makeText(context, "Microfone indisponível: ${e.message}", Toast.LENGTH_SHORT).show()
                }
            }
        }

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
                    Toast.makeText(context, "Erro lanterna: ${e.message}", Toast.LENGTH_SHORT).show()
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
                    false
                }
            } catch (_: Exception) {
                false
            }
        }
    }
}
