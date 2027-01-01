-- Technician codes, daily attendance and per-person cash advances.
alter table public.technicians
  add column if not exists technician_code text;

update public.technicians
set technician_code = 'PK-' || upper(substr(replace(id::text, '-', ''), 1, 8))
where technician_code is null or btrim(technician_code) = '';

alter table public.technicians
  alter column technician_code set not null;

create unique index if not exists technicians_org_code_unique
  on public.technicians(organization_id, technician_code);

alter table public.work_logs
  add column if not exists is_present boolean not null default true,
  add column if not exists clock_in text not null default '',
  add column if not exists clock_out text not null default '',
  add column if not exists advance_satang bigint not null default 0
    check (advance_satang >= 0);

create index if not exists work_logs_org_tech_date
  on public.work_logs(organization_id, technician_id, work_date desc);
