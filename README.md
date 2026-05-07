# spring-boot-mcp-server-demo

```bash
npx skills add jabrena/cursor-rules-java --list
npx skills add jabrena/cursor-rules-java --all --agent cursor
```

## Run locally with Docker Compose

From the repository root:

```bash
docker compose build --no-cache && docker compose up
```

This starts:

- **Keycloak** (admin console `http://localhost:8090`, bootstrap user `admin` / `admin`) with an imported **`demo`** realm and confidential client **`spring-mcp-client`** (secret `spring-mcp-client-secret`).
- **MCP server** on `http://localhost:8080` with MCP at `http://localhost:8080/mcp`.

Demo user (realm **demo**): **`demo` / `demo`**.

### Browser sign-in (OAuth2 authorization code)

Open **`http://localhost:8080/oauth`** (or `/` and follow the link). You are redirected to Keycloak; after login you have a session for the Spring app. MCP clients such as editors still call `/mcp` with a **Bearer access token** (see below); they do not automatically reuse that browser session.

### Obtain an access token for API/MCP calls

Password grant (development only):

```bash
TOKEN=$(
  curl -sS -X POST "http://localhost:8090/realms/demo/protocol/openid-connect/token" \
    -H "Content-Type: application/x-www-form-urlencoded" \
    --data-urlencode "grant_type=password" \
    --data-urlencode "client_id=spring-mcp-client" \
    --data-urlencode "client_secret=spring-mcp-client-secret" \
    --data-urlencode "username=demo" \
    --data-urlencode "password=demo" \
  | sed -n 's/.*"access_token":"\([^"]*\)".*/\1/p'
)
echo "TOKEN acquired (length ${#TOKEN})"
```

Sanity check MCP with JWT:

```bash
# 1) Initialize MCP session and capture Mcp-Session-Id
SESSION_ID=$(
  curl -sS -D - -o /dev/null -X POST "http://localhost:8080/mcp" \
    -H "Content-Type: application/json" \
    -H "Accept: application/json, text/event-stream" \
    -H "Authorization: Bearer ${TOKEN}" \
    --data '{"jsonrpc":"2.0","id":1,"method":"initialize","params":{"protocolVersion":"2025-06-18","capabilities":{},"clientInfo":{"name":"curl","version":"1.0"}}}' \
  | tr -d '\r' \
  | awk -F': ' '/^Mcp-Session-Id:/{print $2}'
)
echo "SESSION_ID=$SESSION_ID"

# 2) List tools
curl -i -X POST "http://localhost:8080/mcp" \
  -H "Content-Type: application/json" \
  -H "Accept: application/json, text/event-stream" \
  -H "Authorization: Bearer ${TOKEN}" \
  -H "Mcp-Session-Id: $SESSION_ID" \
  --data '{"jsonrpc":"2.0","id":2,"method":"tools/list","params":{}}'

# 3) Call a tool (example: getCurrentWeather)
curl -i -X POST "http://localhost:8080/mcp" \
  -H "Content-Type: application/json" \
  -H "Accept: application/json, text/event-stream" \
  -H "Authorization: Bearer ${TOKEN}" \
  -H "Mcp-Session-Id: $SESSION_ID" \
  --data '{"jsonrpc":"2.0","id":3,"method":"tools/call","params":{"name":"getCurrentWeather","arguments":{"city":"Madrid"}}}'
```

To stop:

```bash
docker compose down
```

### Running the app on the host (Keycloak still in Docker)

Use default properties (`application.properties`): issuer `http://localhost:8090/realms/demo`. Start Keycloak with `docker compose up keycloak`, then run the app from `mcp-server` with `./mvnw spring-boot:run` (no `docker` Spring profile).

## Configure Cursor MCP

### OAuth (recommended for Cursor HTTP MCP)

[MCP authorization](https://modelcontextprotocol.io/specification/2025-06-18/basic/authorization) expects the **resource server** (this Spring app) to:

1. Answer unauthenticated `/mcp` calls with **401** and a `WWW-Authenticate` header that points to **OAuth protected resource metadata** ([RFC 9728](https://datatracker.ietf.org/doc/html/rfc9728)).
2. Host that metadata at **`/.well-known/oauth-protected-resource`** so the client can discover Keycloak and open the login/consent page.

This project implements both. After `docker compose up`, verify discovery:

```bash
curl -sS http://localhost:8080/.well-known/oauth-protected-resource | jq .
```

Then confirm **`POST /mcp` returns 401** (not **302**) and exposes `WWW-Authenticate`:

```bash
curl -sS -i -X POST http://localhost:8080/mcp \
  -H 'Content-Type: application/json' \
  -H 'Accept: application/json, text/event-stream' \
  -d '{"jsonrpc":"2.0","id":1,"method":"initialize","params":{"protocolVersion":"2025-06-18","capabilities":{},"clientInfo":{"name":"curl","version":"1"}}}' \
  | head -n 25
```

If you see **302** to `/oauth2/authorization/...`, MCP clients cannot start OAuth discovery and Cursor will log connection failures without opening a browser. This project uses a **dedicated security filter chain for `/mcp`** so unauthenticated MCP calls always get **401** + metadata.

In `.cursor/mcp.json`, a minimal HTTP entry is enough for Cursor to drive OAuth—**no manual Bearer header** if your Cursor build supports MCP OAuth:

```json
{
  "mcpServers": {
    "local-weather-mcp": {
      "type": "http",
      "url": "http://localhost:8080/mcp"
    }
  }
}
```

To avoid `Not connected` when local containers are not running, prefer the auto-start command entry:

```json
{
  "mcpServers": {
    "local-weather-mcp": {
      "command": "bash",
      "args": ["mcp-server/scripts/start-local-weather-mcp.sh"]
    }
  }
}
```

This script starts `keycloak` and `mcp-server` with Docker Compose, waits for the MCP OAuth metadata endpoint, and then bridges Cursor to the HTTP MCP URL via `mcp-remote`.

Use the **same host and port** as `app.oauth.mcp-resource-uri` in `application.properties` (default `http://localhost:8080/mcp`). If you change advertised URLs, set `app.oauth.mcp-resource-uri`, `app.oauth.protected-resource-metadata-url`, and `app.oauth.authorization-servers[0]` accordingly.

**Keycloak:** Cursor typically needs either **dynamic client registration** enabled on the realm, or a **public client** whose redirect URIs match what Cursor uses for localhost callbacks. If OAuth still fails after metadata works, configure those in the Keycloak admin console.

### MCP works but no login prompt

1. **Fix `.cursor/mcp.json`**: the server entry must live **inside** `"mcpServers": { ... }`. If it sits at the root next to `mcpServers`, Cursor may not attach OAuth to that URL the way you expect.
2. **Cached OAuth**: Cursor may already have stored tokens for this MCP URL—connections succeed without showing the browser again. Disconnect the MCP server in Cursor settings (or clear OAuth / stored credentials for that server), then reconnect.
3. **Confirm the server requires auth**: `curl -sS -o /dev/null -w '%{http_code}\n' -X POST http://localhost:8080/mcp -H 'Content-Type: application/json' -d '{"jsonrpc":"2.0","id":1,"method":"initialize","params":{"protocolVersion":"2025-06-18","capabilities":{},"clientInfo":{"name":"t","version":"1"}}}'` should print **`401`**. If you see **`200`**, you are not hitting this secured app (wrong port, old container image, or security profile disabled).

### Static Bearer token (fallback)

If your Cursor version does not complete MCP OAuth, pass a token explicitly:

```json
{
  "mcpServers": {
    "local-weather-mcp": {
      "type": "http",
      "url": "http://localhost:8080/mcp",
      "headers": {
        "Authorization": "Bearer YOUR_ACCESS_TOKEN_HERE"
      }
    }
  }
}
```

If you already have other MCP servers in `.cursor/mcp.json`, merge only the `local-weather-mcp` block inside `mcpServers`.

## Build

From `mcp-server`:

```bash
./mvnw clean verify
```
