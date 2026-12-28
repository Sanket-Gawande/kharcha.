# kharcha

A personal expense tracker: add spends like chat messages, see where your money goes.

- `backend/` is a Next.js API for Vercel, backed by MongoDB.
- `android/` is a native Kotlin + Jetpack Compose app. It's small, starts fast and is Android only.

| Add a spend | See where it went |
|:---:|:---:|
| <img src="docs/add-spend.gif" width="270" alt="Typing 250, lunch and 1200 cab home; the amount left updates right away"> | <img src="docs/insights.gif" width="270" alt="Insights: budget pace, spending by category, a day-by-day calendar and the last 6 months"> |

It follows the phone's light or dark theme:

<p align="center">
  <img src="docs/light-home.png" width="240" alt="Home in light mode">
  <img src="docs/light-insights.png" width="240" alt="Insights in light mode">
  <img src="docs/light-calendar.png" width="240" alt="Day-by-day calendar and monthly totals in light mode">
</p>

<sub>All amounts shown are sample data.</sub>

---

## 1. Run the backend locally

You need Node 20+ and MongoDB running on your PC. Pick one way to run MongoDB:

- Install **MongoDB Community Server** (Windows installer, runs as a service on port 27017), or
- with Docker: `docker run -d --name kharcha-mongo -p 27017:27017 mongo:7`

```powershell
cd backend
npm install
npm run gen:secrets          # prints fresh secrets
copy .env.example .env.local # paste the secrets in, keep MONGODB_URI=mongodb://127.0.0.1:27017
npm test                     # 17 API tests
npm run dev -- -H 0.0.0.0    # listens on your Wi-Fi too, so the phone can reach it
```

Check it at <http://localhost:3000/api/health>.

**Phone on the same Wi-Fi:** find your PC's IP with `ipconfig` (for example 192.168.1.23) and set `kharcha.apiUrl=http://192.168.1.23:3000` in `android/gradle.properties` for a debug build. If the phone can't connect, allow Node through Windows Firewall on private networks.

### Environment variables

| Name | What it is |
|---|---|
| `MONGODB_URI` | Local: `mongodb://127.0.0.1:27017`. Production: your Atlas connection string |
| `MONGODB_DB` | Database name (default `kharcha`) |
| `JWT_SECRET` | Signs login tokens |
| `PIN_PEPPER` | Mixed into PIN hashes, so a database leak alone can't be brute-forced |
| `FIELD_KEY_V1` | 32-byte AES-256 key that encrypts amount, category and note in the database |
| `FIELD_KEY_CURRENT` | Which key version encrypts new data (`1`) |
| `TOKEN_TTL_MINUTES` | How long a login lasts (default 60) |

**Back up `FIELD_KEY_V1` and `PIN_PEPPER`** (in a password manager, for example). Without them the data can't be read and the PIN can't be checked.

---

## 2. Deploy the backend to Vercel

```powershell
cd backend
npx vercel login
npx vercel link            # choose "create a new project", e.g. kharcha-api
# add each variable for Production (paste the value when asked):
npx vercel env add MONGODB_URI production
npx vercel env add MONGODB_DB production
npx vercel env add JWT_SECRET production
npx vercel env add PIN_PEPPER production
npx vercel env add FIELD_KEY_V1 production
npx vercel env add FIELD_KEY_CURRENT production
npx vercel env add TOKEN_TTL_MINUTES production
npx vercel --prod
```

Use **new secrets for production** (`npm run gen:secrets` again), not your local ones.

In Atlas, under Network Access, allow `0.0.0.0/0`, because Vercel functions don't have fixed IPs. That makes the database password the only gate on network access, so use a strong one and a database user limited to the `kharcha` database.

---

## 3. Build and install the Android app

1. Open the `android` folder in Android Studio and let it sync. It downloads Gradle and its libraries the first time.
2. In `android/gradle.properties`, set `kharcha.apiUrl` to your server. It's baked into the build; the app has no setting to change it.
3. Plug in your phone with **USB debugging** on, select it at the top of Android Studio, and press **Run ▶**.

Or build from a terminal: `cd android` then `gradlew.bat installDebug`.

- **Debug builds** may use `http://` (handy for your local PC server).
- **Release builds** (`gradlew.bat assembleRelease`) only allow `https://`, so point them at Vercel.

### First launch

1. Create a 6-digit PIN and confirm it. The first phone creates the account; on later phones the app asks for that same PIN.
2. Turn on fingerprint/face unlock when the app offers it.
3. The app locks itself after a minute in the background.

### Typing spends

| Type | Result |
|---|---|
| `250, lunch with team` | ₹250 in the selected category |
| `1,200 groceries #groc` | `#` picks a category by name |
| `lunch 250` | Amount at the end works too |
| `budget 30000` | Sets this month's budget |

Tap a spend to edit or delete it (deletes can be undone). The pencil on the purple card sets the budget. A month without its own budget carries the last one forward.

---

## Security, in short

- **Login:** the first phone to register creates the account and its PIN, so register right after deploying. Later phones must enter that PIN to register. Each phone gets a random device secret, kept in Android Keystore-protected storage. Every login needs that secret plus your PIN. Biometrics only release the stored PIN on the phone.
- **Brute-force protection:** 5 wrong PINs lock that phone for 1 minute, then 2, 4, 8 … up to 24 hours. Registering a new phone with a wrong PIN is rate-limited per IP and globally (5 wrong PINs lock registration for everyone), and unknown devices are rate-limited by IP. Counters live in MongoDB, so the limits hold across every serverless instance.
- **PIN storage:** PINs are stored as scrypt hashes of an HMAC with the server-only pepper.
- **Tokens:** login tokens are short-lived HS256 JWTs. Changing the PIN signs out every session, and removing a phone revokes it immediately.
- **Data encryption:** amount, category, note, budgets and the category list are encrypted with AES-256-GCM before they reach MongoDB. Each value gets a fresh random IV, and is tied to its record and field so it can't be moved or swapped. Only the date and month are stored readable, so a month can be fetched. Keys can be rotated (add `FIELD_KEY_V2`, set `FIELD_KEY_CURRENT=2`).
- **Request handling:** strict input validation, 16 KB body limit, no-store caching, security headers, and errors that don't leak internals.
