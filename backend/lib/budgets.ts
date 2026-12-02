import { collections } from "./db";
import { decryptField, encryptField } from "./crypto";

const aad = (month: string) => `budget:${month}:amount`;

export type EffectiveBudget = {
  /** Paise, or null when no budget has ever been set up to this month. */
  amountPaise: number | null;
  source: "set" | "carried" | "none";
  /** Month the amount was set in (equals `month` when source is "set"). */
  fromMonth: string | null;
};

export async function setBudget(month: string, amountPaise: number): Promise<void> {
  const { budgets } = await collections();
  await budgets.updateOne(
    { _id: month },
    { $set: { amountEnc: encryptField(String(amountPaise), aad(month)), updatedAt: new Date() } },
    { upsert: true },
  );
}

export async function clearBudget(month: string): Promise<void> {
  const { budgets } = await collections();
  await budgets.deleteOne({ _id: month });
}

/**
 * Effective budget for each requested month: the month's own budget, or the
 * latest earlier month's budget carried forward.
 */
export async function effectiveBudgets(months: string[]): Promise<Map<string, EffectiveBudget>> {
  const { budgets } = await collections();
  const latest = months.reduce((a, b) => (a > b ? a : b));
  const docs = await budgets.find({ _id: { $lte: latest } }).sort({ _id: 1 }).toArray();
  const set = docs.map((d) => ({ month: d._id, paise: Number(decryptField(d.amountEnc, aad(d._id))) }));

  const out = new Map<string, EffectiveBudget>();
  for (const m of months) {
    let found: { month: string; paise: number } | undefined;
    for (const s of set) {
      if (s.month <= m) found = s;
      else break;
    }
    out.set(
      m,
      found
        ? { amountPaise: found.paise, source: found.month === m ? "set" : "carried", fromMonth: found.month }
        : { amountPaise: null, source: "none", fromMonth: null },
    );
  }
  return out;
}

export async function effectiveBudget(month: string): Promise<EffectiveBudget> {
  return (await effectiveBudgets([month])).get(month)!;
}
