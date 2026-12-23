export interface ConfigureWebLogicOptions {
  environment?: string
  apiBaseUrl?: string | null
  wsUrl?: string | null
  realtimeEnabled?: boolean
  http?: unknown
  storage?: unknown
}

export interface RealtimeEvent {
  kind: string
  id?: string | null
  payload: unknown
}

/** Native logic does not load the shared Rust crate. */
export function configureLiveLogicSdk(_overrides: ConfigureWebLogicOptions = {}): void {}

/** Native logic does not load the shared Rust crate. */
export function configureTestLogicSdk(_overrides: ConfigureWebLogicOptions = {}): void {}

/** Native logic has no shared realtime socket. */
export function startRealtime(): void {}

/** Native logic has no shared realtime socket. */
export function stopRealtime(): void {}

/** Native logic has no shared realtime socket. */
export function setRealtimeAuthToken(_token: string | null): void {}

/** Native logic has no shared realtime socket. */
export function setRealtimeEventsListener(_listener: (() => void) | undefined): void {}

/** Native logic has no shared realtime events. */
export function takeRealtimeEvents(): RealtimeEvent[] {
  return []
}
