import "jsr:@supabase/functions-js/edge-runtime.d.ts";

const REQUIRED_PROJECT = "modar-f206f";
const REQUIRED_PACKAGES = [
  "com.aistudio.studentmanager.xpseeg",
  "com.aistudio.madarfamily.xqrmkp",
] as const;
const GOOGLE_SCOPE = "https://www.googleapis.com/auth/cloud-platform";
const GOOGLE_TOKEN_URL = "https://oauth2.googleapis.com/token";
const FIREBASE_API = "https://firebase.googleapis.com/v1beta1";

type FirebaseConfig = {
  project_info?: { project_id?: string };
  client?: Array<{
    client_info?: { android_client_info?: { package_name?: string } };
  }>;
  [key: string]: unknown;
};

type ServiceAccount = {
  type?: string;
  project_id?: string;
  private_key?: string;
  client_email?: string;
};

function jsonResponse(body: unknown, status = 200): Response {
  return new Response(JSON.stringify(body), {
    status,
    headers: {
      "Content-Type": "application/json; charset=utf-8",
      "Cache-Control": "no-store, max-age=0",
      "X-Content-Type-Options": "nosniff",
    },
  });
}

function base64Url(bytes: Uint8Array): string {
  let binary = "";
  for (let offset = 0; offset < bytes.length; offset += 0x8000) {
    binary += String.fromCharCode(...bytes.subarray(offset, offset + 0x8000));
  }
  return btoa(binary).replace(/=/g, "").replace(/\+/g, "-").replace(/\//g, "_");
}

function encodeBase64Url(value: unknown): string {
  return base64Url(new TextEncoder().encode(JSON.stringify(value)));
}

function decodeJsonValue(raw: string): unknown {
  const value = raw.trim().replace(/^\uFEFF/, "");
  try {
    return JSON.parse(value);
  } catch {
    const binary = atob(value.replace(/\s+/g, ""));
    const bytes = Uint8Array.from(binary, (character) => character.charCodeAt(0));
    return JSON.parse(new TextDecoder().decode(bytes));
  }
}

function parseFirebaseConfig(raw: string): FirebaseConfig | null {
  try {
    const parsed = decodeJsonValue(raw) as FirebaseConfig;
    if (parsed && typeof parsed === "object" && Array.isArray(parsed.client)) return parsed;
  } catch {
    // Continue to service-account authentication without exposing the value.
  }
  return null;
}

function isExpectedFirebaseConfig(config: FirebaseConfig): boolean {
  if (config.project_info?.project_id !== REQUIRED_PROJECT) return false;
  const packages = new Set(
    (config.client ?? [])
      .map((client) => client.client_info?.android_client_info?.package_name)
      .filter((value): value is string => typeof value === "string"),
  );
  return REQUIRED_PACKAGES.every((packageName) => packages.has(packageName));
}

function readServiceAccount(): ServiceAccount {
  const raw = Deno.env.get("FIREBASE_SERVICE_ACCOUNT_JSON")?.trim();
  console.info("firebase_config_secret_present", Boolean(raw));
  if (!raw) throw new Error("FIREBASE_SERVICE_ACCOUNT_JSON_MISSING");

  let parsed: ServiceAccount;
  try {
    parsed = decodeJsonValue(raw) as ServiceAccount;
  } catch {
    throw new Error("FIREBASE_SERVICE_ACCOUNT_JSON_INVALID");
  }
  if (parsed?.type !== "service_account") throw new Error("FIREBASE_SERVICE_ACCOUNT_TYPE_INVALID");
  if (parsed.project_id !== REQUIRED_PROJECT) throw new Error("FIREBASE_SERVICE_ACCOUNT_PROJECT_MISMATCH");
  if (typeof parsed.client_email !== "string" || typeof parsed.private_key !== "string") {
    throw new Error("FIREBASE_SERVICE_ACCOUNT_FIELDS_MISSING");
  }
  return parsed;
}

async function createGoogleAccessToken(account: ServiceAccount): Promise<string> {
  const privateKeyPem = account.private_key!
    .replace(/\\n/g, "\n")
    .replace(/-----BEGIN PRIVATE KEY-----|-----END PRIVATE KEY-----|\s/g, "");
  const privateKeyBytes = Uint8Array.from(atob(privateKeyPem), (character) => character.charCodeAt(0));
  const key = await crypto.subtle.importKey(
    "pkcs8",
    privateKeyBytes,
    { name: "RSASSA-PKCS1-v1_5", hash: "SHA-256" },
    false,
    ["sign"],
  );

  const issuedAt = Math.floor(Date.now() / 1000);
  const assertion = [
    encodeBase64Url({ alg: "RS256", typ: "JWT" }),
    encodeBase64Url({
      iss: account.client_email,
      scope: GOOGLE_SCOPE,
      aud: GOOGLE_TOKEN_URL,
      iat: issuedAt,
      exp: issuedAt + 3600,
    }),
  ].join(".");
  const signature = await crypto.subtle.sign(
    { name: "RSASSA-PKCS1-v1_5" },
    key,
    new TextEncoder().encode(assertion),
  );
  const signedAssertion = assertion + "." + base64Url(new Uint8Array(signature));

  const response = await fetch(GOOGLE_TOKEN_URL, {
    method: "POST",
    headers: { "Content-Type": "application/x-www-form-urlencoded" },
    body: new URLSearchParams({
      grant_type: "urn:ietf:params:oauth:grant-type:jwt-bearer",
      assertion: signedAssertion,
    }),
    signal: AbortSignal.timeout(15_000),
  });
  if (!response.ok) throw new Error(`GOOGLE_TOKEN_EXCHANGE_HTTP_${response.status}`);

  const tokenResult = await response.json() as { access_token?: string };
  if (typeof tokenResult.access_token !== "string" || !tokenResult.access_token) {
    throw new Error("GOOGLE_TOKEN_MISSING");
  }
  return tokenResult.access_token;
}

async function googleGetJson(
  url: string,
  accessToken: string,
): Promise<Record<string, unknown>> {
  const response = await fetch(url, {
    headers: { Authorization: `Bearer ${accessToken}` },
    signal: AbortSignal.timeout(20_000),
  });
  if (!response.ok) {
    const failure = await response.json().catch(() => ({})) as {
      error?: {
        status?: string;
        message?: string;
        errors?: Array<{ reason?: string }>;
      };
    };
    const rawMessage = failure.error?.message ?? "";
    const safeMessage = rawMessage
      .replace(/[A-Z0-9._%+-]+@[A-Z0-9.-]+\\.[A-Z]{2,}/gi, "[redacted-email]")
      .replace(/\\s+/g, " ")
      .slice(0, 240);
    console.error("firebase_management_api_denied", {
      http_status: response.status,
      google_status: failure.error?.status ?? "unknown",
      google_reason: failure.error?.errors?.[0]?.reason ?? "unknown",
      message: safeMessage,
    });
    throw new Error(`FIREBASE_MANAGEMENT_API_HTTP_${response.status}`);
  }
  return await response.json() as Record<string, unknown>;
}

async function loadFirebaseConfigFromServiceAccount(
  account: ServiceAccount,
): Promise<FirebaseConfig> {
  const accessToken = await createGoogleAccessToken(account);
  const foundApps = new Map<string, string>();
  let pageToken: string | undefined;

  do {
    const listUrl = new URL(`${FIREBASE_API}/projects/${REQUIRED_PROJECT}/androidApps`);
    listUrl.searchParams.set("pageSize", "100");
    if (pageToken) listUrl.searchParams.set("pageToken", pageToken);

    const listing = await googleGetJson(listUrl.toString(), accessToken);
    const apps = Array.isArray(listing.apps) ? listing.apps as Array<{
      appId?: string;
      packageName?: string;
    }> : [];
    for (const app of apps) {
      if (app.packageName && app.appId &&
          REQUIRED_PACKAGES.includes(app.packageName as typeof REQUIRED_PACKAGES[number])) {
        foundApps.set(app.packageName, app.appId);
      }
    }
    pageToken = typeof listing.nextPageToken === "string" ? listing.nextPageToken : undefined;
  } while (pageToken && REQUIRED_PACKAGES.some((packageName) => !foundApps.has(packageName)));

  if (REQUIRED_PACKAGES.some((packageName) => !foundApps.has(packageName))) {
    throw new Error("FIREBASE_ANDROID_APP_NOT_REGISTERED");
  }

  const appConfigs = await Promise.all(REQUIRED_PACKAGES.map(async (packageName) => {
    const appId = foundApps.get(packageName)!;
    const configResult = await googleGetJson(
      `${FIREBASE_API}/projects/${REQUIRED_PROJECT}/androidApps/${encodeURIComponent(appId)}/config`,
      accessToken,
    );
    const encoded = configResult.configFileContents;
    if (typeof encoded !== "string" || !encoded) throw new Error("FIREBASE_CONFIG_CONTENT_MISSING");
    const binary = atob(encoded);
    const bytes = Uint8Array.from(binary, (character) => character.charCodeAt(0));
    return JSON.parse(new TextDecoder().decode(bytes)) as FirebaseConfig;
  }));

  const first = appConfigs[0];
  const merged: FirebaseConfig = {
    ...first,
    client: appConfigs.flatMap((config) => config.client ?? []),
  };
  if (!isExpectedFirebaseConfig(merged)) {
    throw new Error("FIREBASE_CONFIG_VALIDATION_FAILED");
  }
  return merged;
}

let cachedConfig: FirebaseConfig | null = null;
let cachedAt = 0;
let pendingConfig: Promise<FirebaseConfig> | null = null;

async function resolveFirebaseConfig(): Promise<FirebaseConfig> {
  const directNames = [
    "GOOGLE_SERVICES_JSON_BASE64",
    "GOOGLE_SERVICES_JSON",
    "FIREBASE_CONFIG_BASE64",
    "FIREBASE_CONFIG",
    "FIREBASE_ANDROID_CONFIG_BASE64",
    "FIREBASE_ANDROID_CONFIG",
  ];
  for (const name of directNames) {
    const raw = Deno.env.get(name)?.trim();
    if (!raw) continue;
    const config = parseFirebaseConfig(raw);
    if (config && isExpectedFirebaseConfig(config)) return config;
  }

  if (cachedConfig && Date.now() - cachedAt < 5 * 60 * 1000) return cachedConfig;
  if (pendingConfig) return await pendingConfig;

  const account = readServiceAccount();
  pendingConfig = loadFirebaseConfigFromServiceAccount(account);
  try {
    cachedConfig = await pendingConfig;
    cachedAt = Date.now();
    return cachedConfig;
  } finally {
    pendingConfig = null;
  }
}

Deno.serve(async (request: Request): Promise<Response> => {
  if (request.method !== "GET") {
    return jsonResponse({ error: "METHOD_NOT_ALLOWED" }, 405);
  }

  try {
    const config = await resolveFirebaseConfig();
    // Only the public Android client configuration is returned. The service-account
    // private key and OAuth access token never leave this Edge Function.
    return jsonResponse(config);
  } catch (error) {
    // Only static error codes and HTTP status numbers are logged; never log credentials.
    const code = error instanceof Error ? error.message : "FIREBASE_CONFIG_UNKNOWN_ERROR";
    console.error("firebase_config_failed", { code });
    return jsonResponse({ error: "FIREBASE_CLIENT_CONFIG_UNAVAILABLE" }, 503);
  }
});
