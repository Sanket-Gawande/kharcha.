import { randomUUID } from "node:crypto";
import { z } from "zod";
import { requireAuth } from "@/lib/auth";
import { createExpense, listMonths, present } from "@/lib/expenses";
import { json, parse, query, readJson, route } from "@/lib/http";
import { monthOf, todayIn } from "@/lib/months";
import { amountSchema, categorySchema, dateSchema, idSchema, monthSchema, noteSchema } from "@/lib/validate";

export const runtime = "nodejs";
export const dynamic = "force-dynamic";

/** GET ?month=YYYY-MM → that month's expenses, oldest first. */
export const GET = route(async (req) => {
  await requireAuth(req);
  const month = parse(monthSchema, query(req).get("month") ?? monthOf(todayIn()));
  const items = await listMonths(month, month);
  return json({ month, items: items.map(present) });
});

const Body = z.object({
  /** Client-made id (UUID) so a retried request never creates a duplicate. */
  id: idSchema.optional(),
  amount: amountSchema,
  category: categorySchema,
  note: noteSchema.default(""),
  date: dateSchema,
});

export const POST = route(async (req) => {
  await requireAuth(req);
  const b = await readJson(req, Body);
  const { expense, created } = await createExpense({
    id: b.id ?? randomUUID(),
    date: b.date,
    amountPaise: b.amount,
    category: b.category,
    note: b.note,
  });
  return json({ expense: present(expense) }, created ? 201 : 200);
});
