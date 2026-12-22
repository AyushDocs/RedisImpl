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
- **Asynchronous Master–Slave Replication**
- **Append-Only File (AOF) Persistence**
- **Redis-compatible RDB snapshots** for strings, lists, hashes, and sorted sets

RDB save/load supports Redis RDB versions 5–11 for strings, lists, hashes, and
sorted sets. Unsupported object encodings, databases other than DB 0, and
stream data are rejected rather than silently discarded. On startup, the newer
of a non-empty AOF and `dump.rdb` is used; `DATA_DIR` defaults to `./data`. The
master also sends its current supported RDB snapshot during full replication
sync.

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
    EL --> CH[RequestHandlerChain<br/>Auth → RateLimit → Logging → Validation → Execution]
    CH --> R[CommandRegistry<br/>discovers @Command handlers]
    R --> F[Master / Slave / Subscriber / Replication / AOF<br/>request factories]
    F --> CMD[Command request objects]
    CMD --> ST[InMemoryStorage<br/>strings · lists · hashes · zsets · streams + expiry]
    CMD -->|writes| AOF[AOF append]
    CMD -->|writes| HA[MasterReplicationHandler]
    HA -->|PSYNC + RDB snapshot, then stream| REPL[Replica]
    REPL -->|replicated apply| ST2[Replica storage]
    SV[Periodic sweep in EventLoop] --> ST
    SD[Shutdown hook] --> RDB[RDB save on SIGTERM]
    ST -.->|startup: newer of AOF / dump.rdb| MASTER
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
every data type, enforced lazily on access and by a periodic sweep in the
event loop.

## Limitations

- DB 0 only (`SELECT` rejects other indexes); `KEYS` is an O(n) scan (no `SCAN`).
- RDB: versions 5–11, strings/lists/hashes/sorted sets only — stream data and
  non-string-type expiries are not preserved in snapshots; other encodings are
  rejected loudly instead of being silently dropped.
- No pattern pub/sub (`PSUBSCRIBE`), no stream consumer groups, no Lua, no ACL/TLS:
  `AUTH` is a single shared plaintext password for trusted networks only.
- Single-threaded event loop: one slow/blocking operation stalls all clients,
  and there is no eviction/`maxmemory` policy.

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

