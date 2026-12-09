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
                VStack(spacing: 0) {
                    // Lift banner clearly above home indicator / bottom edge
                    Color.clear.frame(height: 4)

                    Rectangle()
                        .fill(Color.black.opacity(0.08))
                        .frame(height: 1)

                    BannerAdView(banner: banner)
                        .frame(maxWidth: .infinity)
                        .frame(height: max(adManager.bannerHeight, 50))
                        .background(Color(.systemBackground))

                    // Extra bottom space so ad is not clipped / faint behind home bar
                    Color.clear.frame(height: 34)
                }
                .frame(maxWidth: .infinity)
                .background(Color(.systemBackground))
            }
        }
        .background(Color.white)
        .onAppear {
            // Retry once if banner was missed at launch
            if adManager.bannerView == nil {
                DispatchQueue.main.asyncAfter(deadline: .now() + 0.8) {
                    adManager.loadBanner()
                }
            }
        }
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
