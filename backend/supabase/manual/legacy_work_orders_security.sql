-- PK TECH: harden the currently deployed legacy work_orders schema.
-- Applies to the schema created by the earlier SQL Editor script:
-- profiles(role: owner/lead/technician), work_orders(status), work_order_assignments.
-- This is intentionally separate from the newer jobs-based cloud schema migration.

create index if not exists idx_work_order_assignments_technician_job
  on public.work_order_assignments (technician_id, work_order_id);

create or replace function public.guard_technician_work_order_update()
returns trigger
language plpgsql
security definer
set search_path = public
as $$
begin
  -- Owners and leads retain the permissions granted by their RLS policies.
  if public.current_user_role() in ('owner', 'lead') then
    return new;
  end if;

  -- Only an authenticated technician assigned to this exact work order may proceed.
  if auth.uid() is null
     or public.current_user_role() <> 'technician'
     or not exists (
       select 1
       from public.work_order_assignments a
       where a.work_order_id = old.id
         and a.technician_id = auth.uid()
     ) then
    raise exception 'Not allowed to update this work order'
      using errcode = '42501';
  end if;

  -- Technicians may change status only. Price, customer, address, description,
  -- schedule, creator and all other work-order fields are immutable to them.
  if (to_jsonb(new) - array['status', 'updated_at'])
     <> (to_jsonb(old) - array['status', 'updated_at']) then
    raise exception 'Technicians may update work-order status only'
      using errcode = '42501';
  end if;

  if new.status not in ('in_progress', 'completed') then
    raise exception 'Invalid technician work-order status'
      using errcode = '22023';
  end if;

  new.updated_at := now();
  return new;
end;
$$;

drop trigger if exists trg_guard_technician_work_order_update
  on public.work_orders;

create trigger trg_guard_technician_work_order_update
before update on public.work_orders
for each row
execute function public.guard_technician_work_order_update();

comment on function public.guard_technician_work_order_update() is
'PK TECH legacy schema: assigned technicians may update work-order status only; owner and lead updates remain governed by RLS.';
