import { requireAuth } from "@/lib/auth";
import { collections } from "@/lib/db";
import { ApiError, json, parse, route } from "@/lib/http";
import { idSchema } from "@/lib/validate";

export const runtime = "nodejs";
export const dynamic = "force-dynamic";

type Ctx = { params: Promise<{ id: string }> };

/** Sign a phone out for good (it must be set up again with the PIN). */
export const DELETE = route<Ctx>(async (req, ctx) => {
  await requireAuth(req);
  const id = parse(idSchema, (await ctx.params).id);
  const { devices } = await collections();
  const res = await devices.updateOne({ _id: id, revoked: false }, { $set: { revoked: true } });
  if (res.matchedCount === 0) throw new ApiError(404, "not_found", "Device not found");
  return json({ ok: true });
});
