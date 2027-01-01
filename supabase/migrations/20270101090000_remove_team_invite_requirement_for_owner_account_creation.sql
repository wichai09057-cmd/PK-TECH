-- Owner-created team accounts are provisioned by the authenticated
-- owner-create-team-account Edge Function. Do not require a self-service
-- invitation code in the auth.users trigger.
CREATE OR REPLACE FUNCTION public.handle_new_user()
RETURNS trigger
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path TO 'public'
AS $function$
begin
  return new;
end;
$function$;

-- The current owner Edge Function uses "supervisor" for team leads.
ALTER TABLE public.profiles DROP CONSTRAINT IF EXISTS profiles_role_check;
ALTER TABLE public.profiles
  ADD CONSTRAINT profiles_role_check
  CHECK (role = ANY (ARRAY['owner'::text, 'lead'::text, 'supervisor'::text, 'technician'::text]));
