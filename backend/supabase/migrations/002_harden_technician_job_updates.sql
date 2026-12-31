-- PK TECH cloud security hardening
-- Apply after 001_initial_schema.sql.
-- Technicians may update only the status/timestamps of jobs assigned to them.

drop policy if exists job_technician_status_update on public.jobs;
create policy job_technician_status_update on public.jobs
for update to authenticated
using (
  organization_id = public.current_org_id()
  and assigned_technician_id = public.current_technician_id()
)
with check (
  organization_id = public.current_org_id()
  and assigned_technician_id = public.current_technician_id()
);

create or replace function public.guard_technician_job_update()
returns trigger
language plpgsql
security definer
set search_path = public
as $$
begin
  -- Managers are governed by the existing manager policy.
  if public.is_manager() then
    return new;
  end if;

  if auth.uid() is null
     or old.organization_id <> public.current_org_id()
     or old.assigned_technician_id is distinct from public.current_technician_id() then
    raise exception 'Not allowed to update this job' using errcode = '42501';
  end if;

  -- A technician cannot change assignment, customer, address, price,
  -- description, or any other business field.
  if (to_jsonb(new) - array['status', 'updated_at', 'completed_at'])
     <> (to_jsonb(old) - array['status', 'updated_at', 'completed_at']) then
    raise exception 'Technicians may update job status only' using errcode = '42501';
  end if;

  if new.status not in ('IN_PROGRESS', 'COMPLETED') then
    raise exception 'Invalid technician job status' using errcode = '22023';
  end if;

  new.updated_at := now();
  if new.status = 'COMPLETED' then
    new.completed_at := coalesce(new.completed_at, now());
  else
    new.completed_at := null;
  end if;
  return new;
end;
$$;

drop trigger if exists trg_guard_technician_job_update on public.jobs;
create trigger trg_guard_technician_job_update
before update on public.jobs
for each row execute function public.guard_technician_job_update();

comment on function public.guard_technician_job_update() is
'Restricts technician updates to status fields on their assigned jobs.';
