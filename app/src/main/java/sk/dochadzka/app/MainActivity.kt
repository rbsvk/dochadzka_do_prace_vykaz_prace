package sk.dochadzka.app

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.webkit.JavascriptInterface
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.FileProvider
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import java.io.File

class MainActivity : AppCompatActivity() {

    private lateinit var rootContainer: FrameLayout
    private lateinit var webView: WebView

    private var filePathCallback: ValueCallback<Array<Uri>>? = null
    private var pendingExportContent: String? = null

    private val stateLock = Any()
    private val stateFile: File
        get() = File(filesDir, "dochadzka_state.json")

    private val fileChooserLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val callback = filePathCallback
        filePathCallback = null
        if (callback == null) return@registerForActivityResult

        if (result.resultCode == Activity.RESULT_OK && result.data != null) {
            val data = result.data!!
            val uris = mutableListOf<Uri>()
            val clip = data.clipData
            if (clip != null) {
                for (i in 0 until clip.itemCount) {
                    clip.getItemAt(i).uri?.let { uris.add(it) }
                }
            } else {
                data.data?.let { uris.add(it) }
            }
            callback.onReceiveValue(if (uris.isNotEmpty()) uris.toTypedArray() else null)
        } else {
            callback.onReceiveValue(null)
        }
    }

    private val saveDocumentLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val content = pendingExportContent
        pendingExportContent = null
        if (result.resultCode == Activity.RESULT_OK && content != null) {
            val uri = result.data?.data
            if (uri != null) {
                try {
                    contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(content.toByteArray(Charsets.UTF_8))
                        out.flush()
                    }
                    Toast.makeText(this, "Súbor bol uložený", Toast.LENGTH_SHORT).show()
                } catch (e: Exception) {
                    Toast.makeText(this, "Chyba pri ukladaní: ${e.message}", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        rootContainer = findViewById(R.id.rootContainer)
        webView = findViewById(R.id.webView)

        ViewCompat.setOnApplyWindowInsetsListener(rootContainer) { view, windowInsets ->
            val insets = windowInsets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.ime()
            )
            view.setPadding(insets.left, insets.top, insets.right, insets.bottom)
            WindowInsetsCompat.CONSUMED
        }

        val initialDark = (resources.configuration.uiMode and
            Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
        applyNativeTheme(initialDark)

        with(webView.settings) {
            javaScriptEnabled = true
            domStorageEnabled = true
            allowFileAccess = true
            allowContentAccess = true
            cacheMode = WebSettings.LOAD_DEFAULT
            mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
            useWideViewPort = true
            loadWithOverviewMode = true
            setSupportZoom(false)
            builtInZoomControls = false
            displayZoomControls = false
            textZoom = 100
        }

        webView.addJavascriptInterface(AndroidBridge(), "AndroidBridge")
        webView.webViewClient = object : WebViewClient() {
            override fun onPageFinished(view: WebView?, url: String?) {
                super.onPageFinished(view, url)
                webView.evaluateJavascript("window.__onAppResume && window.__onAppResume()", null)
            }
        }

        webView.webChromeClient = object : WebChromeClient() {
            override fun onShowFileChooser(
                view: WebView?,
                callback: ValueCallback<Array<Uri>>?,
                fileChooserParams: FileChooserParams?
            ): Boolean {
                filePathCallback?.onReceiveValue(null)
                filePathCallback = callback

                val intent = Intent(Intent.ACTION_GET_CONTENT).apply {
                    addCategory(Intent.CATEGORY_OPENABLE)
                    // Keep */* so Android file managers do not grey out .json backup files
                    type = "*/*"
                }

                return try {
                    fileChooserLauncher.launch(Intent.createChooser(intent, "Vyberte JSON zálohu"))
                    true
                } catch (e: Exception) {
                    filePathCallback?.onReceiveValue(null)
                    filePathCallback = null
                    Toast.makeText(
                        this@MainActivity,
                        "Nepodarilo sa otvoriť výber súboru",
                        Toast.LENGTH_SHORT
                    ).show()
                    false
                }
            }
        }

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                webView.evaluateJavascript(
                    "(function(){ return window.__handleAndroidBack ? Boolean(window.__handleAndroidBack()) : false; })()"
                ) { result ->
                    if (result != "true") {
                        if (webView.canGoBack()) {
                            webView.goBack()
                        } else {
                            isEnabled = false
                            onBackPressedDispatcher.onBackPressed()
                        }
                    }
                }
            }
        })

        webView.loadUrl("file:///android_asset/index.html")
    }

    override fun onResume() {
        super.onResume()
        webView.evaluateJavascript("window.__onAppResume && window.__onAppResume()", null)
    }

    override fun onPause() {
        webView.evaluateJavascript("window.__forcePersist && window.__forcePersist()", null)
        super.onPause()
    }

    private fun applyNativeTheme(isDark: Boolean) {
        val bgColor = if (isDark) Color.parseColor("#0F1420") else Color.parseColor("#F4F6FB")
        rootContainer.setBackgroundColor(bgColor)
        webView.setBackgroundColor(bgColor)
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.isAppearanceLightStatusBars = !isDark
        controller.isAppearanceLightNavigationBars = !isDark
    }

    inner class AndroidBridge {

        @JavascriptInterface
        fun isNativeApp(): Boolean = true

        @JavascriptInterface
        fun loadState(): String {
            return synchronized(stateLock) {
                try {
                    if (stateFile.exists()) stateFile.readText(Charsets.UTF_8) else ""
                } catch (_: Exception) {
                    ""
                }
            }
        }

        @JavascriptInterface
        fun saveState(json: String): Boolean {
            return synchronized(stateLock) {
                try {
                    val tmp = File(filesDir, "dochadzka_state.json.tmp")
                    tmp.writeText(json, Charsets.UTF_8)
                    if (!tmp.renameTo(stateFile)) {
                        stateFile.writeText(json, Charsets.UTF_8)
                        tmp.delete()
                    }
                    true
                } catch (_: Exception) {
                    false
                }
            }
        }

        @JavascriptInterface
        fun saveFile(filename: String, mimeType: String, content: String) {
            runOnUiThread {
                try {
                    pendingExportContent = content
                    val safeName = filename.replace(Regex("[^a-zA-Z0-9._-]"), "_")
                    val intent = Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
                        addCategory(Intent.CATEGORY_OPENABLE)
                        type = mimeType.ifBlank { "application/octet-stream" }
                        putExtra(Intent.EXTRA_TITLE, safeName)
                    }
                    saveDocumentLauncher.launch(intent)
                } catch (_: Exception) {
                    pendingExportContent = null
                    shareFile(filename, mimeType, content)
                }
            }
        }

        @JavascriptInterface
        fun shareFile(filename: String, mimeType: String, content: String) {
            runOnUiThread {
                try {
                    val safeName = filename.replace(Regex("[^a-zA-Z0-9._-]"), "_")
                    val exportDir = File(cacheDir, "exports")
                    exportDir.mkdirs()
                    val file = File(exportDir, safeName)
                    file.writeText(content, Charsets.UTF_8)

                    val uri = FileProvider.getUriForFile(
                        this@MainActivity,
                        "${packageName}.fileprovider",
                        file
                    )
                    val sendIntent = Intent(Intent.ACTION_SEND).apply {
                        type = mimeType.ifBlank { "text/plain" }
                        putExtra(Intent.EXTRA_STREAM, uri)
                        putExtra(Intent.EXTRA_SUBJECT, safeName)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    startActivity(Intent.createChooser(sendIntent, "Zdieľať súbor"))
                } catch (e: Exception) {
                    Toast.makeText(
                        this@MainActivity,
                        "Nepodarilo sa zdieľať súbor: ${e.message}",
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
        }

        @JavascriptInterface
        fun setTheme(isDark: Boolean) {
            runOnUiThread {
                applyNativeTheme(isDark)
            }
        }

        @JavascriptInterface
        fun getStorageInfo(): String {
            val size = try {
                if (stateFile.exists()) stateFile.length() else 0L
            } catch (_: Exception) {
                0L
            }
            return "Android filesDir (${size} B)"
        }
    }
}
