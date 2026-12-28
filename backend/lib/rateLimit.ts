import { collections } from "./db";
import { ApiError } from "./http";
import type { AttemptDoc } from "./types";

/**
 * Failure counters stored in MongoDB, so limits hold across every serverless
 * instance. After `freeAttempts` failures the key is locked, and each further
 * failure doubles the lock (1 min, 2, 4 … up to 24 h). Success clears it.
 */
export type Policy = { freeAttempts: number; baseLockSec: number; maxLockSec: number };

export const POLICIES = {
  pin: { freeAttempts: 5, baseLockSec: 60, maxLockSec: 24 * 3600 },
  ip: { freeAttempts: 20, baseLockSec: 60, maxLockSec: 24 * 3600 },
  register: { freeAttempts: 5, baseLockSec: 300, maxLockSec: 24 * 3600 },
} satisfies Record<string, Policy>;

const KEEP_FOR_MS = 48 * 3600 * 1000;

export async function assertNotLocked(key: string): Promise<void> {
  const { attempts } = await collections();
  throwIfLocked(await attempts.findOne({ _id: key }));
}

export function throwIfLocked(doc: AttemptDoc | null): void {
  if (doc?.lockedUntil && doc.lockedUntil.getTime() > Date.now()) {
    const retryAfterSec = Math.ceil((doc.lockedUntil.getTime() - Date.now()) / 1000);
    throw new ApiError(429, "locked", "Too many attempts. Try again later.", { retryAfterSec });
  }
}

/** Records a failure. Returns attempts left before a lock (0 = now locked). */
export async function recordFailure(key: string, policy: Policy): Promise<{ attemptsLeft: number; retryAfterSec: number }> {
  const { attempts } = await collections();
  const now = Date.now();
  const doc = await attempts.findOneAndUpdate(
    { _id: key },
    { $inc: { fails: 1 }, $set: { expiresAt: new Date(now + KEEP_FOR_MS) }, $setOnInsert: { lockedUntil: null } },
    { upsert: true, returnDocument: "after" },
  );
  const fails = doc?.fails ?? 1;
  if (fails < policy.freeAttempts) return { attemptsLeft: policy.freeAttempts - fails, retryAfterSec: 0 };
  const lockSec = Math.min(policy.baseLockSec * 2 ** (fails - policy.freeAttempts), policy.maxLockSec);
  await attempts.updateOne({ _id: key }, { $set: { lockedUntil: new Date(now + lockSec * 1000) } });
  return { attemptsLeft: 0, retryAfterSec: lockSec };
}

export async function clearFailures(key: string): Promise<void> {
  const { attempts } = await collections();
  await attempts.deleteOne({ _id: key });
}
