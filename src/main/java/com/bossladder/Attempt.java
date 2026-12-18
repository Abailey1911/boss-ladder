package com.bossladder;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.runelite.api.gameval.ItemID;

/**
 * One run up the ladder, saved as JSON. The money model:
 * <ul>
 * <li><b>Starting bank</b> (stash): what was in the bank when the attempt started. It is left out of
 * every total, and the first time any of it is used (the bank holds less of an item than the stash
 * had) that part is charged as an <b>outside item</b>, as if it had been bought with boss GP.</li>
 * <li><b>Current total</b>: everything owned (inventory, gear, bank, looting bag, GE offers) minus the
 * untouched starting bank, minus outside items. Buying and selling barely move it; eating, drinking,
 * firing ammo and dying do.</li>
 * <li><b>Supplies</b> for a boss: total when the boss started + its loot - total now. That is the
 * "bought 5 sharks, ended with 3" estimate, done for everything at once.</li>
 * <li><b>GP</b>: coins owned, less starting-bank coins and outside items. Below zero means more was
 * spent than the bosses gave.</li>
 * </ul>
 * Prices are frozen per attempt the first time an item is valued, so price swings don't show up as
 * gains or losses.
 */
final class Attempt
{
	interface Prices
	{
		long of(int itemId);
	}

	static final class RungResult
	{
		int index;
		String number;
		String title;
		long killedAt;
		long loot;
		long supplies;
		/** Loot the wiki drop tables expect from this rung's kills; 0 when unknown or skipped. */
		long expected;
		/** What it dropped (item -> quantity), and what went down in what you own while fighting it. */
		Map<Integer, Long> drops = new HashMap<>();
		Map<Integer, Long> used = new HashMap<>();
		/** The drops again, by the boss (or "Clue rewards") they came from: the Dagannoth Kings share a rung. */
		Map<String, Map<Integer, Long>> dropsBy = new LinkedHashMap<>();
		/** Drops of this rung already sold: each one is re-valued at its sale price once. */
		Map<Integer, Long> sold = new HashMap<>();
	}

	static final class Flag
	{
		long t;
		String kind;
		String text;
		long amount;
		boolean approved;
	}

	int number;
	long startedAt;
	long endedAt;
	String endReason;
	List<String> ladder = new ArrayList<>();
	int killsPerBoss = 1;
	int rung;
	Map<String, Integer> kills = new HashMap<>();
	Map<Integer, Long> stash = new HashMap<>();
	/** Starting-bank items taken out and charged: item -> {quantity still out, cost per item}. */
	Map<Integer, long[]> taken = new HashMap<>();
	/** Taken items with no GE price, once the rest is paid for: there was nothing to pay, so they're still the starting bank's. */
	Map<Integer, Long> unpriced = new HashMap<>();
	/** Starting-bank items paid for in coins: item -> {quantity, gp paid}. Once back in the bank they can be sold back for that. */
	Map<Integer, long[]> bought = new HashMap<>();
	/** Inventory options that empty a charged item (a trident's runes, a blowpipe's darts and scales). */
	static final List<String> EMPTY_OPTIONS = java.util.Arrays.asList("Uncharge", "Unload", "Dismantle");
	/** "item:option" for items taken from the starting bank and not emptied that way yet: what's inside is the starting bank's. */
	java.util.Set<String> filled = new java.util.HashSet<>();
	/** What the run owes the starting bank for things taken out of it, until paid back in coins or put back. */
	long owed;
	/**
	 * Potion storage. Its contents aren't in the bank's item list, so it's tracked by doses as potions go
	 * in and out while banking: the run's own doses stored there (and their value), and doses taken from
	 * what was stored before the run ({doses, gp per dose}), which are charged like the starting bank.
	 */
	Map<String, Long> potionDoses = new HashMap<>();
	long potionValue;
	Map<String, long[]> potionTaken = new HashMap<>();
	/** What of taken / potionTaken has been flagged: withdrawals are flagged together when the bank closes. */
	Map<Integer, Long> flaggedTaken = new HashMap<>();
	Map<String, Long> flaggedPotions = new HashMap<>();
	/** 1 once bank placeholders are left out of the bank (older saves counted them as the item). */
	int bankVersion;
	long outside;
	long lootTotal;
	long rungLoot;
	long rungStartTotal;
	long rungStartedAt;
	/** A finished rung still collecting its loot and last supplies; -1 when none. */
	int closingRung = -1;
	long closingLoot;
	long closingStartTotal;
	long closingKilledAt;
	/** Items dropped on the current and closing rungs, and what was owned when each rung started. */
	Map<String, Map<Integer, Long>> rungDropsBy = new LinkedHashMap<>();
	Map<String, Map<Integer, Long>> closingDropsBy = new LinkedHashMap<>();
	Map<Integer, Long> rungStartItems = new HashMap<>();
	Map<Integer, Long> closingStartItems = new HashMap<>();
	List<RungResult> results = new ArrayList<>();
	Map<Integer, Long> prices = new HashMap<>();
	Map<Integer, Long> bank = new HashMap<>();
	Map<Integer, Long> lootingBag = new HashMap<>();
	/** The player's name, for the Discord posts. */
	String player;
	/** The last boss (rung index) checked at its start for starting-bank items being carried. */
	int checkedRung = -1;
	/** GE slot -> {item, quantity done, gp done}, so fills while logged out still get logged. */
	Map<Integer, long[]> ge = new HashMap<>();
	/**
	 * GE offers left up from before the run: slot -> {item, canonical item, buy 1/0, price, total, sold, spent}.
	 * They are no part of the run; once a slot stops holding that offer (collected), everything it held
	 * joins the starting bank.
	 */
	Map<Integer, long[]> preGe = new HashMap<>();
	List<Flag> flags = new ArrayList<>();
	long flaggedExcess;
	boolean overBudgetFlagged;
	int logSeq;
	String logHash = "";
	/** Clue scrolls dropped by ladder bosses and not yet opened, by tier ("hard"): their rewards count as loot. */
	Map<String, Integer> clues = new HashMap<>();
	/** The last lines of the log, for the panel. */
	List<String> recent = new ArrayList<>();
	/**
	 * Items picked up off the ground that weren't this run's to pick up (a drop party, someone else's drop): item ->
	 * quantity. They count for nothing, kept or lost; coins from selling them don't count either.
	 */
	Map<Integer, Long> found = new HashMap<>();
	long foundCoins;
	/** Drops of the current and closing rungs already sold (see RungResult.sold). */
	Map<Integer, Long> rungSold = new HashMap<>();
	Map<Integer, Long> closingSold = new HashMap<>();
	/**
	 * What GE and shop trades moved during the current and closing rungs (+ came in, - went out, coins too), so the
	 * boss's breakdown doesn't list sold loot as supplies used, or count bought gear twice.
	 */
	Map<Integer, Long> rungTrade = new HashMap<>();
	Map<Integer, Long> closingTrade = new HashMap<>();

	/** A trade moved qty of an item in (+) or out (-). */
	void trade(int id, long qty)
	{
		Money.add(closingRung >= 0 ? closingTrade : rungTrade, id, qty);
	}

	boolean active()
	{
		return endedAt == 0;
	}

	static long value(Map<Integer, Long> items, Prices p)
	{
		long v = 0;
		for (Map.Entry<Integer, Long> e : items.entrySet())
		{
			v += p.of(e.getKey()) * e.getValue();
		}
		return v;
	}

	/**
	 * The bank changed: anything it now holds less of than the untouched starting bank was taken out
	 * of the starting bank. Charges it as an outside item and returns one line per item taken.
	 */
	List<String> useStash(Map<Integer, Long> bankNow, Prices p, Names names)
	{
		return useStash(bankNow, p, names, id -> false);
	}

	/** As above; items that are free (teleports, with "Teleports are free" on) leave the starting bank without a charge or a flag. */
	List<String> useStash(Map<Integer, Long> bankNow, Prices p, Names names, java.util.function.IntPredicate free)
	{
		List<String> out = new ArrayList<>();
		for (Map.Entry<Integer, Long> e : new ArrayList<>(stash.entrySet()))
		{
			long have = bankNow.getOrDefault(e.getKey(), 0L);
			if (have >= e.getValue())
			{
				continue;
			}
			if (free.test(e.getKey()))
			{
				// no charge, no flag: it just stops being part of the starting bank
				if (have <= 0)
				{
					stash.remove(e.getKey());
				}
				else
				{
					stash.put(e.getKey(), have);
				}
				continue;
			}
			long unit = p.of(e.getKey()), used = e.getValue() - have, cost = used * unit;
			outside += cost;
			long[] t = taken.computeIfAbsent(e.getKey(), k -> new long[]{0, unit});
			t[0] += used;
			t[1] = unit;
			owed += cost;
			for (String o : EMPTY_OPTIONS)
			{
				filled.add(e.getKey() + ":" + o);
			}
			if (have <= 0)
			{
				stash.remove(e.getKey());
			}
			else
			{
				stash.put(e.getKey(), have);
			}
			// untradeables (a fire cape, a quest item) have no price but taking them is still flagged
			out.add(used + " x " + names.of(e.getKey()) + " (" + (cost > 0 ? Money.gp(cost) : "no GE price") + ")");
		}
		return out;
	}

	/**
	 * An item from the starting bank was emptied: what came out of it was in there before the run, so it's
	 * charged like anything else taken from the starting bank (and refunded once it's put back). If the item
	 * itself hasn't been paid for, the emptied one takes its place. lost is how many of the item are gone
	 * (0 when it stays the same item). Returns what was charged: item -> quantity, empty if it was the run's.
	 */
	Map<Integer, Long> emptied(int item, String option, long lost, Map<Integer, Long> gained, java.util.function.IntPredicate stackable, Prices p)
	{
		Map<Integer, Long> out = new LinkedHashMap<>();
		if (!filled.remove(item + ":" + option))
		{
			return out;
		}
		long[] t = taken.get(item);
		long swap = t == null ? 0 : Math.min(lost, t[0]);
		if (swap > 0)
		{
			outside -= swap * t[1];
			owed = Math.max(0, owed - swap * t[1]);
			t[0] -= swap;
			if (t[0] <= 0)
			{
				taken.remove(item);
			}
		}
		for (Map.Entry<Integer, Long> e : gained.entrySet())
		{
			if (swap <= 0 && !stackable.test(e.getKey()))
			{
				continue; // the item itself, already paid for
			}
			long unit = p.of(e.getKey()), cost = unit * e.getValue();
			long[] g = taken.computeIfAbsent(e.getKey(), k -> new long[]{0, unit});
			g[0] += e.getValue();
			g[1] = unit;
			outside += cost;
			owed += cost;
			out.put(e.getKey(), e.getValue());
		}
		return out;
	}

	/**
	 * Items taken from the starting bank and now back in it: they return to the starting bank and their
	 * charge is refunded. Returns {item, quantity, refund} for each.
	 */
	List<long[]> returnStash(Map<Integer, Long> bankNow)
	{
		List<long[]> out = new ArrayList<>();
		for (Map.Entry<Integer, long[]> e : new ArrayList<>(taken.entrySet()))
		{
			long[] t = e.getValue();
			long extra = bankNow.getOrDefault(e.getKey(), 0L) - stash.getOrDefault(e.getKey(), 0L);
			long back = Math.min(extra, t[0]);
			if (back <= 0)
			{
				continue;
			}
			long refund = back * t[1];
			Money.add(stash, e.getKey(), back);
			outside -= refund;
			owed = Math.max(0, owed - refund);
			t[0] -= back;
			if (t[0] <= 0)
			{
				taken.remove(e.getKey());
			}
			out.add(new long[]{e.getKey(), back, refund});
		}
		for (Map.Entry<Integer, Long> e : new ArrayList<>(unpriced.entrySet()))
		{
			long back = Math.min(e.getValue(), bankNow.getOrDefault(e.getKey(), 0L) - stash.getOrDefault(e.getKey(), 0L));
			if (back > 0)
			{
				Money.add(stash, e.getKey(), back);
				unpriced.merge(e.getKey(), -back, Long::sum);
				unpriced.remove(e.getKey(), 0L);
				out.add(new long[]{e.getKey(), back, 0});
			}
		}
		return out;
	}

	/** Coins in the bank that belong to the run (beyond the starting bank's): what can pay the bank back. */
	/** How many of an item can be sold back to the starting bank: bought from it, and the run has them in the bank. */
	long canSellBack(int id)
	{
		long[] b = bought.get(id);
		return b == null ? 0 : Math.min(b[0], Math.max(0, bank.getOrDefault(id, 0L) - stash.getOrDefault(id, 0L)));
	}

	/** What selling n of them back pays: what they cost. */
	long sellBackValue(int id, long n)
	{
		long[] b = bought.get(id);
		return b == null || b[0] <= 0 ? 0 : b[1] * n / b[0];
	}

	/**
	 * Undoes paying for starting-bank items: up to n of them join the starting bank again and the coins paid
	 * for them are the run's again. Returns {quantity, gp}, zeros if there's nothing to sell back.
	 */
	long[] sellBack(int id, long n, Prices p)
	{
		n = Math.min(n, canSellBack(id));
		long gp = sellBackValue(id, n);
		if (n <= 0 || stash.getOrDefault(ItemID.COINS, 0L) < gp)
		{
			return new long[]{0, 0};
		}
		long[] b = bought.get(id);
		b[0] -= n;
		b[1] -= gp;
		if (b[0] <= 0)
		{
			bought.remove(id);
		}
		Money.add(stash, id, n);
		Money.add(stash, ItemID.COINS, -gp);
		// the item's price can have moved since (bought more of it): that's neither loot nor supplies
		long adj = gp - n * p.of(id);
		if (closingRung >= 0)
		{
			closingStartTotal += adj;
		}
		else
		{
			rungStartTotal += adj;
		}
		return new long[]{n, gp};
	}

	/** The run's own items in the bank: whatever it holds beyond the starting bank (coins too). */
	Map<Integer, Long> runInBank()
	{
		Map<Integer, Long> out = new HashMap<>();
		for (Map.Entry<Integer, Long> e : bank.entrySet())
		{
			long n = e.getValue() - stash.getOrDefault(e.getKey(), 0L);
			if (n > 0)
			{
				out.put(e.getKey(), n);
			}
		}
		return out;
	}

	long runCoinsInBank()
	{
		return Math.max(0, bank.getOrDefault(ItemID.COINS, 0L) - stash.getOrDefault(ItemID.COINS, 0L));
	}

	/**
	 * Pays the starting bank back from the run's coins in the bank: those coins join the starting bank
	 * and the charge comes off. Totals don't move (the cost was already counted); the debt is settled.
	 * All of it or nothing: what was taken is forgotten once it's paid, so a part payment would leave the
	 * rest owed with no way to put the items back instead. Returns the amount paid.
	 */
	long payBack()
	{
		long pay = owed;
		if (pay <= 0 || runCoinsInBank() < pay)
		{
			return 0;
		}
		Money.add(stash, ItemID.COINS, pay);
		outside -= pay;
		owed -= pay;
		taken.forEach((id, t) ->
		{
			if (t[1] == 0)
			{
				Money.add(unpriced, id, t[0]);
			}
			else if (id != ItemID.COINS)
			{
				long[] b = bought.computeIfAbsent(id, k -> new long[2]);
				b[0] += t[0];
				b[1] += t[0] * t[1];
			}
		});
		taken.clear();
		potionTaken.clear();
		flaggedTaken.clear();
		flaggedPotions.clear();
		return pay;
	}

	/**
	 * Doses of a potion moved between the inventory and potion storage while banking: positive came out,
	 * negative went in. The run's own stored doses come out first; anything beyond them was stored before
	 * the run and is charged (and owed). Doses going in refund earlier charges first, then are kept as the
	 * run's. Returns {gp charged, gp refunded, doses from before the run, doses that were the run's}.
	 */
	long[] potionMoved(String potion, long doses, long perDose)
	{
		long charged = 0, refunded = 0, fromStart = 0, own = 0;
		if (doses > 0)
		{
			long mine = Math.min(doses, potionDoses.getOrDefault(potion, 0L));
			own = mine;
			if (mine > 0)
			{
				potionDoses.merge(potion, -mine, Long::sum);
				potionDoses.remove(potion, 0L);
				potionValue = Math.max(0, potionValue - mine * perDose);
			}
			long rest = doses - mine;
			if (rest > 0)
			{
				fromStart = rest;
				charged = rest * perDose;
				outside += charged;
				owed += charged;
				long[] t = potionTaken.computeIfAbsent(potion, k -> new long[]{0, perDose});
				t[0] += rest;
				t[1] = perDose;
			}
		}
		else if (doses < 0)
		{
			long in = -doses;
			long[] t = potionTaken.get(potion);
			long back = t == null ? 0 : Math.min(in, t[0]);
			if (back > 0)
			{
				refunded = back * t[1];
				t[0] -= back;
				if (t[0] == 0)
				{
					potionTaken.remove(potion);
				}
				outside -= refunded;
				owed = Math.max(0, owed - refunded);
			}
			long rest = in - back;
			own = rest;
			if (rest > 0)
			{
				potionDoses.merge(potion, rest, Long::sum);
				potionValue += rest * perDose;
			}
		}
		return new long[]{charged, refunded, fromStart, own};
	}

	/**
	 * Withdrawals from the starting bank (and potion storage) not flagged yet: one line each, and their
	 * cost in out[0]. Marks them flagged. Called when the bank closes so a banking trip is one flag.
	 */
	List<String> unflaggedWithdrawals(Names names, long[] out)
	{
		List<String> lines = new ArrayList<>();
		long gp = 0;
		for (Map.Entry<Integer, long[]> e : taken.entrySet())
		{
			long q = e.getValue()[0] - flaggedTaken.getOrDefault(e.getKey(), 0L);
			if (q > 0)
			{
				long cost = q * e.getValue()[1];
				gp += cost;
				lines.add(q + " x " + names.of(e.getKey()) + " (" + (cost > 0 ? Money.gp(cost) : "no GE price") + ")");
			}
		}
		for (Map.Entry<String, long[]> e : potionTaken.entrySet())
		{
			long q = e.getValue()[0] - flaggedPotions.getOrDefault(e.getKey(), 0L);
			if (q > 0)
			{
				long cost = q * e.getValue()[1];
				gp += cost;
				lines.add(q + " doses of " + e.getKey() + " from potion storage (" + Money.gp(cost) + ")");
			}
		}
		flaggedTaken.clear();
		taken.forEach((k, v) -> flaggedTaken.put(k, v[0]));
		flaggedPotions.clear();
		potionTaken.forEach((k, v) -> flaggedPotions.put(k, v[0]));
		out[0] = gp;
		return lines;
	}

	static long[] preOffer(int item, int canonical, boolean buy, long price, long total, long sold, long spent)
	{
		return new long[]{item, canonical, buy ? 1 : 0, price, total, sold, spent};
	}

	/** True while the slot still holds the pre-run offer (so the run leaves it alone). */
	boolean isPreOffer(int slot, int itemNow, boolean empty)
	{
		long[] p = preGe.get(slot);
		return p != null && !empty && p[0] == itemNow;
	}

	/**
	 * A pre-run slot was looked at again. While it holds the same offer, its progress is noted. Once it
	 * doesn't (collected, or replaced), what it last held goes into the starting bank. Returns the
	 * items released, or null if the offer is still up (or the slot wasn't pre-run).
	 */
	Map<Integer, Long> preOfferUpdate(int slot, int itemNow, boolean empty, long sold, long spent)
	{
		long[] p = preGe.get(slot);
		if (p == null)
		{
			return null;
		}
		if (!empty && p[0] == itemNow)
		{
			p[5] = sold;
			p[6] = spent;
			return null;
		}
		preGe.remove(slot);
		Map<Integer, Long> out = new HashMap<>();
		int item = (int) p[1];
		boolean buy = p[2] == 1;
		long price = p[3], total = p[4], done = p[5], gp = p[6];
		if (buy)
		{
			Money.add(out, item, done);
			Money.add(out, ItemID.COINS, Math.max(0, price * total - gp));
		}
		else
		{
			Money.add(out, item, total - done);
			Money.add(out, ItemID.COINS, Money.afterTax(item, gp, done));
		}
		out.forEach((k, v) -> Money.add(stash, k, v));
		return out;
	}

	interface Names
	{
		String of(int itemId);
	}

	long currentTotal(Map<Integer, Long> owned, Prices p)
	{
		return value(owned, p) - value(stash, p) - foundValue(owned, p) - outside - foundCoins + potionValue;
	}

	/** What the picked-up items still held are worth (they don't count). */
	long foundValue(Map<Integer, Long> owned, Prices p)
	{
		long v = 0;
		for (Map.Entry<Integer, Long> e : found.entrySet())
		{
			v += p.of(e.getKey()) * foundHeld(e.getKey(), owned);
		}
		return v;
	}

	/** How many of a picked-up item are still held, beyond the starting bank's. */
	long foundHeld(int id, Map<Integer, Long> owned)
	{
		return Math.min(found.getOrDefault(id, 0L), Math.max(0, owned.getOrDefault(id, 0L) - stash.getOrDefault(id, 0L)));
	}

	long gp(Map<Integer, Long> owned)
	{
		return owned.getOrDefault(ItemID.COINS, 0L) - stash.getOrDefault(ItemID.COINS, 0L) - foundHeld(ItemID.COINS, owned) - outside - foundCoins;
	}

	/** Supplies used on the boss being fought (or just killed), given the current total. */
	long supplies(long total)
	{
		return closingRung >= 0 ? closingStartTotal + closingLoot - total : rungStartTotal + rungLoot - total;
	}

	/** Every boss on the rung has its kills. */
	boolean rungDone(Ladder.Rung r)
	{
		for (Ladder.Boss b : r.bosses)
		{
			if (kills.getOrDefault(b.name, 0) < killsPerBoss)
			{
				return false;
			}
		}
		return true;
	}

	/** The current rung's kills are in: move the pointer on, keep the rung open to collect its loot. */
	void finishRung(Ladder.Rung r, long now)
	{
		closingRung = r.index;
		closingLoot = rungLoot;
		closingStartTotal = rungStartTotal;
		closingKilledAt = now;
		closingDropsBy = rungDropsBy;
		closingStartItems = rungStartItems;
		closingSold = rungSold;
		rungSold = new HashMap<>();
		closingTrade = rungTrade;
		rungTrade = new HashMap<>();
		rungDropsBy = new LinkedHashMap<>();
		rung = r.index + 1;
		kills.clear();
		rungLoot = 0;
	}

	/** Items a ladder boss dropped, credited to its rung (still being fought, closing, or just finished). */
	void addDrops(int rungIndex, String boss, Map<Integer, Long> items)
	{
		Map<String, Map<Integer, Long>> to = null;
		RungResult done = null;
		if (rungIndex == closingRung)
		{
			to = closingDropsBy;
		}
		else if (rungIndex == rung)
		{
			to = rungDropsBy;
		}
		else
		{
			for (int i = results.size() - 1; i >= 0 && to == null; i--)
			{
				if (results.get(i).index == rungIndex)
				{
					done = results.get(i);
					to = done.dropsBy;
					// it arrived after the next rung started counting: that rung began with it
					items.forEach((k, v) -> Money.add(rungStartItems, k, v));
				}
			}
		}
		if (to != null)
		{
			Map<Integer, Long> t = to.computeIfAbsent(boss, x -> new HashMap<>());
			items.forEach((k, v) -> Money.add(t, k, v));
			if (done != null)
			{
				RungResult d = done;
				items.forEach((k, v) -> Money.add(d.drops, k, v));
			}
		}
	}

	static Map<Integer, Long> merged(Map<String, Map<Integer, Long>> by)
	{
		Map<Integer, Long> out = new HashMap<>();
		by.values().forEach(m -> m.forEach((k, v) -> Money.add(out, k, v)));
		return out;
	}

	/** What went down between the start and now, after adding what dropped: the supplies, item by item. */
	static Map<Integer, Long> used(Map<Integer, Long> start, Map<Integer, Long> drops, Map<Integer, Long> now)
	{
		Map<Integer, Long> out = new HashMap<>();
		Map<Integer, Long> had = Money.sum(start, drops);
		for (Map.Entry<Integer, Long> e : had.entrySet())
		{
			long d = e.getValue() - now.getOrDefault(e.getKey(), 0L);
			if (d > 0)
			{
				out.put(e.getKey(), d);
			}
		}
		return out;
	}

	/** The loot is in: record the finished rung and start counting the next one from here. */
	RungResult closeRung(Ladder ladder, long total)
	{
		return closeRung(ladder, total, null);
	}

	/** As above; with what is owned now, the supplies are itemised too. */
	RungResult closeRung(Ladder ladder, long total, Map<Integer, Long> owned)
	{
		if (closingRung < 0)
		{
			return null;
		}
		Ladder.Rung r = ladder.rungs().get(closingRung);
		RungResult res = new RungResult();
		res.index = r.index;
		res.number = r.number();
		res.title = r.title();
		res.killedAt = closingKilledAt;
		res.loot = closingLoot;
		res.supplies = closingStartTotal + closingLoot - total;
		res.dropsBy = closingDropsBy;
		res.drops = merged(closingDropsBy);
		if (owned != null)
		{
			res.used = used(Money.sum(closingStartItems, closingTrade), res.drops, owned);
			found.keySet().forEach(res.used::remove);
			rungStartItems = new HashMap<>(owned);
		}
		res.sold = closingSold;
		closingSold = new HashMap<>();
		closingTrade = new HashMap<>();
		closingDropsBy = new LinkedHashMap<>();
		closingStartItems = new HashMap<>();
		results.add(res);
		closingRung = -1;
		rungStartTotal = total;
		rungStartedAt = closingKilledAt;
		return res;
	}

	/**
	 * Sold qty of an item for gp in all while it was valued at unit each. Picked-up items go first: they never
	 * counted, so neither do their coins. Then boss drops not sold yet, newest boss first: their loot counts at
	 * what they really sold for. Returns {change to finished bosses' loot, quantity covered}.
	 */
	long[] realizeSale(int id, long qty, long gp, long unit)
	{
		if (qty <= 0)
		{
			return new long[]{0, 0};
		}
		long left = qty, past = 0;
		long f = Math.min(left, found.getOrDefault(id, 0L));
		if (f > 0)
		{
			foundCoins += gp * f / qty;
			found.merge(id, -f, Long::sum);
			found.remove(id, 0L);
			left -= f;
		}
		long[] c;
		if (closingRung < 0)
		{
			c = realizeIn(merged(rungDropsBy), rungSold, id, left, qty, gp, unit);
			left -= c[0];
			rungLoot += c[1];
			lootTotal += c[1];
		}
		else
		{
			c = realizeIn(merged(closingDropsBy), closingSold, id, left, qty, gp, unit);
			left -= c[0];
			closingLoot += c[1];
			lootTotal += c[1];
		}
		for (int i = results.size() - 1; i >= 0 && left > 0; i--)
		{
			RungResult r = results.get(i);
			if (r.sold == null)
			{
				r.sold = new HashMap<>();
			}
			c = realizeIn(r.drops, r.sold, id, left, qty, gp, unit);
			left -= c[0];
			r.loot += c[1];
			lootTotal += c[1];
			past += c[1];
		}
		return new long[]{past, qty - left};
	}

	/** Up to want of an item's unsold drops in one rung: {how many, change in their value}. */
	private static long[] realizeIn(Map<Integer, Long> drops, Map<Integer, Long> sold, int id, long want, long qty, long gp, long unit)
	{
		long n = Math.min(want, Math.max(0, drops.getOrDefault(id, 0L) - sold.getOrDefault(id, 0L)));
		if (n <= 0)
		{
			return new long[]{0, 0};
		}
		Money.add(sold, id, n);
		return new long[]{n, gp * n / qty - unit * n};
	}

	/** Loot that turns up after its rung closed (a raid chest opened later): credit that rung. */
	boolean lateLoot(int rungIndex, long value, long now)
	{
		for (int i = results.size() - 1; i >= 0; i--)
		{
			RungResult r = results.get(i);
			if (r.index == rungIndex && now - r.killedAt < 15 * 60_000L)
			{
				r.loot += value;
				lootTotal += value;
				rungStartTotal += value;
				return true;
			}
		}
		return false;
	}

	/** {loot, expected} summed over finished rungs that have an expected value: the luck meter. */
	long[] luck()
	{
		long loot = 0, exp = 0;
		for (RungResult r : results)
		{
			if (r.expected > 0)
			{
				loot += r.loot;
				exp += r.expected;
			}
		}
		return new long[]{loot, exp};
	}

	Flag flag(String kind, String text, long amount, long now)
	{
		Flag f = new Flag();
		f.t = now;
		f.kind = kind;
		f.text = text;
		f.amount = amount;
		flags.add(f);
		return f;
	}

	int openFlags()
	{
		int n = 0;
		for (Flag f : flags)
		{
			if (!f.approved)
			{
				n++;
			}
		}
		return n;
	}
}
