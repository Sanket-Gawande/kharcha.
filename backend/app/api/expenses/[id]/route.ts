import { z } from "zod";
import { requireAuth } from "@/lib/auth";
import { deleteExpense, getExpense, present, updateExpense } from "@/lib/expenses";
import { ApiError, json, parse, readJson, route } from "@/lib/http";
import { amountSchema, categorySchema, dateSchema, idSchema, noteSchema } from "@/lib/validate";

export const runtime = "nodejs";
export const dynamic = "force-dynamic";

type Ctx = { params: Promise<{ id: string }> };

export const GET = route<Ctx>(async (req, ctx) => {
  await requireAuth(req);
  const id = parse(idSchema, (await ctx.params).id);
  return json({ expense: present(await getExpense(id)) });
});

const Patch = z
  .object({ amount: amountSchema, category: categorySchema, note: noteSchema, date: dateSchema })
  .partial()
  .strict();

export const PATCH = route<Ctx>(async (req, ctx) => {
  await requireAuth(req);
  const id = parse(idSchema, (await ctx.params).id);
  const b = await readJson(req, Patch);
  if (Object.keys(b).length === 0) throw new ApiError(400, "validation_failed", "Nothing to update");
  const updated = await updateExpense(id, {
    ...(b.amount !== undefined && { amountPaise: b.amount }),
    ...(b.category !== undefined && { category: b.category }),
    ...(b.note !== undefined && { note: b.note }),
    ...(b.date !== undefined && { date: b.date }),
  });
  return json({ expense: present(updated) });
});

export const DELETE = route<Ctx>(async (req, ctx) => {
  await requireAuth(req);
  const id = parse(idSchema, (await ctx.params).id);
  await deleteExpense(id);
  return json({ ok: true });
});
