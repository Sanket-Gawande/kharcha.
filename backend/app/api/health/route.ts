import { getDb } from "@/lib/db";
import { json, query, route } from "@/lib/http";

export const runtime = "nodejs";
export const dynamic = "force-dynamic";

/** ?warm=1 also opens the database connection, so the login that follows skips the cold start. */
export const GET = route(async (req) => {
  if (query(req).get("warm") === "1") await getDb().catch(() => undefined);
  return json({ ok: true, service: "kharcha-api", time: new Date().toISOString() });
});
