/** Stored documents. Fields named `*Enc` hold AES-256-GCM ciphertext (see crypto.ts). */

export type OwnerDoc = {
  _id: "owner";
  pinHash: string;
  /** Bumped on PIN change: every issued token stops working. */
  tokenVersion: number;
  createdAt: Date;
  pinChangedAt: Date;
};

export type DeviceDoc = {
  _id: string;
  name: string;
  /** SHA-256 of the 32-byte device secret (the secret itself never leaves the phone after setup). */
  secretHash: string;
  createdAt: Date;
  lastSeenAt: Date;
  revoked: boolean;
};

export type AttemptDoc = {
  _id: string;
  fails: number;
  lockedUntil: Date | null;
  /** TTL index removes the document after this time. */
  expiresAt: Date;
};

export type ExpenseDoc = {
  _id: string;
  /** "YYYY-MM-DD" — plain so a month can be fetched without decrypting everything. */
  date: string;
  /** "YYYY-MM" */
  month: string;
  amountEnc: string;
  categoryEnc: string;
  noteEnc: string;
  createdAt: Date;
  updatedAt: Date;
};

export type BudgetDoc = {
  /** "YYYY-MM" */
  _id: string;
  amountEnc: string;
  updatedAt: Date;
};

export type SettingDoc = {
  _id: "categories";
  dataEnc: string;
  updatedAt: Date;
};

/** Decrypted expense as used in code. Amounts are integer paise to avoid float drift. */
export type Expense = {
  id: string;
  date: string;
  amountPaise: number;
  category: string;
  note: string;
  createdAt: Date;
  updatedAt: Date;
};
