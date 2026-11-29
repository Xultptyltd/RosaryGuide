// swift-tools-version:5.10
import PackageDescription
let package = Package(
  name: "IOSLogicHarness",
  targets: [
    .target(name: "SwiftUI"),
    .target(name: "FirebaseFirestore"),
    .target(name: "RosaryGuide", dependencies: ["SwiftUI", "FirebaseFirestore"], swiftSettings: [.unsafeFlags(["-enable-testing"])]),
    .executableTarget(name: "Golden", dependencies: ["RosaryGuide", "SwiftUI"]),
    .testTarget(name: "RosaryGuideTests", dependencies: ["RosaryGuide", "SwiftUI"]),
  ]
)
