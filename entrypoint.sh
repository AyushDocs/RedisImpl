#!/bin/sh
set -e

# Default values (can be overridden by Docker ENV).
# REDIS_PASSWORD and DATA_DIR are read from the environment by the server
# itself; they are inherited by `exec java` below. Defaults are exported
# here so the paths are explicit.
ROLE=${REDIS_ROLE:-master}
PORT=${REDIS_PORT:-6379}
MASTER_HOST=${REDIS_MASTER_HOST:-none}
MASTER_PORT=${REDIS_MASTER_PORT:-6379}
export DATA_DIR=${DATA_DIR:-/data}

if [ -n "$REDIS_PASSWORD" ]; then
  echo "AUTH enabled (REDIS_PASSWORD is set)"
fi

# Build Java command according to role
if [ "$ROLE" = "slave" ] || [ "$ROLE" = "replica" ]; then
  echo "Starting SLAVE node on port $PORT (master: $MASTER_HOST:$MASTER_PORT)"
  exec java -jar app.jar \
      --port "$PORT" \
      --replicaof "$MASTER_HOST $MASTER_PORT"

else
  echo "Starting MASTER node on port $PORT"
  exec java -jar app.jar \
      --port "$PORT"
fi
