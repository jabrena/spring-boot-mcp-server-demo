#!/usr/bin/env bash
set -euo pipefail

REPO_ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)"
MCP_URL="${MCP_URL:-http://localhost:8080/mcp}"
HEALTH_URL="${MCP_HEALTH_URL:-http://localhost:8080/.well-known/oauth-protected-resource}"
WAIT_SECONDS="${MCP_STARTUP_TIMEOUT_SECONDS:-120}"

cd "${REPO_ROOT}"

docker compose up -d keycloak mcp-server >/dev/null

deadline=$((SECONDS + WAIT_SECONDS))
until curl -fsS "${HEALTH_URL}" >/dev/null; do
  if (( SECONDS >= deadline )); then
    echo "Timed out waiting for MCP endpoint at ${HEALTH_URL}" >&2
    exit 1
  fi
  sleep 2
done

exec npx -y mcp-remote "${MCP_URL}"
