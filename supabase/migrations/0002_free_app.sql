-- GRIF is now free: remove payments, trial, referrals and payouts.

drop trigger guard_activation on scheduled_calls;
drop function guard_activation(), start_trial(), my_access(), has_access(uuid), complete_payment(text,text,int);

create or replace function handle_new_user() returns trigger language plpgsql security definer set search_path = public as $$
begin
  insert into profiles (id) values (new.id);
  return new;
end $$;

-- Terms are now accepted at sign-up.
create or replace function accept_terms(version int) returns void language plpgsql security definer set search_path = public as $$
begin
  if version is distinct from (select max(id) from terms_versions) then raise exception 'OLD_TERMS'; end if;
  insert into terms_acceptances (user_id, terms_id, sha256)
    select auth.uid(), id, sha256 from terms_versions where id = version
    on conflict do nothing;
end $$;

drop table commission_ledger, payout_transactions, payout_accounts, referrals, referral_codes,
  purchases, payment_transactions, trial_entitlements;
