import { requireAuth } from "@/lib/auth";
import { collections } from "@/lib/db";
import { json, route } from "@/lib/http";

export const runtime = "nodejs";
export const dynamic = "force-dynamic";

export const GET = route(async (req) => {
  const session = await requireAuth(req);
  const { devices } = await collections();
  const list = await devices.find({ revoked: false }).sort({ createdAt: 1 }).toArray();
  return json({
    devices: list.map((d) => ({
      id: d._id,
      name: d.name,
      createdAt: d.createdAt.toISOString(),
      lastSeenAt: d.lastSeenAt.toISOString(),
      current: d._id === session.deviceId,
    })),
  });
});
