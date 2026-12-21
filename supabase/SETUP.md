# Supabase Setup Guide for TIMEFLOW

TIMEFLOW replaces Firebase completely with **Supabase** (PostgreSQL + Auth + PostgREST + Realtime + Storage + Edge Functions) while remaining **100% offline-first** with Room as the local source of truth.

> **Free-tier Note**: Supabase Free organizations allow up to **2 active projects**. If your organization already has 2 active projects (e.g., `sonaM.1` and `soniq-chat`), pause one project or upgrade the organization before creating `timeflow`.

## 1. Create the Supabase Project
1. Open [Supabase Dashboard](https://supabase.com/dashboard) → **New Project**.
2. Name: `timeflow`, Region: **South Asia (Mumbai) `ap-south-1`** (lowest latency for Sri Lanka).
3. Copy your **Project URL** (`https://<ref>.supabase.co`) and **Publishable / Anon Key** (never copy the `service_role` key into the Android app!).

## 2. Apply Database Migrations
Using the Supabase CLI:
```bash
supabase link --project-ref <YOUR_PROJECT_REF>
supabase db push
```
Or run these SQL files in order inside the **SQL Editor**:
1. `supabase/migrations/0001_initial_schema.sql`
2. `supabase/migrations/0002_rls_and_functions.sql`
3. `supabase/migrations/0003_realtime_and_storage.sql`

## 3. Verify Row Level Security (RLS)
Run `supabase/tests/rls_verification.sql` in the SQL Editor (it runs inside a rolled-back transaction and asserts zero cross-user leakage).

## 4. Deploy `delete-account` Edge Function (Optional, Recommended)
```bash
supabase functions deploy delete-account
```

## 5. Configure Android & GitHub Actions Secrets
- **Local builds**: Copy `local.properties.example` → `local.properties` and set:
  ```properties
  SUPABASE_URL=https://<YOUR_PROJECT_REF>.supabase.co
  SUPABASE_ANON_KEY=<YOUR_PUBLISHABLE_OR_ANON_KEY>
  ```
- **GitHub Actions CI**: Add repository secrets `SUPABASE_URL` and `SUPABASE_ANON_KEY`. When omitted, TIMEFLOW compiles and runs in full offline-only mode automatically.

## 6. Auth Redirect Configuration
In **Authentication → URL Configuration**:
- Add redirect URL: `timeflow://auth-callback`
- Enable Email provider (and optionally configure email templates/confirmations).
