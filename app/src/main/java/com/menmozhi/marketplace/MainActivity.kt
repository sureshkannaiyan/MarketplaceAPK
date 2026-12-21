package com.menmozhi.marketplace

import android.Manifest
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.ComponentActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat

class MainActivity : ComponentActivity() {
    private lateinit var webView: WebView
    private lateinit var homeView: View
    private var pendingFileChooser: ValueCallback<Array<Uri>>? = null
    private var pendingWebPermission: android.webkit.PermissionRequest? = null
    private val baseUrl = "https://retail.menmozhi.com"

    private val filePicker = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val callback = pendingFileChooser
        pendingFileChooser = null
        if (result.resultCode == Activity.RESULT_OK) {
            val data = result.data
            val results = when {
                data?.clipData != null -> Array(data.clipData!!.itemCount) { data.clipData!!.getItemAt(it).uri }
                data?.data != null -> arrayOf(data.data!!)
                else -> null
            }
            callback?.onReceiveValue(results)
        } else callback?.onReceiveValue(null)
    }

    private val cameraPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        val request = pendingWebPermission
        pendingWebPermission = null
        if (granted && request != null) request.grant(request.resources)
        else {
            request?.deny()
            if (!granted) Toast.makeText(this, "Camera permission is required for camera-based try-on.", Toast.LENGTH_LONG).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        webView = WebView(this)
        configureWebView()
        homeView = buildHomeScreen()
        val root = FrameLayout(this).apply {
            setBackgroundColor(Color.rgb(246, 248, 252))
            addView(webView, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
            addView(homeView, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        }
        // Android 15 enforces edge-to-edge for target SDK 35. Keep app content
        // below the status bar and above the navigation bar so the website header
        // never overlaps the clock, signal, battery, or system navigation area.
        ViewCompat.setOnApplyWindowInsetsListener(root) { view, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.setPadding(0, systemBars.top, 0, systemBars.bottom)
            insets
        }
        setContentView(root)
        ViewCompat.requestApplyInsets(root)
        if (savedInstanceState != null && webView.restoreState(savedInstanceState) != null) {
            homeView.visibility = View.GONE
            webView.visibility = View.VISIBLE
        } else {
            webView.visibility = View.GONE
            homeView.visibility = View.VISIBLE
        }
    }

    private fun configureWebView() {
        CookieManager.getInstance().setAcceptCookie(true)
        CookieManager.getInstance().setAcceptThirdPartyCookies(webView, true)
        webView.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            databaseEnabled = true
            loadsImagesAutomatically = true
            javaScriptCanOpenWindowsAutomatically = true
            setSupportMultipleWindows(false)
            allowFileAccess = true
            allowContentAccess = true
            cacheMode = WebSettings.LOAD_DEFAULT
            mediaPlaybackRequiresUserGesture = false
            mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
            userAgentString = userAgentString + " MenmozhiMarketplaceAndroid/1.0"
        }
        webView.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                val uri = request.url
                val scheme = uri.scheme ?: return false
                if (scheme == "http" || scheme == "https") {
                    val host = uri.host.orEmpty()
                    if (host == "retail.menmozhi.com" || host.endsWith(".menmozhi.com")) return false
                }
                return openExternal(uri)
            }
        }
        webView.webChromeClient = object : WebChromeClient() {
            override fun onShowFileChooser(view: WebView, filePathCallback: ValueCallback<Array<Uri>>, fileChooserParams: FileChooserParams): Boolean {
                pendingFileChooser?.onReceiveValue(null)
                pendingFileChooser = filePathCallback
                return try {
                    filePicker.launch(fileChooserParams.createIntent())
                    true
                } catch (e: Exception) {
                    pendingFileChooser = null
                    filePathCallback.onReceiveValue(null)
                    false
                }
            }
            override fun onPermissionRequest(request: android.webkit.PermissionRequest) {
                runOnUiThread {
                    val wantsVideo = request.resources.contains(android.webkit.PermissionRequest.RESOURCE_VIDEO_CAPTURE)
                    if (wantsVideo && ContextCompat.checkSelfPermission(this@MainActivity, Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
                        pendingWebPermission?.deny()
                        pendingWebPermission = request
                        cameraPermission.launch(Manifest.permission.CAMERA)
                    } else request.grant(request.resources)
                }
            }
        }
    }

    private fun buildHomeScreen(): View {
        val scroll = ScrollView(this)
        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(16), dp(18), dp(28))
        }
        scroll.addView(page)

        val top = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val brand = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; layoutParams = LinearLayout.LayoutParams(0, -2, 1f) }
        brand.addView(label("MENMOZHI", 21, Color.rgb(22, 53, 105), true))
        brand.addView(label("MARKETPLACE", 10, Color.rgb(92, 111, 143), true))
        top.addView(brand)
        top.addView(actionIcon("☰") { showMenu(it) })
        top.addView(actionIcon("🛒") { openMarketplace() })
        page.addView(top)

        val greeting = label("Discover. Shop. Experience.", 23, Color.rgb(25, 38, 64), true)
        greeting.setPadding(0, dp(22), 0, dp(5))
        page.addView(greeting)
        page.addView(label("Your favourite stores and products, all in one place.", 13, Color.rgb(105, 117, 139), false).apply { setPadding(0, 0, 0, dp(16)) })

        val searchRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = rounded(Color.WHITE, 14, Color.rgb(225, 231, 241))
            setPadding(dp(14), dp(3), dp(8), dp(3))
            elevation = dp(2).toFloat()
        }
        val search = EditText(this).apply {
            hint = "Search products, stores and categories"
            textSize = 13f
            setSingleLine(true)
            setTextColor(Color.rgb(35, 48, 72))
            setHintTextColor(Color.rgb(145, 155, 173))
            background = null
            imeOptions = android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH
            layoutParams = LinearLayout.LayoutParams(0, dp(48), 1f)
            setOnEditorActionListener { _, _, _ -> openMarketplace(); true }
        }
        searchRow.addView(search)
        searchRow.addView(textButton("Search", Color.WHITE, Color.rgb(35, 91, 190)) { openMarketplace() })
        page.addView(searchRow)

        sectionTitle(page, "Shop by category", "EXPLORE")
        val categories = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val categoryScroll = HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false; addView(categories) }
        listOf("Sarees", "Women", "Men", "Kids", "Jewellery", "Accessories").forEach { name ->
            val chip = textButton(name, Color.rgb(37, 75, 135), Color.WHITE) { openMarketplace() }
            chip.background = rounded(Color.WHITE, 22, Color.rgb(224, 231, 242))
            chip.setPadding(dp(16), dp(11), dp(16), dp(11))
            val lp = LinearLayout.LayoutParams(-2, -2); lp.marginEnd = dp(8)
            categories.addView(chip, lp)
        }
        page.addView(categoryScroll)

        val banner = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(20), dp(18), dp(18))
            background = GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, intArrayOf(Color.rgb(27, 65, 132), Color.rgb(64, 119, 204))).apply { cornerRadius = dp(18).toFloat() }
            elevation = dp(3).toFloat()
        }
        val badge = label("MENMOZHI MARKETPLACE", 10, Color.rgb(220, 234, 255), true)
        banner.addView(badge)
        val headline = label("A better way to shop", 23, Color.WHITE, true).apply { setPadding(0, dp(8), 0, dp(4)) }
        banner.addView(headline)
        banner.addView(label("Explore products from stores you love.", 13, Color.rgb(235, 242, 255), false))
        banner.addView(textButton("Explore marketplace  →", Color.rgb(35, 75, 145), Color.WHITE) { openMarketplace() }.apply {
            val lp = LinearLayout.LayoutParams(-2, dp(42)); lp.topMargin = dp(16); layoutParams = lp
        })
        val bannerLp = LinearLayout.LayoutParams(-1, -2); bannerLp.topMargin = dp(22)
        page.addView(banner, bannerLp)

        sectionTitle(page, "Quick access", "YOUR SHOPPING")
        val grid = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val row1 = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val row2 = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        row1.addView(featureCard("▣", "My Orders", "Track your purchases") { openMarketplace() }, weighted())
        row1.addView(featureCard("♡", "Wishlist", "Saved favourites") { openMarketplace() }, weighted())
        row2.addView(featureCard("✦", "Virtual Try-On", "Preview your look") { openMarketplace() }, weighted())
        row2.addView(featureCard("⌂", "Stores", "Discover retailers") { openMarketplace() }, weighted())
        grid.addView(row1); grid.addView(row2)
        page.addView(grid)

        sectionTitle(page, "Ready to find something you love?", "START SHOPPING")
        page.addView(textButton("Continue to Menmozhi Marketplace  →", Color.WHITE, Color.rgb(30, 86, 180)) { openMarketplace() }.apply {
            layoutParams = LinearLayout.LayoutParams(-1, dp(52))
        })
        page.addView(label("Secure checkout  •  Easy shopping  •  Virtual Try-On", 11, Color.rgb(124, 137, 158), false).apply {
            gravity = Gravity.CENTER; setPadding(0, dp(18), 0, 0)
        })
        return scroll
    }

    private fun sectionTitle(parent: LinearLayout, title: String, eyebrow: String) {
        val wrap = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(0, dp(22), 0, dp(11)) }
        wrap.addView(label(eyebrow, 9, Color.rgb(66, 112, 185), true))
        wrap.addView(label(title, 17, Color.rgb(34, 48, 72), true).apply { setPadding(0, dp(3), 0, 0) })
        parent.addView(wrap)
    }

    private fun featureCard(icon: String, title: String, subtitle: String, action: () -> Unit): View {
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = rounded(Color.WHITE, 15, Color.rgb(231, 236, 245))
            setPadding(dp(14), dp(14), dp(10), dp(14))
            elevation = dp(1).toFloat()
            isClickable = true; isFocusable = true; setOnClickListener { action() }
        }
        card.addView(label(icon, 23, Color.rgb(43, 99, 184), true))
        card.addView(label(title, 14, Color.rgb(37, 50, 73), true).apply { setPadding(0, dp(8), 0, dp(3)) })
        card.addView(label(subtitle, 10, Color.rgb(121, 133, 153), false))
        return card
    }

    private fun weighted() = LinearLayout.LayoutParams(0, dp(116), 1f).apply { setMargins(dp(3), dp(3), dp(3), dp(7)) }

    private fun actionIcon(text: String, action: (View) -> Unit): View {
        return TextView(this).apply {
            this.text = text; textSize = 21f; gravity = Gravity.CENTER
            setTextColor(Color.rgb(37, 68, 112))
            background = rounded(Color.WHITE, 13, Color.rgb(229, 235, 244))
            layoutParams = LinearLayout.LayoutParams(dp(44), dp(44)).apply { marginStart = dp(8) }
            setOnClickListener { action(this) }
        }
    }

    private fun showMenu(anchor: View) {
        val popup = PopupMenu(this, anchor)
        listOf("Shop all products", "My Account", "My Orders", "Wishlist", "Virtual Try-On", "Help & Support").forEach { item ->
            popup.menu.add(item).setOnMenuItemClickListener { openMarketplace(); true }
        }
        popup.show()
    }

    private fun openMarketplace() {
        homeView.visibility = View.GONE
        webView.visibility = View.VISIBLE
        if (webView.url == null) webView.loadUrl(baseUrl) else if (webView.url == "about:blank") webView.loadUrl(baseUrl)
    }

    private fun label(text: String, size: Int, color: Int, bold: Boolean) = TextView(this).apply {
        this.text = text; textSize = size.toFloat(); setTextColor(color)
        if (bold) setTypeface(null, Typeface.BOLD)
    }

    private fun textButton(text: String, textColor: Int, bg: Int, action: () -> Unit) = TextView(this).apply {
        this.text = text; textSize = 13f; setTextColor(textColor); gravity = Gravity.CENTER
        setTypeface(null, Typeface.BOLD); setPadding(dp(14), dp(10), dp(14), dp(10))
        background = rounded(bg, 11, bg)
        isClickable = true; isFocusable = true; setOnClickListener { action() }
    }

    private fun rounded(color: Int, radius: Int, stroke: Int) = GradientDrawable().apply {
        setColor(color); cornerRadius = dp(radius).toFloat()
        setStroke(dp(1), stroke)
    }

    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()

    private fun openExternal(uri: Uri): Boolean {
        return try {
            startActivity(Intent(Intent.ACTION_VIEW, uri)); true
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(this, "No app available to open this link.", Toast.LENGTH_SHORT).show(); true
        } catch (_: Exception) { true }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        if (::webView.isInitialized && webView.visibility == View.VISIBLE) webView.saveState(outState)
        super.onSaveInstanceState(outState)
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        when {
            ::webView.isInitialized && webView.visibility == View.VISIBLE && webView.canGoBack() -> webView.goBack()
            ::webView.isInitialized && webView.visibility == View.VISIBLE -> {
                webView.visibility = View.GONE
                homeView.visibility = View.VISIBLE
            }
            else -> super.onBackPressed()
        }
    }

    override fun onDestroy() {
        if (::webView.isInitialized) webView.destroy()
        super.onDestroy()
    }
}
