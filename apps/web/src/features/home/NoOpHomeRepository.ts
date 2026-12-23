import type { HomeRepository } from '#/features/home/homeViewModel'

/** Home stores nothing. The generated store still names a dummy `none` effect. */
export class NoOpHomeRepository implements HomeRepository {
  async none(): Promise<void> {}
}
