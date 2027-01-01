-- Owner-controlled team invitations and owner-only attendance editing.
alter table public.technicians add column if not exists profile_id uuid references public.profiles(id) on delete set null;
create unique index if not exists technicians_profile_id_unique on public.technicians(profile_id) where profile_id is not null;
create table if not exists public.team_invites (
  id uuid primary key default gen_random_uuid(),
  organization_id text not null default 'legacy',
  technician_id uuid not null references public.technicians(id) on delete cascade,
  invite_code_hash text not null unique,
  role text not null check (role in ('lead','technician')),
  expires_at timestamptz not null default (now() + interval '14 days'),
  used_at timestamptz,
  created_by uuid not null references public.profiles(id),
  created_at timestamptz not null default now()
);
alter table public.team_invites enable row level security;
revoke all on public.team_invites from anon, authenticated;

create or replace function public.create_team_invite(p_full_name text,p_phone text default '',p_line_id text default '',p_role text default 'technician',p_daily_wage_satang bigint default 0)
returns jsonb language plpgsql security definer set search_path=public as $$
declare v_org text; v_role text; v_code text; v_tech_id uuid;
begin
 if auth.uid() is null or not public.is_owner() then raise exception 'เฉพาะเจ้าของกิจการเท่านั้นที่สร้างบัญชีทีมงานได้'; end if;
 if nullif(btrim(p_full_name),'') is null then raise exception 'กรุณาระบุชื่อทีมงาน'; end if;
 if p_daily_wage_satang < 0 then raise exception 'ค่าแรงต้องไม่ติดลบ'; end if;
 v_role := case when lower(coalesce(p_role,'')) in ('lead','supervisor') then 'lead' else 'technician' end;
 select organization_id into v_org from public.profiles where id=auth.uid();
 if v_org is null then raise exception 'ไม่พบสังกัดกิจการของเจ้าของบัญชี'; end if;
 v_code := upper(encode(gen_random_bytes(5),'hex'));
 insert into public.technicians(organization_id,full_name,technician_code,phone,line_id,role,daily_wage_satang,is_active)
 values(v_org,btrim(p_full_name),'PK-'||upper(substr(encode(gen_random_bytes(8),'hex'),1,8)),coalesce(p_phone,''),coalesce(p_line_id,''),case when v_role='lead' then 'SUPERVISOR' else 'TECHNICIAN' end,p_daily_wage_satang,true)
 returning id into v_tech_id;
 insert into public.team_invites(organization_id,technician_id,invite_code_hash,role,created_by)
 values(v_org,v_tech_id,encode(digest(v_code,'sha256'),'hex'),v_role,auth.uid());
 return jsonb_build_object('invite_code',v_code,'technician_id',v_tech_id,'expires_in_days',14);
end; $$;
revoke all on function public.create_team_invite(text,text,text,text,bigint) from public,anon;
grant execute on function public.create_team_invite(text,text,text,text,bigint) to authenticated;

create or replace function public.handle_new_user() returns trigger language plpgsql security definer set search_path=public as $$
declare v_code text; v_invite public.team_invites%rowtype; v_name text;
begin
 v_code:=upper(btrim(coalesce(new.raw_user_meta_data->>'invite_code','')));
 v_name:=coalesce(nullif(new.raw_user_meta_data->>'display_name',''),nullif(new.raw_user_meta_data->>'full_name',''),nullif(new.email,''),nullif(new.phone,''),'สมาชิก PK TECH');
 if v_code='' then raise exception 'บัญชีทีมงานต้องใช้รหัสเชิญจากเจ้าของกิจการ'; end if;
 select * into v_invite from public.team_invites where invite_code_hash=encode(digest(v_code,'sha256'),'hex') and used_at is null and expires_at>now() for update;
 if not found then raise exception 'รหัสเชิญไม่ถูกต้อง หมดอายุ หรือถูกใช้แล้ว'; end if;
 update public.team_invites set used_at=now() where id=v_invite.id;
 insert into public.profiles(id,display_name,phone,role,organization_id)
 values(new.id,v_name,nullif(new.phone,''),v_invite.role,v_invite.organization_id) on conflict(id) do nothing;
 update public.technicians set profile_id=new.id,full_name=v_name,phone=coalesce(nullif(new.phone,''),phone),updated_at=now() where id=v_invite.technician_id;
 return new;
end; $$;
revoke execute on function public.handle_new_user() from public,anon,authenticated;

drop policy if exists technicians_manage on public.technicians;
create policy technicians_manage on public.technicians for all to authenticated
using(organization_id=(select organization_id from public.profiles where id=auth.uid()) and public.is_owner())
with check(organization_id=(select organization_id from public.profiles where id=auth.uid()) and public.is_owner());
drop policy if exists work_logs_insert on public.work_logs;
create policy work_logs_insert on public.work_logs for insert to authenticated
with check(organization_id=(select organization_id from public.profiles where id=auth.uid()) and public.is_owner());
drop policy if exists work_logs_update on public.work_logs;
create policy work_logs_update on public.work_logs for update to authenticated
using(organization_id=(select organization_id from public.profiles where id=auth.uid()) and public.is_owner())
with check(organization_id=(select organization_id from public.profiles where id=auth.uid()) and public.is_owner());
drop policy if exists work_logs_delete on public.work_logs;
create policy work_logs_delete on public.work_logs for delete to authenticated
using(organization_id=(select organization_id from public.profiles where id=auth.uid()) and public.is_owner());
