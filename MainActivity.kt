package com.myhub.app
import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.webkit.*
import org.json.JSONArray
import org.json.JSONObject

class MainActivity : Activity() {
    private lateinit var wv: WebView
    private var cb: ValueCallback<Array<Uri>>? = null

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        val p = mutableListOf(Manifest.permission.READ_SMS, Manifest.permission.READ_CALENDAR)
        if (Build.VERSION.SDK_INT >= 33) p += listOf(Manifest.permission.READ_MEDIA_IMAGES, Manifest.permission.READ_MEDIA_VIDEO, Manifest.permission.READ_MEDIA_AUDIO, Manifest.permission.POST_NOTIFICATIONS)
        else p += Manifest.permission.READ_EXTERNAL_STORAGE
        requestPermissions(p.toTypedArray(), 1)
        wv = WebView(this)
        setContentView(wv)
        wv.settings.apply {
            javaScriptEnabled = true; domStorageEnabled = true; allowFileAccess = true
            mediaPlaybackRequiresUserGesture = false
        }
        wv.addJavascriptInterface(Bridge(), "Android")
        wv.webViewClient = WebViewClient()
        wv.webChromeClient = object : WebChromeClient() {
            override fun onShowFileChooser(w: WebView, c: ValueCallback<Array<Uri>>, params: FileChooserParams): Boolean {
                cb?.onReceiveValue(null); cb = c
                startActivityForResult(params.createIntent(), 7)
                return true
            }
        }
        wv.loadUrl("file:///android_asset/index.html")
    }

    override fun onActivityResult(rq: Int, rs: Int, d: Intent?) {
        if (rq == 7) { cb?.onReceiveValue(WebChromeClient.FileChooserParams.parseResult(rs, d)); cb = null }
        else super.onActivityResult(rq, rs, d)
    }

    @Deprecated("back keeps music playing")
    override fun onBackPressed() { moveTaskToBack(true) }

    inner class Bridge {
        @JavascriptInterface fun keepAlive(on: Boolean) {
            runOnUiThread {
                val i = Intent(this@MainActivity, PlaybackService::class.java)
                if (on) startForegroundService(i) else stopService(i)
            }
        }
        @JavascriptInterface fun readSms(n: Int): String {
            if (checkSelfPermission(Manifest.permission.READ_SMS) != PackageManager.PERMISSION_GRANTED) return "[]"
            val a = JSONArray()
            contentResolver.query(Uri.parse("content://sms/inbox"), arrayOf("address", "body", "date"), null, null, "date DESC")?.use { c ->
                var k = 0
                while (c.moveToNext() && k < n) { a.put(JSONObject().put("from", c.getString(0)).put("body", c.getString(1)).put("date", c.getLong(2))); k++ }
            }
            return a.toString()
        }
    }
}
