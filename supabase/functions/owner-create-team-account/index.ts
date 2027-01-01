import "jsr:@supabase/functions-js/edge-runtime.d.ts";
import { createClient } from "jsr:@supabase/supabase-js@2";

const cors = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Headers": "authorization, x-client-info, apikey, content-type",
  "Access-Control-Allow-Methods": "POST, OPTIONS",
};

Deno.serve(async (req: Request) => {
  if (req.method === "OPTIONS") return new Response("ok", { headers: cors });
  if (req.method !== "POST") return Response.json({ error: "Method not allowed" }, { status: 405, headers: cors });

  const url = Deno.env.get("SUPABASE_URL")!;
  const anon = Deno.env.get("SUPABASE_ANON_KEY")!;
  const service = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY");
  if (!service) return Response.json({ error: "Server is not configured" }, { status: 500, headers: cors });

  const authHeader = req.headers.get("Authorization") ?? "";
  const token = authHeader.replace(/^Bearer\s+/i, "");
  if (!token) return Response.json({ error: "กรุณาเข้าสู่ระบบใหม่" }, { status: 401, headers: cors });

  const caller = createClient(url, anon, { global: { headers: { Authorization: `Bearer ${token}` } } });
  const { data: { user }, error: userError } = await caller.auth.getUser(token);
  if (userError || !user) return Response.json({ error: "เซสชันไม่ถูกต้อง" }, { status: 401, headers: cors });

  const admin = createClient(url, service, { auth: { persistSession: false, autoRefreshToken: false } });
  const { data: owner, error: ownerError } = await admin.from("profiles").select("role,organization_id").eq("id", user.id).single();
  if (ownerError || owner?.role?.toLowerCase() !== "owner") {
    return Response.json({ error: "เฉพาะเจ้าของกิจการเท่านั้น" }, { status: 403, headers: cors });
  }

  let body: Record<string, unknown>;
  try { body = await req.json(); } catch { return Response.json({ error: "ข้อมูลไม่ถูกต้อง" }, { status: 400, headers: cors }); }
  const fullName = String(body.full_name ?? "").trim();
  const username = String(body.username ?? "").trim().toLowerCase();
  const password = String(body.password ?? "");
  const phone = String(body.phone ?? "").trim();
  const lineId = String(body.line_id ?? "").trim();
  const role = String(body.role ?? "technician").toLowerCase() === "lead" ? "supervisor" : "technician";
  const wage = Number(body.daily_wage_satang ?? 0);

  if (!fullName || !/^[a-z0-9][a-z0-9._-]{3,29}$/.test(username) || !/^[0-9]{6,8}$/.test(password) || !Number.isSafeInteger(wage) || wage < 0) {
    return Response.json({ error: "กรุณาตรวจสอบชื่อ รหัสผู้ใช้ รหัสผ่าน และค่าแรง (รหัสผู้ใช้ 4-30 ตัว และรหัสผ่านต้องเป็นตัวเลข 6-8 หลัก (Supabase กำหนดขั้นต่ำ 6 ตัว))" }, { status: 400, headers: cors });
  }

  const syntheticEmail = `${username}@accounts.pktech.invalid`;
  const { data: created, error: createError } = await admin.auth.admin.createUser({
    email: syntheticEmail,
    password,
    email_confirm: true,
    user_metadata: { full_name: fullName, display_name: fullName, username },
  });
  if (createError || !created.user) {
    return Response.json({ error: createError?.message ?? "สร้างบัญชีไม่สำเร็จ" }, { status: 409, headers: cors });
  }

  const authUserId = created.user.id;
  const { error: profileError } = await admin.from("profiles").insert({
    id: authUserId, display_name: fullName, phone, line_id: lineId,
    role, organization_id: owner.organization_id,
  });
  if (profileError) {
    await admin.auth.admin.deleteUser(authUserId);
    return Response.json({ error: "สร้างโปรไฟล์ไม่สำเร็จ: " + profileError.message }, { status: 500, headers: cors });
  }

  const { data: technician, error: techError } = await admin.from("technicians").insert({
    organization_id: owner.organization_id, full_name: fullName, phone, line_id: lineId,
    role: role === "supervisor" ? "SUPERVISOR" : "TECHNICIAN",
    daily_wage_satang: wage, is_active: true, profile_id: authUserId,
    technician_code: "PK-" + crypto.randomUUID().replaceAll("-", "").slice(0, 8).toUpperCase(),
  }).select("id,technician_code").single();

  if (techError) {
    await admin.from("profiles").delete().eq("id", authUserId);
    await admin.auth.admin.deleteUser(authUserId);
    return Response.json({ error: "สร้างข้อมูลทีมช่างไม่สำเร็จ: " + techError.message }, { status: 500, headers: cors });
  }

  return Response.json({ success: true, username, technician_id: technician.id, technician_code: technician.technician_code }, { headers: cors });
});