import { z } from "zod";
import { issueToken, requireAuth } from "@/lib/auth";
import { collections } from "@/lib/db";
import { hashPin, verifyPin } from "@/lib/crypto";
import { ApiError, json, readJson, route } from "@/lib/http";
import { assertNotLocked, clearFailures, POLICIES, recordFailure } from "@/lib/rateLimit";
import { pinSchema } from "@/lib/validate";

export const runtime = "nodejs";
export const dynamic = "force-dynamic";

const Body = z.object({ currentPin: pinSchema, newPin: pinSchema });

/** Change PIN. Signs out every other session; returns a fresh token for this one. */
export const POST = route(async (req) => {
  const session = await requireAuth(req);
  const body = await readJson(req, Body);
  const pinKey = `pin:device:${session.deviceId}`;
  await assertNotLocked(pinKey);

  const { owner } = await collections();
  const ownerDoc = await owner.findOne({ _id: "owner" });
  if (!ownerDoc || !(await verifyPin(body.currentPin, ownerDoc.pinHash))) {
    const { attemptsLeft, retryAfterSec } = await recordFailure(pinKey, POLICIES.pin);
    if (attemptsLeft === 0) throw new ApiError(429, "locked", "Too many wrong PINs. Try again later.", { retryAfterSec });
    throw new ApiError(401, "wrong_pin", "Current PIN is wrong", { attemptsLeft });
  }
  await clearFailures(pinKey);

  const tokenVersion = ownerDoc.tokenVersion + 1;
  await owner.updateOne(
    { _id: "owner" },
    { $set: { pinHash: await hashPin(body.newPin), tokenVersion, pinChangedAt: new Date() } },
  );
  return json(await issueToken(session.deviceId, tokenVersion));
});
