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

Deno.serve((request: Request): Response => {
  if (request.method !== "GET") {
    return jsonResponse({ error: "METHOD_NOT_ALLOWED" }, 405);
  }

  const encoded = Deno.env.get("GOOGLE_SERVICES_JSON_BASE64")?.trim();
  if (!encoded) {
    return jsonResponse({ error: "FIREBASE_CLIENT_CONFIG_NOT_CONFIGURED" }, 503);
  }

  try {
    const binary = atob(encoded.replace(/\s+/g, ""));
    const bytes = Uint8Array.from(binary, (character) => character.charCodeAt(0));
    const config = JSON.parse(new TextDecoder().decode(bytes));

    const packages = new Set<string>(
      (config.client ?? []).map((client: {
        client_info?: { android_client_info?: { package_name?: string } };
      }) => client.client_info?.android_client_info?.package_name).filter(Boolean),
    );

    if (config.project_info?.project_id !== REQUIRED_PROJECT ||
        [...REQUIRED_PACKAGES].some((packageName) => !packages.has(packageName))) {
      return jsonResponse({ error: "FIREBASE_CLIENT_CONFIG_VALIDATION_FAILED" }, 503);
    }

    // google-services.json is public Android client configuration, not a server key.
    // Never log or return the base64 secret; return only the validated JSON document
    // that is already shipped inside the Teacher and Family Android applications.
    return jsonResponse(config);
  } catch {
    return jsonResponse({ error: "FIREBASE_CLIENT_CONFIG_INVALID" }, 503);
  }
});
