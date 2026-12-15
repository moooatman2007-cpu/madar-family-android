// Requires a signed-in Family account. The service-role key never leaves this function.
import { createClient } from "https://esm.sh/@supabase/supabase-js@2.49.1";

const corsHeaders = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Methods": "POST, OPTIONS",
  "Access-Control-Allow-Headers": "authorization, x-client-info, apikey, content-type",
  "Access-Control-Max-Age": "86400",
  "Vary": "Origin",
};

function jsonResponse(status: number, body: Record<string, unknown>) {
  return new Response(JSON.stringify(body), {
    status,
    headers: {
      ...corsHeaders,
      "Content-Type": "application/json; charset=utf-8",
      "Cache-Control": "no-store",
    },
  });
}

Deno.serve(async (req: Request) => {
  if (req.method === "OPTIONS") return new Response(null, { status: 204, headers: corsHeaders });
  if (req.method !== "POST") {
    return jsonResponse(405, { error_code: "METHOD_NOT_ALLOWED", message: "POST required" });
  }

  const authorization = req.headers.get("Authorization") ?? "";
  if (!/^Bearer\s+\S+$/i.test(authorization)) {
    return jsonResponse(401, { error_code: "AUTH_REQUIRED", message: "سجّل الدخول ثم أعد طلب حذف الحساب." });
  }

  const supabaseUrl = Deno.env.get("SUPABASE_URL");
  const anonKey = Deno.env.get("SUPABASE_ANON_KEY");
  const serviceRoleKey = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY");
  if (!supabaseUrl || !anonKey || !serviceRoleKey) {
    return jsonResponse(500, { error_code: "SERVER_CONFIGURATION", message: "خدمة حذف الحساب غير مكتملة الإعداد." });
  }

  let confirmation: unknown;
  try {
    confirmation = (await req.json())?.confirmDeletion;
  } catch {
    return jsonResponse(400, { error_code: "INVALID_REQUEST", message: "بيانات الطلب غير صالحة." });
  }
  if (confirmation !== true) {
    return jsonResponse(400, { error_code: "CONFIRMATION_REQUIRED", message: "يجب تأكيد طلب حذف الحساب." });
  }

  const userClient = createClient(supabaseUrl, anonKey, {
    global: { headers: { Authorization: authorization } },
    auth: { autoRefreshToken: false, persistSession: false },
  });
  const serviceClient = createClient(supabaseUrl, serviceRoleKey, {
    auth: { autoRefreshToken: false, persistSession: false },
  });

  const { data: authData, error: authError } = await userClient.auth.getUser();
  const user = authData?.user;
  if (authError || !user) {
    return jsonResponse(401, { error_code: "INVALID_SESSION", message: "انتهت جلسة الدخول. سجّل الدخول مرة أخرى." });
  }

  const { data: objects, error: objectQueryError } = await serviceClient.rpc(
    "get_madar_family_account_storage_objects",
    { p_user_id: user.id },
  );
  if (objectQueryError) {
    console.error("Family deletion storage lookup failed:", objectQueryError.message);
    return jsonResponse(503, { error_code: "STORAGE_LOOKUP_FAILED", message: "تعذر تجهيز ملفات الحساب للحذف. لم يُحذف الحساب." });
  }

  const grouped = new Map<string, string[]>();
  for (const object of (objects ?? []) as Array<{ bucket_id: string; object_name: string }>) {
    if (!["family-message-attachments", "family-homework-submissions"].includes(object.bucket_id)) continue;
    const current = grouped.get(object.bucket_id) ?? [];
    current.push(object.object_name);
    grouped.set(object.bucket_id, current);
  }

  for (const [bucket, names] of grouped.entries()) {
    if (names.length === 0) continue;
    const { error: storageError } = await serviceClient.storage.from(bucket).remove(names);
    if (storageError) {
      console.error("Family deletion storage removal failed:", bucket, storageError.message);
      return jsonResponse(503, { error_code: "STORAGE_DELETE_FAILED", message: "تعذر حذف بعض الملفات الخاصة. لم يُحذف الحساب؛ أعد المحاولة أو تواصل مع الدعم." });
    }
  }

  const { data: cleanupRole, error: cleanupError } = await serviceClient.rpc(
    "prepare_madar_family_account_deletion",
    { p_user_id: user.id },
  );
  if (cleanupError || !cleanupRole) {
    console.error("Family deletion preparation failed:", cleanupError?.message ?? "ROLE_MISSING");
    return jsonResponse(409, {
      error_code: "ACCOUNT_CANNOT_BE_DELETED_HERE",
      message: "تعذر حذف هذا الحساب من مسار مدار فاملي. قد يكون حسابًا وظيفيًا أو مرتبطًا بسجلات تدقيق يجب مراجعتها.",
    });
  }

  const { error: deleteError } = await serviceClient.auth.admin.deleteUser(user.id);
  if (deleteError) {
    console.error("Family Auth user deletion failed:", deleteError.message);
    return jsonResponse(503, {
      error_code: "AUTH_DELETE_FAILED",
      message: "تم تجهيز بيانات الأسرة للحذف، لكن تعذر إغلاق حساب الدخول نهائيًا. أعد المحاولة أو تواصل مع الدعم.",
    });
  }

  return jsonResponse(200, {
    success: true,
    account_role: cleanupRole,
    message: "تم حذف حساب مدار فاملي وبياناته الخاصة. احتُفظ فقط بالسجلات التعليمية التي تخص المدرس أو ولي أمر آخر، وفق ما يلزم لاستمرار الخدمة.",
  });
});
