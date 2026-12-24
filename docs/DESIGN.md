# Design notes

> Moved from README.md. These are implementation notes and lessons from
> building RedisImpl; the [README](../README.md) describes behavior, this
> file records *why* the code is shaped the way it is.

## Design notes & learning fixes

Small design improvements and correctness fixes made while building the server:

- **Commands are values, not constants.** `requests.model.Command` has no
  hard-coded list of commands; instances come from `Command.of(...)` and
  supported commands are determined by discovered `@Command` handlers.
- **Lombok `@Data` for value objects.** `Command` uses `@Data` for
  getters/`equals`/`hashCode`, with a custom `toString()` so command names render
  as `SET`, `GET`, etc.
- **Typed storage types.** `Storage.typeOf` returns `ValueType`
  (`STRING`, `LIST`, `HASH`, `ZSET`, `STREAM`, `NONE`); `wireName()` supplies
  the lowercase name for Redis `TYPE` responses instead of magic strings.
- **Client state as an enum, not state classes.** The first attempt used a
  State pattern where every state implemented every action and threw
  `UnsupportedOperationException` for invalid ones. Since the states are just
  four mutually exclusive modes with simple transitions, `ClientState` is now an
  enum and `Client` owns guarded transition methods that return `boolean`.
  Invalid transitions (for example nested `MULTI` or `SUBSCRIBE` during a
  transaction) return protocol errors instead of throwing exceptions that could
  escape command execution.
- **`TTL` vs `PTTL`.** Both share one handler: `PTTL` returns exact remaining
  milliseconds, while `TTL` rounds to nearest seconds with
  `(remaining + 500) / 1000`. Missing keys return `-2`, keys with no expiry
  return `-1`, and replies use 64-bit integers to avoid overflow on long TTLs.
- **Command execution serialization.** Normal commands run on the single event
  loop, but blocking-op threads, replication, and the expiry sweep also touch
  storage and clients. A shared `CommandExecutor` lock serializes request
  execution, blocking callbacks, close/pub-sub disconnects, replicated request
  apply, RDB restore, and expiry sweeps. Locking each `doExecute()` on a fresh
  request instance would not coordinate concurrent commands, and atomics alone
  would not make multi-step operations (`INCR`, `BLPOP`, `SET NX`) atomic.
- **Segregated storage interfaces.** `StreamStorage` and `SortedSetStorage` are
  separate interfaces instead of one combined interface with `UnsupportedOperationException`
  stubs in each implementation; `Storage` extends both.
- **Supporting shared-state fixes.** `RepositoryManager` uses a `static final`
  lazy proxy, replicas are tracked in a concurrent set, and AOF append/periodic
  flush operations are synchronized around the shared buffer.

