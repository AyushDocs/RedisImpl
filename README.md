# AyushDocs/RedisImpl

![CI](https://github.com/AyushDocs/RedisImpl/actions/workflows/ci.yml/badge.svg)

A lightweight **Redis re-implementation in Java**, built to understand the internals of Redis such as event loops, data structures, persistence, and replication.

## Overview
This project implements core Redis functionality from scratch, focusing on performance, networking, and system design concepts behind an in-memory data store

## Features
- **Non-blocking Event Loop** with I/O multiplexing  
- **Core Data Structures**
  - Strings
  - Lists
  - Hashes
  - Sorted Sets (ZSets)
  - GeoSpatial data
- **Pub/Sub messaging**
- **Streams**
- **Transactions**
- **Full-resync replication from an RDB snapshot (no partial resync yet), atomic snapshot-to-stream handover**
- **Handles TCP-fragmented and pipelined requests with per-client frame buffers, bounded by size and length caps**
- **Append-Only File (AOF) Persistence**
- **Redis-compatible RDB snapshots** for strings, lists, hashes, sorted sets, and streams

RDB save/load supports Redis RDB versions 5–11 for strings, lists, hashes,
sorted sets, and streams, including expiries on all supported types.
Unsupported object encodings and databases other than DB 0 are rejected rather
than silently discarded. On startup, the master prefers a non-empty `aof.txt`
and falls back to `dump.rdb` only when the AOF is missing or empty; `DATA_DIR`
defaults to `./data`. Full-resync replication from an RDB snapshot (no partial
resync yet) is supported. See [Runtime behavior and
limitations](#runtime-behavior-and-limitations) for the exact guarantees.

When `REDIS_PASSWORD` is set, clients must authenticate with `AUTH <password>`
before issuing other commands. The password is shared by master and replica
processes; replicas use it during the replication handshake. If it is unset or
empty, authentication is disabled. Authentication compares passwords without
early-exit string comparison. The protocol is not encrypted, so use this only
on trusted networks unless transport encryption is provided externally.

The request pipeline can apply a fixed-window rate limit per client
connection, but it is **disabled by default**. Set
`REDIS_RATE_LIMIT_MAX_REQUESTS` to a positive integer to allow at most that
many requests per connection per second; rejected requests receive a RESP
error and the quota resets at the next one-second window.

Pub/sub is transient: messages are delivered only to clients subscribed at
publish time, are not retained, and are routed by exact channel name (no
pattern matching or message filters). Disconnected clients are detached from
all channels.

## Architecture

```mermaid
flowchart LR
    C[redis-cli / any RESP client] --> EL[EventLoop<br/>Java NIO selector, single-threaded]
    EL --> CH[RequestHandlerChain<br/>Logging → RateLimit → Auth → Validation → Execution]
    CH --> R[CommandRegistry<br/>discovers @Command handlers]
    R --> F[Master / Slave / Subscriber / Replication / AOF<br/>request factories]
    F --> CMD[Command request objects]
    CMD --> ST[InMemoryStorage<br/>strings · lists · hashes · zsets · streams + expiry]
    CMD -->|writes| AOF[AOF append]
    CMD -->|writes| HA[MasterReplicationHandler]
    HA -->|PSYNC full RDB snapshot, then stream| REPL[Replica]
    REPL -->|replicated apply| ST2[Replica storage]
    SV[Expiry sweep in EventLoop] --> ST
    SD[Shutdown hook] --> RDB[RDB save on SIGTERM]
    ST -.->|startup: non-empty AOF, else dump.rdb| MASTER
```

### Adding a command

Commands are discovered automatically by annotation, similar to Spring's
`@Service` component scan. To add a handler, create a class under
`requests` that implements `RequestCreator` and annotate it:

```java
@Command(value = "MYCOMMAND", contexts = CommandContext.MASTER)
final class MyCommandService implements RequestCreator {
    @Override
    public Request create(List<String> items) {
        return new MyCommandRequest(items.get(1));
    }
}
```

Component annotations provide shared defaults. Values declared on `@Command`
take precedence; command name and contexts fall back independently to the
nearest `@CommandComponent` (on the handler itself or an enclosing container
class, including meta-annotated stereotypes):

```java
@MasterCommandComponent
final class MasterCommands {
    @Command("SET") // contexts inherited: CommandContext.MASTER
    static final class SetService implements RequestCreator {
        @Override
        public Request create(List<String> items) {
            return new SetMasterRequest(/* ... */);
        }
    }
}
```

No registry or factory map needs to be edited. The scanner supports classes in
exploded class directories and shaded JARs, and fails fast on duplicate
command/context registrations.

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

## Supported commands

| Group | Commands |
| --- | --- |
| Connection | `AUTH` `CLIENT` (stub) `HELLO` `SELECT` (DB 0 only) `QUIT` `PING` `ECHO` `COMMAND` `INFO` |
| Keys | `DEL` `EXISTS` `KEYS` `TYPE` `FLUSHALL` `FLUSHDB` `TTL` `PTTL` `EXPIRE` `PEXPIRE` `PERSIST` |
| Strings | `SET` (PX/EX/NX/XX/GET/KEEPTTL) `GET` `MGET` `MSET` `INCR` `INCRBY` `DECRBY` `APPEND` `STRLEN` |
| Lists | `LPUSH` `RPUSH` `LPOP` `LRANGE` `LLEN` `BLPOP` |
| Hashes | `HSET` `HSETNX` `HGET` `HMGET` `HGETALL` `HKEYS` `HVALS` `HEXISTS` `HLEN` `HDEL` `HINCRBY` |
| Sorted sets | `ZADD` `ZREM` `ZRANK` `ZCARD` `ZSCORE` `ZRANGE` |
| Streams | `XADD` `XRANGE` `XREAD` |
| Geo | `GEOADD` `GEOPOS` `GEODIST` |
| Pub/Sub | `SUBSCRIBE` `UNSUBSCRIBE` `PUBLISH` |
| Transactions | `MULTI` `EXEC` `DISCARD` |
| Replication | `REPLCONF` `PSYNC` |

Expiry (`EXPIRE`/`PEXPIRE`/`TTL`/`PTTL`/`PERSIST`, plus `SET` PX/EX) works for
every data type, enforced lazily on access and by a sweep in the event loop.
See [Key expiry](#key-expiry) below for details.

## Runtime behavior and limitations

### Replication sync

- **Full sync only.** `PSYNC` always answers `+FULLRESYNC <replid> 0` and sends
  an RDB snapshot; the replica always requests `PSYNC ? -1`. There is no
  replication backlog, usable offset tracking (the reported
  `master_repl_offset` is never advanced and replication ACKs send `0`), or
  partial resync. After the initial
  TCP retry loop, a disconnect during the handshake, snapshot transfer, or
  command stream terminates `SlaveReplicationHandler`; the replica does not
  reconnect or resume. Restarting the replica starts a new full sync. On the
  master, a replica whose socket errors during propagation is removed and its
  connection closed.
- **No snapshot write buffer.** The snapshot is taken and RDB-encoded
  synchronously on the single event-loop thread while the command-execution
  lock is held. There is no fork, copy-on-write, or background snapshot.
  Writes cannot execute while the snapshot is being encoded, so none are
  committed concurrently, and writes committed afterwards are propagated
  through `MasterReplicationHandler`'s shared single-thread executor. There is
  no per-replica or shared replication buffer/backlog.
- **Atomic snapshot-to-stream handover.** `PSYNC` holds the command-execution
  lock across snapshot creation, the RDB write, and replica registration, so
  no write can commit between the snapshot and registration.
  `MasterReplicationHandler.propagateRequests` also snapshots the target
  replica set at submission time (`List.copyOf(...)`), so a propagation task
  queued before `PSYNC` can never observe the newly registered replica and
  re-send a pre-snapshot write after the RDB. This prevents double-applying
  non-idempotent commands (for example `INCR`). Covered by a test that fires
  continuous `INCR`s during full resync, 20 iterations, and asserts the
  replica counter equals the master's.
- **RDB transfer path.** The replica reads the RDB bulk string
  (`$<len>\r\n<bytes>`, with no trailing CRLF) in `receiveRdbFile` by reading
  exactly `<len>` bytes into a dedicated buffer across as many reads as
  needed; it does not go through `RespDeserializer.parseBulkString` (which
  expects a trailing CRLF). The replication command stream after the snapshot
  uses the same per-client growable, compacting frame buffer as the event
  loop, so fragmented/pipelined replication commands are handled.

### Event loop and clients

- The event loop is a single-threaded Java NIO selector with a per-client
  `ByteBuffer` (initially 4 KB) attached to the `Client`/selection key. On each
  readable event it reads more bytes, grows the buffer by doubling up to a
  64 MiB cap when full, parses complete RESP commands in a loop, executes each
  immediately, and compacts the buffer to retain an incomplete command.
  Partial frames from TCP fragmentation and multiple pipelined commands in one
  read are buffered and handled correctly.
- A request that would exceed the 64 MiB frame-buffer cap, a declared bulk
  length above 32 MiB, a negative length other than the `-1` null bulk string,
  or an array longer than 1,000,000 elements is rejected by closing that
  client's connection. Declared bulk lengths are validated and checked against
  the currently buffered bytes before allocating the payload array, and array
  parsing uses a small initial `ArrayList` capacity (not the declared length),
  so neither allocation is sized by an unvalidated header. Malformed input
  from one client is isolated and does not terminate the server. The caps are
  per connection, so many clients each holding a large buffer can still
  exhaust memory; there is no global per-server frame memory budget. When a
  grown buffer becomes empty after compaction it is replaced with a fresh
  4 KB buffer. Parsing an incomplete command is side-effect free (it only
  allocates the partially built item list, which is discarded), but a large
  array is re-parsed from the start on each read, so fragmented very large
  arrays have quadratic re-parsing cost.
- Response/propagation writes loop `SocketChannel.write` until the buffer is
  fully written, so partial writes are no longer silently truncated for a
  responsive client. There is still no `OP_WRITE` output queue or
  backpressure: a very slow or stuck client can stall the single-threaded
  loop in that write loop instead of having its reply dropped. Expensive
  commands and synchronous operations (such as `KEYS`, large range replies,
  and `PSYNC` snapshotting/encoding) likewise stall every client.

### Startup persistence

- **AOF-first:** a non-empty `aof.txt` is replayed; `dump.rdb` is used only if
  the AOF is absent or empty. File modification times are not consulted, so
  writes that exist only in the AOF win even when `dump.rdb` has a newer
  timestamp.
- On graceful shutdown the AOF is flushed before the RDB snapshot is saved.
  With the default `EVERY_SEC` policy, writes are buffered for up to one second;
  a hard crash can lose unflushed writes.
- If an AOF line is malformed or cannot be applied, loading throws
  `IOException` with the line number and startup fails with exit status 1
  instead of silently falling back to `dump.rdb`. A corrupt RDB also fails
  startup. There is no truncated-AOF recovery: AOF lines have no
  framing/checksum, so a truncation that still parses as a valid command (for
  example cutting a value token short) cannot be detected.
- AOF lines are space-delimited (`SET key value ...`), so values containing
  spaces are not round-tripped, and TTL-bearing commands are replayed as
  relative delays rather than absolute deadlines.

### Key expiry

- `EXPIRE`/`PEXPIRE`/`SET` PX/EX store absolute deadlines in milliseconds for
  every data type; `PERSIST` removes them. Key accesses purge expired keys
  lazily before operating, and the event loop calls `purgeExpiredKeys()` on
  each iteration (with a 100 ms selector timeout when idle) while holding the
  command-execution lock.
- `TTL` rounds remaining time to nearest seconds with `(remaining + 500) /
  1000`; `PTTL` returns exact milliseconds. Missing keys return `-2`, keys with
  no expiry return `-1`; expired keys are removed before `TYPE`, `EXISTS`,
  `KEYS`, and data commands observe them.
- Expiry is propagated and AOF-logged as a relative delay (the original
  `EXPIRE`/`PEXPIRE` argument), so replay/replication timing can drift from the
  original wall-clock deadline. RDB stores absolute expiry timestamps and drops
  already-expired keys on save/load. `INCR` and `INCRBY` preserve the remaining
  TTL.

### Tested client coverage

- Covered by 13 integration tests using a custom RESP client, not the real
  `redis-cli`. There is no automated compatibility suite using the real
  `redis-cli`. The Docker healthcheck only runs `redis-cli ... PING` (expecting
  `PONG`). `ServerIntegrationTest` uses a small custom RESP client (one test
  sends `CLIENT SETINFO lib-name redis-cli` as a protocol stub check).
- Socket-level integration tests exercise: `PING`, `PING hello`,
  `CLIENT SETINFO`, `HELLO`, `HELLO 3`, `SELECT 0`, rejected `SELECT 1`,
  `SET`/`GET`, `MSET`/`MGET`, `APPEND`, `STRLEN`, `INCR` (non-integer error,
  missing-key creation with no TTL, and TTL preservation), `INCRBY`, `DECRBY`,
  `EXISTS`, `KEYS`, `SET` with `PX`/`NX`/`XX`/`GET`, `PTTL`, `PEXPIRE`,
  `PERSIST`, `LPUSH`, `LLEN`, `TYPE`, `TTL`, `MULTI`/`EXEC`,
  `SUBSCRIBE`/`PUBLISH`, `FLUSHALL`, restart persistence, master/replica
  propagation (`SET` and `INCRBY` on the master, `GET` on the replica), a
  fragmented request larger than the initial buffer, a request sent one byte
  at a time plus an every-split-point loop over a command (also covered at unit
  level for every prefix in `RequestParserTest`), pipelined commands in one
  write, oversized/invalid length rejection, a >4 KB RDB snapshot transferred
  across reads during replication, and continuous `INCR` during PSYNC (20
  iterations) asserting no duplication on the replica. Unit tests cover
  parsers and individual command classes. Compatibility with a real
  `redis-cli` beyond `PING` is not claimed.

## Limitations

- DB 0 only (`SELECT` rejects other indexes); `KEYS` is an O(n) scan (no `SCAN`).
- RDB: versions 5–11, strings/lists/hashes/sorted sets/streams and expiries are
  supported; unsupported encodings and databases other than DB 0 are rejected
  loudly instead of being silently dropped.
- No pattern pub/sub (`PSUBSCRIBE`), no stream consumer groups, no Lua, no ACL/TLS:
  `AUTH` is a single shared plaintext password for trusted networks only.
- Single-threaded event loop: one expensive/blocking operation stalls all
  clients; no eviction/`maxmemory` policy; writes loop until complete but
  there is no `OP_WRITE` response queue/backpressure, and the 64 MiB frame
  cap is per connection with no global memory budget (see above).
- Replication is full-sync only, with no backlog, partial resync, reconnect
  after a failed sync/stream, or non-blocking snapshotting (see above).
- AOF persistence uses a space-delimited line format, relative TTL replay, and
  every-second flushing by default; corrupt/truncated selected persistence
  files fail startup (see above).

## Benchmark

Start the server, then run `python3 scripts/benchmark.py`. It uses a Python 3 RESP
client (not `redis-benchmark`) to measure loopback PING and mixed SET/GET
throughput and client-side RTT. Each connection sends one command and waits for
its reply before sending the next; there is no pipelining. Defaults are 16
concurrent clients, 80 requests per client per round, and 3 rounds per
invocation. That is 3,840 measured commands per workload per invocation.
`REDIS_PASSWORD` is used when set. SET/GET writes and deletes temporary keys,
though AOF may retain the benchmark commands.

Recorded local results from six invocations (18 rounds per workload):

| Workload | Median of six invocation medians | Range of invocation medians |
| --- | ---: | ---: |
| PING | 12,866 ops/s | 9,850–19,002 ops/s |
| SET+GET | 10,565 ops/s | 7,143–16,214 ops/s |

The median of the six reported p95 RTTs was 3.56 ms for PING and 3.82 ms for
SET+GET. The throughput range shows notable run-to-run variation; these are
local measurements, not a comparison with Redis.

Environment: Intel Core i7-10510U @ 1.80 GHz (8 logical CPUs), Linux
7.0.0-44-generic x86_64, OpenJDK 25.0.5.1, and Python 3.12.3. These numbers
predate disabling the default rate limit — re-run locally for current figures.

## Tech Stack
- **Language:** Java  
- **Build Tool:** Maven  
- **Networking:** Java NIO  
- **Containerization:** Docker & Docker Compose  


## Getting Started

Prerequisites: Java 21 and Maven (or Docker).

### Option A: Docker Compose (30-second demo)
```bash
git clone https://github.com/AyushDocs/RedisImpl.git
cd RedisImpl

docker compose up -d --build
redis-cli -p 6379 PING          # PONG
redis-cli -p 6379 SET user:1 Alice
redis-cli -p 6379 GET user:1    # Alice
redis-cli -p 6380 GET user:1    # Alice (replica, after propagation)
docker compose down
```

Run a single master only with `docker build -t redis-clone .` and
`docker run -p 6379:6379 redis-clone`. Set `REDIS_PASSWORD` in the
environment to enable `AUTH`; `DATA_DIR` defaults to `/data` in containers
and `./data` locally.

### Option B: Local jar
```bash
mvn clean package
java -jar target/redis-1.0-SNAPSHOT.jar --port 6379
# replica: java -jar target/redis-1.0-SNAPSHOT.jar --port 6380 --replicaof "127.0.0.1 6379"
```

### Tests
```bash
mvn test   # unit tests + socket-level integration tests (persistence, replication, pub/sub)
```

### Example Usage
```bash
redis-cli -p 6379

SET user:1 Alice
GET user:1
SET session:1 abc EX 60
TTL session:1

LPUSH tasks "build redis clone"
HSET profile name Alice age 24

MULTI
SET a 10
SET b 20
EXEC
```

