/*
 * Local OIDC test client for the embedded GroundOps SSO provider.
 *
 * It uses the existing "groundops" client and redirect URI:
 *   http://localhost:5173/callback
 *
 * The client secret is read from backend/.env, so no secret is stored in this
 * file. Run with Node 18+:
 *
 *   node tools/sso-test-client/server.js
 *
 * Then open http://localhost:5173
 */
const http = require("http");
const crypto = require("crypto");
const fs = require("fs");
const path = require("path");

const ROOT = path.resolve(__dirname, "..", "..");
const ENV_FILE = path.join(ROOT, "backend", ".env");

function readEnvFile(file) {
    const values = {};
    if (!fs.existsSync(file)) {
        return values;
    }
    for (const rawLine of fs.readFileSync(file, "utf8").split(/\r?\n/)) {
        const line = rawLine.trim();
        if (!line || line.startsWith("#")) {
            continue;
        }
        const separator = line.indexOf("=");
        if (separator < 1) {
            continue;
        }
        const key = line.slice(0, separator).trim();
        let value = line.slice(separator + 1).trim();
        if (value.length >= 2 && value.startsWith('"') && value.endsWith('"')) {
            value = value.slice(1, -1);
        }
        values[key] = value;
    }
    return values;
}

const fileEnv = readEnvFile(ENV_FILE);
const ISSUER = (process.env.SSO_ISSUER || fileEnv.SSO_ISSUER || "http://localhost:8080")
    .replace(/\/+$/, "");
const CLIENT_ID = process.env.SSO_CLIENT_ID || fileEnv.SSO_GROUNDOPS_CLIENT_ID || "groundops";
const CLIENT_SECRET = process.env.SSO_CLIENT_SECRET || fileEnv.SSO_GROUNDOPS_CLIENT_SECRET || "";
const PORT = Number(process.env.PORT || 5173);
const REDIRECT_URI = process.env.SSO_REDIRECT_URI || `http://localhost:${PORT}/callback`;
const SCOPES = "openid profile email offline_access";

if (!CLIENT_SECRET) {
    console.error("Missing SSO_GROUNDOPS_CLIENT_SECRET in backend/.env (or SSO_CLIENT_SECRET).");
    process.exit(1);
}

const pending = new Map();

function base64url(buffer) {
    return Buffer.from(buffer).toString("base64url");
}

function sha256(value) {
    return crypto.createHash("sha256").update(value).digest();
}

function decodeJwtPayload(token) {
    try {
        return JSON.parse(Buffer.from(token.split(".")[1], "base64url").toString("utf8"));
    } catch {
        return null;
    }
}

function escapeHtml(value) {
    return String(value)
        .replaceAll("&", "&amp;")
        .replaceAll("<", "&lt;")
        .replaceAll(">", "&gt;")
        .replaceAll('"', "&quot;");
}

function page(title, body) {
    return `<!doctype html>
<html lang="en">
<head>
  <meta charset="utf-8">
  <meta name="viewport" content="width=device-width, initial-scale=1">
  <title>${escapeHtml(title)}</title>
  <style>
    body { font: 15px/1.5 system-ui, sans-serif; max-width: 920px; margin: 40px auto; padding: 0 20px; color: #17202a; }
    a, button { color: #0b5cad; }
    .card { border: 1px solid #d8dee4; border-radius: 10px; padding: 20px; margin: 18px 0; }
    .muted { color: #5c6773; }
    pre { background: #f4f6f8; padding: 14px; border-radius: 8px; overflow: auto; white-space: pre-wrap; }
    code { background: #f4f6f8; padding: 2px 5px; border-radius: 4px; }
    .error { border-color: #d1242f; background: #fff5f5; }
    details { margin-top: 12px; }
  </style>
</head>
<body>
${body}
</body>
</html>`;
}

function send(res, status, body, contentType = "text/html; charset=utf-8") {
    res.writeHead(status, {
        "Content-Type": contentType,
        "Cache-Control": "no-store",
        "X-Content-Type-Options": "nosniff",
    });
    res.end(body);
}

function loginPage() {
    const state = base64url(crypto.randomBytes(24));
    const verifier = base64url(crypto.randomBytes(48));
    const challenge = base64url(sha256(verifier));
    pending.set(state, { verifier, createdAt: Date.now() });

    const authUrl = new URL(`${ISSUER}/oauth2/authorize`);
    authUrl.searchParams.set("response_type", "code");
    authUrl.searchParams.set("client_id", CLIENT_ID);
    authUrl.searchParams.set("redirect_uri", REDIRECT_URI);
    authUrl.searchParams.set("scope", SCOPES);
    authUrl.searchParams.set("state", state);
    authUrl.searchParams.set("code_challenge", challenge);
    authUrl.searchParams.set("code_challenge_method", "S256");

    return page("GroundOps SSO test client", `
      <h1>GroundOps SSO test client</h1>
      <div class="card">
        <p>This performs the real OIDC Authorization Code + PKCE flow against the embedded SSO provider.</p>
        <p class="muted">Issuer: <code>${escapeHtml(ISSUER)}</code><br>
        Client: <code>${escapeHtml(CLIENT_ID)}</code><br>
        Redirect: <code>${escapeHtml(REDIRECT_URI)}</code></p>
        <p><a href="${escapeHtml(authUrl.toString())}" style="font-size: 18px;">Sign in with GroundOps SSO</a></p>
      </div>
      <div class="card">
        <strong>Quick checks</strong>
        <p><a href="${escapeHtml(ISSUER)}/.well-known/openid-configuration">Discovery document</a> ·
           <a href="${escapeHtml(ISSUER)}/oauth2/jwks">JWKS</a> ·
           <a href="${escapeHtml(ISSUER)}/login">SSO login page</a></p>
      </div>
    `);
}

async function callback(req, res, url) {
    const error = url.searchParams.get("error");
    if (error) {
        return send(res, 400, page("SSO error", `
          <h1>SSO returned an error</h1>
          <div class="card error"><pre>${escapeHtml(url.search)}</pre></div>
          <p><a href="/">Try again</a></p>
        `));
    }

    const state = url.searchParams.get("state") || "";
    const code = url.searchParams.get("code") || "";
    const entry = pending.get(state);
    pending.delete(state);

    if (!code || !entry) {
        return send(res, 400, page("Invalid callback", `
          <h1>Invalid callback</h1>
          <div class="card error"><p>The state or authorization code is missing or expired.</p></div>
          <p><a href="/">Try again</a></p>
        `));
    }

    const tokenBody = new URLSearchParams({
        grant_type: "authorization_code",
        code,
        redirect_uri: REDIRECT_URI,
        client_id: CLIENT_ID,
        client_secret: CLIENT_SECRET,
        code_verifier: entry.verifier,
    });

    const tokenResponse = await fetch(`${ISSUER}/oauth2/token`, {
        method: "POST",
        headers: { "Content-Type": "application/x-www-form-urlencoded" },
        body: tokenBody,
    });
    const tokenText = await tokenResponse.text();
    let tokens;
    try {
        tokens = JSON.parse(tokenText);
    } catch {
        tokens = { raw: tokenText };
    }

    if (!tokenResponse.ok || !tokens.access_token) {
        return send(res, 502, page("Token exchange failed", `
          <h1>Token exchange failed</h1>
          <div class="card error"><pre>${escapeHtml(JSON.stringify(tokens, null, 2))}</pre></div>
          <p><a href="/">Try again</a></p>
        `));
    }

    const userInfoResponse = await fetch(`${ISSUER}/userinfo`, {
        headers: { Authorization: `Bearer ${tokens.access_token}` },
    });
    const userInfoText = await userInfoResponse.text();
    let userInfo;
    try {
        userInfo = JSON.parse(userInfoText);
    } catch {
        userInfo = { raw: userInfoText };
    }

    const idClaims = tokens.id_token ? decodeJwtPayload(tokens.id_token) : null;
    const logoutUrl = new URL(`${ISSUER}/connect/logout`);
    if (tokens.id_token) {
        logoutUrl.searchParams.set("id_token_hint", tokens.id_token);
    }
    logoutUrl.searchParams.set("post_logout_redirect_uri", `http://localhost:${PORT}/`);

    return send(res, 200, page("SSO test result", `
      <h1>SSO test result</h1>
      <div class="card">
        <p><strong>Token exchange succeeded.</strong></p>
        <p class="muted">Token type: <code>${escapeHtml(tokens.token_type || "")}</code> ·
        Expires in: <code>${escapeHtml(tokens.expires_in || "")}</code> ·
        Refresh token: <code>${tokens.refresh_token ? "received" : "not issued"}</code></p>
      </div>
      <div class="card">
        <h2>UserInfo</h2>
        <pre>${escapeHtml(JSON.stringify(userInfo, null, 2))}</pre>
      </div>
      <div class="card">
        <h2>ID token claims</h2>
        <pre>${escapeHtml(JSON.stringify(idClaims, null, 2))}</pre>
      </div>
      <div class="card">
        <details>
          <summary>Show raw tokens (local testing only)</summary>
          <h3>Access token</h3>
          <pre>${escapeHtml(tokens.access_token)}</pre>
          <h3>ID token</h3>
          <pre>${escapeHtml(tokens.id_token || "")}</pre>
          <h3>Refresh token</h3>
          <pre>${escapeHtml(tokens.refresh_token || "")}</pre>
        </details>
      </div>
      <p><a href="/">Run another test</a> · <a href="${escapeHtml(logoutUrl.toString())}">Sign out of SSO</a></p>
    `));
}

const server = http.createServer(async (req, res) => {
    try {
        const url = new URL(req.url, `http://localhost:${PORT}`);
        if (url.pathname === "/callback") {
            return await callback(req, res, url);
        }
        if (url.pathname === "/favicon.ico") {
            res.writeHead(204);
            return res.end();
        }
        return send(res, 200, loginPage());
    } catch (error) {
        console.error(error);
        return send(res, 500, page("Test client error", `
          <h1>Test client error</h1>
          <div class="card error"><pre>${escapeHtml(error.stack || error.message)}</pre></div>
        `));
    }
});

server.listen(PORT, () => {
    console.log(`SSO test client: http://localhost:${PORT}`);
    console.log(`Issuer: ${ISSUER}`);
    console.log(`Client: ${CLIENT_ID}`);
    console.log(`Redirect: ${REDIRECT_URI}`);
});
