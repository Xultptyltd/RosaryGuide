import Foundation
public struct Timestamp: Equatable { public let date: Date; public init(date: Date) { self.date = date }; public func dateValue() -> Date { date } }
public protocol ListenerRegistration: AnyObject { func remove() }
public final class FieldValue { public static func serverTimestamp() -> FieldValue { FieldValue() }; public static func delete() -> FieldValue { FieldValue() } }
