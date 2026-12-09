package com.chrjobs.jobs

import android.webkit.JavascriptInterface

class AdBridge(private val activity: MainActivity) {
    @JavascriptInterface
    fun showInterstitial() {
        activity.runOnUiThread {
            activity.onTabSwitchFromWeb()
        }
    }
}
