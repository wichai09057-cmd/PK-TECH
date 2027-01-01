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


## Self-registration and owner approval

The Android app supports self-registration with email/password or phone/password. New registrations are created in Supabase Auth with `user_metadata.registration_status = PENDING_APPROVAL`; the app does **not** create a `profiles` row and does not grant an organization or role. A new account therefore cannot pass the app's profile gate or access organization data until the owner provisions it.

Owner approval procedure (Supabase Dashboard):
1. Open Authentication → Users and locate the new user. Confirm the requested name and contact details with the applicant.
2. Approve the account by creating its `public.profiles` row with the Auth user UUID, the correct existing organization UUID, full name, phone (required by the current schema), and an explicitly selected role.
3. For a technician, create/link its `public.technicians` row with `profile_id` set to that Auth user UUID.
4. Rejecting a request means leaving it without a profile or deleting the Auth user. Do not assign OWNER to ordinary signups.

The current app build implements the registration request and fail-closed profile gate. An in-app owner approval queue is not yet included; approval is performed in the Supabase dashboard. Phone signup also depends on enabling the Supabase Phone provider and configuring a real SMS provider/API key. The project currently has no Textlocal account/API key, so phone self-registration is intentionally blocked in the app with a clear message; phone sign-in remains available for already-created accounts. The registration screen defaults to email. Email signup may require email confirmation depending on the project's Auth settings. On Supabase hosted projects, the built-in email service may only deliver to authorized team-member addresses until custom SMTP is configured.
