// Prints fresh secrets for .env.local / Vercel. Run: npm run gen:secrets
import { randomBytes } from "node:crypto";
const b64 = (n) => randomBytes(n).toString("base64");
console.log(`JWT_SECRET=${b64(48)}
PIN_PEPPER=${b64(48)}
FIELD_KEY_V1=${b64(32)}
FIELD_KEY_CURRENT=1`);
