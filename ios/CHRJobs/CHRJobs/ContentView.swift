import SwiftUI
import GoogleMobileAds

struct ContentView: View {
    @EnvironmentObject private var adManager: AdManager

    var body: some View {
        VStack(spacing: 0) {
            WebViewContainer(url: AdConfig.startURL) {
                adManager.onPageFinished()
            }

            if let banner = adManager.bannerView {
                let height = banner.adSize.size.height
                BannerAdView(banner: banner)
                    .frame(maxWidth: .infinity)
                    .frame(height: height > 0 ? height : 50)
                    .background(Color(.systemBackground))
                    .clipShape(RoundedRectangle(cornerRadius: 14, style: .continuous))
                    .shadow(color: Color.black.opacity(0.10), radius: 8, x: 0, y: -2)
                    .padding(.horizontal, 10)
                    .padding(.top, 10)
                    .padding(.bottom, 6)
                    .background(Color(.secondarySystemBackground).opacity(0.55))
            }
        }
        .background(Color.white)
        // Keep banner above the home indicator instead of glued to the screen bottom
        .safeAreaPadding(.bottom, 2)
    }
}

struct BannerAdView: UIViewRepresentable {
    let banner: BannerView

    func makeUIView(context: Context) -> BannerView {
        banner
    }

    func updateUIView(_ uiView: BannerView, context: Context) {}
}

#Preview {
    ContentView()
        .environmentObject(AdManager())
}
