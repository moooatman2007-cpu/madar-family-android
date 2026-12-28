import "jsr:@supabase/functions-js/edge-runtime.d.ts";

const REQUIRED_PACKAGES = new Set([
  "com.aistudio.studentmanager.xpseeg",
  "com.aistudio.madarfamily.xqrmkp",
]);
const REQUIRED_PROJECT = "modar-f206f";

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

function readConfiguredValue(): string | undefined {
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

  for (const name of preferredNames) {
    const value = environment[name]?.trim();
    if (value) return value;
  }

  // Accept an existing Firebase/Google JSON or Base64 secret under a project-specific name.
  const fallbackName = Object.keys(environment)
    .filter((name) => /(firebase|google)/i.test(name) && /(json|config|base64)/i.test(name))
    .sort()
    .find((name) => Boolean(environment[name]?.trim()));

  return fallbackName ? environment[fallbackName].trim() : undefined;
}

function parseConfig(rawValue: string): Record<string, unknown> {
  const trimmed = rawValue.trim();
  if (trimmed.startsWith("{")) {
    return JSON.parse(trimmed);
  }

  const binary = atob(trimmed.replace(/\s+/g, ""));
  const bytes = Uint8Array.from(binary, (character) => character.charCodeAt(0));
  return JSON.parse(new TextDecoder().decode(bytes));
}

Deno.serve((request: Request): Response => {
  if (request.method !== "GET") {
    return jsonResponse({ error: "METHOD_NOT_ALLOWED" }, 405);
  }

  const configuredValue = readConfiguredValue();
  if (!configuredValue) {
    return jsonResponse({ error: "FIREBASE_CLIENT_CONFIG_NOT_CONFIGURED" }, 503);
  }

  try {
    const config = parseConfig(configuredValue);
    const packages = new Set<string>(
      ((config.client as Array<{
        client_info?: { android_client_info?: { package_name?: string } };
      }> | undefined) ?? [])
        .map((client) => client.client_info?.android_client_info?.package_name)
        .filter((packageName): packageName is string => Boolean(packageName)),
    );

    if (config.project_info && (config.project_info as { project_id?: string }).project_id !== REQUIRED_PROJECT ||
        [...REQUIRED_PACKAGES].some((packageName) => !packages.has(packageName))) {
      return jsonResponse({ error: "FIREBASE_CLIENT_CONFIG_VALIDATION_FAILED" }, 503);
    }

    if (!config.project_info) {
      return jsonResponse({ error: "FIREBASE_CLIENT_CONFIG_INVALID" }, 503);
    }

    // google-services.json is public Android client configuration, not a server key.
    // Never log or return the stored secret value; return only the validated JSON document
    // that is already shipped inside the Teacher and Family Android applications.
    return jsonResponse(config);
  } catch {
    return jsonResponse({ error: "FIREBASE_CLIENT_CONFIG_INVALID" }, 503);
  }
});
