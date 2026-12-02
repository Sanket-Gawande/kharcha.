import { collections } from "./db";
import { decryptField, encryptField } from "./crypto";

export const DEFAULT_CATEGORIES = ["Food", "Groceries", "Travel", "Shopping", "Bills", "Health", "Fun", "Other"];

const AAD = "settings:categories";

export async function getCategories(): Promise<string[]> {
  const { settings } = await collections();
  const doc = await settings.findOne({ _id: "categories" });
  if (!doc) return [...DEFAULT_CATEGORIES];
  const parsed: unknown = JSON.parse(decryptField(doc.dataEnc, AAD));
  return Array.isArray(parsed) ? parsed.filter((c): c is string => typeof c === "string") : [...DEFAULT_CATEGORIES];
}

export async function saveCategories(list: string[]): Promise<string[]> {
  const { settings } = await collections();
  await settings.updateOne(
    { _id: "categories" },
    { $set: { dataEnc: encryptField(JSON.stringify(list), AAD), updatedAt: new Date() } },
    { upsert: true },
  );
  return list;
}
