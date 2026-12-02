import { z } from "zod";
import { requireAuth } from "@/lib/auth";
import { clearBudget, effectiveBudget, setBudget } from "@/lib/budgets";
import { json, parse, readJson, route } from "@/lib/http";
import { paiseToRupees, amountSchema, monthSchema } from "@/lib/validate";

export const runtime = "nodejs";
export const dynamic = "force-dynamic";

type Ctx = { params: Promise<{ month: string }> };

async function present(month: string) {
  const b = await effectiveBudget(month);
  return {
    month,
    amount: b.amountPaise === null ? null : paiseToRupees(b.amountPaise),
    source: b.source,
    fromMonth: b.fromMonth,
  };
}

/** Effective budget: this month's own, else carried from the latest earlier month. */
export const GET = route<Ctx>(async (req, ctx) => {
  await requireAuth(req);
  const month = parse(monthSchema, (await ctx.params).month);
  return json(await present(month));
});

export const PUT = route<Ctx>(async (req, ctx) => {
  await requireAuth(req);
  const month = parse(monthSchema, (await ctx.params).month);
  const { amount } = await readJson(req, z.object({ amount: amountSchema }));
  await setBudget(month, amount);
  return json(await present(month));
});

/** Remove this month's own budget so the previous one carries over again. */
export const DELETE = route<Ctx>(async (req, ctx) => {
  await requireAuth(req);
  const month = parse(monthSchema, (await ctx.params).month);
  await clearBudget(month);
  return json(await present(month));
});
