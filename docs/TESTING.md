# Testing notes

> Moved from README.md. The README's "Tested client coverage" table
> summarizes what the tests prove; this file lists the exercised commands
> and scenarios in full.

- Integration tests live in `ServerIntegrationTest`
  (`src/test/java/integration/ServerIntegrationTest.java`) and use a custom
  RESP client, not the real `redis-cli` (one test sends
  `CLIENT SETINFO lib-name redis-cli` as a protocol stub check). There is no
  automated compatibility suite using the real `redis-cli`; the Docker
  healthcheck only runs `redis-cli ... PING` (expecting `PONG`).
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
  across reads during replication, continuous `INCR` during PSYNC (20
  iterations) asserting no duplication on the replica, RESP-framed AOF
  round-tripping values with spaces across a restart (plus legacy-format
  replay), absolute-expiry AOF replay (a key's `PTTL` keeps counting down
  across downtime instead of resetting, and a key whose `PEXPIREAT` deadline
  is already past does not exist after startup), AOF preferred over a newer
  `dump.rdb`, a truncated RESP AOF failing startup, a publish delivered to a
  fully idle subscriber, and `BLPOP` waking when another client pushes.
  `ClientWriteBatchTest` covers batched-reply flushing at the 64 KiB
  threshold, and `ValidationEquivalenceTest` checks the fast validation
  path's error messages against full Bean Validation for 17 request types
  (plus a non-`@NotNull` fallback case). Unit tests cover parsers (including every split point and listpack
  decoding) and individual command classes. RDB files were additionally
  cross-checked manually against real Redis (see the README's Benchmark
  section for the exact `redis-server --version` output) in both directions;
  compatibility with a real `redis-cli` beyond `PING` is not claimed.
