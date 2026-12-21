# GRIF architecture

GRIF is free. There are no purchases, trial, referrals or payouts.

## Parts
- **Android app:** Kotlin, Jetpack Compose, MVVM. Room caches schedules; AlarmManager rings them.
- **Backend:** Supabase Auth (verified email) and PostgreSQL with row-level security.

## Planned layout
```
app/src/main/java/.../grif/
  data/  alarm/  ui/ (theme, auth, dashboard, callers, schedule, incoming, follow, terms, settings, admin)
supabase/migrations/   docs/
```

## Access and following
Every verified user can activate calls. Terms are accepted at sign-up.
YouTube and Instagram buttons are optional: skippable, never checked, never rewarded, nothing locks. They also appear in Settings, with a dismissible occasional reminder.

## Android limits
- Notifications need permission on Android 13+.
- Exact alarms need permitted access; without it calls may ring late.
- Alarms must be restored after reboot. Battery savers can delay them.

## Administrator setup (run once in the Supabase SQL editor, never commit the email)
```sql
insert into user_roles select id, 'parent_admin' from auth.users where email = '<ADMIN_EMAIL>';
```
Admin actions require multi-factor sign-in.

## Open before launch
- Privacy Policy, Terms and legal review (Kenya Data Protection Act).
- Rate limiting and audit logging.

## Phases
1. Architecture and database (run migrations in order; not yet tested)
2. Branding, UI, themes
3. Sign-up, login, Terms
4. Callers
5. Scheduling and simulated calls
6. Follow screen
7. Admin
8. Security and tests
9. Builds
