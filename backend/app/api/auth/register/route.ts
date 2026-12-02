import { z } from "zod";
import { collections, isDuplicateKey } from "@/lib/db";
import { hashPin, randomToken, sha256, verifyPin } from "@/lib/crypto";
import { ApiError, clientIp, json, readJson, route } from "@/lib/http";
import { assertNotLocked, clearFailures, POLICIES, recordFailure } from "@/lib/rateLimit";
import { deviceNameSchema, pinSchema } from "@/lib/validate";

export const runtime = "nodejs";
export const dynamic = "force-dynamic";

const Body = z.object({
  pin: pinSchema,
  deviceName: deviceNameSchema,
});

const MAX_DEVICES = 5;

/**
 * Registers this phone. First run: creates the owner with this PIN.
 * Later phones must supply the existing PIN (rate-limited per IP and globally).
 * Returns a device id + secret the app keeps in Android Keystore-protected storage.
 */
export const POST = route(async (req) => {
  const ipKey = `register:ip:${clientIp(req)}`;
  await assertNotLocked(ipKey);
  const body = await readJson(req, Body);

  const { owner, devices } = await collections();
  let ownerDoc = await owner.findOne({ _id: "owner" });
  let isNewOwner = false;

  if (!ownerDoc) {
    const now = new Date();
    const doc = { _id: "owner" as const, pinHash: await hashPin(body.pin), tokenVersion: 1, createdAt: now, pinChangedAt: now };
    try {
      await owner.insertOne(doc);
      ownerDoc = doc;
      isNewOwner = true;
    } catch (err) {
      if (!isDuplicateKey(err)) throw err;
      ownerDoc = await owner.findOne({ _id: "owner" });
    }
  }
  if (!ownerDoc) throw new Error("Owner missing after create");

  if (!isNewOwner) {
    const pinKey = "pin:register";
    await assertNotLocked(pinKey);
    if (!(await verifyPin(body.pin, ownerDoc.pinHash))) {
      const [ip, global] = await Promise.all([
        recordFailure(ipKey, POLICIES.register),
        recordFailure(pinKey, POLICIES.pin),
      ]);
      const attemptsLeft = Math.min(ip.attemptsLeft, global.attemptsLeft);
      const retryAfterSec = Math.max(ip.retryAfterSec, global.retryAfterSec);
      if (attemptsLeft === 0) throw new ApiError(429, "locked", "Too many wrong PINs. Try again later.", { retryAfterSec });
      throw new ApiError(401, "wrong_pin", "PIN doesn't match this account", { attemptsLeft });
    }
    await clearFailures(pinKey);
  }

  const active = await devices.countDocuments({ revoked: false });
  if (active >= MAX_DEVICES) {
    throw new ApiError(409, "too_many_devices", `At most ${MAX_DEVICES} phones. Remove one first.`);
  }

  const deviceId = randomToken(16);
  const deviceSecret = randomToken(32);
  const now = new Date();
  await devices.insertOne({
    _id: deviceId,
    name: body.deviceName,
    secretHash: sha256(deviceSecret),
    createdAt: now,
    lastSeenAt: now,
    revoked: false,
  });
  await clearFailures(ipKey);

  return json({ deviceId, deviceSecret, isNewOwner }, 201);
});
