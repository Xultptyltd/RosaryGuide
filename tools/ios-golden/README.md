# iOS logic oracle

Compiles the iOS app's non-UI logic (copied from `ios-src` at 37056a8, with SwiftUI/Firebase stubbed)
on Linux and writes the golden tables Android is tested against.

```sh
export PATH=/path/to/swift-6.0.3-RELEASE/usr/bin:$PATH
swift build --product Golden
TZ=Australia/Perth .build/debug/Golden /tmp/golden
cp /tmp/golden/*.tsv ../../core/data/src/test/resources/ios-golden/
```

`IosGoldenParityTest` (core/data) compares Android output to these tables. Re-copy the Swift sources
when iOS logic changes, regenerate, and fix any Android mismatch. See docs/parity-v2/logic-parity.md.
