import { z } from "zod";

const base64Key32 = z
  .string()
  .refine((v) => Buffer.from(v, "base64").length === 32, "must be 32 random bytes, base64-encoded");

const schema = z.object({
  MONGODB_URI: z.string().min(1, "required"),
  MONGODB_DB: z.string().min(1).default("kharcha"),
  /** Signs login tokens. At least 32 characters of randomness. */
  JWT_SECRET: z.string().min(32, "must be at least 32 characters"),
  /** Mixed into PIN hashes so a database leak alone can't be brute-forced. */
  PIN_PEPPER: z.string().min(32, "must be at least 32 characters"),
  /** Which FIELD_KEY_V<n> encrypts new data. */
  FIELD_KEY_CURRENT: z.string().regex(/^\d+$/).default("1"),
  FIELD_KEY_V1: base64Key32,
  /** Login token lifetime. The app asks for PIN/biometric again after this. */
  TOKEN_TTL_MINUTES: z.coerce.number().int().min(5).max(1440).default(60),
});

export type Env = z.infer<typeof schema>;

let cached: Env | undefined;

export function env(): Env {
  if (!cached) {
    const parsed = schema.safeParse(process.env);
    if (!parsed.success) {
      const problems = parsed.error.issues.map((i) => `${i.path.join(".")}: ${i.message}`).join("; ");
      throw new Error(`Server misconfigured: ${problems}`);
    }
    cached = parsed.data;
  }
  return cached;
}

/** Tests change process.env between cases. */
export function resetEnvCache(): void {
  cached = undefined;
}
