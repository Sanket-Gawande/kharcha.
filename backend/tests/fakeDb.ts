/**
 * Minimal in-memory stand-in for the MongoDB driver, covering only the calls
 * this backend makes. Filters and update operators are evaluated by `mingo`,
 * which implements MongoDB query semantics.
 */
import { Query } from "mingo";
import { update } from "mingo/updater";
import type { Db } from "mongodb";

type Doc = Record<string, unknown> & { _id: unknown };
type Sort = Record<string, 1 | -1>;

const clone = <T>(v: T): T => structuredClone(v);

function matches(filter: object, doc: Doc): boolean {
  return new Query(filter as never, {}).test(doc as never);
}

function sortDocs(docs: Doc[], sort?: Sort): Doc[] {
  if (!sort) return docs.sort((a, b) => (String(a._id) < String(b._id) ? -1 : 1));
  const keys = Object.entries(sort);
  return docs.sort((a, b) => {
    for (const [k, dir] of keys) {
      const av = a[k] as never, bv = b[k] as never;
      if (av < bv) return -1 * dir;
      if (av > bv) return 1 * dir;
    }
    return 0;
  });
}

function applyUpdate(doc: Doc, upd: Record<string, object>, inserting: boolean): void {
  const { $setOnInsert, ...rest } = upd;
  if (Object.keys(rest).length) update(doc as never, rest as never);
  if (inserting && $setOnInsert) update(doc as never, { $set: $setOnInsert } as never);
}

function seedFromFilter(filter: Record<string, unknown>): Doc {
  const doc: Record<string, unknown> = {};
  for (const [k, v] of Object.entries(filter)) {
    if (!k.startsWith("$") && !(v && typeof v === "object" && !(v instanceof Date) && Object.keys(v).some((x) => x.startsWith("$")))) {
      doc[k] = v;
    }
  }
  return doc as Doc;
}

class FakeCursor {
  private _sort?: Sort;
  private _limit?: number;
  constructor(private readonly source: () => Doc[]) {}
  sort(s: Sort) { this._sort = s; return this; }
  limit(n: number) { this._limit = n; return this; }
  async toArray() {
    const out = sortDocs(this.source().map(clone), this._sort);
    return this._limit ? out.slice(0, this._limit) : out;
  }
}

export class FakeCollection {
  docs: Doc[] = [];

  async createIndex() { return "ok"; }

  async findOne(filter: object) {
    const d = this.docs.find((x) => matches(filter, x));
    return d ? clone(d) : null;
  }

  find(filter: object = {}) {
    return new FakeCursor(() => this.docs.filter((x) => matches(filter, x)));
  }

  async countDocuments(filter: object = {}) {
    return this.docs.filter((x) => matches(filter, x)).length;
  }

  async insertOne(doc: Doc) {
    if (this.docs.some((d) => d._id === doc._id)) {
      throw Object.assign(new Error("E11000 duplicate key"), { code: 11000 });
    }
    this.docs.push(clone(doc));
    return { acknowledged: true, insertedId: doc._id };
  }

  async updateOne(filter: Record<string, unknown>, upd: Record<string, object>, opts: { upsert?: boolean } = {}) {
    const d = this.docs.find((x) => matches(filter, x));
    if (d) {
      applyUpdate(d, upd, false);
      return { matchedCount: 1, modifiedCount: 1, upsertedCount: 0 };
    }
    if (!opts.upsert) return { matchedCount: 0, modifiedCount: 0, upsertedCount: 0 };
    const nd = seedFromFilter(filter);
    applyUpdate(nd, upd, true);
    this.docs.push(nd);
    return { matchedCount: 0, modifiedCount: 0, upsertedCount: 1 };
  }

  async findOneAndUpdate(
    filter: Record<string, unknown>,
    upd: Record<string, object>,
    opts: { upsert?: boolean; returnDocument?: "before" | "after" } = {},
  ) {
    let d = this.docs.find((x) => matches(filter, x));
    const before = d ? clone(d) : null;
    if (d) applyUpdate(d, upd, false);
    else if (opts.upsert) {
      d = seedFromFilter(filter);
      applyUpdate(d, upd, true);
      this.docs.push(d);
    }
    return opts.returnDocument === "after" ? (d ? clone(d) : null) : before;
  }

  async deleteOne(filter: object) {
    const i = this.docs.findIndex((x) => matches(filter, x));
    if (i < 0) return { deletedCount: 0 };
    this.docs.splice(i, 1);
    return { deletedCount: 1 };
  }
}

export function createFakeDb() {
  const cols = new Map<string, FakeCollection>();
  const db = {
    collection(name: string) {
      if (!cols.has(name)) cols.set(name, new FakeCollection());
      return cols.get(name)!;
    },
  };
  return { db: db as unknown as Db, raw: (name: string) => db.collection(name) };
}
