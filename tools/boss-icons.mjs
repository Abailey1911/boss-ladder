// Rebuilds src/main/resources/com/bossladder/icons.json (boss -> item id of its pet, or a signature drop) from the OSRS Wiki.
// Usage: node tools/boss-icons.mjs src/main/resources/com/bossladder/icons.json
const UA = {"User-Agent": "boss-ladder-plugin-dev (icons)"};
const W = "https://oldschool.runescape.wiki/api.php";
const icon = {
 "Brutus":"Beef","Obor":"Hill giant club","Barrows":"Dharok's helm","Bryophyta":"Bryophyta's essence","Gemstone Crab":"Uncut diamond","Mimic":"Reward casket (elite)",
 "Chaos Fanatic":"Pet chaos elemental","Crazy Archaeologist":"Fedora","Scorpia":"Scorpia's offspring","Giant Mole":"Baby mole","Shellbane Gryphon":"Gryphon feather",
 "Scurrius":"Scurry","Amoxliatl":"Moxi","Calvar'ion":"Vet'ion jr.","Deranged Archaeologist":"Fedora","King Black Dragon":"Prince black dragon",
 "Hespori":"Bottomless compost bucket","Kraken":"Pet kraken","Thermonuclear Smoke Devil":"Pet smoke devil","Spindel":"Venenatis spiderling",
 "Dagannoth Prime":"Pet dagannoth prime","Dagannoth Rex":"Pet dagannoth rex","Dagannoth Supreme":"Pet dagannoth supreme","Chaos Elemental":"Pet chaos elemental",
 "Cerberus":"Hellpuppy","Sarachnis":"Sraracha","Artio":"Callisto cub","Skotizo":"Skotos","Grotesque Guardians":"Noon","Moons of Peril":"Blood moon helm",
 "Kalphite Queen":"Kalphite princess","Zalcano":"Smolcano","Abyssal Sire":"Abyssal orphan","Royal Titans":"Bran","Alchemical Hydra":"Ikkle hydra",
 "Vet'ion":"Vet'ion jr.","Venenatis":"Venenatis spiderling","Callisto":"Callisto cub","Tombs of Amascut":"Tumeken's guardian","Tombs of Amascut: Expert Mode":"Tumeken's guardian","Doom of Mokhaiotl":"Dom",
 "Kree'arra":"Pet kree'arra","Commander Zilyana":"Pet zilyana","General Graardor":"Pet general graardor","The Hueycoatl":"Huberte","K'ril Tsutsaroth":"Pet k'ril tsutsaroth",
 "The Gauntlet":"Youngllef","TzTok-Jad":"Tzrek-jad","Zulrah":"Pet snakeling","Vorkath":"Vorki","Phantom Muspah":"Muphin","Duke Sucellus":"Baron","Vardorvis":"Butch",
 "Corporeal Beast":"Pet dark core","The Whisperer":"Wisp","The Leviathan":"Lil'viathan","The Nightmare":"Little nightmare","Araxxor":"Nid",
 "The Corrupted Gauntlet":"Youngllef","Nex":"Nexling","Phosani's Nightmare":"Little nightmare","Theatre of Blood: Entry Mode":"Lil' zik","Theatre of Blood":"Lil' zik","Chambers of Xeric":"Olmlet",
 "Yama":"Yami","TzKal-Zuk":"Jal-nib-rek","Sol Heredit":"Smol heredit"};
const out = {};
const titles = [...new Set(Object.values(icon))];
const ids = {};
for (let i = 0; i < titles.length; i += 40) {
  const j = await (await fetch(W + "?action=query&prop=revisions&rvprop=content&rvslots=main&format=json&redirects=1&titles=" + encodeURIComponent(titles.slice(i, i + 40).join("|")), {headers: UA})).json();
  const redir = {}; (j.query.redirects || []).forEach(r => redir[r.to] = r.from); (j.query.normalized || []).forEach(r => redir[r.to] = redir[r.to] || r.from);
  for (const p of Object.values(j.query.pages)) {
    const t = p.revisions ? p.revisions[0].slots.main["*"] : "";
    const ib = t.indexOf("{{Infobox Item"); const m = ib < 0 ? null : /\|\s*id\d?\s*=\s*(\d+)/.exec(t.slice(ib));
    const key = titles.find(x => x.toLowerCase() === p.title.toLowerCase()) || redir[p.title] || p.title;
    ids[key] = m ? +m[1] : null;
  }
}
for (const [b, it] of Object.entries(icon)) out[b] = ids[it] ?? ids[Object.keys(ids).find(k => k.toLowerCase() === it.toLowerCase())] ?? null;
console.log(Object.entries(out).filter(([b, v]) => !v).map(([b]) => b + " (" + icon[b] + ")").join(", ") || "all found");
(await import("fs")).writeFileSync(process.argv[2], JSON.stringify(out));
console.log(JSON.stringify(out).slice(0, 400));
