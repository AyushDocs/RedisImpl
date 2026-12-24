# RedisImpl

![CI](https://github.com/AyushDocs/RedisImpl/actions/workflows/ci.yml/badge.svg)

A Redis-compatible in-memory server written in Java from scratch: a
single-threaded NIO event loop, RESP parsing, AOF and RDB persistence, and
master-replica replication. Built to learn how Redis works underneath.

```bash
docker compose up -d --build
redis-cli -p 6379 SET user:1 Alice     # OK
sleep 1                                # replication is asynchronous
redis-cli -p 6380 GET user:1           # "Alice" (from the replica)
```

## What was hard

- **TCP framing.** Per-client frame buffers reassemble fragmented and
  pipelined RESP commands, with size and length caps so a bad client can't
  crash the server. Tested at every split point.
- **Replication handover.** The snapshot, replica registration and stream
  start happen under one lock, and propagation tasks capture their replica
  set at submission time, so no write is lost or double-applied. Tested with
  continuous `INCR` during sync.
- **Recovery.** AOF-first startup, with AOF commands stored as raw RESP so
  values containing spaces round-trip and a truncated final command is
  detected. A corrupt file fails loudly (exit code 1) instead of silently
  falling back to older data.
- **Extensibility.** Commands register themselves by annotation. No central
  switch statement to edit.

## Status

| Works | Known gaps |
| --- | --- |
| Strings, lists, hashes, sorted sets, streams, geo | No sets, no `SCAN`, DB 0 only |
| AOF + RDB persistence (RDB files cross-checked against real Redis, see below) | No AOF rewrite/compaction — the file grows without bound and startup replays all of it |
| Full-resync replication with atomic snapshot-to-stream handover | No partial resync; `PSYNC` snapshot blocks the event loop |
| Pub/sub, transactions, key expiry | No `WATCH`, no pattern pub/sub, no TLS; no `OP_WRITE` queue |
| | Stream RDB encoding is custom (not interoperable with real Redis); no `SAVE`/`BGSAVE` — RDB snapshots are written only on shutdown and on `PSYNC` |

Details of every gap are in [Runtime behavior and limitations](#runtime-behavior-and-limitations) below.

## Getting Started

Prerequisites: Java 21 or newer and Maven (or Docker). The build targets
Java 21; development and benchmarking used OpenJDK 25.

### Option A: Docker Compose (30-second demo)
```bash
git clone https://github.com/AyushDocs/RedisImpl.git
cd RedisImpl

docker compose up -d --build
redis-cli -p 6379 PING          # PONG
redis-cli -p 6379 SET user:1 Alice
redis-cli -p 6379 GET user:1    # Alice
sleep 1                         # replication is asynchronous; the replica may lag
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

### Configuration notes

- When `REDIS_PASSWORD` is set, clients must `AUTH <password>` before other
  commands (the same password is used by master and replica). Unset/empty
  disables authentication. Passwords are compared without early exit, but the
  protocol is plaintext — trusted networks only.
- An optional per-connection fixed-window rate limit exists but is **disabled
  by default**; set `REDIS_RATE_LIMIT_MAX_REQUESTS` to a positive integer to
  cap requests per connection per second.
- Pub/sub is transient: messages go only to clients subscribed at publish
  time (exact channel name, no pattern matching) and are not retained.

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

Design notes and implementation lessons are in [docs/DESIGN.md](docs/DESIGN.md).

## Supported commands

| Group | Commands |
| --- | --- |
| Connection | `AUTH` `CLIENT` (stub) `HELLO` `SELECT` (DB 0 only) `QUIT` `PING` `ECHO` `COMMAND` `INFO` |
| Keys | `DEL` `EXISTS` `KEYS` `TYPE` `FLUSHALL` `FLUSHDB` `TTL` `PTTL` `EXPIRE` `PEXPIRE` `PERSIST` |
| Strings | `SET` (PX/EX/NX/XX/GET/KEEPTTL) `GET` `MGET` `MSET` `INCR` `INCRBY` `DECRBY` `APPEND` `STRLEN` |
| Lists | `LPUSH` `RPUSH` `LPOP` `RPOP` `LRANGE` `LLEN` `BLPOP` |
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
  an RDB snapshot; the replica always requests `PSYNC ? -1`.
- There is no replication backlog or partial resync.
- Offsets are not tracked usefully: the reported `master_repl_offset` is never
  advanced and replication ACKs send `0`.
- **No reconnect.** After the initial TCP retry loop, a disconnect during the
  handshake, snapshot transfer, or command stream terminates
  `SlaveReplicationHandler`; the replica does not reconnect or resume.
  Restarting the replica starts a new full sync.
- On the master, a replica whose socket errors during propagation is removed
  and its connection closed.
- **No snapshot write buffer.** The snapshot is taken and RDB-encoded
  synchronously on the single event-loop thread while the command-execution
  lock is held. There is no fork, copy-on-write, or background snapshot.
- Writes cannot execute while the snapshot is being encoded, so none are
  committed concurrently.
- Writes committed afterwards are propagated through
  `MasterReplicationHandler`'s shared single-thread executor.
- There is no per-replica or shared replication buffer/backlog.
- **Atomic snapshot-to-stream handover.** `PSYNC` holds the command-execution
  lock across snapshot creation, the RDB write, and replica registration, so
  no write can commit between the snapshot and registration.
- `MasterReplicationHandler.propagateRequests` also snapshots the target
  replica set at submission time (`List.copyOf(...)`), so a propagation task
  queued before `PSYNC` can never observe the newly registered replica and
  re-send a pre-snapshot write after the RDB.
- This prevents double-applying non-idempotent commands (for example `INCR`).
- Covered by a test that fires continuous `INCR`s during full resync, 20
  iterations, and asserts the replica counter equals the master's.
- **RDB transfer path.** The replica reads the RDB bulk string
  (`$<len>\r\n<bytes>`, with no trailing CRLF) in `receiveRdbFile` by reading
  exactly `<len>` bytes into a dedicated buffer across as many reads as
  needed; it does not go through `RespDeserializer.parseBulkString` (which
  expects a trailing CRLF).
- The replication command stream after the snapshot uses the same per-client
  growable, compacting frame buffer as the event loop, so fragmented/pipelined
  replication commands are handled.

### Event loop and clients

- The event loop is a single-threaded Java NIO selector.
- Each client has a `ByteBuffer` (initially 4 KB) attached to its selection key.
- On a readable event the loop reads more bytes and grows the buffer by
  doubling, up to a 64 MiB cap, when full.
- It parses complete RESP commands in a loop and executes each immediately.
- The buffer is compacted to retain an incomplete command.
- Partial frames from TCP fragmentation are buffered and handled.
- Multiple pipelined commands in one read are handled.
- A request that would exceed the 64 MiB frame-buffer cap closes that client.
- A declared bulk length above 32 MiB closes that client.
- A negative length other than `-1` (null bulk string) closes that client.
- An array longer than 1,000,000 elements closes that client.
- Declared bulk lengths are validated against the buffered bytes before the
  payload array is allocated.
- Array parsing uses a small initial `ArrayList` capacity (not the declared
  length), so allocation is never sized by an unvalidated header.
- Malformed input from one client is isolated and does not terminate the server.
- The caps are per connection, so many clients each holding a large buffer can
  still exhaust memory; there is no global per-server frame memory budget.
- When a grown buffer becomes empty after compaction it is replaced with a
  fresh 4 KB buffer.
- Parsing an incomplete command is side-effect free (it only allocates the
  partially built item list, which is discarded).
- A large array is re-parsed from the start on each read, so fragmented very
  large arrays have quadratic re-parsing cost.
- Replies produced while processing one read are accumulated in a per-client
  buffer and written to the socket once at the end of the batch, flushing
  mid-batch whenever the buffer reaches 64 KiB (replication propagation and
  pub/sub writes outside a batch go directly).
- That write loops `SocketChannel.write` until the buffer is fully written, so
  partial writes are not silently truncated for a responsive client.
- There is still no `OP_WRITE` output queue or backpressure: a very slow or
  stuck client can stall the single-threaded loop in that write loop instead
  of having its reply dropped.
- Expensive commands (`KEYS`, large range replies, `PSYNC`
  snapshotting/encoding) likewise stall every client while they run.

### Startup persistence

- **AOF-first:** a non-empty `aof.txt` is replayed; `dump.rdb` is used only if
  the AOF is absent or empty.
- File modification times are not consulted, so writes that exist only in the
  AOF win even when `dump.rdb` has a newer timestamp.
- **What the shutdown RDB is for.** Because startup prefers a non-empty AOF, a
  `dump.rdb` written on shutdown is ignored whenever an AOF is present. It is
  loaded only when the AOF is missing or empty, so its remaining uses are a
  manual/portable backup and seeding a fresh data directory.
- On graceful shutdown the AOF is flushed before the RDB snapshot is saved.
- With the default `EVERY_SEC` policy, writes are buffered for up to one second;
  a hard crash can lose unflushed writes.
- **No AOF rewrite/compaction.** The AOF grows without bound and startup
  replays all of it.
- AOF commands are stored as raw RESP arrays, so values containing spaces
  round-trip correctly.
- If a command is malformed, cannot be applied, or is truncated (a crash
  mid-write), loading throws `IOException` with the command number/byte offset
  and startup fails with exit status 1 instead of silently falling back to
  `dump.rdb`. A corrupt RDB also fails startup.
- Files written by older versions in the legacy space-delimited line format are
  still replayed for compatibility (new writes are always RESP-framed).
- TTL-bearing commands are written to the AOF as absolute deadlines
  (`PEXPIREAT` / `SET ... PXAT`); older relative entries are still replayed.
- **Snapshots happen only on shutdown and on `PSYNC`.** There is no `SAVE` or
  `BGSAVE` command.
- **RDB format scope.** This server writes RDB version 11 using plain
  encodings for strings, lists, hashes and sorted sets (type 5, binary
  scores).
- It reads versions 5–17, including the listpack and quicklist-2 encodings
  modern Redis writes for hashes, sorted sets and lists, and rejects
  unsupported encodings loudly rather than discarding data.
- Streams use a custom payload in this server's own files only — they do not
  interoperate with real Redis stream RDB encodings, and there is no set type.
- Cross-checked both directions against real `redis-server` 8.12.2 in
  December 2026 (this server loaded a Redis dump and Redis loaded this
  server's dump; strings/lists/hashes/zsets and expiries matched). The exact
  `redis-server --version` output is in the [Benchmark](#benchmark) section.
  That check is manual, not part of CI.

### Key expiry

- `EXPIRE`/`PEXPIRE`/`SET` PX/EX store absolute deadlines in milliseconds for
  every data type; `PERSIST` removes them.
- Key accesses purge expired keys lazily before operating.
- The event loop calls `purgeExpiredKeys()` on each iteration (with a 100 ms
  selector timeout when idle) while holding the command-execution lock.
- `TTL` rounds remaining time to nearest seconds with `(remaining + 500) /
  1000`; `PTTL` returns exact milliseconds.
- Missing keys return `-2`, keys with no expiry return `-1`.
- Expired keys are removed before `TYPE`, `EXISTS`, `KEYS`, and data commands
  observe them.
- **AOF:** expiry is logged as an absolute deadline (`PEXPIREAT` for
  `EXPIRE`/`PEXPIRE`, `SET ... PXAT` for `SET` PX/EX), so a restart does not
  restart the TTL clock. Covered by an integration test that records a `PTTL`,
  restarts after a delay, and checks the remaining TTL reflects the original
  deadline.
- **Replication:** expiry is propagated as a relative delay (the original
  `EXPIRE`/`PEXPIRE`/`SET` TTL argument), so a replica's deadline can drift
  from the master's by the replication lag.
- RDB stores absolute expiry timestamps and drops already-expired keys on
  save/load.
- `INCR` and `INCRBY` preserve the remaining TTL.

### Tested client coverage

Integration tests live in `ServerIntegrationTest`
(`src/test/java/integration/ServerIntegrationTest.java`) and use a custom RESP
client, not the real `redis-cli`. The full command/scenario list is in
[docs/TESTING.md](docs/TESTING.md).

| Area | What the tests prove |
| --- | --- |
| Connection & strings | `PING`, `HELLO`, `SELECT 0` (and `SELECT 1` rejected), `SET`/`GET`/`MGET`/`APPEND`/`STRLEN`, `INCR`/`INCRBY`/`DECRBY` including TTL preservation |
| Keys & expiry | `EXISTS`, `KEYS`, `TTL`/`PTTL`/`PEXPIRE`/`PERSIST`, `SET` with `PX`/`NX`/`XX`/`GET` |
| Lists & transactions | `LPUSH`/`LLEN`/`LRANGE`, `MULTI`/`EXEC`, `FLUSHALL` |
| Framing | Fragmented and pipelined requests, requests larger than the initial buffer, one-byte-at-a-time delivery, every split point (also in `RequestParserTest`), oversized/invalid length rejection |
| Pub/sub | `SUBSCRIBE`/`PUBLISH` over real sockets |
| Persistence | Restart recovery, RESP-framed AOF round-tripping values with spaces, legacy AOF replay, absolute-expiry replay across downtime, truncated AOF failing startup |
| Replication | `SET`/`INCRBY` propagation to a replica, >4 KB RDB snapshot transferred across reads, continuous `INCR` during `PSYNC` (20 iterations) with no duplication |

## Benchmark

Measured with `redis-benchmark` (identical command for both servers, same
machine, December 2026). `/tmp` server output was redirected to a file.

Setup — both servers persisted with AOF fsync every second, so the comparison
is like-for-like:

- This implementation: AOF on (every write), `EVERY_SEC` fsync policy (the default).
- Real Redis: `redis-server --appendonly yes --appendfsync everysec --save ''`.

```text
$ redis-server --version
Redis server v=8.12.2 sha=00000000:1 malloc=jemalloc-5.3.0 bits=64 build=45cb64290a692cbf
```

A discarded warm-up run (`-n 100000`) preceded the measured run so the JIT is
warm:

```bash
redis-benchmark -p <port> -t set,get -n 1000000 -c 50 -P 16
```

Medians of three measured runs per server (warm-up discarded before each
mode), same methodology for `-P 16` (pipelined) and `-P 1` (no pipelining):

| Mode | Server | SET (req/s) | GET (req/s) |
| --- | --- | ---: | ---: |
| `-P 16` | This implementation | 172,861 | 466,200 |
| `-P 16` | Real Redis 8.12.2 | 265,816 | 550,964 |
| `-P 1` | This implementation | 51,501 | 64,234 |
| `-P 1` | Real Redis 8.12.2 | 62,676 | 66,041 |

With pipelining that is roughly **65% of Redis's SET throughput and 85% of its
GET throughput**; without pipelining (`-P 1`) both servers converge
(ours ~82% SET / ~97% GET), since throughput is then bound by round-trip
latency rather than per-request work — the batched-write gain above is
mostly a pipelined-mode gain. This implementation is still unoptimized; the
point of the numbers is the comparison, not the absolute values. SET now
trails GET by a wide margin under pipelining, which points at the AOF append
path (only writes touch it); that path has not yet been profiled.

How it got there (measured at each step, same methodology):

1. **Batched writes** (19,016 / 19,253 → 62,956 / 108,366 req/s). A JFR
   profile showed the event-loop thread mostly waiting (`EPoll.wait` was 74%
   of native samples), and `strace` counted 200,571 `write` syscalls for
   200,000 requests — one per reply. Replies are now accumulated per read
   batch and written once (13,066 write syscalls for the same 200,000
   requests).
2. **Validation fast path** (62,610 / 107,956 → 72,328 / 125,707 req/s in
   isolation, +15% / +16%). `validator.validate()` was ~25% of on-CPU
   samples; request types only use field-level `@NotNull`, which is now
   checked directly from a cached per-class plan, with full Bean Validation
   as fallback for any other constraint.
3. **Per-request logging demoted** (→ 159,642 / 411,015 req/s in isolation).
   Once write-batched, the loop became CPU-bound and log-file writes
   dominated native samples; at WARN the same benchmark measured
   122,429 SET / 319,387 GET req/s vs 62,610 / 107,956 at INFO (with
   validation still full), so the three per-request log lines are now DEBUG
   instead of INFO. A `TCP_NODELAY` A/B test showed no measurable change
   (+0.9% / −0.4%) and was not kept.

Local environment: Intel Core i7-10510U @ 1.80 GHz (8 logical CPUs), Linux
7.0.0-44-generic x86_64, OpenJDK 25.0.5.1 (the build targets Java 21; CI runs
on Java 21).
`scripts/benchmark.py` is an older Python client script kept for reference;
it is not comparable to the `redis-benchmark` figures above.
