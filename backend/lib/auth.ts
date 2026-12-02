import { SignJWT, jwtVerify } from "jose";
import { collections } from "./db";
import { env } from "./env";
import { ApiError } from "./http";
import { randomToken } from "./crypto";

const ISSUER = "kharcha-api";
const AUDIENCE = "kharcha-app";

function secretKey(): Uint8Array {
  return new TextEncoder().encode(env().JWT_SECRET);
}

export async function issueToken(deviceId: string, tokenVersion: number): Promise<{ token: string; expiresAt: string }> {
  const ttlSec = env().TOKEN_TTL_MINUTES * 60;
  const exp = Math.floor(Date.now() / 1000) + ttlSec;
  const token = await new SignJWT({ did: deviceId, tv: tokenVersion })
    .setProtectedHeader({ alg: "HS256", typ: "JWT" })
    .setSubject("owner")
    .setIssuer(ISSUER)
    .setAudience(AUDIENCE)
    .setIssuedAt()
    .setExpirationTime(exp)
    .setJti(randomToken(12))
    .sign(secretKey());
  return { token, expiresAt: new Date(exp * 1000).toISOString() };
}

export type Session = { deviceId: string };

/** Verifies the bearer token, the device and the token version. Throws 401. */
export async function requireAuth(req: Request): Promise<Session> {
  const header = req.headers.get("authorization") ?? "";
  const match = /^Bearer ([A-Za-z0-9._-]+)$/.exec(header);
  if (!match) throw new ApiError(401, "unauthorized", "Sign in required");

  let did: unknown, tv: unknown;
  try {
    const { payload } = await jwtVerify(match[1]!, secretKey(), {
      issuer: ISSUER,
      audience: AUDIENCE,
      algorithms: ["HS256"],
      subject: "owner",
    });
    did = payload.did;
    tv = payload.tv;
  } catch {
    throw new ApiError(401, "unauthorized", "Session expired. Unlock again.");
  }
  if (typeof did !== "string" || typeof tv !== "number") throw new ApiError(401, "unauthorized", "Sign in required");

  const { devices, owner } = await collections();
  const [device, ownerDoc] = await Promise.all([devices.findOne({ _id: did }), owner.findOne({ _id: "owner" })]);
  if (!device || device.revoked || !ownerDoc || ownerDoc.tokenVersion !== tv) {
    throw new ApiError(401, "unauthorized", "Session no longer valid. Unlock again.");
  }
  return { deviceId: did };
}
