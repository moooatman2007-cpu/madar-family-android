import "jsr:@supabase/functions-js/edge-runtime.d.ts";

const REQUIRED_PACKAGES = new Set([
  "com.aistudio.studentmanager.xpseeg",
  "com.aistudio.madarfamily.xqrmkp",
]);
const REQUIRED_PROJECT = "modar-f206f";

type FirebaseConfig = {
  project_info?: { project_id?: string };
  client?: Array<{
    client_info?: { android_client_info?: { package_name?: string } };
  }>;
  [key: string]: unknown;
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

function parseObject(raw: string): FirebaseConfig | null {
  const trimmed = raw.trim().replace(/^\uFEFF/, "");
  try {
    const parsed: unknown = JSON.parse(trimmed);
    if (parsed && typeof parsed === "object" && !Array.isArray(parsed)) {
      return parsed as FirebaseConfig;
    }
  } catch {
    // Try Base64 below; no value is logged or returned on failure.
  }

  try {
    const binary = atob(trimmed.replace(/\s+/g, ""));
    const bytes = Uint8Array.from(binary, (character) => character.charCodeAt(0));
    const parsed: unknown = JSON.parse(new TextDecoder().decode(bytes));
    if (parsed && typeof parsed === "object" && !Array.isArray(parsed)) {
      return parsed as FirebaseConfig;
    }
  } catch {
    // Not a JSON or Base64-encoded JSON environment value.
  }
  return null;
}

function isExpectedFirebaseConfig(config: FirebaseConfig): boolean {
  if (config.project_info?.project_id !== REQUIRED_PROJECT) return false;
  const packages = new Set(
    (config.client ?? [])
      .map((client) => client.client_info?.android_client_info?.package_name)
      .filter((packageName): packageName is string => typeof packageName === "string"),
  );
  return [...REQUIRED_PACKAGES].every((packageName) => packages.has(packageName));
}

function readFirebaseConfig(): FirebaseConfig | null {
  const environment = Deno.env.toObject();
  const preferredNames = [
    "GOOGLE_SERVICES_JSON_BASE64",
    "GOOGLE_SERVICES_JSON",
    "FIREBASE_CONFIG_BASE64",
    "FIREBASE_CONFIG",
    "FIREBASE_ANDROID_CONFIG_BASE64",
    "FIREBASE_ANDROID_CONFIG",
    "GOOGLE_SERVICES_BASE64",
  ];
  const allNames = [
    ...preferredNames,
    ...Object.keys(environment).filter((name) =>
      !preferredNames.includes(name) && !name.startsWith("SUPABASE_")
    ),
  ];

  // Match by the Firebase project and both package IDs, not by the secret's label.
  // This supports existing custom secret names without exposing any secret values.
  for (const name of allNames) {
    const raw = environment[name]?.trim();
    if (!raw || raw.length < 64) continue;
    const config = parseObject(raw);
    if (config && isExpectedFirebaseConfig(config)) return config;
  }
  return null;
}

Deno.serve((request: Request): Response => {
  if (request.method !== "GET") {
    return jsonResponse({ error: "METHOD_NOT_ALLOWED" }, 405);
  }

  const config = readFirebaseConfig();
  if (!config) {
    return jsonResponse({ error: "FIREBASE_CLIENT_CONFIG_NOT_CONFIGURED" }, 503);
  }

  // google-services.json is public Android client configuration, not a server key.
  // Return only the validated JSON document already shipped inside both Android apps.
  return jsonResponse(config);
});
