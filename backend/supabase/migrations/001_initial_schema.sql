-- PK TECH cloud backend foundation
-- Apply in Supabase SQL Editor after creating a project.
-- Uses UUIDs so records can be created offline before first sync.

create extension if not exists pgcrypto;

create table if not exists public.organizations (
  id uuid primary key default gen_random_uuid(),
  name text not null,
  created_at timestamptz not null default now()
);

create table if not exists public.profiles (
  id uuid primary key references auth.users(id) on delete cascade,
  organization_id uuid not null references public.organizations(id) on delete restrict,
  full_name text not null,
  display_name text,
  phone text unique,
  role text not null check (role in ('OWNER','SUPERVISOR','TECHNICIAN')),
  is_active boolean not null default true,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now()
);

create table if not exists public.technicians (
  id uuid primary key default gen_random_uuid(),
  organization_id uuid not null references public.organizations(id) on delete cascade,
  profile_id uuid unique references public.profiles(id) on delete set null,
  full_name text not null,
  phone text not null default '',
  line_id text not null default '',
  role text not null default 'TECHNICIAN' check (role in ('SUPERVISOR','TECHNICIAN')),
  daily_wage_satang bigint not null default 0 check (daily_wage_satang >= 0),
  is_active boolean not null default true,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now(),
  deleted_at timestamptz
);

create table if not exists public.customers (
  id uuid primary key default gen_random_uuid(),
  organization_id uuid not null references public.organizations(id) on delete cascade,
  name text not null,
  phone text not null default '',
  address text not null default '',
  notes text not null default '',
  created_by uuid references auth.users(id) on delete set null,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now(),
  deleted_at timestamptz
);

create table if not exists public.jobs (
  id uuid primary key default gen_random_uuid(),
  organization_id uuid not null references public.organizations(id) on delete cascade,
  job_code text not null,
  customer_id uuid references public.customers(id) on delete set null,
  customer_name text not null,
  customer_phone text not null default '',
  site_address text not null default '',
  job_type text not null default 'SOLAR',
  description text not null default '',
  assigned_technician_id uuid references public.technicians(id) on delete set null,
  quoted_amount_satang bigint not null default 0 check (quoted_amount_satang >= 0),
  status text not null default 'PENDING' check (status in ('PENDING','ASSIGNED','IN_PROGRESS','COMPLETED','CANCELLED')),
  scheduled_at timestamptz,
  completed_at timestamptz,
  created_by uuid references auth.users(id) on delete set null,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now(),
  deleted_at timestamptz,
  unique (organization_id, job_code)
);

create table if not exists public.job_events (
  id uuid primary key default gen_random_uuid(),
  organization_id uuid not null references public.organizations(id) on delete cascade,
  job_id uuid not null references public.jobs(id) on delete cascade,
  actor_id uuid references auth.users(id) on delete set null,
  event_type text not null,
  note text not null default '',
  created_at timestamptz not null default now()
);

create table if not exists public.finance_entries (
  id uuid primary key default gen_random_uuid(),
  organization_id uuid not null references public.organizations(id) on delete cascade,
  kind text not null check (kind in ('INCOME','EXPENSE')),
  category text not null default 'GENERAL',
  description text not null default '',
  amount_satang bigint not null check (amount_satang > 0),
  job_id uuid references public.jobs(id) on delete set null,
  entry_date timestamptz not null default now(),
  created_by uuid references auth.users(id) on delete set null,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now(),
  deleted_at timestamptz
);

create table if not exists public.work_logs (
  id uuid primary key default gen_random_uuid(),
  organization_id uuid not null references public.organizations(id) on delete cascade,
  technician_id uuid not null references public.technicians(id) on delete restrict,
  job_id uuid references public.jobs(id) on delete set null,
  work_date date not null,
  normal_days numeric(6,2) not null default 1 check (normal_days >= 0),
  holiday_days numeric(6,2) not null default 0 check (holiday_days >= 0),
  wage_per_day_satang bigint not null check (wage_per_day_satang >= 0),
  additional_pay_satang bigint not null default 0 check (additional_pay_satang >= 0),
  paid boolean not null default false,
  notes text not null default '',
  created_by uuid references auth.users(id) on delete set null,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now(),
  deleted_at timestamptz
);

create index if not exists idx_profiles_org_role on public.profiles(organization_id, role);
create index if not exists idx_technicians_org on public.technicians(organization_id);
create index if not exists idx_customers_org on public.customers(organization_id);
create index if not exists idx_jobs_org_status on public.jobs(organization_id, status);
create index if not exists idx_jobs_assignee on public.jobs(assigned_technician_id);
create index if not exists idx_job_events_job on public.job_events(job_id, created_at desc);
create index if not exists idx_finance_org_date on public.finance_entries(organization_id, entry_date desc);
create index if not exists idx_work_logs_tech_date on public.work_logs(technician_id, work_date desc);

-- SECURITY DEFINER helpers avoid recursive profile RLS checks.
create or replace function public.current_org_id()
returns uuid language sql stable security definer set search_path = public
as $$
  select organization_id from public.profiles
  where id = auth.uid() and is_active = true
  limit 1
$$;

create or replace function public.current_role()
returns text language sql stable security definer set search_path = public
as $$
  select role from public.profiles
  where id = auth.uid() and is_active = true
  limit 1
$$;

create or replace function public.is_manager()
returns boolean language sql stable security definer set search_path = public
as $$ select coalesce(public.current_role() in ('OWNER','SUPERVISOR'), false) $$;

create or replace function public.is_owner()
returns boolean language sql stable security definer set search_path = public
as $$ select coalesce(public.current_role() = 'OWNER', false) $$;

create or replace function public.current_technician_id()
returns uuid language sql stable security definer set search_path = public
as $
  select id from public.technicians
  where profile_id = auth.uid() and organization_id = public.current_org_id()
  limit 1
$;

-- Create a profile for each email or phone signup and attach it to the PK TECH workspace.
create or replace function public.handle_new_user()
returns trigger
language plpgsql
security definer
set search_path = public
as $
declare
  v_org_id uuid;
  v_name text;
begin
  select id into v_org_id from public.organizations order by created_at asc limit 1;
  if v_org_id is null then
    insert into public.organizations(name) values ('PK TECH') returning id into v_org_id;
  end if;
  v_name := coalesce(
    nullif(new.raw_user_meta_data->>'display_name',''),
    nullif(new.raw_user_meta_data->>'full_name',''),
    nullif(new.email,''),
    nullif(new.phone,''),
    'สมาชิก PK TECH'
  );
  insert into public.profiles(id, organization_id, full_name, display_name, phone, role, is_active)
  values (new.id, v_org_id, v_name, v_name, nullif(new.phone,''), 'TECHNICIAN', true)
  on conflict (id) do nothing;
  return new;
end;
$;

drop trigger if exists on_auth_user_created on auth.users;
create trigger on_auth_user_created
after insert on auth.users
for each row execute function public.handle_new_user();

revoke execute on function public.handle_new_user() from public, anon, authenticated;

alter table public.organizations enable row level security;
alter table public.profiles enable row level security;
alter table public.technicians enable row level security;
alter table public.customers enable row level security;
alter table public.jobs enable row level security;
alter table public.job_events enable row level security;
alter table public.finance_entries enable row level security;
alter table public.work_logs enable row level security;

drop policy if exists org_read_member on public.organizations;
create policy org_read_member on public.organizations for select to authenticated
using (id = public.current_org_id());

drop policy if exists profile_read_same_org on public.profiles;
create policy profile_read_same_org on public.profiles for select to authenticated
using (id = auth.uid() or (organization_id = public.current_org_id() and public.is_manager()));
drop policy if exists profile_owner_update on public.profiles;
create policy profile_owner_update on public.profiles for update to authenticated
using (organization_id = public.current_org_id() and public.is_owner())
with check (organization_id = public.current_org_id() and public.is_owner());

drop policy if exists technician_read_scoped on public.technicians;
create policy technician_read_scoped on public.technicians for select to authenticated
using (organization_id = public.current_org_id()
  and (public.is_manager() or profile_id = auth.uid()));
drop policy if exists technician_manager_write on public.technicians;
create policy technician_manager_write on public.technicians for all to authenticated
using (organization_id = public.current_org_id() and public.is_manager())
with check (organization_id = public.current_org_id() and public.is_manager());

drop policy if exists customer_read_scoped on public.customers;
create policy customer_read_scoped on public.customers for select to authenticated
using (organization_id = public.current_org_id()
  and (public.is_manager() or exists (
    select 1 from public.jobs j
    where j.customer_id = customers.id
      and j.assigned_technician_id = public.current_technician_id()
      and j.deleted_at is null
  )));
drop policy if exists customer_manager_write on public.customers;
create policy customer_manager_write on public.customers for all to authenticated
using (organization_id = public.current_org_id() and public.is_manager())
with check (organization_id = public.current_org_id() and public.is_manager());

drop policy if exists job_read_scoped on public.jobs;
create policy job_read_scoped on public.jobs for select to authenticated
using (organization_id = public.current_org_id()
  and (public.is_manager() or assigned_technician_id = public.current_technician_id()));
drop policy if exists job_manager_write on public.jobs;
create policy job_manager_write on public.jobs for all to authenticated
using (organization_id = public.current_org_id() and public.is_manager())
with check (organization_id = public.current_org_id() and public.is_manager());
drop policy if exists job_technician_status_update on public.jobs;
create policy job_technician_status_update on public.jobs for update to authenticated
using (organization_id = public.current_org_id() and assigned_technician_id = public.current_technician_id())
with check (organization_id = public.current_org_id() and assigned_technician_id = public.current_technician_id());

drop policy if exists job_event_read_scoped on public.job_events;
create policy job_event_read_scoped on public.job_events for select to authenticated
using (organization_id = public.current_org_id() and exists (
  select 1 from public.jobs j where j.id = job_events.job_id
  and (public.is_manager() or j.assigned_technician_id = public.current_technician_id())
));
drop policy if exists job_event_insert_scoped on public.job_events;
create policy job_event_insert_scoped on public.job_events for insert to authenticated
with check (organization_id = public.current_org_id() and actor_id = auth.uid() and exists (
  select 1 from public.jobs j where j.id = job_events.job_id
  and (public.is_manager() or j.assigned_technician_id = public.current_technician_id())
));

drop policy if exists finance_owner_only on public.finance_entries;
create policy finance_owner_only on public.finance_entries for all to authenticated
using (organization_id = public.current_org_id() and public.is_owner())
with check (organization_id = public.current_org_id() and public.is_owner());

drop policy if exists work_log_read_scoped on public.work_logs;
create policy work_log_read_scoped on public.work_logs for select to authenticated
using (organization_id = public.current_org_id()
  and (public.is_manager() or technician_id = public.current_technician_id()));
drop policy if exists work_log_manager_write on public.work_logs;
create policy work_log_manager_write on public.work_logs for all to authenticated
using (organization_id = public.current_org_id() and public.is_manager())
with check (organization_id = public.current_org_id() and public.is_manager());
drop policy if exists work_log_technician_insert on public.work_logs;
create policy work_log_technician_insert on public.work_logs for insert to authenticated
with check (organization_id = public.current_org_id()
  and technician_id = public.current_technician_id()
  and created_by = auth.uid());

grant select on public.organizations, public.profiles, public.technicians, public.customers,
  public.jobs, public.job_events, public.finance_entries, public.work_logs to authenticated;
grant insert, update, delete on public.technicians, public.customers, public.jobs,
  public.job_events, public.finance_entries, public.work_logs to authenticated;
grant update on public.profiles to authenticated;
