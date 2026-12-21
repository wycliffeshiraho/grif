# GRIF architecture (Phase 1)

## Parts
- **Android app:** Kotlin, Jetpack Compose, MVVM. Room caches schedules; AlarmManager rings them.
- **Backend:** Supabase Auth (verified email), PostgreSQL with row-level security, Edge Functions for M-Pesa.

## Planned layout
```
app/src/main/java/.../grif/
  data/      (Supabase client, Room, repositories)
  alarm/     (scheduler, receivers, boot recovery, notification)
  ui/        (theme, auth, dashboard, callers, schedule, incoming, payment, terms, referral, settings, admin)
supabase/migrations/   supabase/functions/   docs/
```

## Access rule
Parent admin, OR unexpired trial, OR (verified purchase AND latest Terms accepted). Enforced by a database trigger. Because alarms run on the phone, the app must also check `my_access()` or a cached expiry when an alarm fires. A modified app could still ring locally.

## Payments
Edge Function creates an STK push (sandbox first), records the exchange rate, source and time, then confirms the result with Daraja's status query before calling `complete_payment`. A callback alone is not trusted.

## Commissions
Referred sale: USD 4 to the direct referrer, USD 1 to the parent. No referrer: USD 5 to the parent (assumption). Fees, taxes and refunds: undecided; proposed to come from the parent share first, with a holding period before commissions become available.

## Android limits
- Notifications need permission on Android 13+.
- Exact alarms need user-granted or policy-permitted access; without it calls may ring late.
- Alarms must be restored after reboot. Some manufacturers' battery savers can still delay them.

## Administrator setup (run once in the Supabase SQL editor, never commit the email)
```sql
insert into user_roles select id, 'parent_admin' from auth.users where email = '<ADMIN_EMAIL>';
```
Admin actions also require multi-factor sign-in.

## Open before launch
- Google Play generally requires Play Billing for digital unlocks. Decide: Play Billing, or distribute the APK directly with M-Pesa.
- Make the Terms readable before payment too; acceptance stays after payment.
- Legal review (Kenya Data Protection Act, consumer law) and M-Pesa payout approval.
- Rate limiting and audit logging are not built yet. New email addresses can obtain new trials.

## Phases
1 Architecture and database (schema written, not yet run or tested). 2 Branding, UI, themes. 3 Auth. 4 Callers. 5 Scheduling and calls. 6 Limits and trial. 7 Payments. 8 Terms. 9 Referrals. 10 Admin. 11 Security and tests. 12 Builds.
