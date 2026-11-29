public struct Color: Equatable, Hashable { public let name: String; public init(_ name: String) { self.name = name } }
public enum ColorScheme: Equatable, Hashable { case light, dark }
