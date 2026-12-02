import { z } from "zod";
import { requireAuth } from "@/lib/auth";
import { getCategories, saveCategories } from "@/lib/categories";
import { json, readJson, route } from "@/lib/http";
import { categorySchema } from "@/lib/validate";

export const runtime = "nodejs";
export const dynamic = "force-dynamic";

export const GET = route(async (req) => {
  await requireAuth(req);
  return json({ categories: await getCategories() });
});

const Body = z.object({
  categories: z
    .array(categorySchema)
    .min(1)
    .max(30)
    .refine((l) => new Set(l.map((c) => c.toLowerCase())).size === l.length, "names must be unique"),
});

/** Replace the category list (order is kept; the app colours the first 8). */
export const PUT = route(async (req) => {
  await requireAuth(req);
  const { categories } = await readJson(req, Body);
  return json({ categories: await saveCategories(categories) });
});
