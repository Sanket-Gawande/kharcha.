import { randomBytes } from "node:crypto";
import { beforeEach, describe, expect, it } from "vitest";

process.env.MONGODB_URI = "mongodb://unused";
process.env.MONGODB_DB = "kharcha_test";
process.env.JWT_SECRET = randomBytes(48).toString("base64");
process.env.PIN_PEPPER = randomBytes(48).toString("base64");
process.env.FIELD_KEY_V1 = randomBytes(32).toString("base64");
process.env.FIELD_KEY_CURRENT = "1";

import { setDbOverride } from "@/lib/db";
import { resetEnvCache } from "@/lib/env";
import { createFakeDb } from "./fakeDb";
import * as health from "@/app/api/health/route";
import * as register from "@/app/api/auth/register/route";
import * as login from "@/app/api/auth/login/route";
import * as pin from "@/app/api/auth/pin/route";
import * as devices from "@/app/api/auth/devices/route";
import * as deviceById from "@/app/api/auth/devices/[id]/route";
import * as home from "@/app/api/home/route";
import * as expenses from "@/app/api/expenses/route";
import * as expenseById from "@/app/api/expenses/[id]/route";
import * as budgets from "@/app/api/budgets/[month]/route";
import * as insights from "@/app/api/insights/route";
import * as categories from "@/app/api/categories/route";

type Handler = (req: Request, ctx: any) => Promise<Response>;

let raw: ReturnType<typeof createFakeDb>["raw"];

async function call(
  h: Handler,
  method: string,
  path: string,
  opts: { body?: unknown; token?: string; params?: Record<string, string>; ip?: string; rawBody?: string; type?: string } = {},
) {
  const headers: Record<string, string> = { "x-real-ip": opts.ip ?? "1.2.3.4" };
  if (opts.token) headers.authorization = `Bearer ${opts.token}`;
  let body: string | undefined;
  if (opts.body !== undefined || opts.rawBody !== undefined) {
    headers["content-type"] = opts.type ?? "application/json";
    body = opts.rawBody ?? JSON.stringify(opts.body);
  }
  const res = await h(new Request(`http://localhost${path}`, { method, headers, body }), {
    params: Promise.resolve(opts.params ?? {}),
  });
  const text = await res.text();
  return { status: res.status, body: text ? JSON.parse(text) : null, headers: res.headers };
}

async function setup(pinCode = "482913") {
  const r = await call(register.POST, "POST", "/api/auth/register", {
    body: { pin: pinCode, deviceName: "Motorola" },
  });
  expect(r.status).toBe(201);
  const l = await call(login.POST, "POST", "/api/auth/login", {
    body: { deviceId: r.body.deviceId, deviceSecret: r.body.deviceSecret, pin: pinCode },
  });
  expect(l.status).toBe(200);
  return { ...r.body, token: l.body.token as string };
}

beforeEach(() => {
  resetEnvCache();
  const fake = createFakeDb();
  raw = fake.raw;
  setDbOverride(fake.db);
});

describe("health", () => {
  it("responds without auth and sets no-store", async () => {
    const r = await call(health.GET, "GET", "/api/health");
    expect(r.status).toBe(200);
    expect(r.body.ok).toBe(true);
    expect(r.headers.get("cache-control")).toBe("no-store");
  });

  it("warms up without leaking anything extra", async () => {
    const r = await call(health.GET, "GET", "/api/health?warm=1");
    expect(r.status).toBe(200);
    expect(Object.keys(r.body).sort()).toEqual(["ok", "service", "time"]);
  });
});

describe("registration", () => {
  it("locks a second phone's IP after 5 wrong PINs", async () => {
    await setup("482913");
    for (let i = 4; i >= 1; i--) {
      const r = await call(register.POST, "POST", "/api/auth/register", {
        body: { pin: "111111", deviceName: "x" },
        ip: "9.9.9.9",
      });
      expect(r.status).toBe(401);
      expect(r.body.attemptsLeft).toBe(i);
    }
    const locked = await call(register.POST, "POST", "/api/auth/register", {
      body: { pin: "111111", deviceName: "x" },
      ip: "9.9.9.9",
    });
    expect(locked.status).toBe(429);
    expect(Number(locked.headers.get("retry-after"))).toBeGreaterThan(0);
    // Even the right PIN is refused while locked.
    const stillLocked = await call(register.POST, "POST", "/api/auth/register", {
      body: { pin: "482913", deviceName: "x" },
      ip: "9.9.9.9",
    });
    expect(stillLocked.status).toBe(429);
  });

  it("locks registration globally after 5 wrong PINs from different IPs", async () => {
    await setup("482913");
    for (let i = 1; i <= 5; i++) {
      const r = await call(register.POST, "POST", "/api/auth/register", {
        body: { pin: "111111", deviceName: "x" },
        ip: `10.0.0.${i}`,
      });
      expect(r.status).toBe(i < 5 ? 401 : 429);
    }
    const fresh = await call(register.POST, "POST", "/api/auth/register", {
      body: { pin: "482913", deviceName: "x" },
      ip: "10.0.0.99",
    });
    expect(fresh.status).toBe(429);
  });

  it("creates the owner once; a second phone needs the same PIN", async () => {
    const first = await setup("482913");
    expect(first.isNewOwner).toBe(true);
    const owner = await raw("owner").findOne({ _id: "owner" });
    expect(String(owner!.pinHash)).toMatch(/^scrypt\$/);
    expect(String(owner!.pinHash)).not.toContain("482913");

    const wrong = await call(register.POST, "POST", "/api/auth/register", {
      body: { pin: "000000", deviceName: "Tablet" },
    });
    expect(wrong.status).toBe(401);
    expect(wrong.body.error).toBe("wrong_pin");

    const second = await call(register.POST, "POST", "/api/auth/register", {
      body: { pin: "482913", deviceName: "Tablet" },
    });
    expect(second.status).toBe(201);
    expect(second.body.isNewOwner).toBe(false);
    const dev = await raw("devices").findOne({ _id: second.body.deviceId });
    expect(dev!.secretHash).not.toBe(second.body.deviceSecret);
  });

  it("validates input", async () => {
    const r = await call(register.POST, "POST", "/api/auth/register", {
      body: { pin: "12ab", deviceName: "" },
    });
    expect(r.status).toBe(400);
    expect(r.body.fields.map((f: any) => f.path)).toEqual(expect.arrayContaining(["pin", "deviceName"]));
  });
});

describe("login", () => {
  it("rejects a bad device secret", async () => {
    const s = await setup();
    const r = await call(login.POST, "POST", "/api/auth/login", {
      body: { deviceId: s.deviceId, deviceSecret: "x".repeat(43), pin: "482913" },
    });
    expect(r.status).toBe(401);
    expect(r.body.error).toBe("invalid_device");
  });

  it("locks the phone after 5 wrong PINs, with escalating lock", async () => {
    const s = await setup();
    const attempt = (p: string) =>
      call(login.POST, "POST", "/api/auth/login", { body: { deviceId: s.deviceId, deviceSecret: s.deviceSecret, pin: p } });
    for (let left = 4; left >= 1; left--) {
      const r = await attempt("000000");
      expect(r.status).toBe(401);
      expect(r.body).toMatchObject({ error: "wrong_pin", attemptsLeft: left });
    }
    const fifth = await attempt("000000");
    expect(fifth.status).toBe(429);
    expect(fifth.body.retryAfterSec).toBe(60);
    expect((await attempt("482913")).status).toBe(429); // right PIN still blocked

    // Lock expires → one more wrong PIN doubles the lock.
    const key = `pin:device:${s.deviceId}`;
    await raw("auth_attempts").updateOne({ _id: key }, { $set: { lockedUntil: new Date(Date.now() - 1000) } });
    const sixth = await attempt("000000");
    expect(sixth.status).toBe(429);
    expect(sixth.body.retryAfterSec).toBe(120);

    await raw("auth_attempts").updateOne({ _id: key }, { $set: { lockedUntil: new Date(Date.now() - 1000) } });
    const ok = await attempt("482913");
    expect(ok.status).toBe(200);
    expect(await raw("auth_attempts").findOne({ _id: key })).toBeNull();
  });

  it("protects every data route", async () => {
    expect((await call(home.GET, "GET", "/api/home")).status).toBe(401);
    expect((await call(home.GET, "GET", "/api/home", { token: "abc.def.ghi" })).status).toBe(401);
    const s = await setup();
    expect((await call(home.GET, "GET", "/api/home?today=2026-12-14", { token: s.token })).status).toBe(200);
  });
});

describe("expenses", () => {
  it("validates amounts, dates and notes", async () => {
    const { token } = await setup();
    const bad = [
      { amount: -5, category: "Food", date: "2026-12-14" },
      { amount: 10.123, category: "Food", date: "2026-12-14" },
      { amount: 10, category: "Food", date: "2026-02-30" },
      { amount: 10, category: "", date: "2026-12-14" },
      { amount: 10, category: "Food", date: "2026-12-14", note: "x".repeat(201) },
      { amount: "10", category: "Food", date: "2026-12-14" },
    ];
    for (const body of bad) {
      const r = await call(expenses.POST, "POST", "/api/expenses", { token, body });
      expect(r.status, JSON.stringify(body)).toBe(400);
    }
  });

  it("creates idempotently, stores only ciphertext, updates and deletes", async () => {
    const { token } = await setup();
    const body = { id: "a1b2c3d4-0000-4000-8000-000000000001", amount: 640.5, category: "Fun", note: "Movie tickets", date: "2026-12-13" };
    const c1 = await call(expenses.POST, "POST", "/api/expenses", { token, body });
    expect(c1.status).toBe(201);
    expect(c1.body.expense).toMatchObject({ amount: 640.5, category: "Fun", note: "Movie tickets", date: "2026-12-13" });
    const c2 = await call(expenses.POST, "POST", "/api/expenses", { token, body });
    expect(c2.status).toBe(200);
    expect(raw("expenses").docs).toHaveLength(1);

    const stored = JSON.stringify(raw("expenses").docs[0]);
    expect(stored).not.toContain("Movie");
    expect(stored).not.toContain("Fun");
    expect(stored).not.toContain("64050");
    expect(stored).toContain('"month":"2026-12"');

    const p = await call(expenseById.PATCH, "PATCH", `/api/expenses/${body.id}`, {
      token, params: { id: body.id }, body: { amount: 700, date: "2026-11-30" },
    });
    expect(p.status).toBe(200);
    expect(p.body.expense).toMatchObject({ amount: 700, date: "2026-11-30", note: "Movie tickets" });
    expect(raw("expenses").docs[0]!.month).toBe("2026-11");

    const extra = await call(expenseById.PATCH, "PATCH", `/api/expenses/${body.id}`, {
      token, params: { id: body.id }, body: { owner: "me" },
    });
    expect(extra.status).toBe(400);

    const list = await call(expenses.GET, "GET", "/api/expenses?month=2026-11", { token });
    expect(list.body.items).toHaveLength(1);

    const d = await call(expenseById.DELETE, "DELETE", `/api/expenses/${body.id}`, { token, params: { id: body.id } });
    expect(d.status).toBe(200);
    const d2 = await call(expenseById.DELETE, "DELETE", `/api/expenses/${body.id}`, { token, params: { id: body.id } });
    expect(d2.status).toBe(404);
  });

  it("refuses tampered ciphertext without leaking details", async () => {
    const { token } = await setup();
    await call(expenses.POST, "POST", "/api/expenses", {
      token, body: { id: "tamper-0001", amount: 85, category: "Food", note: "Chai", date: "2026-12-14" },
    });
    const doc = raw("expenses").docs[0]!;
    [doc.amountEnc, doc.noteEnc] = [doc.noteEnc, doc.amountEnc]; // swap fields
    const r = await call(expenses.GET, "GET", "/api/expenses?month=2026-12", { token });
    expect(r.status).toBe(500);
    expect(r.body).toEqual({ error: "internal", message: "Something went wrong" });
  });

  it("rejects wrong content type and oversized bodies", async () => {
    const { token } = await setup();
    const t = await call(expenses.POST, "POST", "/api/expenses", { token, rawBody: "a=1", type: "text/plain" });
    expect(t.status).toBe(415);
    const big = await call(expenses.POST, "POST", "/api/expenses", { token, rawBody: JSON.stringify({ note: "x".repeat(20000) }) });
    expect(big.status).toBe(413);
    const junk = await call(expenses.POST, "POST", "/api/expenses", { token, rawBody: "{oops" });
    expect(junk.status).toBe(400);
  });
});

describe("budgets", () => {
  it("carries the latest earlier budget forward", async () => {
    const { token } = await setup();
    const put = (month: string, amount: number) =>
      call(budgets.PUT, "PUT", `/api/budgets/${month}`, { token, params: { month }, body: { amount } });
    const get = (month: string) => call(budgets.GET, "GET", `/api/budgets/${month}`, { token, params: { month } });

    expect((await get("2026-12")).body).toMatchObject({ amount: null, source: "none" });
    expect((await put("2026-11", 30000)).body).toMatchObject({ amount: 30000, source: "set" });
    expect((await get("2026-12")).body).toMatchObject({ amount: 30000, source: "carried", fromMonth: "2026-11" });
    expect((await get("2027-03")).body).toMatchObject({ amount: 30000, source: "carried", fromMonth: "2026-11" });
    expect((await get("2026-10")).body).toMatchObject({ amount: null, source: "none" });
    await put("2026-12", 35000);
    expect((await get("2027-01")).body).toMatchObject({ amount: 35000, fromMonth: "2026-12" });
    const del = await call(budgets.DELETE, "DELETE", "/api/budgets/2026-12", { token, params: { month: "2026-12" } });
    expect(del.body).toMatchObject({ amount: 30000, source: "carried" });
    expect(JSON.stringify(raw("budgets").docs)).not.toContain("3000000");
    expect((await call(budgets.GET, "GET", "/api/budgets/2026-13", { token, params: { month: "2026-13" } })).status).toBe(400);
  });
});

describe("home + insights match the design's sample numbers", () => {
  it("computes budget left, per-day, pace, categories and trend", async () => {
    const { token } = await setup();
    await call(budgets.PUT, "PUT", "/api/budgets/2026-11", { token, params: { month: "2026-11" }, body: { amount: 30000 } });
    const daily = [1450, 620, 380, 2280, 960, 410, 830, 540, 760, 1499, 330, 1376, 820, 385];
    const cats = ["Groceries", "Food", "Travel", "Groceries", "Food", "Travel", "Bills", "Food", "Travel", "Shopping", "Food", "Groceries", "Fun", "Food"];
    for (let i = 0; i < daily.length; i++) {
      await call(expenses.POST, "POST", "/api/expenses", {
        token, body: { amount: daily[i], category: cats[i], note: `day ${i + 1}`, date: `2026-12-${String(i + 1).padStart(2, "0")}` },
      });
    }
    await call(expenses.POST, "POST", "/api/expenses", {
      token, body: { amount: 27830, category: "Bills", note: "november", date: "2026-11-20" },
    });

    const h = await call(home.GET, "GET", "/api/home?month=2026-12&today=2026-12-14", { token });
    expect(h.body.summary).toMatchObject({
      budget: 30000, budgetSource: "carried", budgetFromMonth: "2026-11",
      spent: 12640, left: 17360, perDay: 964.44, daysLeft: 18, dayOfMonth: 14, daysInMonth: 31,
    });
    expect(h.body.items).toHaveLength(14);
    expect(h.body.categories).toHaveLength(8);

    const ins = await call(insights.GET, "GET", "/api/insights?month=2026-12&today=2026-12-14", { token });
    expect(ins.status).toBe(200);
    expect(ins.body.pace).toMatchObject({ expectedByToday: 13548.39, underBy: 908.39 });
    expect(ins.body.pace.projectedMonthTotal).toBeCloseTo(27988.57, 1);
    expect(ins.body.dailyAverage).toBe(902.86);
    expect(ins.body.cumulative[13]).toMatchObject({ day: 14, total: 12640 });
    expect(ins.body.cumulative).toHaveLength(31);
    expect(ins.body.byCategory[0].category).toBe("Groceries");
    expect(ins.body.byCategory.reduce((s: number, c: any) => s + c.total, 0)).toBe(12640);
    expect(ins.body.top[0]).toMatchObject({ amount: 2280 });
    expect(ins.body.trend.map((t: any) => t.month)).toEqual(["2026-07", "2026-08", "2026-09", "2026-10", "2026-11", "2026-12"]);
    expect(ins.body.trend[4]).toMatchObject({ spent: 27830, budget: 30000, over: 0 });
    expect(ins.body.trend[0]).toMatchObject({ spent: 0, budget: null });
  });
});

describe("account security", () => {
  it("changing the PIN signs out old tokens", async () => {
    const s = await setup("482913");
    const ch = await call(pin.POST, "POST", "/api/auth/pin", { token: s.token, body: { currentPin: "482913", newPin: "135790" } });
    expect(ch.status).toBe(200);
    expect((await call(home.GET, "GET", "/api/home?today=2026-12-14", { token: s.token })).status).toBe(401);
    expect((await call(home.GET, "GET", "/api/home?today=2026-12-14", { token: ch.body.token })).status).toBe(200);
    const oldPin = await call(login.POST, "POST", "/api/auth/login", {
      body: { deviceId: s.deviceId, deviceSecret: s.deviceSecret, pin: "482913" },
    });
    expect(oldPin.status).toBe(401);
  });

  it("a removed phone can't use its token or log in again", async () => {
    const s = await setup();
    const list = await call(devices.GET, "GET", "/api/auth/devices", { token: s.token });
    expect(list.body.devices[0]).toMatchObject({ name: "Motorola", current: true });
    const del = await call(deviceById.DELETE, "DELETE", `/api/auth/devices/${s.deviceId}`, { token: s.token, params: { id: s.deviceId } });
    expect(del.status).toBe(200);
    expect((await call(home.GET, "GET", "/api/home", { token: s.token })).status).toBe(401);
    const l = await call(login.POST, "POST", "/api/auth/login", {
      body: { deviceId: s.deviceId, deviceSecret: s.deviceSecret, pin: "482913" },
    });
    expect(l.body.error).toBe("invalid_device");
  });
});

describe("categories", () => {
  it("starts with defaults and saves a unique, encrypted list", async () => {
    const { token } = await setup();
    expect((await call(categories.GET, "GET", "/api/categories", { token })).body.categories[0]).toBe("Food");
    const dup = await call(categories.PUT, "PUT", "/api/categories", { token, body: { categories: ["Food", "food"] } });
    expect(dup.status).toBe(400);
    const ok = await call(categories.PUT, "PUT", "/api/categories", { token, body: { categories: ["Food", "Rent", "Pets"] } });
    expect(ok.body.categories).toEqual(["Food", "Rent", "Pets"]);
    expect(JSON.stringify(raw("settings").docs)).not.toContain("Pets");
  });
});
