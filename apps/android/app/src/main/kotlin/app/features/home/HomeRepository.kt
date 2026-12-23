package app.features.home

/** Home stores nothing. The generated effect is a dummy, so the implementation is a no-op. */
class NoOpHomeRepository : HomeRepository {
    override suspend fun none() {}
}
