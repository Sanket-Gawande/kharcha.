import { z } from "zod";
import { issueToken } from "@/lib/auth";
import { collections } from "@/lib/db";
import { safeEqual, sha256, verifyPin } from "@/lib/crypto";
import { ApiError, clientIp, json, readJson, route } from "@/lib/http";
import { clearFailures, POLICIES, recordFailure, throwIfLocked } from "@/lib/rateLimit";
import { idSchema, pinSchema } from "@/lib/validate";

export const runtime = "nodejs";
export const dynamic = "force-dynamic";

const Body = z.object({
  deviceId: idSchema,
  deviceSecret: z.string().min(20).max(100),
  pin: pinSchema,
});

/** PIN (typed, or released by fingerprint/face on the phone) + this phone's device secret → short-lived token. */
export const POST = route(async (req) => {
  const ipKey = `login:ip:${clientIp(req)}`;
  const body = await readJson(req, Body);
  const pinKey = `pin:device:${body.deviceId}`;

  const { devices, owner, attempts } = await collections();
  const [ipAttempts, pinAttempts, device, ownerDoc] = await Promise.all([
    attempts.findOne({ _id: ipKey }),
    attempts.findOne({ _id: pinKey }),
    devices.findOne({ _id: body.deviceId }),
    owner.findOne({ _id: "owner" }),
  ]);

  throwIfLocked(ipAttempts);
  const deviceOk = !!device && !device.revoked && safeEqual(sha256(body.deviceSecret), device.secretHash);
  if (!deviceOk) {
    await recordFailure(ipKey, POLICIES.ip);
    throw new ApiError(401, "invalid_device", "This phone isn't registered. Set it up again.");
  }

  throwIfLocked(pinAttempts);
  if (!ownerDoc) throw new ApiError(401, "invalid_device", "This phone isn't registered. Set it up again.");

  if (!(await verifyPin(body.pin, ownerDoc.pinHash))) {
    const { attemptsLeft, retryAfterSec } = await recordFailure(pinKey, POLICIES.pin);
    if (attemptsLeft === 0) throw new ApiError(429, "locked", "Too many wrong PINs. Try again later.", { retryAfterSec });
    throw new ApiError(401, "wrong_pin", "Wrong PIN", { attemptsLeft });
  }

  await Promise.all([
    clearFailures(pinKey),
    clearFailures(ipKey),
    devices.updateOne({ _id: body.deviceId }, { $set: { lastSeenAt: new Date() } }),
  ]);
  const { token, expiresAt } = await issueToken(body.deviceId, ownerDoc.tokenVersion);
  return json({ token, expiresAt });
});
