export const dynamic = "force-static";

const features = [
  ["Type it like a message", "Write “250, lunch” and it's logged. No forms."],
  ["See where it went", "Monthly charts by category, day and budget."],
  ["Yours alone", "PIN and fingerprint unlock. Your data is encrypted at rest."],
];

const html = `<!doctype html>
<html lang="en">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<title>kharcha</title>
<link rel="preconnect" href="https://fonts.googleapis.com">
<link rel="preconnect" href="https://fonts.gstatic.com" crossorigin>
<link href="https://fonts.googleapis.com/css2?family=Plus+Jakarta+Sans:wght@500;700;800&display=swap" rel="stylesheet">
<style>
:root{--ground:#F5F3FA;--card:#FFFFFF;--ink:#15121D;--sub:#5E586E;--line:#E7E3F0;--violet:#6B2EF5;--vtext:#6B2EF5}
@media (prefers-color-scheme:dark){:root{--ground:#0E0B15;--card:#1A1624;--ink:#F2EFF8;--sub:#B3ACC3;--line:#2C2639;--vtext:#A586FF}}
*{box-sizing:border-box}
body{margin:0;background:var(--ground);color:var(--ink);font:500 16px/1.55 "Plus Jakarta Sans",system-ui,sans-serif;-webkit-font-smoothing:antialiased}
.wrap{max-width:960px;margin:0 auto;padding:0 20px}
header{padding:24px 0}
.mark{font-size:24px;font-weight:800;letter-spacing:-.03em}
.mark span{color:var(--vtext)}
.hero{padding:72px 0 56px;text-align:center}
h1{font-size:clamp(36px,6vw,56px);line-height:1.08;font-weight:800;letter-spacing:-.03em;margin:0 auto 16px;max-width:640px}
h1 em{font-style:normal;color:var(--vtext)}
.hero p{color:var(--sub);font-size:18px;margin:0 auto;max-width:480px}
.grid{display:grid;grid-template-columns:repeat(auto-fit,minmax(240px,1fr));gap:16px;padding-bottom:72px}
.card{background:var(--card);border:1px solid var(--line);border-radius:24px;padding:24px}
.card h2{font-size:17px;font-weight:800;margin:0 0 6px}
.card p{margin:0;color:var(--sub);font-size:15px}
footer{border-top:1px solid var(--line);padding:24px 0 32px;color:var(--sub);font-size:14px}
</style>
</head>
<body>
<header class="wrap"><div class="mark">kharcha<span>.</span></div></header>
<main class="wrap">
<section class="hero">
<h1>Know where your <em>money</em> goes.</h1>
<p>A simple expense tracker for Android. Add a spend in a second, see your month at a glance.</p>
</section>
<section class="grid">
${features.map(([t, d]) => `<div class="card"><h2>${t}</h2><p>${d}</p></div>`).join("")}
</section>
</main>
<footer class="wrap">&copy; ${new Date().getFullYear()} kharcha</footer>
</body>
</html>`;

export function GET(): Response {
  return new Response(html, { headers: { "Content-Type": "text/html; charset=utf-8" } });
}
