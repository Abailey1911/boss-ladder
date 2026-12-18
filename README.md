# Boss Ladder

A RuneLite plugin for from-scratch bossing ladders: kill every boss in combat-level order, one kill
each, and gear up only with what the bosses drop.

- **Attempts**: start with your bank open. Whatever is in the bank then is set aside; anything taken
  out of it later is counted against the GP the bosses gave.
- **The ladder**: every boss from Brutus to Sol Heredit by combat level, each Dagannoth King on its own.
  Every boss can be turned on or off in the settings (the Bosses sections). Off by default: Slayer-task
  bosses, bosses that need an item first (Mimic, Hespori, Skotizo), Corporeal Beast, Phosani's Nightmare,
  Nex and Zalcano. Tombs of Amascut counts at raid level 150 or more; Entry Mode Theatre of Blood is its own
  rung before normal Theatre of Blood; Doom of Mokhaiotl sits near the end.
- **Boss breakdown**: click a finished boss to see each drop with its picture, value and drop rate (1/100
  or rarer is marked as a spoon), and the supplies it cost item by item.
- **Money**: loot from each boss, current total, GP from bosses, and supplies used per boss
  (what you had at the start of the boss, plus its loot, minus what you have now).
- **Buys**: GE buys and sells and shop buys (Barrows gloves, Perdu and the like) are logged, at the prices you
  actually paid and got: supplies you bought cost what you paid for them, and boss drops you sell count as loot
  at what they sold for.
- **Paying your bank back**: anything taken from the starting bank is owed to it. The amount is set aside from the
  run's coins in the bank and paid when the next boss starts; if they don't cover it, the panel says how much to
  deposit. Put the items back before then and nothing is owed.
  What comes out of a charged item (uncharging a trident, unloading a blowpipe) is the starting bank's as well.
  Finished with something you paid for? Bank it, click it in **Run's bank** (gold outline) and sell it back for what you paid.
- **The run's own in your bank**: supplies and gp the run bought or looted and then banked stay the
  run's. Deposits and withdrawals are logged, and the panel (and chat, after each boss) lists what's
  there (open **Run's bank** in the panel), so you know what you can take back out or sell.
- **Hide overlay / Show overlay** at the top of the panel turns the on-screen boxes off and on. The run is tracked either way.
- **Not yours**: items picked up off the ground that weren't your drop (a drop party, someone else's loot) count for
  nothing, kept, banked, lost or sold.
- **Teleports are free** (on by default): tabs, teleport jewellery and diary teleport items aren't charged or flagged
  when taken from the starting bank, and using them isn't counted as supplies.
- **Luck meter**: loot from each boss against what the OSRS Wiki drop tables expect from that kill,
  per boss and for the run so far ("Luck 132%"). Bosses without a usable table (Chambers of Xeric
  and Tombs of Amascut, which pay out by points, plus Jad, Zuk and Sol Heredit) are left out of it.
- **Proof**: a screenshot of every boss drop and death, and a log where each line carries
  the hash of the line before it, so edits show up ("Check log" in the panel also checks every screenshot against the hash logged with it, and
  that no lines were cut off the end).
- **Flags**: starting a boss carrying something taken out of the starting bank (taking it out and
  putting it back isn't flagged), kills out of order, extra kills, loot from the wrong boss, clue rewards
  from clues no ladder boss dropped, wealth that came from nowhere, and spending more than the bosses gave.
- **Discord** (optional): each boss's drop ("Pho K · Attempt #2 · Boss #1 Brutus · 348 gp", with a
  screenshot), the end of an attempt, and a flag when a boss is started carrying starting-bank items.
  Everything else stays in the log; the posts show your luck and how many flags are open.

Crystal shards are valued at what they make as divine super combat potions, so Gauntlet and Zalcano
shards count as loot.

The expected drops in `src/main/resources/com/bossladder/expected.json` come from the OSRS Wiki;
`tools/expected-drops.mjs` rebuilds them.
