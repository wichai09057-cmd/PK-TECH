# PK TECH Supabase backend setup

## Important: inspect the existing project before applying SQL

The Android client expects these public tables and columns from migration 001:
- `profiles(id, organization_id, full_name, phone, role, is_active)`
- `organizations`
- `technicians`
- `customers`
- `jobs`
- `job_events`
- `finance_entries`
- `work_logs`

The existing Supabase project may already contain older tables such as `work_orders`, `transactions`, or `technician_wages`. Do not run the migrations blindly on a live database until its columns and policies have been checked and a backup has been taken. These migrations create the new schema; they do not automatically convert legacy table structures.

## Migration order

Run in Supabase SQL Editor, one file at a time, only after reviewing the warning above:

1. [001_initial_schema.sql](migrations/001_initial_schema.sql)
2. [002_harden_technician_job_updates.sql](migrations/002_harden_technician_job_updates.sql)

## Phone authentication

1. In Supabase Dashboard, open Authentication → Sign In / Providers → Phone and enable Phone.
2. Create each user in Authentication with a phone number in international format (Thailand: +66...), and set a password.
3. Create a row in `public.profiles` for that exact Auth user UUID. Set `organization_id` to an existing organization UUID, `full_name`, `phone`, and one role: `OWNER`, `SUPERVISOR`, or `TECHNICIAN`.
4. Link technician accounts to a row in `public.technicians` by setting `profile_id` to the same Auth user UUID.
5. Never put a Supabase service-role key in the Android app. The app uses only the publishable key and the signed-in user's access token; Row Level Security must remain enabled.

## Current Android scope

The Android project includes Room local storage for customers, technicians, jobs, finance entries and work logs. This provides local CRUD/offline data storage. The current branch also uses Supabase phone/password authentication and role-aware dashboard visibility.

An organization-scoped Supabase REST client foundation is now present in `SupabaseCloudClient.kt`. It sends the signed-in user's access token, scopes reads/writes/deletes by the verified `organization_id`, and leaves Row Level Security as the server-side authorization boundary. It is not yet connected to the Room repositories or an offline outbox. Full bidirectional multi-device sync, stable local-to-cloud UUID mapping, conflict resolution, secure session refresh and live testing against the actual Supabase schema still require implementation. Do not treat a successful APK build as proof that cloud sync is complete.
