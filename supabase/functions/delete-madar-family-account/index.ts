import { createClient } from "https://esm.sh/@supabase/supabase-js@2.49.1";

const corsHeaders = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Methods": "GET, POST, OPTIONS",
  "Access-Control-Allow-Headers": "authorization, x-client-info, apikey, content-type",
  "Access-Control-Max-Age": "86400",
  "Vary": "Origin",
};

function jsonResponse(status: number, body: Record<string, unknown>) {
  return new Response(JSON.stringify(body), {
    status,
    headers: { ...corsHeaders, "Content-Type": "application/json; charset=utf-8", "Cache-Control": "no-store" },
  });
}

function deletionPage() {
  const html = [
    '<!doctype html>',
    '<html lang="ar" dir="rtl"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">',
    '<meta name="robots" content="noindex,nofollow"><title>حذف حساب مدار فاملي</title>',
    '<style>body{margin:0;padding:20px;min-height:100vh;display:grid;place-items:center;box-sizing:border-box;background:#f7f7f5;color:#17243a;font-family:system-ui,sans-serif}main{width:min(100%,560px);box-sizing:border-box;padding:28px;border:1px solid #e5e7eb;border-radius:22px;background:#fff;box-shadow:0 14px 40px #10213a12}h1{font-size:25px}p{line-height:1.8;color:#536174}.note{margin:18px 0;padding:14px;border-radius:12px;background:#f7f8fa;line-height:1.8;color:#46556a}label{display:block;margin:18px 0 7px;font-weight:650}input{width:100%;box-sizing:border-box;padding:14px;border:1px solid #cbd5e1;border-radius:12px;font:inherit}button{width:100%;margin-top:14px;padding:14px;border:0;border-radius:12px;background:#152b4e;color:#fff;font:inherit;font-weight:700}button.danger{background:#9b2c2c}button:disabled{opacity:.55}.hidden{display:none}#status{min-height:28px;margin-top:15px;line-height:1.7}.small{display:block;margin-top:12px;color:#637083;line-height:1.7}</style></head><body><main>',
    '<h1>حذف حساب مدار فاملي وبياناته</h1>',
    '<p>رابط مستقل لطلب حذف حساب ولي الأمر أو الطالب، ويمكن استخدامه حتى بعد إزالة التطبيق.</p>',
    '<div class="note">سنرسل رمز تحقق إلى البريد الإلكتروني المسجل. بعد التحقق والتأكيد سيُحذف حساب الدخول والبيانات الخاصة والملفات. قد تبقى السجلات التعليمية التي تخص مدرسًا أو ولي أمر آخر بعد فصلها عن حسابك، وفق متطلبات الاحتفاظ القانونية.</div>',
    '<form id="request"><label for="email">البريد الإلكتروني للحساب</label><input id="email" type="email" autocomplete="email" required maxlength="254" placeholder="name@example.com"><button id="send" type="submit">إرسال رمز التحقق</button></form>',
    '<form id="confirm" class="hidden"><label for="otp">رمز التحقق المرسل إلى بريدك</label><input id="otp" inputmode="numeric" autocomplete="one-time-code" pattern="[0-9]{6,8}" minlength="6" maxlength="8" required placeholder="أدخل رمز البريد"><div class="note">هذا الإجراء نهائي بعد التأكيد. لا تستخدمه إلا إذا كنت صاحب الحساب.</div><button id="delete" class="danger" type="submit">تأكيد حذف الحساب نهائيًا</button></form>',
    '<div id="status" role="status" aria-live="polite"></div><small class="small">لا تشارك رمز التحقق مع أي شخص. للدعم، استخدم وسيلة التواصل الرسمية المدرجة في صفحة التطبيق على Google Play.</small>',
    '<script>',
    'const endpoint=location.href.split("?")[0], requestForm=document.getElementById("request"), confirmForm=document.getElementById("confirm"), statusNode=document.getElementById("status"), sendButton=document.getElementById("send"), deleteButton=document.getElementById("delete");',
    'function setStatus(v){statusNode.textContent=v;}',
    'async function post(payload){const r=await fetch(endpoint,{method:"POST",headers:{"Content-Type":"application/json","apikey":"sb_publishable_A2v_-bSRxq1K0KDKXUjnCw_BiivScUp"},cache:"no-store",body:JSON.stringify(payload)});let b={};try{b=await r.json();}catch(e){}return {ok:r.ok,body:b};}',
    'requestForm.addEventListener("submit",async function(e){e.preventDefault();sendButton.disabled=true;setStatus("جارٍ طلب رمز التحقق...");const email=document.getElementById("email").value.trim().toLowerCase();try{const r=await post({action:"REQUEST_OTP",email:email});if(!r.ok)throw new Error(r.body.message||"تعذر إرسال الرمز.");requestForm.classList.add("hidden");confirmForm.classList.remove("hidden");setStatus("إن كان البريد مرتبطًا بحساب مدار فاملي، فستصلك رسالة تحقق.");}catch(err){setStatus(err.message||"تعذر إرسال الرمز.");sendButton.disabled=false;}});',
    'confirmForm.addEventListener("submit",async function(e){e.preventDefault();deleteButton.disabled=true;setStatus("جارٍ التحقق وتنفيذ الحذف...");const email=document.getElementById("email").value.trim().toLowerCase(),token=document.getElementById("otp").value.trim();try{const r=await post({action:"CONFIRM_WEB_DELETE",email:email,token:token});if(!r.ok||r.body.success!==true)throw new Error(r.body.message||"تعذر إتمام الحذف.");requestForm.classList.add("hidden");confirmForm.classList.add("hidden");setStatus("تم حذف حساب مدار فاملي والبيانات الخاصة به.");}catch(err){setStatus(err.message||"تعذر إتمام الحذف.");deleteButton.disabled=false;}});',
    '</script></main></body></html>',
  ].join("\n");
  return new Response(html, {
    status: 200,
    headers: { ...corsHeaders, "Content-Type": "text/html; charset=utf-8", "Cache-Control": "no-store", "X-Content-Type-Options": "nosniff", "Referrer-Policy": "no-referrer", "Content-Security-Policy": "default-src 'none'; style-src 'unsafe-inline'; script-src 'unsafe-inline'; connect-src 'self'; base-uri 'none'; form-action 'none'; frame-ancestors 'none'" },
  });
}

async function performDeletion(accessToken: string, supabaseUrl: string, anonKey: string, serviceRoleKey: string) {
  const userClient = createClient(supabaseUrl, anonKey, {
    global: { headers: { Authorization: "Bearer " + accessToken } },
    auth: { autoRefreshToken: false, persistSession: false },
  });
  const serviceClient = createClient(supabaseUrl, serviceRoleKey, {
    auth: { autoRefreshToken: false, persistSession: false },
  });
  const { data: authData, error: authError } = await userClient.auth.getUser();
  const user = authData?.user;
  if (authError || !user) return { status: 401, body: { success: false, message: "انتهت جلسة التحقق. سجّل الدخول أو اطلب رمزًا جديدًا." } };

  // Validate role and prepare relational cleanup before removing private files.
  const { data: cleanupRole, error: cleanupError } = await serviceClient.rpc("prepare_madar_family_account_deletion", { p_user_id: user.id });
  if (cleanupError || !cleanupRole) {
    console.error("Family deletion preparation failed:", cleanupError?.message ?? "ROLE_MISSING");
    return { status: 409, body: { success: false, message: "تعذر حذف هذا الحساب من مدار فاملي. قد يكون حسابًا وظيفيًا أو مرتبطًا بسجلات يجب الاحتفاظ بها." } };
  }

  const { data: objects, error: objectQueryError } = await serviceClient.rpc("get_madar_family_account_storage_objects", { p_user_id: user.id });
  if (objectQueryError) {
    console.error("Family deletion storage lookup failed:", objectQueryError.message);
    return { status: 503, body: { success: false, message: "تم تجهيز بيانات الحساب للحذف، لكن تعذر حصر ملفاته. أعد الطلب لإكمال الحذف." } };
  }

  const grouped = new Map<string, string[]>();
  for (const object of (objects ?? []) as Array<{ bucket_id: string; object_name: string }>) {
    if (!["family-message-attachments", "family-homework-submissions"].includes(object.bucket_id)) continue;
    const current = grouped.get(object.bucket_id) ?? [];
    current.push(object.object_name);
    grouped.set(object.bucket_id, current);
  }
  for (const [bucket, names] of grouped.entries()) {
    for (let offset = 0; offset < names.length; offset += 100) {
      const { error: storageError } = await serviceClient.storage.from(bucket).remove(names.slice(offset, offset + 100));
      if (storageError) {
        console.error("Family deletion storage removal failed:", bucket, storageError.message);
        return { status: 503, body: { success: false, message: "تم تجهيز البيانات للحذف، لكن تعذر حذف بعض الملفات. أعد الطلب لإكمال الحذف." } };
      }
    }
  }

  const { error: deleteError } = await serviceClient.auth.admin.deleteUser(user.id);
  if (deleteError) {
    console.error("Family Auth user deletion failed:", deleteError.message);
    return { status: 503, body: { success: false, message: "تم تجهيز البيانات والملفات للحذف، لكن تعذر إغلاق الحساب نهائيًا. أعد الطلب." } };
  }
  return { status: 200, body: { success: true, account_role: cleanupRole, message: "تم حذف حساب مدار فاملي وبياناته الخاصة. احتُفظ فقط بالسجلات التعليمية التي تخص مدرسًا أو ولي أمر آخر بعد فصلها عن الحساب." } };
}

Deno.serve(async (req: Request) => {
  if (req.method === "OPTIONS") return new Response(null, { status: 204, headers: corsHeaders });
  if (req.method === "GET") return deletionPage();
  if (req.method !== "POST") return jsonResponse(405, { success: false, message: "POST required" });

  const supabaseUrl = Deno.env.get("SUPABASE_URL");
  const serviceRoleKey = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY");
  const anonKey = Deno.env.get("SUPABASE_ANON_KEY");
  if (!supabaseUrl || !serviceRoleKey || !anonKey) return jsonResponse(500, { success: false, message: "خدمة حذف الحساب غير مكتملة الإعداد." });

  let body: { action?: string; email?: string; token?: string; confirmDeletion?: boolean };
  try { body = await req.json(); } catch { return jsonResponse(400, { success: false, message: "بيانات الطلب غير صالحة." }); }

  if (body.action === "REQUEST_OTP") {
    const email = (body.email ?? "").trim().toLowerCase();
    if (!email || email.length > 254 || !/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email)) return jsonResponse(400, { success: false, message: "أدخل بريدًا إلكترونيًا صحيحًا." });
    const authClient = createClient(supabaseUrl, anonKey, { auth: { autoRefreshToken: false, persistSession: false } });
    const { error } = await authClient.auth.signInWithOtp({ email, options: { shouldCreateUser: false } });
    if (error) console.warn("Family deletion OTP request not accepted:", error.message);
    // Generic response prevents account enumeration.
    return jsonResponse(202, { success: true, message: "إن كان البريد مرتبطًا بحساب، فستصلك رسالة تحقق." });
  }

  if (body.action === "CONFIRM_WEB_DELETE") {
    const email = (body.email ?? "").trim().toLowerCase();
    const token = (body.token ?? "").trim();
    if (!email || !token || token.length < 6 || token.length > 8) return jsonResponse(400, { success: false, message: "أدخل البريد ورمز التحقق." });
    const authClient = createClient(supabaseUrl, anonKey, { auth: { autoRefreshToken: false, persistSession: false } });
    const { data, error } = await authClient.auth.verifyOtp({ email, token, type: "email" });
    if (error || !data.session?.access_token || data.user?.email?.trim().toLowerCase() !== email) return jsonResponse(401, { success: false, message: "رمز التحقق غير صحيح أو انتهت صلاحيته." });
    const result = await performDeletion(data.session.access_token, supabaseUrl, anonKey, serviceRoleKey);
    return jsonResponse(result.status, result.body);
  }

  const authorization = req.headers.get("Authorization") ?? "";
  if (!/^Bearer\s+\S+$/i.test(authorization) || body.confirmDeletion !== true) return jsonResponse(401, { success: false, message: "سجّل الدخول وأكد طلب حذف الحساب." });
  const result = await performDeletion(authorization.replace(/^Bearer\s+/i, ""), supabaseUrl, anonKey, serviceRoleKey);
  return jsonResponse(result.status, result.body);
});
