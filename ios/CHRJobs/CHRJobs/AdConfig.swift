import Foundation

/// AdMob configuration for the iOS app.
enum AdConfig {
    /// AdMob App ID — must match Info.plist GADApplicationIdentifier
    static let applicationID = "ca-app-pub-8380240397159714~6144077100"

    /// CHR Banner
    static let bannerUnitID = "ca-app-pub-8380240397159714/6517638318"

    static let startURL = URL(string: "https://chrsd-ca487.web.app/?v=20261217a")!

    static let allowedHost = "chrsd-ca487.web.app"
}