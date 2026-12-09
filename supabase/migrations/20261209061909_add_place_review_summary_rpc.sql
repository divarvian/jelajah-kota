-- =============================================================================
-- JelajahKota — Accurate Server-Side Review Aggregates RPC
-- Computes exact total review count, mean rating, and 5★..1★ breakdown across
-- ALL reviews of a destination regardless of client pagination offset.
--
-- Uses SECURITY INVOKER so PostgreSQL RLS policies on public.reviews and
-- public.places are enforced transparently for both anon and authenticated callers.
-- =============================================================================

create or replace function public.get_place_review_summary(p_place_id text)
returns table (
    total_count integer,
    average_rating numeric(3, 2),
    star_5 integer,
    star_4 integer,
    star_3 integer,
    star_2 integer,
    star_1 integer
)
language sql
stable
security invoker
set search_path = public
as $$
    select
        count(r.id)::integer as total_count,
        coalesce(round(avg(r.rating)::numeric, 2), 0.00)::numeric(3, 2) as average_rating,
        count(*) filter (where round(r.rating)::integer = 5)::integer as star_5,
        count(*) filter (where round(r.rating)::integer = 4)::integer as star_4,
        count(*) filter (where round(r.rating)::integer = 3)::integer as star_3,
        count(*) filter (where round(r.rating)::integer = 2)::integer as star_2,
        count(*) filter (where round(r.rating)::integer = 1)::integer as star_1
    from public.reviews r
    where r.place_id = p_place_id;
$$;

revoke all on function public.get_place_review_summary(text) from public;
grant execute on function public.get_place_review_summary(text) to anon, authenticated;
