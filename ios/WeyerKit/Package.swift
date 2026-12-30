// swift-tools-version:5.9
import PackageDescription

/// WeyerKit: alles ohne Oberfläche (Adressen, Meldungen, Termine, Seitenaufbereitung, Kartendaten).
/// Läuft auch unter Linux – die Logiktests brauchen keinen Mac.
let package = Package(
    name: "WeyerKit",
    platforms: [.iOS(.v17), .macOS(.v14)],
    products: [.library(name: "WeyerKit", targets: ["WeyerKit"])],
    dependencies: [
        // HTML lesen und bereinigen (Gegenstück zu jsoup in der Android-App)
        .package(url: "https://github.com/scinfu/SwiftSoup.git", "2.7.0"..<"2.8.0"),
    ],
    targets: [
        .target(name: "WeyerKit", dependencies: ["SwiftSoup"]),
        .testTarget(name: "WeyerKitTests", dependencies: ["WeyerKit"]),
    ]
)
