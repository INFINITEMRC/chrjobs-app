package com.chrjobs.jobs

import android.annotation.SuppressLint
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.webkit.GeolocationPermissions
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.appcompat.app.AppCompatActivity
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback

class MainActivity : AppCompatActivity() {

    private lateinit var webView: WebView
    private lateinit var bannerAd: AdView
    private var interstitialAd: InterstitialAd? = null
    private var tabSwitchCount = 0

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        MobileAds.initialize(this) {}
        webView = findViewById(R.id.webView)
        bannerAd = findViewById(R.id.bannerAd)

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

        bannerAd.loadAd(AdRequest.Builder().build())
        loadInterstitial()
        webView.loadUrl(AdConfig.START_URL)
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

    override fun onBackPressed() {
        if (webView.canGoBack()) {
            webView.goBack()
        } else {
            super.onBackPressed()
        }
    }

    override fun onPause() {
        bannerAd.pause()
        super.onPause()
    }

    override fun onResume() {
        super.onResume()
        bannerAd.resume()
    }

    override fun onDestroy() {
        bannerAd.destroy()
        super.onDestroy()
    }
}
