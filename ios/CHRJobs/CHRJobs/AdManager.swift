import Foundation
import GoogleMobileAds
import UIKit

@MainActor
final class AdManager: NSObject, ObservableObject {
    @Published var bannerView: BannerView?
    @Published var bannerHeight: CGFloat = 50
    @Published private(set) var interstitialReady = false

    private var interstitialAd: InterstitialAd?
    private var pageLoadCount = 0

    func loadBanner() {
        let width = bannerWidth()
        guard width >= 32 else { return }

        let adSize = currentOrientationAnchoredAdaptiveBanner(width: width)
        let banner = BannerView(adSize: adSize)
        banner.adUnitID = AdConfig.bannerUnitID
        banner.rootViewController = topViewController()
        banner.delegate = self
        banner.load(Request())

        bannerHeight = max(adSize.size.height, 50)
        bannerView = banner
    }

    private func bannerWidth() -> CGFloat {
        let scenes = UIApplication.shared.connectedScenes.compactMap { $0 as? UIWindowScene }
        if let scene = scenes.first {
            let windowWidth = scene.windows.first(where: \.isKeyWindow)?.bounds.width
                ?? scene.coordinateSpace.bounds.width
            if windowWidth >= 32 { return windowWidth - 20 }
        }
        return max(UIScreen.main.bounds.width - 20, 32)
    }

    func loadInterstitial() {
        InterstitialAd.load(
            with: AdConfig.interstitialUnitID,
            request: Request()
        ) { [weak self] ad, error in
            Task { @MainActor in
                guard let self else { return }
                if let error {
                    print("Interstitial failed to load: \(error.localizedDescription)")
                    self.interstitialAd = nil
                    self.interstitialReady = false
                    return
                }
                self.interstitialAd = ad
                self.interstitialReady = ad != nil
                ad?.fullScreenContentDelegate = self
            }
        }
    }

    func onPageFinished() {
        pageLoadCount += 1
        guard pageLoadCount % AdConfig.interstitialEveryNPages == 0 else { return }
        showInterstitialIfReady()
    }

    private func showInterstitialIfReady() {
        guard let interstitialAd,
              let root = topViewController() else { return }
        interstitialAd.present(from: root)
    }

    private func topViewController() -> UIViewController? {
        let scenes = UIApplication.shared.connectedScenes
            .compactMap { $0 as? UIWindowScene }
        let window = scenes
            .flatMap { $0.windows }
            .first { $0.isKeyWindow }
        var top = window?.rootViewController
        while let presented = top?.presentedViewController {
            top = presented
        }
        return top
    }
}

extension AdManager: BannerViewDelegate {
    nonisolated func bannerViewDidReceiveAd(_ bannerView: BannerView) {
        Task { @MainActor in
            let h = bannerView.adSize.size.height
            self.bannerHeight = h > 0 ? h : 50
            // Re-publish so SwiftUI refreshes the banner slot
            self.bannerView = bannerView
            print("Banner ad loaded, height=\(self.bannerHeight)")
        }
    }

    nonisolated func bannerView(_ bannerView: BannerView, didFailToReceiveAdWithError error: Error) {
        Task { @MainActor in
            print("Banner failed: \(error.localizedDescription)")
        }
    }
}

extension AdManager: FullScreenContentDelegate {
    nonisolated func adDidDismissFullScreenContent(_ ad: FullScreenPresentingAd) {
        Task { @MainActor in
            interstitialAd = nil
            interstitialReady = false
            loadInterstitial()
        }
    }

    nonisolated func ad(
        _ ad: FullScreenPresentingAd,
        didFailToPresentFullScreenContentWithError error: Error
    ) {
        Task { @MainActor in
            interstitialAd = nil
            interstitialReady = false
            loadInterstitial()
        }
    }
}
