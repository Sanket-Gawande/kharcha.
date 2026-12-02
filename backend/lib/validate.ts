import { z } from "zod";

const NO_CONTROL_CHARS = /^[^\u0000-\u001f\u007f]*$/;

export const monthSchema = z.string().regex(/^\d{4}-(0[1-9]|1[0-2])$/, "use YYYY-MM");

export const dateSchema = z
  .string()
  .regex(/^\d{4}-\d{2}-\d{2}$/, "use YYYY-MM-DD")
  .refine((s) => {
    const d = new Date(`${s}T00:00:00Z`);
    return !Number.isNaN(d.getTime()) && d.toISOString().slice(0, 10) === s;
  }, "not a real date")
  .refine((s) => s >= "2000-01-01" && s <= "2100-12-31", "date out of range");

export const pinSchema = z.string().regex(/^\d{6}$/, "PIN must be 6 digits");

export const idSchema = z.string().regex(/^[A-Za-z0-9_-]{8,64}$/, "invalid id");

/** Rupees with at most 2 decimals → integer paise. */
export const amountSchema = z
  .number()
  .finite()
  .positive("must be more than 0")
  .max(10_000_000, "too large")
  .refine((n) => Math.abs(Math.round(n * 100) - n * 100) < 1e-6, "at most 2 decimals")
  .transform((n) => Math.round(n * 100));

export const categorySchema = z
  .string()
  .trim()
  .min(1, "required")
  .max(32, "max 32 characters")
  .regex(NO_CONTROL_CHARS, "invalid characters");

export const noteSchema = z
  .string()
  .trim()
  .max(200, "max 200 characters")
  .regex(NO_CONTROL_CHARS, "invalid characters");

export const deviceNameSchema = z.string().trim().min(1).max(60).regex(NO_CONTROL_CHARS);

export function paiseToRupees(paise: number): number {
  return Math.round(paise) / 100;
}
