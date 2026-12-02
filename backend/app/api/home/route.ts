import { requireAuth } from "@/lib/auth";
import { effectiveBudget } from "@/lib/budgets";
import { getCategories } from "@/lib/categories";
import { listMonths, present } from "@/lib/expenses";
import { json, parse, query, route } from "@/lib/http";
import { budgetSummary } from "@/lib/insights";
import { monthOf, todayIn } from "@/lib/months";
import { dateSchema, monthSchema } from "@/lib/validate";

export const runtime = "nodejs";
export const dynamic = "force-dynamic";

/** Everything the Home screen needs in one round trip. ?month=YYYY-MM&today=YYYY-MM-DD */
export const GET = route(async (req) => {
  await requireAuth(req);
  const q = query(req);
  const today = parse(dateSchema, q.get("today") ?? todayIn());
  const month = parse(monthSchema, q.get("month") ?? monthOf(today));
  const [items, budget, categories] = await Promise.all([listMonths(month, month), effectiveBudget(month), getCategories()]);
  return json({
    summary: budgetSummary(items, budget, month, today),
    items: items.map(present),
    categories,
  });
});
