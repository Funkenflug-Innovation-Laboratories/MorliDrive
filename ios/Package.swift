// swift-tools-version: 5.9
import PackageDescription
let package = Package(name: "SpurfalkeKit", platforms: [.macOS(.v13), .iOS(.v17)],
    targets: [.target(name: "SpurfalkeKit", path: "Core"),
              .testTarget(name: "SpurfalkeTests", dependencies: ["SpurfalkeKit"], path: "Tests")])
