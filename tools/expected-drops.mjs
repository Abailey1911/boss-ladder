// Regenerates src/main/resources/com/bossladder/expected.json from OSRS Wiki drop tables.
// Usage: node tools/expected-drops.mjs src/main/resources/com/bossladder/expected.json report.json
// Not part of the plugin build; the plugin only reads the JSON it writes.
import fs from "fs";
const UA = {"User-Agent": "boss-ladder-plugin-dev (drop data)"};
const W = "https://oldschool.runescape.wiki/api.php";
const pages = {
 "Brutus":"Brutus","Obor":"Obor","Barrows":"Chest (Barrows)","Bryophyta":"Bryophyta","Gemstone Crab":"Gemstone Crab","Mimic":"The Mimic",
 "Chaos Fanatic":"Chaos Fanatic","Crazy Archaeologist":"Crazy archaeologist","Scorpia":"Scorpia","Giant Mole":"Giant Mole","Shellbane Gryphon":"Shellbane gryphon",
 "Scurrius":"Scurrius","Amoxliatl":"Amoxliatl","Calvar'ion":"Calvar'ion","Deranged Archaeologist":"Deranged archaeologist","King Black Dragon":"King Black Dragon",
 "Hespori":"Hespori","Kraken":"Kraken","Thermonuclear Smoke Devil":"Thermonuclear smoke devil","Spindel":"Spindel","Dagannoth Prime":"Dagannoth Prime",
 "Dagannoth Rex":"Dagannoth Rex","Dagannoth Supreme":"Dagannoth Supreme","Chaos Elemental":"Chaos Elemental","Cerberus":"Cerberus","Sarachnis":"Sarachnis",
 "Artio":"Artio","Skotizo":"Skotizo","Grotesque Guardians":"Grotesque Guardians","Moons of Peril":"Lunar Chest","Kalphite Queen":"Kalphite Queen",
 "Zalcano":"Zalcano","Abyssal Sire":"Abyssal Sire","Royal Titans":"Branda the Fire Queen","Alchemical Hydra":"Alchemical Hydra","Vet'ion":"Vet'ion",
 "Venenatis":"Venenatis","Callisto":"Callisto","Tombs of Amascut":"Chest (Tombs of Amascut)","Doom of Mokhaiotl":"Doom of Mokhaiotl",
 "Kree'arra":"Kree'arra","Commander Zilyana":"Commander Zilyana","General Graardor":"General Graardor","The Hueycoatl":"The Hueycoatl","K'ril Tsutsaroth":"K'ril Tsutsaroth",
 "The Gauntlet":"Reward Chest (The Gauntlet)","TzTok-Jad":"TzTok-Jad","Zulrah":"Zulrah","Vorkath":"Vorkath","Phantom Muspah":"Phantom Muspah",
 "Duke Sucellus":"Duke Sucellus","Vardorvis":"Vardorvis","Corporeal Beast":"Corporeal Beast","The Whisperer":"The Whisperer","The Leviathan":"The Leviathan",
 "The Nightmare":"The Nightmare","Araxxor":"Araxxor","The Corrupted Gauntlet":"Reward Chest (The Gauntlet)","Nex":"Nex",
 "Phosani's Nightmare":"Phosani's Nightmare","Theatre of Blood":"Monumental chest","Chambers of Xeric":"Ancient chest",
 "Yama":"Yama","TzKal-Zuk":"TzKal-Zuk","Sol Heredit":"Sol Heredit"};
// Which drop table version to use when a page has several (dropversion=...); first match wins, else the first version on the page.
const prefer = {"The Corrupted Gauntlet": /corrupted/i, "The Gauntlet": /^regular$/i, "Scurrius": /mvp|solo/i, "Vet'ion": /solo|^(?!.*group)/i,
  "Venenatis": /solo|^(?!.*group)/i, "Callisto": /solo|^(?!.*group)/i, "Yama": /^$/, "Obor": /members/i, "Bryophyta": /members/i, "Brutus": /members/i};
async function wikitext(t){ const j = await (await fetch(W+"?action=query&prop=revisions&rvprop=content&rvslots=main&format=json&redirects=1&titles="+encodeURIComponent(t),{headers:UA})).json(); const p=Object.values(j.query.pages)[0]; return p.revisions?p.revisions[0].slots.main["*"]:""; }
function num(s){ return Number(String(s).replace(/,/g,"")); }
function rate(r){
  r = String(r || "").trim();
  if (/^always$/i.test(r)) return 1;
  const m = /~?\s*([0-9.,]+)\s*\/\s*([0-9.,]+)/.exec(r);
  return m ? num(m[1]) / num(m[2]) : null;
}
function qty(q){
  q = String(q || "1").replace(/\(noted\)|\(.*?\)|<[^>]*>|\{\{[^}]*\}\}/gi, "").trim();
  const one = x => { x = x.trim(); return Number(x); };
  const parts = q.split(/[;,]/).map(x => x.trim()).filter(Boolean);
  const vals = parts.map(p => { const m = /^([0-9.,]+)\s*[-–]\s*([0-9.,]+)$/.exec(p); return m ? (one(m[1]) + one(m[2])) / 2 : one(p); }).filter(x => !isNaN(x));
  return vals.length ? vals.reduce((a, b) => a + b, 0) / vals.length : 1;
}
// Top-level templates with nested {{...}} kept whole.
function templates(t){
  const out = []; let i = 0;
  while ((i = t.indexOf("{{", i)) >= 0) {
    let d = 0, j = i;
    for (; j < t.length - 1; j++) { if (t[j] === "{" && t[j+1] === "{") { d++; j++; } else if (t[j] === "}" && t[j+1] === "}") { d--; j++; if (d === 0) break; } }
    out.push(t.slice(i, j + 1)); i = j + 1;
  }
  return out;
}
function expr(v){ return v.replace(/\{\{#expr:([^{}]*?)(?:\s+round\s+\d+)?\}\}/g, (m, e) => /^[0-9.\/()*+\- ]+$/.test(e) ? String(Function("return (" + e + ")")()) : m); }
function params(t){ const o = {}; let body = t.slice(2, -2), d = 0, cur = "", parts = [];
  for (let k = 0; k < body.length; k++) { const c = body[k], n = body[k+1];
    if ((c === "{" && n === "{") || (c === "[" && n === "[")) { d++; cur += c + n; k++; continue; }
    if ((c === "}" && n === "}") || (c === "]" && n === "]")) { d--; cur += c + n; k++; continue; }
    if (c === "|" && d === 0) { parts.push(cur); cur = ""; continue; } cur += c; }
  parts.push(cur); parts.slice(1).forEach(kv => { const i = kv.indexOf("="); if (i > 0) o[kv.slice(0, i).trim().toLowerCase()] = expr(kv.slice(i + 1).trim()); }); return o; }
function paramsOld(t){ const o = {}; t.replace(/^\{\{[^|]*\|?/, "").replace(/\}\}$/, "").split("|").forEach(kv => { const i = kv.indexOf("="); if (i > 0) o[kv.slice(0, i).trim().toLowerCase()] = kv.slice(i + 1).trim(); }); return o; }
const mapping = await (await fetch("https://prices.runescape.wiki/api/v1/osrs/mapping", {headers: UA})).json();
const latest = (await (await fetch("https://prices.runescape.wiki/api/v1/osrs/latest", {headers: UA})).json()).data;
const idOf = {}; mapping.forEach(m => { idOf[m.name.toLowerCase()] = m.id; });
idOf["coins"] = 995;
const priceOf = id => id === 995 ? 1 : (latest[id] ? ((latest[id].high || latest[id].low || 0) + (latest[id].low || latest[id].high || 0)) / 2 : 0);
const out = {}, report = {}, chances = {};
for (const [boss, page] of Object.entries(pages)) {
  const t = await wikitext(page);
  const toks = templates(t).filter(x => /^\{\{(DropsTableHead|DropsLine|DropsLineReward)\s*\|/.test(x) || /^\{\{DropsTableHead\s*\}\}/.test(x));
  const versions = [...new Set(toks.filter(x => x.startsWith("{{DropsTableHead")).map(x => params(x).dropversion || ""))];
  let ver = prefer[boss] ? versions.find(v => prefer[boss].test(v)) : undefined; if (ver === undefined) ver = versions.find(v => v) || "";
  let cur = "", ev = 0, lines = {}, chance = {}, skipped = 0;
  for (const tok of toks) {
    const p = params(tok);
    if (tok.startsWith("{{DropsTableHead")) { cur = p.dropversion || ""; continue; }
    if (cur !== "" && cur !== ver) continue;
    if (/awakened|quest variant|only dropped by the quest/i.test(p.raritynotes || "") || /awakened/i.test(p.namenotes || "")) continue;
    const r = rate(p.rarity); if (r === null) { skipped++; continue; }
    let name = (p.name || "").toLowerCase().replace(/#.*$/, "").trim(); if (name === "coins" || /^coins?$/.test(name)) name = "coins";
    const id = idOf[name]; if (!id) continue;   // untradeable or unknown: worth nothing to the totals anyway
    const e = r * qty(p.quantity) * (Number(p.rolls) || 1);
    lines[id] = (lines[id] || 0) + e; ev += e * priceOf(id);
    chance[id] = Math.min(1, (chance[id] || 0) + r * (Number(p.rolls) || 1));
  }
  out[boss] = Object.entries(lines).map(([id, e]) => [Number(id), Math.round(e * 1e6) / 1e6]).filter(x => x[1] > 0);
  chances[boss] = Object.entries(chance).filter(([id]) => Number(id) !== 995).map(([id, c]) => [Number(id), Number(c.toPrecision(4))]);
  report[boss] = {ev: Math.round(ev), lines: out[boss].length, ver, skipped, total: toks.length};
}
for (const b of ["Chambers of Xeric", "Tombs of Amascut", "TzTok-Jad", "TzKal-Zuk", "Sol Heredit"]) { out[b] = []; chances[b] = []; report[b].ev = 0; report[b].note = "no estimate"; }
report["Theatre of Blood"] = {ev: 360632, note: "wiki Average drop value (Monumental chest)"};
const items = {}; for (const [b, v] of Object.entries(out)) { if (v.length) items[b] = v; }
const rates = {}; for (const [b, v] of Object.entries(chances)) { if (v.length) rates[b] = v; }
fs.writeFileSync(process.argv[2], JSON.stringify({note: "Expected drops per kill (item id, average quantity) and the chance of each item per kill (rates), from OSRS Wiki drop tables on " + new Date().toISOString().slice(0, 10) + ". Bosses missing here (points-based raid chests, Jad, Zuk, Sol) are left out of the luck meter.", items, rates, fixed: {"Theatre of Blood": 360632}}));
fs.writeFileSync(process.argv[3], JSON.stringify(report, null, 1));
for (const [b, r] of Object.entries(report)) console.log(b.padEnd(26), String(r.ev).padStart(10), String(r.lines).padStart(4), "/", String(r.total).padEnd(4), r.ver, r.skipped ? "(no rate: " + r.skipped + ")" : "");
