package com.chrjobs.jobs

import android.webkit.JavascriptInterface

/** Kept for web compatibility. Full-screen interstitials are disabled (banner only). */
class AdBridge(private val activity: MainActivity) {
    @JavascriptInterface
    fun showInterstitial() {
        // No-op: only bottom banner ads are shown.
    }

    @JavascriptInterface
    fun requestLocation(requestId: String) {
        activity.runOnUiThread { activity.requestNativeLocation(requestId) }
    }
}
