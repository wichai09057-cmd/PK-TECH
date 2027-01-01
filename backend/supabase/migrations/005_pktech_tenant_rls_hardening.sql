-- PK TECH tenant isolation hardening for the live legacy-compatible schema.
-- All predicates derive organization_id from the authenticated profile.
drop policy if exists customer_read on public.customers;
create policy customer_read on public.customers
for select to authenticated
using (
  organization_id = (select p.organization_id from public.profiles p where p.id = (select auth.uid()))
  and (select public.is_manager())
);

drop policy if exists customer_insert on public.customers;
create policy customer_insert on public.customers
for insert to authenticated
with check (
  organization_id = (select p.organization_id from public.profiles p where p.id = (select auth.uid()))
  and (select public.is_manager())
);

drop policy if exists customer_update on public.customers;
create policy customer_update on public.customers
for update to authenticated
using (
  organization_id = (select p.organization_id from public.profiles p where p.id = (select auth.uid()))
  and (select public.is_manager())
)
with check (
  organization_id = (select p.organization_id from public.profiles p where p.id = (select auth.uid()))
  and (select public.is_manager())
);

drop policy if exists customer_delete on public.customers;
create policy customer_delete on public.customers
for delete to authenticated
using (
  organization_id = (select p.organization_id from public.profiles p where p.id = (select auth.uid()))
  and (select public.is_owner())
);

drop policy if exists jobs_manage on public.jobs;
create policy jobs_manage on public.jobs
for all to authenticated
using (
  organization_id = (select p.organization_id from public.profiles p where p.id = (select auth.uid()))
  and (select public.is_manager())
)
with check (
  organization_id = (select p.organization_id from public.profiles p where p.id = (select auth.uid()))
  and (select public.is_manager())
);

drop policy if exists profile_read on public.profiles;
create policy profile_read on public.profiles
for select to authenticated
using (
  id = (select auth.uid())
  or (
    organization_id = (select p.organization_id from public.profiles p where p.id = (select auth.uid()))
    and (select public.is_manager())
  )
);

drop policy if exists profile_update on public.profiles;
create policy profile_update on public.profiles
for update to authenticated
using (
  id = (select auth.uid())
  or (
    organization_id = (select p.organization_id from public.profiles p where p.id = (select auth.uid()))
    and (select public.is_owner())
  )
)
with check (
  (
    id = (select auth.uid())
    and role = (select p.role from public.profiles p where p.id = (select auth.uid()))
    and organization_id = (select p.organization_id from public.profiles p where p.id = (select auth.uid()))
  )
  or (
    organization_id = (select p.organization_id from public.profiles p where p.id = (select auth.uid()))
    and (select public.is_owner())
  )
);
