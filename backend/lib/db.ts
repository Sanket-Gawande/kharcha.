import { MongoClient, type Db } from "mongodb";
import { env } from "./env";
import type { AttemptDoc, BudgetDoc, DeviceDoc, ExpenseDoc, OwnerDoc, SettingDoc } from "./types";

type State = { db?: Promise<Db>; override?: Db };

// Survives hot reloads in dev and is reused across invocations on Vercel.
const g = globalThis as unknown as { __kharchaDb?: State };
const state: State = (g.__kharchaDb ??= {});

/** Tests inject an in-memory database here. */
export function setDbOverride(db: Db | undefined): void {
  state.override = db;
}

export async function getDb(): Promise<Db> {
  if (state.override) return state.override;
  if (!state.db) {
    state.db = (async () => {
      const e = env();
      const client = new MongoClient(e.MONGODB_URI, {
        appName: "kharcha",
        maxPoolSize: 5,
        serverSelectionTimeoutMS: 8000,
        retryWrites: true,
      });
      await client.connect();
      const db = client.db(e.MONGODB_DB);
      await ensureIndexes(db);
      return db;
    })().catch((err) => {
      state.db = undefined; // let the next request retry
      throw err;
    });
  }
  return state.db;
}

export async function ensureIndexes(db: Db): Promise<void> {
  await Promise.all([
    db.collection("expenses").createIndex({ month: 1, date: 1 }),
    db.collection("auth_attempts").createIndex({ expiresAt: 1 }, { expireAfterSeconds: 0 }),
  ]);
}

export async function collections() {
  const db = await getDb();
  return {
    owner: db.collection<OwnerDoc>("owner"),
    devices: db.collection<DeviceDoc>("devices"),
    attempts: db.collection<AttemptDoc>("auth_attempts"),
    expenses: db.collection<ExpenseDoc>("expenses"),
    budgets: db.collection<BudgetDoc>("budgets"),
    settings: db.collection<SettingDoc>("settings"),
  };
}

export function isDuplicateKey(err: unknown): boolean {
  return typeof err === "object" && err !== null && (err as { code?: number }).code === 11000;
}
