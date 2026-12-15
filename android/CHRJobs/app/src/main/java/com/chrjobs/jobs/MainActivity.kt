package com.chrjobs.jobs

import android.annotation.SuppressLint
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.util.DisplayMetrics
import android.util.Log
import android.view.ViewGroup
import android.webkit.GeolocationPermissions
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import com.google.android.gms.ads.AdListener
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback

class MainActivity : AppCompatActivity() {

    private lateinit var webView: WebView
    private lateinit var bannerContainer: FrameLayout
    private var bannerAd: AdView? = null
    private var interstitialAd: InterstitialAd? = null
    private var tabSwitchCount = 0
    private var bannerRetryCount = 0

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
            val minExtra = (72 * density).toInt()
            val extraPad = (20 * density).toInt()
            view.layoutParams = view.layoutParams.apply {
                height = maxOf(minExtra, navBottom + extraPad)
            }
            view.requestLayout()
            insets
        }
        ViewCompat.requestApplyInsets(spacer)

        webView.settings.javaScriptEnabled = true
        webView.settings.domStorageEnabled = true
        webView.settings.mediaPlaybackRequiresUserGesture = false
        webView.settings.setGeolocationEnabled(true)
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
                callback.invoke(origin, true, false)
            }
        }

        MobileAds.initialize(this) {
            runOnUiThread {
                setupAndLoadBanner()
                loadInterstitial()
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

    fun onTabSwitchFromWeb() {
        tabSwitchCount += 1
        if (tabSwitchCount % AdConfig.INTERSTITIAL_EVERY_N_TABS != 0) return
        showInterstitialIfReady()
    }

    private fun showInterstitialIfReady() {
        interstitialAd?.show(this) ?: loadInterstitial()
    }

    private fun loadInterstitial() {
        InterstitialAd.load(
            this,
            AdConfig.INTERSTITIAL_UNIT_ID,
            AdRequest.Builder().build(),
            object : InterstitialAdLoadCallback() {
                override fun onAdLoaded(ad: InterstitialAd) {
                    interstitialAd = ad
                    ad.fullScreenContentCallback = object :
                        com.google.android.gms.ads.FullScreenContentCallback() {
                        override fun onAdDismissedFullScreenContent() {
                            interstitialAd = null
                            loadInterstitial()
                        }

                        override fun onAdFailedToShowFullScreenContent(
                            error: com.google.android.gms.ads.AdError
                        ) {
                            interstitialAd = null
                            loadInterstitial()
                        }
                    }
                }

                override fun onAdFailedToLoad(error: LoadAdError) {
                    Log.e(TAG, "Interstitial failed: ${error.code} ${error.message}")
                    interstitialAd = null
                }
            }
        )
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
