# YATRA Supabase Setup Guide

1. **Local Android Configuration (`local.properties`, gitignored):**
   - Copy `local.properties.example` values into `local.properties` and populate:
     - `SUPABASE_URL` (project HTTPS URL)
     - `SUPABASE_ANON_KEY` (public anon or `sb_publishable_...` key — never use `service_role` or `sb_secret_...` in the Android client)
   - `app/build.gradle.kts` injects `BuildConfig.SUPABASE_URL` and `BuildConfig.SUPABASE_ANON_KEY` (also accepting `SUPABASE_PUBLISHABLE_KEY` as a fallback property/env name).

2. **Database Schema & RLS Migrations (apply in Supabase SQL Editor):**
   - Consolidated baseline: `supabase/schema.sql`
   - Or incremental migrations in order:
     1. `supabase/phase4_booking_payments.sql`
     2. `supabase/phase5_seats.sql`
     3. `supabase/phase7_location.sql`

3. **Security Notes:**
   - Never commit `.env`, `local.properties`, `SUPABASE_SECRET_KEY`, `service_role` keys, or PostgreSQL database passwords.
   - `SupabaseConfig.isConfigured` rejects `service_role` and `sb_secret_` keys client-side.
