import { collections, isDuplicateKey } from "./db";
import { decryptField, encryptField } from "./crypto";
import { ApiError } from "./http";
import { monthOf } from "./months";
import type { Expense, ExpenseDoc } from "./types";
import { paiseToRupees } from "./validate";

const aad = (id: string, field: string) => `expense:${id}:${field}`;

export function toDoc(e: Expense): ExpenseDoc {
  return {
    _id: e.id,
    date: e.date,
    month: monthOf(e.date),
    amountEnc: encryptField(String(e.amountPaise), aad(e.id, "amount")),
    categoryEnc: encryptField(e.category, aad(e.id, "category")),
    noteEnc: encryptField(e.note, aad(e.id, "note")),
    createdAt: e.createdAt,
    updatedAt: e.updatedAt,
  };
}

export function fromDoc(d: ExpenseDoc): Expense {
  const amountPaise = Number(decryptField(d.amountEnc, aad(d._id, "amount")));
  if (!Number.isSafeInteger(amountPaise)) throw new Error(`Corrupt amount in expense ${d._id}`);
  return {
    id: d._id,
    date: d.date,
    amountPaise,
    category: decryptField(d.categoryEnc, aad(d._id, "category")),
    note: decryptField(d.noteEnc, aad(d._id, "note")),
    createdAt: d.createdAt,
    updatedAt: d.updatedAt,
  };
}

/** API shape: rupees, ISO timestamps. */
export function present(e: Expense) {
  return {
    id: e.id,
    date: e.date,
    amount: paiseToRupees(e.amountPaise),
    category: e.category,
    note: e.note,
    createdAt: e.createdAt.toISOString(),
    updatedAt: e.updatedAt.toISOString(),
  };
}

function byDateThenCreated(a: Expense, b: Expense): number {
  return a.date === b.date ? a.createdAt.getTime() - b.createdAt.getTime() : a.date < b.date ? -1 : 1;
}

export async function listMonths(fromMonth: string, toMonth: string): Promise<Expense[]> {
  const { expenses } = await collections();
  const docs = await expenses.find({ month: { $gte: fromMonth, $lte: toMonth } }).limit(20000).toArray();
  return docs.map(fromDoc).sort(byDateThenCreated);
}

export type NewExpense = { id: string; date: string; amountPaise: number; category: string; note: string };

/** Idempotent create: retrying with the same id returns the stored expense. */
export async function createExpense(input: NewExpense): Promise<{ expense: Expense; created: boolean }> {
  const { expenses } = await collections();
  const now = new Date();
  const expense: Expense = { ...input, createdAt: now, updatedAt: now };
  try {
    await expenses.insertOne(toDoc(expense));
    return { expense, created: true };
  } catch (err) {
    if (!isDuplicateKey(err)) throw err;
    const existing = await expenses.findOne({ _id: input.id });
    if (!existing) throw err;
    return { expense: fromDoc(existing), created: false };
  }
}

export async function getExpense(id: string): Promise<Expense> {
  const { expenses } = await collections();
  const doc = await expenses.findOne({ _id: id });
  if (!doc) throw new ApiError(404, "not_found", "Expense not found");
  return fromDoc(doc);
}

export async function updateExpense(
  id: string,
  patch: Partial<Pick<Expense, "date" | "amountPaise" | "category" | "note">>,
): Promise<Expense> {
  const { expenses } = await collections();
  const current = await getExpense(id);
  const next: Expense = { ...current, ...patch, updatedAt: new Date() };
  const { _id, ...fields } = toDoc(next);
  const res = await expenses.updateOne({ _id }, { $set: fields });
  if (res.matchedCount === 0) throw new ApiError(404, "not_found", "Expense not found");
  return next;
}

export async function deleteExpense(id: string): Promise<void> {
  const { expenses } = await collections();
  const res = await expenses.deleteOne({ _id: id });
  if (res.deletedCount === 0) throw new ApiError(404, "not_found", "Expense not found");
}
