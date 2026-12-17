import Foundation
import GoogleMobileAds
import UIKit

@MainActor
final class AdManager: NSObject, ObservableObject {
    @Published var bannerView: BannerView?
    @Published var bannerHeight: CGFloat = 50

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
