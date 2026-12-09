// =============================================================================
// JelajahKota — Supabase Edge Function: delete-account
// Authenticates caller JWT, removes all owned Storage objects (avatars &
// visitor-photos) via Storage Admin API, then deletes the user from auth.users
// (cascading cleanly to profiles, public_profiles, reviews, votes, reports,
// favorites, visit_plans, and visitor_photos).
// =============================================================================

import { createClient, type SupabaseClient } from "npm:@supabase/supabase-js@2";

const corsHeaders = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Headers": "authorization, x-client-info, apikey, content-type",
  "Access-Control-Allow-Methods": "POST, OPTIONS",
};

function jsonResponse(body: Record<string, unknown>, status: number): Response {
  return new Response(JSON.stringify(body), {
    status,
    headers: { ...corsHeaders, "Content-Type": "application/json" },
  });
}

async function listAllPathsUnderPrefix(
  adminClient: SupabaseClient,
  bucket: string,
  prefix: string,
): Promise<string[]> {
  const collected: string[] = [];
  const queue: string[] = [prefix];

  while (queue.length > 0) {
    const currentFolder = queue.shift()!;
    let offset = 0;
    const limit = 100;

    while (true) {
      const { data, error } = await adminClient.storage
        .from(bucket)
        .list(currentFolder, { limit, offset });

      if (error || !data || data.length === 0) {
        break;
      }

      for (const item of data) {
        const fullPath = `${currentFolder}/${item.name}`;
        // Supabase Storage list returns id === null for virtual subfolders
        if (item.id === null) {
          queue.push(fullPath);
        } else {
          collected.push(fullPath);
        }
      }

      if (data.length < limit) {
        break;
      }
      offset += limit;
    }
  }

  return collected;
}

async function purgeUserBucket(
  adminClient: SupabaseClient,
  bucket: string,
  userId: string,
): Promise<void> {
  const paths = await listAllPathsUnderPrefix(adminClient, bucket, userId);
  if (paths.length === 0) return;

  // Delete in batches of 100 objects
  for (let i = 0; i < paths.length; i += 100) {
    const batch = paths.slice(i, i + 100);
    await adminClient.storage.from(bucket).remove(batch);
  }
}

Deno.serve(async (req: Request): Promise<Response> => {
  if (req.method === "OPTIONS") {
    return new Response("ok", { headers: corsHeaders });
  }

  if (req.method !== "POST") {
    return jsonResponse({ error: "Method not allowed" }, 405);
  }

  const supabaseUrl = Deno.env.get("SUPABASE_URL");
  const supabaseServiceRoleKey = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY");

  if (!supabaseUrl || !supabaseServiceRoleKey) {
    return jsonResponse({ error: "Server configuration incomplete" }, 500);
  }

  const authHeader = req.headers.get("Authorization");
  if (!authHeader || !authHeader.toLowerCase().startsWith("bearer ")) {
    return jsonResponse({ error: "Unauthorized" }, 401);
  }
  const jwt = authHeader.slice(7).trim();
  if (!jwt) {
    return jsonResponse({ error: "Unauthorized" }, 401);
  }

  try {
    // 1. Use service-role admin client strictly inside Edge Function runtime
    const adminClient = createClient(supabaseUrl, supabaseServiceRoleKey, {
      auth: { persistSession: false, autoRefreshToken: false },
    });

    // 2. Verify caller identity against GoTrue using their bearer JWT (never trust client userId)
    const { data: userData, error: userError } = await adminClient.auth.getUser(jwt);
    if (userError || !userData?.user) {
      return jsonResponse({ error: "Invalid or expired session" }, 401);
    }

    const userId = userData.user.id;

    // 3. Remove user's Storage objects via official Storage API (never direct SQL)
    await Promise.allSettled([
      purgeUserBucket(adminClient, "avatars", userId),
      purgeUserBucket(adminClient, "visitor-photos", userId),
    ]);

    // 4. Delete auth user (triggers ON DELETE CASCADE across all owned tables)
    const { error: deleteError } = await adminClient.auth.admin.deleteUser(userId);
    if (deleteError) {
      return jsonResponse({ error: "Failed to delete user account" }, 500);
    }

    return jsonResponse({ deleted: true }, 200);
  } catch {
    return jsonResponse({ error: "Unexpected error while deleting account" }, 500);
  }
});
