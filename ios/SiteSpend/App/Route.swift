import Foundation

/// Typed navigation destinations, so pushes are checked by the compiler instead of matched on strings.
enum Route: Hashable {
    case project(ProjectSummary)
}
