-- =============================================================================
-- JelajahKota — Revoke API Role EXECUTE Privileges on SECURITY DEFINER Triggers
-- Resolves Supabase database linter warnings:
--   - 0028_anon_security_definer_function_executable
--   - 0029_authenticated_security_definer_function_executable
--
-- PostgreSQL fires triggers without checking EXECUTE privileges for the calling
-- session role at runtime. Revoking EXECUTE from PUBLIC, anon, and authenticated
-- removes unnecessary API exposure while keeping all triggers functional.
-- =============================================================================

revoke all on function public.handle_new_user() from public, anon, authenticated;
revoke all on function public.handle_auth_user_email_updated() from public, anon, authenticated;
revoke all on function public.sync_public_profile() from public, anon, authenticated;
revoke all on function public.sync_place_review_stats() from public, anon, authenticated;
revoke all on function public.sync_review_helpful_count() from public, anon, authenticated;
