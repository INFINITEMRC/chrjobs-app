package com.chrjobs.jobs

import android.Manifest
import android.annotation.SuppressLint
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.provider.Settings
import android.net.Uri
import android.os.Bundle
import android.util.DisplayMetrics
import android.util.Log
import android.view.ViewGroup
import android.app.Activity
import android.provider.MediaStore
import android.webkit.GeolocationPermissions
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.core.location.LocationManagerCompat
import com.google.android.gms.location.CurrentLocationRequest
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import org.json.JSONObject
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import com.google.android.gms.ads.AdListener
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds

class MainActivity : AppCompatActivity() {

    private lateinit var webView: WebView
    private lateinit var bannerContainer: FrameLayout
    private var bannerAd: AdView? = null
    private var bannerRetryCount = 0
    private var filePathCallback: ValueCallback<Array<Uri>>? = null
    private var cameraPhotoUri: Uri? = null
    private var pendingGeoOrigin: String? = null
    private var pendingGeoCallback: GeolocationPermissions.Callback? = null

    private val pendingNativeLocationIds = mutableListOf<String>()
    private var locationPermissionInFlight = false

    private val locationPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { grants ->
            locationPermissionInFlight = false
            val granted = grants.values.any { it }
            getSharedPreferences("chr_prefs", MODE_PRIVATE).edit().putBoolean("loc_asked", true).apply()
            val blocked = !granted && !shouldShowRequestPermissionRationale(Manifest.permission.ACCESS_FINE_LOCATION)
            val origin = pendingGeoOrigin
            val callback = pendingGeoCallback
            pendingGeoOrigin = null
            pendingGeoCallback = null
            if (origin != null && callback != null) {
                callback.invoke(origin, granted, false)
            }
            val ids = pendingNativeLocationIds.toList()
            pendingNativeLocationIds.clear()
            ids.forEach { id ->
                when {
                    granted -> fetchNativeLocation(id)
                    blocked -> {
                        openAppSettings()
                        deliverNativeLocation(id, null, "permission_settings")
                    }
                    else -> deliverNativeLocation(id, null, "permission")
                }
            }
        }

    private val fileChooserLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            val callback = filePathCallback ?: return@registerForActivityResult
            filePathCallback = null
            var uris: Array<Uri>? = null
            if (result.resultCode == Activity.RESULT_OK) {
                val data = result.data
                val clip = data?.clipData
                uris = when {
                    clip != null && clip.itemCount > 0 ->
                        Array(clip.itemCount) { clip.getItemAt(it).uri }
                    data?.data != null -> arrayOf(data.data!!)
                    cameraPhotoUri != null -> arrayOf(cameraPhotoUri!!)
                    else -> null
                }
            }
            cameraPhotoUri = null
            // The WebView requires the callback to be invoked (null = cancelled) or later picks stop working.
            callback.onReceiveValue(uris)
        }

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, true)
        setContentView(R.layout.activity_main)

        webView = findViewById(R.id.webView)
        bannerContainer = findViewById(R.id.bannerContainer)

        val spacer = findViewById<android.view.View>(R.id.bannerBottomSpacer)
        ViewCompat.setOnApplyWindowInsetsListener(spacer) { view, insets ->
            val navBottom = insets.getInsets(
                WindowInsetsCompat.Type.navigationBars() or WindowInsetsCompat.Type.displayCutout()
            ).bottom
            val density = resources.displayMetrics.density
            // Banner sits right above the system navigation bar, never under it.
            val extraPad = (2 * density).toInt()
            view.layoutParams = view.layoutParams.apply {
                height = navBottom + extraPad
            }
            view.requestLayout()
            insets
        }
        ViewCompat.requestApplyInsets(spacer)

        // Hide the banner while the keyboard is open so it doesn't sit on top of the form.
        val rootView = window.decorView
        val divider = findViewById<android.view.View>(R.id.bannerDivider)
        var keyboardShown = false
        rootView.viewTreeObserver.addOnGlobalLayoutListener {
            val imeVisible = ViewCompat.getRootWindowInsets(rootView)
                ?.isVisible(WindowInsetsCompat.Type.ime()) == true
            if (imeVisible != keyboardShown) {
                keyboardShown = imeVisible
                val vis = if (imeVisible) android.view.View.GONE else android.view.View.VISIBLE
                bannerContainer.visibility = vis
                divider.visibility = vis
                spacer.visibility = vis
            }
        }

        webView.settings.javaScriptEnabled = true
        webView.settings.domStorageEnabled = true
        webView.settings.mediaPlaybackRequiresUserGesture = false
        webView.settings.setGeolocationEnabled(true)
        // Keep bridge for older web builds; interstitial is disabled.
        webView.addJavascriptInterface(AdBridge(this), "Android")

        webView.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                val url = request.url.toString()
                if (shouldOpenExternally(url)) {
                    startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                    return true
                }
                return false
            }
        }

        webView.webChromeClient = object : WebChromeClient() {
            override fun onGeolocationPermissionsShowPrompt(
                origin: String,
                callback: GeolocationPermissions.Callback
            ) {
                if (hasLocationPermission()) {
                    callback.invoke(origin, true, false)
                    return
                }
                pendingGeoCallback?.invoke(pendingGeoOrigin ?: origin, false, false)
                pendingGeoOrigin = origin
                pendingGeoCallback = callback
                launchLocationPermission()
            }

            override fun onShowFileChooser(
                view: WebView,
                callback: ValueCallback<Array<Uri>>,
                params: FileChooserParams
            ): Boolean {
                filePathCallback?.onReceiveValue(null)
                filePathCallback = callback
                return try {
                    fileChooserLauncher.launch(buildChooserIntent(params))
                    true
                } catch (e: Exception) {
                    Log.e(TAG, "File chooser failed", e)
                    filePathCallback = null
                    callback.onReceiveValue(null)
                    false
                }
            }
        }

        MobileAds.initialize(this) {
            runOnUiThread {
                setupAndLoadBanner()
            }
        }
        webView.loadUrl(AdConfig.START_URL)
    }

    private fun bannerWidthDp(): Int {
        val display = windowManager.defaultDisplay
        val outMetrics = DisplayMetrics()
        display.getMetrics(outMetrics)
        val widthPixels = outMetrics.widthPixels.toFloat()
        val density = outMetrics.density
        return (widthPixels / density).toInt().coerceAtLeast(320)
    }

    private fun setupAndLoadBanner() {
        bannerContainer.removeAllViews()
        bannerAd?.destroy()

        val adView = AdView(this)
        adView.adUnitId = AdConfig.BANNER_UNIT_ID
        adView.setAdSize(
            AdSize.getCurrentOrientationAnchoredAdaptiveBannerAdSize(this, bannerWidthDp())
        )
        adView.layoutParams = FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        )
        adView.adListener = object : AdListener() {
            override fun onAdLoaded() {
                bannerRetryCount = 0
                Log.i(TAG, "Banner loaded")
            }

            override fun onAdFailedToLoad(error: LoadAdError) {
                Log.e(TAG, "Banner failed: ${error.code} ${error.message}")
                if (bannerRetryCount < 5) {
                    bannerRetryCount += 1
                    adView.postDelayed({
                        adView.loadAd(AdRequest.Builder().build())
                    }, 8_000L * bannerRetryCount)
                }
            }
        }

        bannerContainer.addView(adView)
        bannerAd = adView
        adView.loadAd(AdRequest.Builder().build())
    }

    private fun launchLocationPermission() {
        if (locationPermissionInFlight) return
        locationPermissionInFlight = true
        locationPermissionLauncher.launch(
            arrayOf(
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION
            )
        )
    }

    private fun openAppSettings() {
        try {
            startActivity(
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null))
            )
        } catch (e: Exception) {
            Log.e(TAG, "Cannot open app settings", e)
        }
    }

    fun requestNativeLocation(requestId: String) {
        val asked = getSharedPreferences("chr_prefs", MODE_PRIVATE).getBoolean("loc_asked", false)
        if (hasLocationPermission()) {
            fetchNativeLocation(requestId)
        } else if (asked && !shouldShowRequestPermissionRationale(Manifest.permission.ACCESS_FINE_LOCATION)) {
            // Permission was denied permanently: Android will not show the dialog again.
            openAppSettings()
            deliverNativeLocation(requestId, null, "permission_settings")
        } else {
            pendingNativeLocationIds.add(requestId)
            launchLocationPermission()
        }
    }

    @SuppressLint("MissingPermission")
    private fun fetchNativeLocation(requestId: String) {
        val manager = getSystemService(LOCATION_SERVICE) as LocationManager
        if (!LocationManagerCompat.isLocationEnabled(manager)) {
            deliverNativeLocation(requestId, null, "disabled")
            try {
                startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
            } catch (e: Exception) {
                Log.e(TAG, "Cannot open location settings", e)
            }
            return
        }

        val client = LocationServices.getFusedLocationProviderClient(this)
        val request = CurrentLocationRequest.Builder()
            .setPriority(Priority.PRIORITY_HIGH_ACCURACY)
            .setMaxUpdateAgeMillis(2 * 60 * 1000L)
            .setDurationMillis(20_000L)
            .build()

        val fallbackToLast = {
            client.lastLocation
                .addOnSuccessListener { last ->
                    deliverNativeLocation(requestId, last, if (last == null) "unavailable" else null)
                }
                .addOnFailureListener { deliverNativeLocation(requestId, null, "unavailable") }
        }

        client.getCurrentLocation(request, null)
            .addOnSuccessListener { location ->
                if (location != null) deliverNativeLocation(requestId, location, null) else fallbackToLast()
            }
            .addOnFailureListener { e ->
                Log.e(TAG, "Fused location failed", e)
                fallbackToLast()
            }
    }

    private fun deliverNativeLocation(requestId: String, location: Location?, error: String?) {
        val id = JSONObject.quote(requestId)
        val js = if (location != null) {
            "window.__chrNativeLocation && window.__chrNativeLocation($id, ${location.latitude}, ${location.longitude}, ${location.accuracy}, null)"
        } else {
            "window.__chrNativeLocation && window.__chrNativeLocation($id, null, null, null, ${JSONObject.quote(error ?: "unavailable")})"
        }
        webView.evaluateJavascript(js, null)
    }

    private fun hasLocationPermission(): Boolean {
        return ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED
    }

    private fun buildChooserIntent(params: WebChromeClient.FileChooserParams): Intent {
        val accept = params.acceptTypes.filter { it.isNotBlank() }
        val mime = accept.firstOrNull() ?: "*/*"
        val galleryIntent = Intent(Intent.ACTION_GET_CONTENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = mime
            if (params.mode == WebChromeClient.FileChooserParams.MODE_OPEN_MULTIPLE) {
                putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
            }
        }

        val extras = mutableListOf<Intent>()
        if (mime.startsWith("image/") || mime == "*/*") {
            createCameraIntent()?.let { extras.add(it) }
        }

        return Intent.createChooser(galleryIntent, null).apply {
            if (extras.isNotEmpty()) {
                putExtra(Intent.EXTRA_INITIAL_INTENTS, extras.toTypedArray())
            }
        }
    }

    private fun createCameraIntent(): Intent? {
        return try {
            val dir = java.io.File(cacheDir, "camera").apply { mkdirs() }
            val photo = java.io.File.createTempFile("photo_", ".jpg", dir)
            val uri = FileProvider.getUriForFile(this, "$packageName.fileprovider", photo)
            cameraPhotoUri = uri
            Intent(MediaStore.ACTION_IMAGE_CAPTURE).apply {
                putExtra(MediaStore.EXTRA_OUTPUT, uri)
                addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION or Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Camera intent failed", e)
            cameraPhotoUri = null
            null
        }
    }

    private fun shouldOpenExternally(url: String): Boolean {
        val lower = url.lowercase()
        if (lower.startsWith("tel:") || lower.startsWith("mailto:") ||
            lower.startsWith("sms:") || lower.startsWith("whatsapp:") ||
            lower.startsWith("geo:") || lower.startsWith("https://wa.me/") ||
            lower.startsWith("https://api.whatsapp.com/")
        ) {
            return true
        }
        return false
    }

    @Suppress("DEPRECATION")
    override fun onBackPressed() {
        if (webView.canGoBack()) {
            webView.goBack()
        } else {
            super.onBackPressed()
        }
    }

    override fun onPause() {
        bannerAd?.pause()
        super.onPause()
    }

    override fun onResume() {
        super.onResume()
        bannerAd?.resume()
    }

    override fun onDestroy() {
        bannerAd?.destroy()
        bannerAd = null
        super.onDestroy()
    }

    companion object {
        private const val TAG = "CHRJobsAds"
    }
}
