import {
  createCipheriv,
  createDecipheriv,
  createHash,
  createHmac,
  randomBytes,
  scrypt as scryptCb,
  timingSafeEqual,
  type ScryptOptions,
} from "node:crypto";
import { env } from "./env";

/*
 * Field encryption: AES-256-GCM with the server-side secret key.
 *
 * Every value gets a fresh random 96-bit IV, stored next to the ciphertext.
 * (A fixed IV would break GCM: two values encrypted with the same key+IV leak
 * each other's contents and let an attacker forge ciphertexts.)
 *
 * The additional authenticated data (AAD) ties each value to its record and
 * field, so ciphertexts can't be copied between rows or swapped between fields.
 *
 * Format: "v<keyVersion>.<iv>.<tag>.<ciphertext>" (base64url parts).
 * Rotation: add FIELD_KEY_V2, set FIELD_KEY_CURRENT=2; old values still decrypt.
 */

const ALGO = "aes-256-gcm";

function fieldKey(version: string): Buffer {
  env(); // validates FIELD_KEY_V1 and friends
  const b64 = process.env[`FIELD_KEY_V${version}`];
  if (!b64) throw new Error(`Missing FIELD_KEY_V${version}`);
  const key = Buffer.from(b64, "base64");
  if (key.length !== 32) throw new Error(`FIELD_KEY_V${version} must be 32 bytes`);
  return key;
}

export function encryptField(plain: string, aad: string): string {
  const version = env().FIELD_KEY_CURRENT;
  const iv = randomBytes(12);
  const cipher = createCipheriv(ALGO, fieldKey(version), iv);
  cipher.setAAD(Buffer.from(aad, "utf8"));
  const ct = Buffer.concat([cipher.update(plain, "utf8"), cipher.final()]);
  const tag = cipher.getAuthTag();
  return `v${version}.${iv.toString("base64url")}.${tag.toString("base64url")}.${ct.toString("base64url")}`;
}

export function decryptField(sealed: string, aad: string): string {
  const parts = sealed.split(".");
  if (parts.length !== 4) throw new Error("Malformed ciphertext");
  const [v, iv, tag, ct] = parts as [string, string, string, string];
  if (!/^v\d+$/.test(v)) throw new Error("Malformed ciphertext");
  const decipher = createDecipheriv(ALGO, fieldKey(v.slice(1)), Buffer.from(iv, "base64url"));
  decipher.setAAD(Buffer.from(aad, "utf8"));
  decipher.setAuthTag(Buffer.from(tag, "base64url"));
  return Buffer.concat([decipher.update(Buffer.from(ct, "base64url")), decipher.final()]).toString("utf8");
}

// ---- PIN hashing: scrypt over an HMAC with a server-only pepper ----------

const SCRYPT = { N: 1 << 15, r: 8, p: 1, keylen: 32 };

function scrypt(password: Buffer, salt: Buffer, keylen: number, opts: ScryptOptions): Promise<Buffer> {
  return new Promise((resolve, reject) =>
    scryptCb(password, salt, keylen, opts, (err, key) => (err ? reject(err) : resolve(key))),
  );
}

function peppered(pin: string): Buffer {
  return createHmac("sha256", env().PIN_PEPPER).update(pin, "utf8").digest();
}

export async function hashPin(pin: string): Promise<string> {
  const salt = randomBytes(16);
  const { N, r, p, keylen } = SCRYPT;
  const hash = await scrypt(peppered(pin), salt, keylen, { N, r, p, maxmem: 128 * N * r * 2 });
  return `scrypt$${N}$${r}$${p}$${salt.toString("base64url")}$${hash.toString("base64url")}`;
}

export async function verifyPin(pin: string, stored: string): Promise<boolean> {
  const parts = stored.split("$");
  if (parts.length !== 6 || parts[0] !== "scrypt") return false;
  const [, nS, rS, pS, saltS, hashS] = parts as [string, string, string, string, string, string];
  const N = Number(nS), r = Number(rS), p = Number(pS);
  const expected = Buffer.from(hashS, "base64url");
  const actual = await scrypt(peppered(pin), Buffer.from(saltS, "base64url"), expected.length, {
    N, r, p, maxmem: 128 * N * r * 2,
  });
  return actual.length === expected.length && timingSafeEqual(actual, expected);
}

// ---- Misc ---------------------------------------------------------------

export function sha256(value: string): string {
  return createHash("sha256").update(value, "utf8").digest("base64url");
}

export function randomToken(bytes = 32): string {
  return randomBytes(bytes).toString("base64url");
}

/** Constant-time string comparison (hashes first so lengths don't leak). */
export function safeEqual(a: string, b: string): boolean {
  const ha = createHash("sha256").update(a, "utf8").digest();
  const hb = createHash("sha256").update(b, "utf8").digest();
  return timingSafeEqual(ha, hb);
}
