/**
 * Aura AI Wallet — Cloudflare Worker Free Tier Relay (Zero npm dependencies!)
 *
 * Routes:
 *   GET  /health        -> Liveness check (never exposes secrets)
 *   GET  /pay?code=...  -> Decrypts APAY1 ECIES P-256 + AES-256-GCM token, enforces
 *                          strict 120s window + single-use replay protection, creates
 *                          a fresh Dodo Payments Checkout Session, and redirects (302).
 *   POST /webhook/dodo  -> Verifies Standard Webhooks HMAC-SHA256 signature, handles
 *                          `payment.succeeded` (issues 1-device ECDSA license via GitHub
 *                          Actions) and `refund.succeeded` (revokes license).
 *   GET  /success       -> Branded dark return page after payment
 *   GET  /cancel        -> Branded dark cancel page
 *
 * Required Secrets (set via `npx wrangler secret put <NAME>` — NEVER commit!):
 *   - DODO_API_KEY
 *   - DODO_WEBHOOK_SECRET        (starts with `whsec_`)
 *   - PAYMENT_ENC_PRIVATE_PKCS8_B64 (Base64 DER PKCS#8 of aura_payment_enc_private.pem)
 *   - GITHUB_PAT                 (Fine-Grained PAT: Actions Read/Write on VoiceAgentOS only)
 *
 * Optional Vars in wrangler.toml:
 *   - DODO_ENV                   ("live" or "test")
 *   - DODO_PRODUCT_PRO_30D       (Product ID for 1 Month — $5 USD, 1 device)
 *   - DODO_PRODUCT_PRO_1Y        (Product ID for 1 Year  — confirm USD price, 1 device)
 *   - DODO_PRODUCT_LIFETIME      (Product ID for Lifetime — $500 USD, 1 device)
 *   - GITHUB_REPO                ("Atul2041/VoiceAgentOS")
 *   - GITHUB_WORKFLOW_FILE       ("issue-license.yml")
 *
 * Optional KV Binding in wrangler.toml:
 *   - AURA_SESSIONS (for strict one-time QR replay protection & webhook idempotency)
 */

const DEVICE_CODE_RE = /^[A-F0-9]{4}-[A-F0-9]{4}-[A-F0-9]{4}$/;
const SESSION_ID_RE = /^[A-F0-9]{8}$/;
const PLAN_CONFIG = {
  "PRO-30D": { envKey: "DODO_PRODUCT_PRO_30D", days: "30", lifetime: "false", label: "AURA Pro (30 Days • 1 Device)" },
  "PRO-1Y": { envKey: "DODO_PRODUCT_PRO_1Y", days: "365", lifetime: "false", label: "AURA Pro (1 Year • 1 Device)" },
  "LIFETIME": { envKey: "DODO_PRODUCT_LIFETIME", days: "0", lifetime: "true", label: "AURA Lifetime (1 Device)" },
};

const enc = new TextEncoder();
const dec = new TextDecoder();

function b64ToBytes(b64) {
  const bin = atob(b64);
  const out = new Uint8Array(bin.length);
  for (let i = 0; i < bin.length; i++) out[i] = bin.charCodeAt(i);
  return out;
}

function b64UrlToBytes(b64url) {
  const padded = b64url.replace(/-/g, "+").replace(/_/g, "/") + "=".repeat((4 - (b64url.length % 4)) % 4);
  return b64ToBytes(padded);
}

function bytesToB64(bytes) {
  let s = "";
  const arr = bytes instanceof Uint8Array ? bytes : new Uint8Array(bytes);
  for (let i = 0; i < arr.length; i++) s += String.fromCharCode(arr[i]);
  return btoa(s);
}

function timingSafeEqualStr(a, b) {
  if (a.length !== b.length) return false;
  let diff = 0;
  for (let i = 0; i < a.length; i++) diff |= a.charCodeAt(i) ^ b.charCodeAt(i);
  return diff === 0;
}

function htmlPage(title, heading, message, accent = "#F3C66E") {
  return new Response(
    `<!doctype html>
<html lang="en">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1">
<title>${title}</title>
<style>
  body{margin:0;min-height:100vh;display:flex;align-items:center;justify-content:center;background:#070B19;color:#F8FAFC;font-family:system-ui,-apple-system,sans-serif;padding:20px}
  .card{max-width:420px;width:100%;background:#111A36;border:1px solid ${accent}55;border-radius:20px;padding:28px;text-align:center;box-shadow:0 20px 60px #00000080}
  h1{margin:0 0 10px;font-size:22px;color:${accent}}
  p{margin:0;font-size:14px;line-height:1.55;color:#CBD5E1}
  .tag{display:inline-block;margin-top:16px;padding:6px 12px;border-radius:999px;background:${accent}22;color:${accent};font-size:11px;font-weight:700;letter-spacing:.4px}
</style>
</head>
<body><div class="card"><h1>${heading}</h1><p>${message}</p><div class="tag">AURA AI WALLET</div></div></body>
</html>`,
    { headers: { "Content-Type": "text/html; charset=utf-8", "Cache-Control": "no-store" } }
  );
}

/**
 * Decrypts `APAY1.<ephPubSpkiB64u>.<ivB64u>.<cipherAndTagB64u>` using WebCrypto
 * (identical wire format to Android AuraLicenseManager.createEncryptedPaymentCode).
 */
export async function decryptApay1(token, privatePkcs8B64) {
  const parts = String(token || "").trim().split(".");
  if (parts.length !== 4 || parts[0] !== "APAY1") {
    throw new Error("Invalid payment code format");
  }
  const ephPubDer = b64UrlToBytes(parts[1]);
  const iv = b64UrlToBytes(parts[2]);
  const cipherAndTag = b64UrlToBytes(parts[3]);
  if (iv.length !== 12 || cipherAndTag.length < 17) {
    throw new Error("Invalid cipher payload");
  }

  const ownerPriv = await crypto.subtle.importKey(
    "pkcs8",
    b64ToBytes(privatePkcs8B64.trim()),
    { name: "ECDH", namedCurve: "P-256" },
    false,
    ["deriveBits"]
  );
  const ephPub = await crypto.subtle.importKey(
    "spki",
    ephPubDer,
    { name: "ECDH", namedCurve: "P-256" },
    false,
    []
  );
  const sharedBits = new Uint8Array(
    await crypto.subtle.deriveBits({ name: "ECDH", public: ephPub }, ownerPriv, 256)
  );

  const label = enc.encode("AURA-PAY-ENC-v1");
  const kdfInput = new Uint8Array(sharedBits.length + label.length);
  kdfInput.set(sharedBits, 0);
  kdfInput.set(label, sharedBits.length);

  const aesKeyBytes = await crypto.subtle.digest("SHA-256", kdfInput);
  const aesKey = await crypto.subtle.importKey("raw", aesKeyBytes, { name: "AES-GCM" }, false, ["decrypt"]);
  const plainBuf = await crypto.subtle.decrypt(
    { name: "AES-GCM", iv, additionalData: enc.encode("APAY1"), tagLength: 128 },
    aesKey,
    cipherAndTag
  );
  return JSON.parse(dec.decode(plainBuf));
}

/**
 * Verifies Standard Webhooks signature used by Dodo Payments:
 *   signed_content = `${webhook-id}.${webhook-timestamp}.${rawBody}`
 *   key = base64_decode(secret without `whsec_` prefix)
 */
export async function verifyDodoWebhook(rawBody, headers, secret, nowSec = Math.floor(Date.now() / 1000)) {
  const webhookId = headers.get("webhook-id") || "";
  const webhookTs = headers.get("webhook-timestamp") || "";
  const webhookSig = headers.get("webhook-signature") || "";
  if (!webhookId || !webhookTs || !webhookSig || !secret) return false;

  const tsNum = Number(webhookTs);
  if (!Number.isFinite(tsNum) || Math.abs(nowSec - tsNum) > 300) return false;

  const cleanSecret = secret.startsWith("whsec_") ? secret.slice(6) : secret;
  const keyBytes = b64ToBytes(cleanSecret);
  const key = await crypto.subtle.importKey("raw", keyBytes, { name: "HMAC", hash: "SHA-256" }, false, ["sign"]);
  const signedContent = `${webhookId}.${webhookTs}.${rawBody}`;
  const sigBuf = await crypto.subtle.sign("HMAC", key, enc.encode(signedContent));
  const expectedB64 = bytesToB64(new Uint8Array(sigBuf));

  const candidates = webhookSig.trim().split(/\s+/);
  for (const item of candidates) {
    const [ver, sig] = item.split(",", 2);
    if (ver === "v1" && sig && timingSafeEqualStr(sig, expectedB64)) {
      return true;
    }
  }
  return false;
}

function dodoBaseUrl(env) {
  return String(env.DODO_ENV || "test").toLowerCase() === "live"
    ? "https://live.dodopayments.com"
    : "https://test.dodopayments.com";
}

async function triggerLicenseWorkflow(env, { deviceCode, action, planCode }) {
  const cleanDevice = String(deviceCode || "").trim().toUpperCase();
  // Strict single-device enforcement: never allow ALL or MASTER from a payment webhook
  if (!DEVICE_CODE_RE.test(cleanDevice)) {
    throw new Error(`Invalid single-device code: ${cleanDevice}`);
  }
  const plan = PLAN_CONFIG[planCode] || PLAN_CONFIG["PRO-30D"];
  const repo = env.GITHUB_REPO || "Atul2041/VoiceAgentOS";
  const workflow = env.GITHUB_WORKFLOW_FILE || "issue-license.yml";
  const url = `https://api.github.com/repos/${repo}/actions/workflows/${workflow}/dispatches`;

  const resp = await fetch(url, {
    method: "POST",
    headers: {
      Authorization: `Bearer ${env.GITHUB_PAT}`,
      Accept: "application/vnd.github+json",
      "X-GitHub-Api-Version": "2022-11-28",
      "User-Agent": "aura-wallet-relay",
      "Content-Type": "application/json",
    },
    body: JSON.stringify({
      ref: "main",
      inputs: {
        device_code: cleanDevice,
        action: action === "revoke" ? "revoke" : "issue",
        days: action === "revoke" ? "0" : plan.days,
        lifetime: action === "revoke" ? "false" : plan.lifetime,
        plan: planCode || "PRO-30D",
      },
    }),
  });
  if (!resp.ok) {
    const errText = await resp.text();
    throw new Error(`GitHub dispatch failed (${resp.status}): ${errText}`);
  }
}

async function handlePay(request, env, url) {
  const code = url.searchParams.get("code") || "";
  if (!code) {
    return htmlPage("Missing Code", "Invalid Payment Link", "Please open Aura AI Wallet and generate a fresh 120-second QR code.", "#F87171");
  }
  if (!env.PAYMENT_ENC_PRIVATE_PKCS8_B64 || !env.DODO_API_KEY) {
    return htmlPage("Setup Pending", "Wallet Relay Not Configured", "Gateway secrets are not configured on the Cloudflare Worker yet.", "#F59E0B");
  }

  let payload;
  try {
    payload = await decryptApay1(code, env.PAYMENT_ENC_PRIVATE_PKCS8_B64);
  } catch {
    return htmlPage("Invalid Code", "Encrypted Code Invalid", "This payment code could not be verified. Please generate a new QR code inside AURA AI.", "#F87171");
  }

  const nowSec = Math.floor(Date.now() / 1000);
  const deviceCode = String(payload.d || "").trim().toUpperCase();
  const sessionId = String(payload.s || "").trim().toUpperCase();
  const planCode = String(payload.p || "").trim().toUpperCase();
  const iat = Number(payload.iat || 0);
  const exp = Number(payload.exp || 0);

  if (payload.v !== 1 || !DEVICE_CODE_RE.test(deviceCode) || !SESSION_ID_RE.test(sessionId) || !PLAN_CONFIG[planCode]) {
    return htmlPage("Invalid Payload", "Invalid Request", "This payment request does not match a valid single-device AURA plan.", "#F87171");
  }
  // Enforce strict 120-second door (plus reject unreasonable future timestamps)
  if (!Number.isFinite(exp) || !Number.isFinite(iat) || exp - iat > 125 || nowSec > exp || iat > nowSec + 60) {
    return htmlPage(
      "Door Closed",
      "120-Second Door Expired",
      "This one-time QR code has expired. Please return to AURA AI Wallet and tap Request New QR.",
      "#F87171"
    );
  }

  // Strict single-use replay guard via Cloudflare KV (when AURA_SESSIONS is bound)
  if (env.AURA_SESSIONS) {
    const usedKey = `used:${deviceCode}:${sessionId}`;
    const alreadyUsed = await env.AURA_SESSIONS.get(usedKey);
    if (alreadyUsed) {
      return htmlPage(
        "Already Used",
        "QR Code Already Used",
        "Each encrypted QR code works only once. Please generate a brand-new 120s QR inside AURA AI.",
        "#F87171"
      );
    }
    await env.AURA_SESSIONS.put(usedKey, String(nowSec), { expirationTtl: 86400 });
  }

  const plan = PLAN_CONFIG[planCode];
  const productId = env[plan.envKey];
  if (!productId) {
    return htmlPage("Plan Unavailable", "Plan Not Active Yet", `Product ID for ${planCode} is not configured in Dodo Payments yet.`, "#F59E0B");
  }

  const origin = url.origin;
  const dodoResp = await fetch(`${dodoBaseUrl(env)}/checkouts`, {
    method: "POST",
    headers: {
      Authorization: `Bearer ${env.DODO_API_KEY}`,
      "Content-Type": "application/json",
    },
    body: JSON.stringify({
      product_cart: [{ product_id: productId, quantity: 1 }],
      // Note: Dodo enforces a 15-minute minimum on hosted session expiry; our Relay
      // strictly closes the QR entry door at 120 seconds.
      session_expires_in_minutes: 15,
      return_url: `${origin}/success`,
      cancel_url: `${origin}/cancel`,
      customization: { theme: "dark" },
      feature_flags: {
        allow_currency_selection: true,
        redirect_immediately: true,
      },
      metadata: {
        device_code: deviceCode,
        plan_code: planCode,
        session_id: sessionId,
        license_scope: "SINGLE_DEVICE",
      },
    }),
  });

  if (!dodoResp.ok) {
    const errText = await dodoResp.text();
    console.error("Dodo checkout error:", dodoResp.status, errText);
    return htmlPage("Checkout Error", "Could Not Start Checkout", "Payment gateway returned an error. Please try again in a moment.", "#F87171");
  }

  const session = await dodoResp.json();
  if (!session.checkout_url) {
    return htmlPage("Checkout Error", "No Checkout URL", "Payment gateway did not return a hosted checkout link.", "#F87171");
  }
  return Response.redirect(session.checkout_url, 302);
}

async function handleDodoWebhook(request, env) {
  const rawBody = await request.text();
  const valid = await verifyDodoWebhook(rawBody, request.headers, env.DODO_WEBHOOK_SECRET || "");
  if (!valid) {
    return new Response("Invalid signature", { status: 401 });
  }

  const webhookId = request.headers.get("webhook-id") || "";
  if (env.AURA_SESSIONS && webhookId) {
    const seen = await env.AURA_SESSIONS.get(`wh:${webhookId}`);
    if (seen) return new Response("Already processed", { status: 200 });
  }

  const event = JSON.parse(rawBody);
  const type = String(event.type || "");
  const data = event.data || {};
  const meta = data.metadata || {};
  const deviceCode = String(meta.device_code || "").trim().toUpperCase();
  const planCode = String(meta.plan_code || "PRO-30D").trim().toUpperCase();

  if (type === "payment.succeeded" && DEVICE_CODE_RE.test(deviceCode)) {
    await triggerLicenseWorkflow(env, { deviceCode, action: "issue", planCode });
  } else if ((type === "refund.succeeded" || type === "dispute.opened") && DEVICE_CODE_RE.test(deviceCode)) {
    await triggerLicenseWorkflow(env, { deviceCode, action: "revoke", planCode });
  }

  if (env.AURA_SESSIONS && webhookId) {
    await env.AURA_SESSIONS.put(`wh:${webhookId}`, "1", { expirationTtl: 604800 });
  }
  return new Response("OK", { status: 200 });
}

export default {
  async fetch(request, env) {
    const url = new URL(request.url);
    if (url.pathname === "/health" && request.method === "GET") {
      return Response.json({ ok: true, service: "aura-wallet-relay", gateway: "dodo" });
    }
    if (url.pathname === "/pay" && request.method === "GET") {
      return handlePay(request, env, url);
    }
    if (url.pathname === "/webhook/dodo" && request.method === "POST") {
      return handleDodoWebhook(request, env);
    }
    if (url.pathname === "/success") {
      return htmlPage(
        "Payment Received",
        "Payment Successful",
        "Your single-device AURA AI license is being activated automatically. Return to the AURA AI app — it will unlock within 20–40 seconds.",
        "#34D399"
      );
    }
    if (url.pathname === "/cancel") {
      return htmlPage(
        "Payment Cancelled",
        "Payment Cancelled",
        "No charge was made. Return to AURA AI Wallet and generate a new 120-second QR code whenever you are ready.",
        "#F59E0B"
      );
    }
    return new Response("Aura AI Wallet Relay", { status: 200 });
  },
};
