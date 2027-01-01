-- Use a non-exposed SECURITY DEFINER helper to avoid recursive profiles RLS lookups.
create schema if not exists private;
revoke all on schema private from public, anon;
grant usage on schema private to authenticated;

create or replace function private.current_org_id()
returns text
language sql
stable
security definer
set search_path = ''
as $$
  select p.organization_id
  from public.profiles as p
  where p.id = (select auth.uid())
  limit 1
$$;
revoke all on function private.current_org_id() from public, anon;
grant execute on function private.current_org_id() to authenticated;

drop policy if exists customer_read on public.customers;
create policy customer_read on public.customers for select to authenticated
using (organization_id = (select private.current_org_id()) and (select public.is_manager()));

drop policy if exists customer_insert on public.customers;
create policy customer_insert on public.customers for insert to authenticated
with check (organization_id = (select private.current_org_id()) and (select public.is_manager()));

drop policy if exists customer_update on public.customers;
create policy customer_update on public.customers for update to authenticated
using (organization_id = (select private.current_org_id()) and (select public.is_manager()))
with check (organization_id = (select private.current_org_id()) and (select public.is_manager()));

drop policy if exists customer_delete on public.customers;
create policy customer_delete on public.customers for delete to authenticated
using (organization_id = (select private.current_org_id()) and (select public.is_owner()));

drop policy if exists jobs_manage on public.jobs;
create policy jobs_manage on public.jobs for all to authenticated
using (organization_id = (select private.current_org_id()) and (select public.is_manager()))
with check (organization_id = (select private.current_org_id()) and (select public.is_manager()));

drop policy if exists profile_read on public.profiles;
create policy profile_read on public.profiles for select to authenticated
using (
  id = (select auth.uid())
  or (organization_id = (select private.current_org_id()) and (select public.is_manager()))
);

drop policy if exists profile_update on public.profiles;
create policy profile_update on public.profiles for update to authenticated
using (
  id = (select auth.uid())
  or (organization_id = (select private.current_org_id()) and (select public.is_owner()))
)
with check (
  (
    id = (select auth.uid())
    and role = (select public.current_user_role())
    and organization_id = (select private.current_org_id())
  )
  or (organization_id = (select private.current_org_id()) and (select public.is_owner()))
);
