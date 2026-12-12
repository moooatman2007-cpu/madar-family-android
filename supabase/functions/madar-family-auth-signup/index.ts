// ============================================================================
// MADAR FAMILY — Edge Function: madar-family-auth-signup
// Server-controlled signup for PARENT and STUDENT accounts.
// Sets raw_app_meta_data.account_origin = 'madar_family' using service_role
// so handle_new_user() NEVER creates a teacher/grade record.
// ============================================================================

import { createClient } from "https://esm.sh/@supabase/supabase-js@2.49.1";

interface SignupRequestBody {
  action?: "RESEND_OTP";
  accountType?: "PARENT" | "STUDENT";
  email: string;
  password: string;
  fullName?: string;
  phone?: string;
  studentInviteCode?: string;
}

function jsonResponse(status: number, body: Record<string, unknown>) {
  return new Response(JSON.stringify(body), {
    status,
    headers: { "Content-Type": "application/json" },
  });
}

async function sha256Hex(rawCode: string): Promise<string | null> {
  const clean = rawCode.replace(/[^A-Za-z0-9]/g, "").toUpperCase();
  if (clean.length < 8) return null;
  const bytes = new TextEncoder().encode(clean);
  const digest = await crypto.subtle.digest("SHA-256", bytes);
  return Array.from(new Uint8Array(digest))
    .map((b) => b.toString(16).padStart(2, "0"))
    .join("");
}

const signupAttempts = new Map<string, { count: number; resetAt: number }>();

function checkSignupRateLimit(key: string): boolean {
  const now = Date.now();
  const entry = signupAttempts.get(key);
  if (!entry || entry.resetAt <= now) {
    signupAttempts.set(key, { count: 1, resetAt: now + 15 * 60 * 1000 });
    return true;
  }
  if (entry.count >= 10) return false;
  entry.count += 1;
  return true;
}


/**
 * Materialize the Family parent identity explicitly from a server-created Auth user.
 * The database trigger remains a secondary safeguard; signup must not depend on
 * trigger timing or on Auth metadata being visible during the initial INSERT.
 */
async function ensureParentIdentity(
  adminClient: ReturnType<typeof createClient>,
  user: {
    id: string;
    email?: string | null;
    phone?: string | null;
    user_metadata?: Record<string, unknown> | null;
    app_metadata?: Record<string, unknown> | null;
  },
): Promise<void> {
  const appMetadata = user.app_metadata ?? {};
  if (
    appMetadata.account_origin !== "madar_family" ||
    appMetadata.family_signup_intent !== "PARENT"
  ) {
    throw new Error("PARENT_IDENTITY_METADATA_MISMATCH");
  }

  const userMetadata = user.user_metadata ?? {};
  const metadataName = typeof userMetadata.full_name === "string"
    ? userMetadata.full_name.trim()
    : "";
  const fullName = metadataName || user.email?.trim() || "";
  if (!fullName) throw new Error("PARENT_IDENTITY_NAME_MISSING");

  const { error: profileError } = await adminClient
    .from("parent_profiles")
    .upsert({
      id: user.id,
      full_name: fullName,
      phone: (user.phone ?? (typeof userMetadata.phone === "string" ? userMetadata.phone : "")).trim() || null,
      email: user.email?.trim().toLowerCase() || null,
      status: "active",
    }, { onConflict: "id", ignoreDuplicates: true });
  if (profileError) throw new Error(`PARENT_PROFILE_UPSERT_FAILED: ${profileError.message}`);

  const { error: preferencesError } = await adminClient
    .from("notification_preferences")
    .upsert({ user_id: user.id }, { onConflict: "user_id", ignoreDuplicates: true });
  if (preferencesError) throw new Error(`PARENT_PREFERENCES_UPSERT_FAILED: ${preferencesError.message}`);

  const { error: roleError } = await adminClient
    .from("madar_user_role_state")
    .upsert({ user_id: user.id, active_role: "PARENT" }, { onConflict: "user_id", ignoreDuplicates: true });
  if (roleError) throw new Error(`PARENT_ROLE_UPSERT_FAILED: ${roleError.message}`);
}


Deno.serve(async (req: Request) => {
  if (req.method !== "POST") {
    return jsonResponse(405, { error_code: "METHOD_NOT_ALLOWED", message: "POST required" });
  }

  const clientIp = (req.headers.get("x-forwarded-for") ?? "unknown").split(",")[0].trim();
  if (!checkSignupRateLimit(clientIp)) {
    return jsonResponse(429, { error_code: "RATE_LIMITED", message: "Too many signup attempts. Please wait." });
  }

  const supabaseUrl = Deno.env.get("SUPABASE_URL");
  const serviceRoleKey = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY");
  const anonKey = Deno.env.get("SUPABASE_ANON_KEY");

  if (!supabaseUrl || !serviceRoleKey || !anonKey) {
    return jsonResponse(500, { error_code: "TEMPORARY_FAILURE", message: "Server configuration missing" });
  }

  let body: SignupRequestBody;
  try {
    body = await req.json();
  } catch {
    return jsonResponse(400, { error_code: "INVALID_REQUEST", message: "Invalid JSON payload" });
  }

  const adminClient = createClient(supabaseUrl, serviceRoleKey, {
    auth: { autoRefreshToken: false, persistSession: false },
  });

  // This response intentionally does not disclose whether an email is registered.
  // Repair any partially provisioned parent identity using server-owned Auth metadata.
  if (body.action === "RESEND_OTP") {
    const resendEmail = (body.email ?? "").trim().toLowerCase();
    if (resendEmail.includes("@")) {
      const { data: parentProfile, error: parentLookupError } = await adminClient
        .from("parent_profiles")
        .select("id")
        .eq("email", resendEmail)
        .maybeSingle();

      if (parentLookupError) {
        console.error("Family parent identity lookup failed:", parentLookupError.message);
      } else if (parentProfile?.id) {
        const { data: existingUser, error: userLookupError } = await adminClient.auth.admin.getUserById(parentProfile.id);
        if (!userLookupError && existingUser.user) {
          try {
            await ensureParentIdentity(adminClient, existingUser.user);
          } catch (error) {
            console.error("Family parent identity repair failed:", String(error));
            return jsonResponse(503, {
              error_code: "PARENT_PROFILE_SETUP_FAILED",
              message: "تعذر استكمال ملف ولي الأمر حالياً. يرجى المحاولة مرة أخرى.",
            });
          }
        }
      }

      const userClient = createClient(supabaseUrl, anonKey, {
        auth: { autoRefreshToken: false, persistSession: false },
      });
      await userClient.auth.signInWithOtp({
        email: resendEmail,
        options: { shouldCreateUser: false },
      });
    }
    return jsonResponse(202, {
      message: "إذا كان الحساب موجودًا وقابلًا للتحقق، فسيصلك رمز جديد على بريدك.",
    });
  }

  const accountType = body.accountType;
  const email = (body.email ?? "").trim().toLowerCase();
  const password = body.password ?? "";
  const fullName = (body.fullName ?? "").trim();
  const phone = (body.phone ?? "").trim();

  if (accountType !== "PARENT" && accountType !== "STUDENT") {
    return jsonResponse(400, { error_code: "INVALID_ROLE", message: "accountType must be PARENT or STUDENT" });
  }
  if (!email || !email.includes("@")) {
    return jsonResponse(400, { error_code: "INVALID_REQUEST", message: "Valid email is required" });
  }
  if (password.length < 8) {
    return jsonResponse(400, { error_code: "WEAK_PASSWORD", message: "Password must be at least 8 characters" });
  }

  if (accountType === "PARENT" && !fullName) {
    return jsonResponse(400, { error_code: "INVALID_REQUEST", message: "Full name is required for parent signup" });
  }

  // For STUDENT signup, pre-verify invitation code exists, is active, and is unexpired BEFORE creating auth user
  if (accountType === "STUDENT") {
    const inviteHash = await sha256Hex(body.studentInviteCode ?? "");
    if (!inviteHash) {
      return jsonResponse(400, { error_code: "INVALID_INVITATION", message: "Valid student invitation code is required" });
    }

    const { data: inv, error: invErr } = await adminClient
      .from("student_account_invitations")
      .select("id, family_student_id, status, expires_at")
      .eq("code_hash", inviteHash)
      .maybeSingle();

    if (invErr || !inv) {
      return jsonResponse(400, { error_code: "INVALID_INVITATION", message: "Student invitation code is invalid" });
    }
    if (inv.status !== "active") {
      return jsonResponse(409, { error_code: "INVITATION_USED", message: "Student invitation is no longer active" });
    }
    if (new Date(inv.expires_at).getTime() <= Date.now()) {
      return jsonResponse(410, { error_code: "INVITATION_EXPIRED", message: "Student invitation has expired" });
    }
  }

  // Create Auth user with Server-Controlled app_metadata
  const { data: created, error: createErr } = await adminClient.auth.admin.createUser({
    email,
    password,
    // Student invitations are redeemed immediately below; Parent accounts use the
    // explicit email OTP flow and remain unconfirmed until the user verifies it.
    email_confirm: accountType === "STUDENT",
    user_metadata: {
      full_name: fullName || undefined,
      phone: phone || undefined,
    },
    app_metadata: {
      account_origin: "madar_family",
      family_signup_intent: accountType,
    },
  });

  if (createErr || !created.user) {
    const rawMsg = (createErr?.message ?? "").toLowerCase();
    const isDuplicate = rawMsg.includes("already") || rawMsg.includes("exists") || rawMsg.includes("registered");
    return jsonResponse(isDuplicate ? 409 : 400, {
      error_code: isDuplicate ? "DUPLICATE_ACCOUNT" : "SIGNUP_FAILED",
      message: isDuplicate ? "An account with this email already exists." : "Could not create account.",
    });
  }

  if (accountType === "PARENT") {
    try {
      await ensureParentIdentity(adminClient, created.user);
    } catch (error) {
      // Do not delete the Auth identity here: a retry must be able to finish
      // provisioning without creating a second account.
      console.error("Family parent identity provisioning failed:", String(error));
      return jsonResponse(503, {
        error_code: "PARENT_PROFILE_SETUP_FAILED",
        message: "تم إنشاء الحساب، لكن تعذر تجهيز ملف ولي الأمر. أعد المحاولة من شاشة التحقق.",
      });
    }
  }

  // If STUDENT, redeem the invitation immediately using a short-lived user session or service call
  if (accountType === "STUDENT") {
    const userClient = createClient(supabaseUrl, anonKey, {
      auth: { autoRefreshToken: false, persistSession: false },
    });

    // Confirm or sign in only if email confirmation is disabled; otherwise return pending verification
    const { data: signInData } = await userClient.auth.signInWithPassword({ email, password });
    if (signInData.session) {
      const { data: redeemData, error: redeemErr } = await userClient.rpc(
        "redeem_student_account_invitation",
        { p_code: body.studentInviteCode },
      );

      if (redeemErr || !redeemData?.[0]?.success) {
        // Rollback created orphan auth user on redemption failure
        await adminClient.auth.admin.deleteUser(created.user.id);
        return jsonResponse(400, {
          error_code: redeemData?.[0]?.error_code ?? "INVITATION_FAILED",
          message: redeemData?.[0]?.error_message ?? "Failed to bind student account",
        });
      }

      return jsonResponse(201, {
        user_id: created.user.id,
        account_type: "STUDENT",
        bound_student_id: redeemData[0].family_student_id,
        requires_email_verification: false,
      });
    }

    return jsonResponse(201, {
      user_id: created.user.id,
      account_type: "STUDENT",
      requires_email_verification: true,
      next_step: "verify_email_then_call_redeem_student_account_invitation",
    });
  }

  // admin.createUser does not itself send an email OTP. Ask Auth to send the
  // verification code for the already-created, unconfirmed Parent account.
  const userClient = createClient(supabaseUrl, anonKey, {
    auth: { autoRefreshToken: false, persistSession: false },
  });
  const { error: otpErr } = await userClient.auth.signInWithOtp({
    email,
    options: { shouldCreateUser: false },
  });
  if (otpErr) {
    // Keep the unconfirmed user so the resend path can resume this registration
    // without creating a second account.
    return jsonResponse(201, {
      user_id: created.user.id,
      account_type: "PARENT",
      requires_email_verification: true,
      otp_delivery_status: "RETRY_REQUIRED",
      message: "تم إنشاء الحساب. لم نتمكن من تأكيد إرسال الرمز؛ استخدم إعادة الإرسال.",
    });
  }

  return jsonResponse(201, {
    user_id: created.user.id,
    account_type: "PARENT",
    requires_email_verification: true,
    otp_delivery_status: "SENT",
    message: "تم إرسال رمز التحقق إلى بريدك الإلكتروني.",
  });
});
