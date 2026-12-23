import Foundation

/// Home stores nothing across launches. The generated effect is a dummy unused `none`.
final class LiveHomeRepository: HomeRepository {
    func none() {}
}

/// In-memory no-op, for previews and tests.
final class InMemoryHomeRepository: HomeRepository {
    func none() {}
}
