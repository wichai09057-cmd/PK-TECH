# PK TECH Cloud backend (Supabase)

This folder defines the first cloud database contract for PK TECH. It is a foundation, not a claim that the Android app is already connected or production-ready.

## 1. Create the cloud project

1. Create a Supabase project in the business owner's account.
2. Choose a strong database password and keep it private.
3. Open **SQL Editor** and run `migrations/001_initial_schema.sql`, then run `migrations/002_harden_technician_job_updates.sql`.
4. In **Authentication → Providers**, enable Phone if the team will sign in with phone numbers. Configure an SMS provider and test delivery before inviting staff.
5. In **Project Settings → API**, copy the Project URL and **publishable key** for Android configuration.

Never put a Supabase secret/service-role key in the Android app, GitHub, screenshots, or chat. The publishable key is designed for mobile clients; Row Level Security (RLS) is what protects each organization's data.

## 2. First owner and organization

Create the first owner account through Supabase Auth using the phone sign-in method configured above. Then run a one-time SQL statement as the project administrator, replacing the values with the new Auth user's UUID and the actual business name:

```sql
with new_org as (
  insert into public.organizations (name)
  values ('PK TECH')
  returning id
)
insert into public.profiles (id, organization_id, full_name, phone, role)
select
  'AUTH_USER_UUID'::uuid,
  new_org.id,
  'OWNER_DISPLAY_NAME',
  '+66XXXXXXXXX',
  'OWNER'
from new_org;
```

Do not create staff by inserting arbitrary profile rows. Staff provisioning should be performed by a trusted owner-only server/Edge Function that creates the Auth user and profile together. That provisioning endpoint is a required follow-up before inviting supervisors and technicians.

## 3. Data model and access boundaries

- OWNER: organization administration, staff, jobs, customers, finance, wages and reports.
- SUPERVISOR: operational records, staff, jobs, customers and wage records; no finance ledger access.
- TECHNICIAN: assigned jobs, related customer contact details, job updates and own work logs.
- All business records carry an organization UUID. RLS policies scope queries to the signed-in user's organization.
- Money is stored as integer satang. Record IDs are UUIDs so the device can create records while offline.
- Deleted records use `deleted_at` so a future sync process can propagate deletions.

## 4. Android connection and offline-first plan

The Android app must keep Room as its local source of truth. The cloud integration will:
1. Create local UUIDs and an outbox/change queue in the same Room transaction as each user edit.
2. Use WorkManager with network constraints to upload queued changes.
3. Pull server changes using a per-organization sync cursor and update Room.
4. Retry transient failures with backoff; retain pending changes while offline.
5. Use server-side authorization and deterministic conflict rules. Never silently overwrite a newer server record.
6. Show sync state and last successful sync time in the app.

The current Android app has not yet implemented these cloud steps. Existing numeric Room primary keys need a safe migration/mapping to UUIDs before syncing existing customer/job/technician/finance/work-log data.

## 5. Required verification before production

- Test OWNER, SUPERVISOR and TECHNICIAN access with separate Auth accounts.
- Verify cross-organization reads and writes are denied.
- Verify technicians cannot read the finance ledger or another technician's assigned jobs.
- Test offline create/update/delete, retry, duplicate delivery, conflict resolution and reinstall/restore.
- Configure Storage policies before enabling job photo uploads.
- Review RLS policies and database backups before real customer or payroll data is entered.

## Current status

Schema and initial RLS policies plus technician job-update hardening are committed. The SQL migrations still need to be applied in the Supabase dashboard. Supabase Auth provisioning, Android SDK/auth integration, Room migration/outbox, background synchronization, conflict handling, Storage and end-to-end security tests are still pending.
