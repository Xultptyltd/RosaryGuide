import Foundation


/// Raw values are stored and synced (firestore.rules allows "black", "white", "blue") and name
/// the artwork, so they never change. Since 1.589 (5) Marian blue is the primary icon and black
/// is an alternate; before that black was the primary. Listed in Settings in this order.
enum AppIconOption: String, CaseIterable, Identifiable, Codable {
    case blue
    case black
    case white

    var id: String { rawValue }

    var title: String {
        switch self {
        case .black: "Black"
        case .white: "White"
        case .blue: "Blue"
        }
    }

    /// `nil` restores the primary (Marian blue) icon.
    var alternateIconName: String? {
        switch self {
        case .blue: nil
        case .black: "AppIconBlack"
        case .white: "AppIconWhite"
        }
    }

    var previewImageName: String {
        switch self {
        case .black: "IconPreviewBlack"
        case .white: "IconPreviewWhite"
        case .blue: "IconPreviewBlue"
        }
    }

    static func from(alternateIconName name: String?) -> AppIconOption {
        switch name {
        case "AppIconBlack": .black
        case "AppIconWhite": .white
        // "AppIconBlue" is the blue alternate from before blue became the primary. It stays in
        // the bundle (same artwork) so a device that picked it keeps its icon with no alert.
        default: .blue
        }
    }
}


