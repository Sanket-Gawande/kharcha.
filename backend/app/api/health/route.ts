import { json, route } from "@/lib/http";

export const runtime = "nodejs";
export const dynamic = "force-dynamic";

export const GET = route(async () => json({ ok: true, service: "kharcha-api", time: new Date().toISOString() }));
