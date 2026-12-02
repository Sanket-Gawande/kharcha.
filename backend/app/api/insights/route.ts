import { requireAuth } from "@/lib/auth";
import { json, parse, query, route } from "@/lib/http";
import { buildInsights } from "@/lib/insights";
import { monthOf, todayIn } from "@/lib/months";
import { dateSchema, monthSchema } from "@/lib/validate";

export const runtime = "nodejs";
export const dynamic = "force-dynamic";

/** GET ?month=YYYY-MM&today=YYYY-MM-DD → numbers for the Insights screen. */
export const GET = route(async (req) => {
  await requireAuth(req);
  const q = query(req);
  const today = parse(dateSchema, q.get("today") ?? todayIn());
  const month = parse(monthSchema, q.get("month") ?? monthOf(today));
  return json(await buildInsights(month, today));
});
