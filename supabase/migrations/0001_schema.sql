-- GRIF Phase 1 schema (Supabase / PostgreSQL). No secrets or personal emails belong in this file.

create table profiles (
  id uuid primary key references auth.users on delete cascade,
  theme text not null default 'system' check (theme in ('light','dark','system')),
  created_at timestamptz not null default now()
);
create table user_roles (
  user_id uuid primary key references profiles on delete cascade,
  role text not null check (role = 'parent_admin')
);
create table caller_categories (
  id uuid primary key default gen_random_uuid(),
  user_id uuid references profiles on delete cascade, -- null = built in
  name text not null check (char_length(name) between 1 and 40),
  unique nulls not distinct (user_id, name)
);
insert into caller_categories (name) values ('Work'),('Family'),('Friend'),('Hospital'),('Prison'),('Wife'),('Side Chick'),('Son'),('Daughter'),('Mum'),('Dad'),('Sister'),('Brother'),('Doctor'),('Pastor'),('Lawyer'),('Landlord');

create table caller_profiles (
  id uuid primary key default gen_random_uuid(),
  user_id uuid not null default auth.uid() references profiles on delete cascade,
  category_id uuid not null references caller_categories,
  name text not null check (char_length(name) between 1 and 80),
  description text check (char_length(description) <= 500),
  picture_path text,
  ringtone text,
  unique (id, user_id)
);
create table scheduled_calls (
  id uuid primary key default gen_random_uuid(),
  user_id uuid not null default auth.uid() references profiles on delete cascade,
  caller_id uuid not null,
  scheduled_at timestamptz not null,
  ring_seconds int not null default 30 check (ring_seconds between 5 and 120),
  repeat_minutes int check (repeat_minutes >= 1),
  status text not null default 'inactive' check (status in ('inactive','active','paused','completed','cancelled')),
  foreign key (caller_id, user_id) references caller_profiles (id, user_id) on delete cascade
);
create index on scheduled_calls (user_id, scheduled_at);

create table trial_entitlements (
  user_id uuid primary key references profiles on delete cascade, -- one per account
  started_at timestamptz not null default now(),
  expires_at timestamptz not null default now() + interval '3 hours'
);
create table payment_transactions (
  id uuid primary key default gen_random_uuid(),
  user_id uuid not null references profiles,
  checkout_request_id text unique,
  mpesa_receipt text unique,
  usd_cents int not null default 500,
  amount_kes int not null check (amount_kes > 0),
  fx_rate numeric not null,
  fx_source text not null,
  fx_at timestamptz not null,
  status text not null default 'pending' check (status in ('pending','success','failed')),
  created_at timestamptz not null default now()
);
create table purchases (
  id uuid primary key default gen_random_uuid(),
  user_id uuid not null unique references profiles,
  transaction_id uuid not null unique references payment_transactions,
  refunded_at timestamptz,
  created_at timestamptz not null default now()
);
create table terms_versions (
  id int primary key,
  body text not null,
  sha256 text not null,
  published_at timestamptz not null default now()
);
create table terms_acceptances (
  user_id uuid not null references profiles,
  terms_id int not null references terms_versions,
  sha256 text not null,
  accepted_at timestamptz not null default now(),
  primary key (user_id, terms_id)
);
create table referral_codes (
  user_id uuid primary key references profiles,
  code text not null unique default substr(md5(gen_random_uuid()::text),1,10)
);
create table referrals (
  referred_id uuid primary key references profiles,
  referrer_id uuid not null references profiles,
  check (referred_id <> referrer_id)
);
create table commission_ledger (
  id uuid primary key default gen_random_uuid(),
  purchase_id uuid not null references purchases,
  beneficiary_id uuid references profiles, -- null = parent account
  usd_cents int not null,
  status text not null default 'pending' check (status in ('pending','available','paid','reversed')),
  unique nulls not distinct (purchase_id, beneficiary_id)
);
create table payout_accounts (
  user_id uuid primary key default auth.uid() references profiles,
  mpesa_phone text not null check (mpesa_phone ~ '^254[17][0-9]{8}$')
);
create table payout_transactions (
  id uuid primary key default gen_random_uuid(),
  user_id uuid not null references profiles,
  amount_kes int not null check (amount_kes > 0),
  mpesa_receipt text unique,
  status text not null default 'pending' check (status in ('pending','success','failed')),
  created_at timestamptz not null default now()
);
create table app_settings (key text primary key, value jsonb not null);
create table announcements (id uuid primary key default gen_random_uuid(), body text not null, created_at timestamptz not null default now());
create table audit_logs (id bigint generated always as identity primary key, actor uuid, action text not null, detail jsonb, at timestamptz not null default now());

-- Role checks. Admin powers also require multi-factor sign-in (aal2).
create function has_admin_role(uid uuid default auth.uid()) returns boolean language sql stable security definer set search_path = public as
$$ select exists (select 1 from user_roles where user_id = uid) $$;
create function is_admin() returns boolean language sql stable security definer set search_path = public as
$$ select has_admin_role() and coalesce(auth.jwt()->>'aal','') = 'aal2' $$;

-- Access = admin, live trial, or (paid, not refunded, latest terms accepted).
create function has_access(uid uuid) returns boolean language sql stable security definer set search_path = public as $$
  select has_admin_role(uid)
    or exists (select 1 from trial_entitlements where user_id = uid and expires_at > now())
    or (exists (select 1 from purchases where user_id = uid and refunded_at is null)
        and exists (select 1 from terms_acceptances where user_id = uid and terms_id = (select max(id) from terms_versions)))
$$;
create function my_access() returns boolean language sql stable security definer set search_path = public as
$$ select has_access(auth.uid()) $$;

create function guard_activation() returns trigger language plpgsql security definer set search_path = public as $$
begin
  if new.status = 'active' and not has_access(new.user_id) then
    raise exception 'ACCESS_REQUIRED';
  end if;
  return new;
end $$;
create trigger guard_activation before insert or update on scheduled_calls for each row execute function guard_activation();

create function start_trial() returns timestamptz language plpgsql security definer set search_path = public as $$
declare ends timestamptz;
begin
  if not exists (select 1 from auth.users where id = auth.uid() and email_confirmed_at is not null) then
    raise exception 'EMAIL_NOT_VERIFIED';
  end if;
  insert into trial_entitlements (user_id) values (auth.uid()) on conflict do nothing returning expires_at into ends;
  if ends is null then raise exception 'TRIAL_USED'; end if;
  return ends;
end $$;

create function accept_terms(version int) returns void language plpgsql security definer set search_path = public as $$
begin
  if version is distinct from (select max(id) from terms_versions) then raise exception 'OLD_TERMS'; end if;
  if not exists (select 1 from purchases where user_id = auth.uid() and refunded_at is null) then raise exception 'NO_PURCHASE'; end if;
  insert into terms_acceptances (user_id, terms_id, sha256)
    select auth.uid(), id, sha256 from terms_versions where id = version
    on conflict do nothing;
end $$;

-- Called only by the payment Edge Function after it has verified the M-Pesa result.
create function complete_payment(checkout text, receipt text, paid_kes int) returns void language plpgsql security definer set search_path = public as $$
declare t payment_transactions; p uuid; ref uuid;
begin
  select * into t from payment_transactions where checkout_request_id = checkout for update;
  if t.id is null or t.status <> 'pending' or paid_kes < t.amount_kes then return; end if;
  update payment_transactions set status = 'success', mpesa_receipt = receipt where id = t.id;
  insert into purchases (user_id, transaction_id) values (t.user_id, t.id) on conflict (user_id) do nothing returning id into p;
  if p is null then return; end if; -- duplicate payment: refund manually
  select referrer_id into ref from referrals where referred_id = t.user_id;
  if ref is null then
    insert into commission_ledger (purchase_id, usd_cents) values (p, 500);
  else
    insert into commission_ledger (purchase_id, beneficiary_id, usd_cents) values (p, ref, 400), (p, null, 100);
  end if;
  insert into referral_codes (user_id) values (t.user_id) on conflict do nothing;
end $$;

create function handle_new_user() returns trigger language plpgsql security definer set search_path = public as $$
begin
  insert into profiles (id) values (new.id);
  insert into referrals (referred_id, referrer_id)
    select new.id, user_id from referral_codes where code = new.raw_user_meta_data->>'referral_code';
  return new;
end $$;
create trigger on_auth_user_created after insert on auth.users for each row execute function handle_new_user();

revoke execute on function has_admin_role(uuid), has_access(uuid), complete_payment(text,text,int) from public, anon, authenticated;
revoke execute on function start_trial(), accept_terms(int), my_access() from public, anon;
grant execute on function complete_payment(text,text,int) to service_role;

-- Row-level security: everything is denied unless a policy allows it.
do $$ declare t text; begin
  for t in select tablename from pg_tables where schemaname = 'public' loop
    execute format('alter table %I enable row level security', t);
  end loop;
end $$;

create policy own_read on profiles for select using (id = auth.uid() or is_admin());
create policy own_theme on profiles for update using (id = auth.uid()) with check (id = auth.uid());
create policy cat_read on caller_categories for select using (user_id is null or user_id = auth.uid());
create policy cat_write on caller_categories for all using (user_id = auth.uid()) with check (user_id = auth.uid());
create policy own_callers on caller_profiles for all using (user_id = auth.uid())
  with check (user_id = auth.uid() and exists (select 1 from caller_categories c where c.id = category_id and (c.user_id is null or c.user_id = auth.uid())));
create policy own_calls on scheduled_calls for all using (user_id = auth.uid()) with check (user_id = auth.uid());
create policy own_trial on trial_entitlements for select using (user_id = auth.uid() or is_admin());
create policy own_tx on payment_transactions for select using (user_id = auth.uid() or is_admin());
create policy own_purchase on purchases for select using (user_id = auth.uid() or is_admin());
create policy read_terms on terms_versions for select using (true);
create policy own_accept on terms_acceptances for select using (user_id = auth.uid() or is_admin());
create policy own_code on referral_codes for select using (user_id = auth.uid() or is_admin());
create policy own_referred on referrals for select using (referrer_id = auth.uid() or is_admin());
create policy own_ledger on commission_ledger for select using (beneficiary_id = auth.uid() or is_admin());
create policy own_payout on payout_accounts for all using (user_id = auth.uid() and (not exists (select 1 from user_roles r where r.user_id = auth.uid()) or is_admin()))
  with check (user_id = auth.uid());
create policy role_self on user_roles for select using (user_id = auth.uid());
create policy own_payouts on payout_transactions for select using (user_id = auth.uid() or is_admin());
create policy read_news on announcements for select using (true);
create policy admin_news on announcements for all using (is_admin()) with check (is_admin());
create policy admin_settings on app_settings for all using (is_admin()) with check (is_admin());
create policy admin_audit on audit_logs for select using (is_admin());
