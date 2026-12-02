import { effectiveBudgets, type EffectiveBudget } from "./budgets";
import { listMonths, present } from "./expenses";
import { dayOf, daysInMonth, lastMonths, monthOf } from "./months";
import type { Expense } from "./types";
import { paiseToRupees } from "./validate";

const r = paiseToRupees;

/** Where `today` sits relative to `month`. */
export function monthProgress(month: string, today: string) {
  const dim = daysInMonth(month);
  const tm = monthOf(today);
  if (tm === month) {
    const day = dayOf(today);
    return { daysInMonth: dim, dayOfMonth: day, daysLeft: dim - day + 1, state: "current" as const };
  }
  if (tm > month) return { daysInMonth: dim, dayOfMonth: dim, daysLeft: 0, state: "past" as const };
  return { daysInMonth: dim, dayOfMonth: 0, daysLeft: dim, state: "future" as const };
}

export function budgetSummary(items: Expense[], budget: EffectiveBudget, month: string, today: string) {
  const spent = items.reduce((s, e) => s + e.amountPaise, 0);
  const p = monthProgress(month, today);
  const left = budget.amountPaise === null ? null : budget.amountPaise - spent;
  const perDay = left !== null && left > 0 && p.daysLeft > 0 ? Math.floor(left / p.daysLeft) : null;
  return {
    month,
    budget: budget.amountPaise === null ? null : r(budget.amountPaise),
    budgetSource: budget.source,
    budgetFromMonth: budget.fromMonth,
    spent: r(spent),
    left: left === null ? null : r(left),
    perDay: perDay === null ? null : r(perDay),
    usedPct: budget.amountPaise ? Math.round((spent / budget.amountPaise) * 1000) / 10 : null,
    ...p,
  };
}

export async function buildInsights(month: string, today: string) {
  const months = lastMonths(month, 6);
  const [all, budgets] = await Promise.all([listMonths(months[0]!, month), effectiveBudgets(months)]);
  const items = all.filter((e) => monthOf(e.date) === month);
  const budget = budgets.get(month)!;
  const summary = budgetSummary(items, budget, month, today);
  const spentPaise = items.reduce((s, e) => s + e.amountPaise, 0);
  const { daysInMonth: dim, dayOfMonth: day } = summary;

  // By category, biggest first.
  const cats = new Map<string, { total: number; count: number }>();
  for (const e of items) {
    const c = cats.get(e.category) ?? { total: 0, count: 0 };
    c.total += e.amountPaise;
    c.count += 1;
    cats.set(e.category, c);
  }
  const byCategory = [...cats.entries()]
    .map(([category, c]) => ({
      category,
      total: r(c.total),
      count: c.count,
      share: spentPaise ? Math.round((c.total / spentPaise) * 1000) / 10 : 0,
      average: r(Math.round(c.total / c.count)),
    }))
    .sort((a, b) => b.total - a.total || a.category.localeCompare(b.category));

  // Daily totals and running total (up to today for the current month).
  const daily = Array.from({ length: dim }, () => 0);
  for (const e of items) daily[dayOf(e.date) - 1]! += e.amountPaise;
  let running = 0;
  const cumulative = daily.map((d, i) => {
    running += d;
    return { day: i + 1, spent: r(d), total: r(running) };
  });

  // Pace against an even spread of the budget.
  let pace = null;
  if (budget.amountPaise !== null && day > 0) {
    const expected = Math.round((budget.amountPaise * day) / dim);
    const projected = Math.round((spentPaise / day) * dim);
    pace = {
      expectedByToday: r(expected),
      underBy: r(expected - spentPaise), // negative = ahead of pace (overspending)
      projectedMonthTotal: r(projected),
      projectedLeft: r(budget.amountPaise - projected),
    };
  }

  const top = [...items].sort((a, b) => b.amountPaise - a.amountPaise).slice(0, 3).map(present);

  const trend = months.map((m) => {
    const total = all.filter((e) => monthOf(e.date) === m).reduce((s, e) => s + e.amountPaise, 0);
    const b = budgets.get(m)!;
    return {
      month: m,
      spent: r(total),
      budget: b.amountPaise === null ? null : r(b.amountPaise),
      over: b.amountPaise !== null && total > b.amountPaise ? r(total - b.amountPaise) : 0,
    };
  });

  return {
    ...summary,
    count: items.length,
    dailyAverage: day > 0 ? r(Math.round(spentPaise / day)) : 0,
    byCategory,
    cumulative,
    pace,
    top,
    trend,
  };
}
