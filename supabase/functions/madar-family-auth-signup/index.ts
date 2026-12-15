// MADAR FAMILY — Signup and email authentication gateway.
// Public endpoint: server-owned app_metadata, OTP login, CORS for browser clients.
import { createClient } from "https://esm.sh/@supabase/supabase-js@2.49.1";

type AccountType = "PARENT" | "STUDENT";
type Action = "RESEND_OTP" | "REQUEST_LOGIN_OTP" | "RESEND_STUDENT_SIGNUP_OTP" | "COMPLETE_STUDENT_SIGNUP";

interface SignupRequestBody {
  action?: Action;
  accountType?: AccountType;
  email?: string;
  password?: string;
  fullName?: string;
  phone?: string;
  studentInviteCode?: string;
}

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

function optionsResponse() {
  return new Response(null, { status: 204, headers: corsHeaders });
}

async function sha256Hex(rawCode: string): Promise<string | null> {
  const clean = rawCode.replace(/[^A-Za-z0-9]/g, "").toUpperCase();
  if (clean.length < 8) return null;
  const digest = await crypto.subtle.digest(
    "SHA-256",
    new TextEncoder().encode(clean),
  );
  return Array.from(new Uint8Array(digest))
    .map((b) => b.toString(16).padStart(2, "0"))
    .join("");
}

// Best-effort per-isolate protection. Database-backed invitation throttling
// remains authoritative for code redemption.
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
      phone: (
        user.phone ??
        (typeof userMetadata.phone === "string" ? userMetadata.phone : "")
      ).trim() || null,
      email: user.email?.trim().toLowerCase() || null,
      status: "active",
    }, { onConflict: "id", ignoreDuplicates: true });
  if (profileError) {
    throw new Error(`PARENT_PROFILE_UPSERT_FAILED: ${profileError.message}`);
  }

  const { error: preferencesError } = await adminClient
    .from("notification_preferences")
    .upsert({ user_id: user.id }, { onConflict: "user_id", ignoreDuplicates: true });
  if (preferencesError) {
    throw new Error(`PARENT_PREFERENCES_UPSERT_FAILED: ${preferencesError.message}`);
  }

  const { error: roleError } = await adminClient
    .from("madar_user_role_state")
    .upsert({ user_id: user.id, active_role: "PARENT" }, {
      onConflict: "user_id",
      ignoreDuplicates: true,
    });
  if (roleError) {
    throw new Error(`PARENT_ROLE_UPSERT_FAILED: ${roleError.message}`);
  }
}

Deno.serve(async (req: Request) => {
  if (req.method === "OPTIONS") return optionsResponse();
  if (req.method !== "POST") {
    return jsonResponse(405, {
      error_code: "METHOD_NOT_ALLOWED",
      message: "POST required",
    });
  }

  const clientIp = (req.headers.get("x-forwarded-for") ?? "unknown")
    .split(",")[0].trim();

  if (!checkSignupRateLimit(clientIp)) {
    return jsonResponse(429, {
      error_code: "RATE_LIMITED",
      message: "Too many requests. Please wait before trying again.",
    });
  }

  const supabaseUrl = Deno.env.get("SUPABASE_URL");
  const serviceRoleKey = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY");
  const anonKey = Deno.env.get("SUPABASE_ANON_KEY");
  if (!supabaseUrl || !serviceRoleKey || !anonKey) {
    return jsonResponse(500, {
      error_code: "TEMPORARY_FAILURE",
      message: "Server configuration missing",
    });
  }

  let body: SignupRequestBody;
  try {
    body = await req.json();
  } catch {
    return jsonResponse(400, {
      error_code: "INVALID_REQUEST",
      message: "Invalid JSON payload",
    });
  }

  const email = (body.email ?? "").trim().toLowerCase();
  if (!email || !/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email)) {
    return jsonResponse(400, {
      error_code: "INVALID_REQUEST",
      message: "A valid email address is required",
    });
  }

  const adminClient = createClient(supabaseUrl, serviceRoleKey, {
    auth: { autoRefreshToken: false, persistSession: false },
  });
  const userClient = createClient(supabaseUrl, anonKey, {
    auth: { autoRefreshToken: false, persistSession: false },
  });

  // A student invitation is not proof of email ownership. Send signup OTP first,
  // then accept the invite only from the authenticated, email-confirmed account.
  if (body.action === "RESEND_STUDENT_SIGNUP_OTP") {
    const { error: resendError } = await userClient.auth.resend({
      type: "signup",
      email,
      options: { emailRedirectTo: "madar://login-callback" },
    });
    if (resendError) {
      console.error("Family student signup OTP resend failed:", resendError.message);
      return jsonResponse(503, {
        error_code: "OTP_DELIVERY_FAILED",
        otp_delivery_status: "FAILED",
        message: "تعذر إرسال رمز تأكيد بريد الطالب الآن. راجع إعدادات البريد وحاول مرة أخرى.",
      });
    }
    return jsonResponse(202, {
      otp_delivery_status: "REQUESTED",
      requires_email_verification: true,
      message: "تم طلب رمز تأكيد بريد الطالب. لن يتم ربط كود الدعوة قبل التحقق من البريد.",
    });
  }

  if (body.action === "COMPLETE_STUDENT_SIGNUP") {
    const authorization = req.headers.get("Authorization") ?? "";
    if (!/^Bearer\\s+\\S+$/i.test(authorization)) {
      return jsonResponse(401, { error_code: "AUTH_REQUIRED", message: "تحقق من البريد ثم سجّل الدخول لإكمال الربط." });
    }
    const verifiedClient = createClient(supabaseUrl, anonKey, {
      global: { headers: { Authorization: authorization } },
      auth: { autoRefreshToken: false, persistSession: false },
    });
    const { data: verifiedData, error: verifiedError } = await verifiedClient.auth.getUser();
    const verifiedUser = verifiedData?.user;
    if (
      verifiedError || !verifiedUser ||
      !verifiedUser.email_confirmed_at ||
      verifiedUser.email?.trim().toLowerCase() !== email ||
      verifiedUser.app_metadata?.account_origin !== "madar_family" ||
      verifiedUser.app_metadata?.family_signup_intent !== "STUDENT"
    ) {
      return jsonResponse(403, {
        error_code: "VERIFIED_STUDENT_SESSION_REQUIRED",
        message: "يجب تأكيد بريد الطالب من الرسالة المرسلة إليه قبل استهلاك كود الدعوة.",
      });
    }

    // Idempotency: if the response was lost after a successful redemption,
    // the same verified account can safely retry without consuming the invite twice.
    const { data: existingBinding, error: bindingError } = await adminClient
      .from("family_students")
      .select("id")
      .eq("student_user_id", verifiedUser.id)
      .maybeSingle();
    if (bindingError) {
      console.error("Family student binding lookup failed:", bindingError.message);
      return jsonResponse(503, {
        error_code: "BINDING_LOOKUP_FAILED",
        message: "تعذر التحقق من ربط حساب الطالب. حاول مرة أخرى.",
      });
    }

    let familyStudentId = existingBinding?.id as string | undefined;
    if (!familyStudentId) {
      const inviteHash = await sha256Hex(body.studentInviteCode ?? "");
      if (!inviteHash) {
        return jsonResponse(400, { error_code: "INVALID_INVITATION", message: "كود تسجيل الطالب غير صالح." });
      }
      const { data: teacherInvite, error: teacherLookupError } = await adminClient
        .from("student_teacher_signup_invitations")
        .select("status, expires_at")
        .eq("code_hash", inviteHash)
        .maybeSingle();
      if (teacherLookupError) {
        console.error("Family student invite lookup failed:", teacherLookupError.message);
        return jsonResponse(503, { error_code: "INVITATION_LOOKUP_FAILED", message: "تعذر التحقق من كود الطالب." });
      }

      let inviteSource: "TEACHER" | "PARENT";
      let inviteStatus: string | null = teacherInvite?.status ?? null;
      let inviteExpiresAt: string | null = teacherInvite?.expires_at ?? null;
      if (teacherInvite) {
        inviteSource = "TEACHER";
      } else {
        const { data: parentInvite, error: parentLookupError } = await adminClient
          .from("student_account_invitations")
          .select("status, expires_at")
          .eq("code_hash", inviteHash)
          .maybeSingle();
        if (parentLookupError) {
          console.error("Family parent invite lookup failed:", parentLookupError.message);
          return jsonResponse(503, { error_code: "INVITATION_LOOKUP_FAILED", message: "تعذر التحقق من كود الطالب." });
        }
        if (!parentInvite) {
          return jsonResponse(400, { error_code: "INVALID_INVITATION", message: "كود تسجيل الطالب غير صحيح." });
        }
        inviteSource = "PARENT";
        inviteStatus = parentInvite.status;
        inviteExpiresAt = parentInvite.expires_at;
      }

      if (inviteStatus !== "active") {
        return jsonResponse(409, { error_code: "INVITATION_USED", message: "كود تسجيل الطالب غير نشط أو سبق استخدامه." });
      }
      if (!inviteExpiresAt || new Date(inviteExpiresAt).getTime() <= Date.now()) {
        return jsonResponse(410, { error_code: "INVITATION_EXPIRED", message: "انتهت صلاحية كود تسجيل الطالب." });
      }

      const { data: redeemed, error: redeemError } = await verifiedClient.rpc(
        inviteSource === "TEACHER"
          ? "redeem_student_teacher_signup_invitation"
          : "redeem_student_account_invitation",
        { p_code: body.studentInviteCode },
      );
      if (redeemError || !redeemed?.[0]?.success) {
        console.error("Family student invite redemption failed:", redeemError?.message ?? redeemed?.[0]?.error_code);
        return jsonResponse(400, {
          error_code: redeemed?.[0]?.error_code ?? "INVITATION_FAILED",
          message: redeemed?.[0]?.error_message ?? "تعذر ربط حساب الطالب. تحقق من كود الدعوة.",
        });
      }
      familyStudentId = redeemed[0].family_student_id as string;
    }

    return jsonResponse(200, {
      user_id: verifiedUser.id,
      account_type: "STUDENT",
      bound_student_id: familyStudentId,
      requires_email_verification: false,
      message: "تم تأكيد البريد وربط حساب الطالب بالسجل الدراسي.",
    });
  }

  // Both OTP request actions intentionally use the same public response so
  // callers cannot discover whether an email belongs to an account.
  if (body.action === "RESEND_OTP" || body.action === "REQUEST_LOGIN_OTP") {
    if (body.action === "RESEND_OTP") {
      const { data: parentProfile, error: parentLookupError } = await adminClient
        .from("parent_profiles")
        .select("id")
        .eq("email", email)
        .maybeSingle();

      if (parentLookupError) {
        console.error("Family parent identity lookup failed:", parentLookupError.message);
      } else if (parentProfile?.id) {
        const { data: existingUser, error: userLookupError } =
          await adminClient.auth.admin.getUserById(parentProfile.id);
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
    }

    const { error: otpError } = await userClient.auth.signInWithOtp({
      email,
      options: {
        shouldCreateUser: false,
        emailRedirectTo: "madar://login-callback",
      },
    });
    if (otpError) {
      console.error("Family email OTP request failed:", otpError.message);
      return jsonResponse(503, {
        error_code: "OTP_DELIVERY_FAILED",
        otp_delivery_status: "FAILED",
        message: "تعذر إرسال رمز التحقق الآن. راجع إعدادات البريد وحاول مرة أخرى.",
      });
    }

    return jsonResponse(202, {
      otp_delivery_status: "REQUESTED",
      message: "تم طلب إرسال رمز التحقق. راجع الوارد والرسائل غير المرغوب فيها.",
    });
  }

  const accountType = body.accountType;
  const password = body.password ?? "";
  const fullName = (body.fullName ?? "").trim();
  const phone = (body.phone ?? "").trim();

  if (accountType !== "PARENT" && accountType !== "STUDENT") {
    return jsonResponse(400, {
      error_code: "INVALID_ROLE",
      message: "accountType must be PARENT or STUDENT",
    });
  }
  if (password.length < 8) {
    return jsonResponse(400, {
      error_code: "WEAK_PASSWORD",
      message: "Password must be at least 8 characters",
    });
  }
  if (accountType === "PARENT" && fullName.length < 2) {
    return jsonResponse(400, {
      error_code: "INVALID_REQUEST",
      message: "Full name is required for parent signup",
    });
  }

  // Accept both invitation sources without mixing their database identities:
  // teacher-issued codes connect directly to the teacher's student record;
  // existing parent-issued codes remain supported for backward compatibility.
  let studentInviteSource: "TEACHER" | "PARENT" = "TEACHER";
  if (accountType === "STUDENT") {
    const inviteHash = await sha256Hex(body.studentInviteCode ?? "");
    if (!inviteHash) {
      return jsonResponse(400, {
        error_code: "INVALID_INVITATION",
        message: "Valid student invitation code is required",
      });
    }

    let invitationStatus: string | null = null;
    let invitationExpiresAt: string | null = null;

    const { data: teacherInvitation, error: teacherInvitationError } = await adminClient
      .from("student_teacher_signup_invitations")
      .select("id, teacher_student_id, status, expires_at")
      .eq("code_hash", inviteHash)
      .maybeSingle();

    if (teacherInvitationError) {
      console.error("Student teacher-invitation lookup failed:", teacherInvitationError.message);
      return jsonResponse(503, {
        error_code: "INVITATION_LOOKUP_FAILED",
        message: "تعذر التحقق من كود التسجيل الآن. حاول مرة أخرى.",
      });
    }

    if (teacherInvitation) {
      invitationStatus = teacherInvitation.status;
      invitationExpiresAt = teacherInvitation.expires_at;
      studentInviteSource = "TEACHER";
    } else {
      const { data: parentInvitation, error: parentInvitationError } = await adminClient
        .from("student_account_invitations")
        .select("id, family_student_id, status, expires_at")
        .eq("code_hash", inviteHash)
        .maybeSingle();

      if (parentInvitationError) {
        console.error("Student parent-invitation lookup failed:", parentInvitationError.message);
        return jsonResponse(503, {
          error_code: "INVITATION_LOOKUP_FAILED",
          message: "تعذر التحقق من كود التسجيل الآن. حاول مرة أخرى.",
        });
      }

      if (!parentInvitation) {
        return jsonResponse(400, {
          error_code: "INVALID_INVITATION",
          message: "Student registration code is invalid",
        });
      }
      invitationStatus = parentInvitation.status;
      invitationExpiresAt = parentInvitation.expires_at;
      studentInviteSource = "PARENT";
    }

    if (invitationStatus !== "active") {
      return jsonResponse(409, {
        error_code: "INVITATION_USED",
        message: "Student registration code is no longer active",
      });
    }
    if (!invitationExpiresAt || new Date(invitationExpiresAt).getTime() <= Date.now()) {
      return jsonResponse(410, {
        error_code: "INVITATION_EXPIRED",
        message: "Student registration code has expired",
      });
    }
  }

  const { data: created, error: createError } =
    await adminClient.auth.admin.createUser({
      email,
      password,
      email_confirm: false,
      user_metadata: {
        full_name: fullName || undefined,
        phone: phone || undefined,
      },
      app_metadata: {
        account_origin: "madar_family",
        family_signup_intent: accountType,
      },
    });

  if (createError || !created.user) {
    const message = (createError?.message ?? "").toLowerCase();
    const duplicate =
      message.includes("already") ||
      message.includes("exists") ||
      message.includes("registered");
    return jsonResponse(duplicate ? 409 : 400, {
      error_code: duplicate ? "DUPLICATE_ACCOUNT" : "SIGNUP_FAILED",
      message: duplicate
        ? "An account with this email already exists. Sign in or request an email code."
        : "Could not create account.",
    });
  }

  if (accountType === "PARENT") {
    try {
      await ensureParentIdentity(adminClient, created.user);
    } catch (error) {
      console.error("Family parent identity provisioning failed:", String(error));
      return jsonResponse(503, {
        error_code: "PARENT_PROFILE_SETUP_FAILED",
        message: "تم إنشاء الحساب، لكن تعذر تجهيز ملف ولي الأمر. استخدم إعادة إرسال رمز التحقق لاستكمال التجهيز.",
      });
    }

    const { error: otpError } = await userClient.auth.signInWithOtp({
      email,
      options: {
        shouldCreateUser: false,
        emailRedirectTo: "madar://login-callback",
      },
    });
    if (otpError) {
      console.error("Family signup OTP delivery failed:", otpError.message);
      return jsonResponse(201, {
        user_id: created.user.id,
        account_type: "PARENT",
        requires_email_verification: true,
        otp_delivery_status: "RETRY_REQUIRED",
        message: "تم إنشاء الحساب. تعذر تأكيد إرسال الرمز؛ استخدم إعادة الإرسال.",
      });
    }

    return jsonResponse(201, {
      user_id: created.user.id,
      account_type: "PARENT",
      requires_email_verification: true,
      otp_delivery_status: "REQUESTED",
      message: "تم إنشاء الحساب وإرسال طلب رمز التحقق إلى البريد.",
    });
  }

  // The invitation is validated above but deliberately remains unused until
  // the email owner confirms the OTP and repeats the request with a verified session.
  const { error: studentOtpError } = await userClient.auth.resend({
    type: "signup",
    email,
    options: { emailRedirectTo: "madar://login-callback" },
  });
  if (studentOtpError) {
    console.error("Family student signup OTP delivery failed:", studentOtpError.message);
    return jsonResponse(503, {
      error_code: "OTP_DELIVERY_FAILED",
      otp_delivery_status: "FAILED",
      message: "تم إنشاء الحساب غير المفعّل، لكن تعذر إرسال رمز البريد. استخدم إعادة إرسال الرمز.",
    });
  }

  return jsonResponse(201, {
    user_id: created.user.id,
    account_type: "STUDENT",
    bound_student_id: null,
    requires_email_verification: true,
    otp_delivery_status: "REQUESTED",
    message: "تم إنشاء حساب الطالب غير المفعّل وإرسال رمز تأكيد البريد. لم يُستهلك كود الدعوة بعد.",
  });
});
