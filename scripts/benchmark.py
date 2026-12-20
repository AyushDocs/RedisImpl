#!/usr/bin/env python3
import argparse
import concurrent.futures
import os
import socket
import statistics
import threading
import time


def encode(*parts):
    chunks = [f"*{len(parts)}\r\n".encode()]
    for part in parts:
        value = str(part).encode()
        chunks.extend((f"${len(value)}\r\n".encode(), value, b"\r\n"))
    return b"".join(chunks)


def read_reply(stream):
    line = stream.readline()
    if not line:
        raise RuntimeError("server closed the connection")
    if line.startswith(b"$"):
        size = int(line[1:-2])
        if size < 0:
            return None
        value = stream.read(size)
        if len(value) != size or stream.read(2) != b"\r\n":
            raise RuntimeError("incomplete bulk reply")
        return value
    return line


def connect_clients(args, round_number):
    clients = []
    try:
        for client_id in range(args.clients):
            connection = socket.create_connection(
                (args.host, args.port), timeout=args.timeout
            )
            connection.setsockopt(socket.IPPROTO_TCP, socket.TCP_NODELAY, 1)
            stream = connection.makefile("rb")
            clients.append((connection, stream, round_number, client_id))
            if args.password:
                connection.sendall(encode("AUTH", args.password))
                reply = read_reply(stream)
                if reply != b"+OK\r\n":
                    raise RuntimeError(f"AUTH failed: {reply!r}")
    except Exception:
        for connection, stream, *_ in clients:
            stream.close()
            connection.close()
        raise
    return clients


def run_round(args, mode, round_number):
    clients = connect_clients(args, round_number)
    barrier = threading.Barrier(args.clients + 1)

    def worker(connection, stream, client_id):
        samples = {}

        def execute(command, expected):
            started = time.perf_counter_ns()
            connection.sendall(command)
            reply = read_reply(stream)
            elapsed_ms = (time.perf_counter_ns() - started) / 1_000_000
            if isinstance(reply, bytes) and reply.startswith(b"-"):
                raise RuntimeError(f"{mode} rejected: {reply!r}")
            if reply != expected:
                raise RuntimeError(f"unexpected reply: {reply!r}")
            return elapsed_ms

        key = f"bench:resume:{time.time_ns()}:{round_number}:{client_id}"
        value = f"value-{client_id}"
        barrier.wait()

        if mode == "PING":
            samples["PING"] = [
                execute(encode("PING"), b"+PONG\r\n")
                for _ in range(args.requests_per_client)
            ]
        else:
            set_count = args.requests_per_client // 2
            get_count = args.requests_per_client - set_count
            samples["SET"] = [
                execute(encode("SET", key, value), b"+OK\r\n")
                for _ in range(set_count)
            ]
            samples["GET"] = [
                execute(encode("GET", key), value.encode())
                for _ in range(get_count)
            ]
            connection.sendall(encode("DEL", key))
            read_reply(stream)

        return samples

    try:
        with concurrent.futures.ThreadPoolExecutor(
            max_workers=args.clients
        ) as executor:
            futures = [
                executor.submit(worker, connection, stream, client_id)
                for connection, stream, _, client_id in clients
            ]
            started = time.perf_counter()
            barrier.wait()
            results = [future.result() for future in futures]
            elapsed = time.perf_counter() - started
    finally:
        for connection, stream, *_ in clients:
            stream.close()
            connection.close()

    samples = {}
    for result in results:
        for command, command_samples in result.items():
            samples.setdefault(command, []).extend(command_samples)
    operation_count = sum(len(values) for values in samples.values())
    return operation_count / elapsed, samples


def percentile(values, percentile):
    ordered = sorted(values)
    index = round((len(ordered) - 1) * percentile / 100)
    return ordered[index]


def report(name, rounds):
    rates = [rate for rate, _ in rounds]
    samples = {}
    for _, round_samples in rounds:
        for command, command_samples in round_samples.items():
            samples.setdefault(command, []).extend(command_samples)

    all_samples = [sample for values in samples.values() for sample in values]
    print(
        f"{name}: median throughput {statistics.median(rates):.0f} ops/s "
        f"(rounds: {', '.join(f'{rate:.0f}' for rate in rates)})"
    )
    print(
        "  combined RTT: "
        f"p50 {percentile(all_samples, 50):.3f} ms, "
        f"p95 {percentile(all_samples, 95):.3f} ms, "
        f"p99 {percentile(all_samples, 99):.3f} ms"
    )
    for command, values in sorted(samples.items()):
        print(
            f"  {command} RTT: "
            f"p50 {percentile(values, 50):.3f} ms, "
            f"p95 {percentile(values, 95):.3f} ms, "
            f"p99 {percentile(values, 99):.3f} ms"
        )


def main():
    parser = argparse.ArgumentParser(
        description="Measure local RESP PING and SET/GET throughput and RTT."
    )
    parser.add_argument("--host", default="127.0.0.1")
    parser.add_argument("--port", type=int, default=6379)
    parser.add_argument("--clients", type=int, default=16)
    parser.add_argument("--requests-per-client", type=int, default=80)
    parser.add_argument("--rounds", type=int, default=3)
    parser.add_argument("--timeout", type=float, default=5)
    args = parser.parse_args()
    args.password = os.environ.get("REDIS_PASSWORD", "")

    if args.clients < 1:
        parser.error("--clients must be positive")
    if not 2 <= args.requests_per_client <= 98:
        parser.error("--requests-per-client must be between 2 and 98")
    if args.rounds < 1:
        parser.error("--rounds must be positive")

    print(
        f"Target: {args.host}:{args.port}; clients: {args.clients}; "
        f"requests/client/round: {args.requests_per_client}; rounds: {args.rounds}"
    )
    print(
        "Each connection stays below the server's 100-requests/second limit. "
        "Connection setup is excluded; RTT is client-side loopback round-trip."
    )
    try:
        ping_rounds = [
            run_round(args, "PING", round_number)
            for round_number in range(args.rounds)
        ]
        mixed_rounds = [
            run_round(args, "SET+GET", round_number)
            for round_number in range(args.rounds)
        ]
    except (OSError, RuntimeError) as error:
        raise SystemExit(f"Benchmark failed: {error}") from error

    report("PING", ping_rounds)
    report("SET+GET", mixed_rounds)
    print(
        "SET+GET writes then deletes temporary keys; AOF may retain the "
        "benchmark commands."
    )


if __name__ == "__main__":
    main()
