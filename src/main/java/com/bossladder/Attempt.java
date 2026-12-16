package com.bossladder;

import java.util.ArrayList;
import java.util.HashMap;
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
	Map<Integer, Long> rungDrops = new HashMap<>();
	Map<Integer, Long> closingDrops = new HashMap<>();
	Map<Integer, Long> rungStartItems = new HashMap<>();
	Map<Integer, Long> closingStartItems = new HashMap<>();
	List<RungResult> results = new ArrayList<>();
	Map<Integer, Long> prices = new HashMap<>();
	Map<Integer, Long> bank = new HashMap<>();
	Map<Integer, Long> lootingBag = new HashMap<>();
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
		List<String> out = new ArrayList<>();
		for (Map.Entry<Integer, Long> e : new ArrayList<>(stash.entrySet()))
		{
			long have = bankNow.getOrDefault(e.getKey(), 0L);
			if (have >= e.getValue())
			{
				continue;
			}
			long used = e.getValue() - have, cost = used * p.of(e.getKey());
			outside += cost;
			if (have <= 0)
			{
				stash.remove(e.getKey());
			}
			else
			{
				stash.put(e.getKey(), have);
			}
			if (cost > 0)
			{
				out.add(used + " x " + names.of(e.getKey()) + " (" + Money.gp(cost) + ")");
			}
		}
		return out;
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
			Money.add(out, ItemID.COINS, gp);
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
		return value(owned, p) - value(stash, p) - outside;
	}

	long gp(Map<Integer, Long> owned)
	{
		return owned.getOrDefault(ItemID.COINS, 0L) - stash.getOrDefault(ItemID.COINS, 0L) - outside;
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
		closingDrops = rungDrops;
		closingStartItems = rungStartItems;
		rungDrops = new HashMap<>();
		rung = r.index + 1;
		kills.clear();
		rungLoot = 0;
	}

	/** Items a ladder boss dropped, credited to its rung (still being fought, closing, or just finished). */
	void addDrops(int rungIndex, Map<Integer, Long> items)
	{
		Map<Integer, Long> to = null;
		if (rungIndex == closingRung)
		{
			to = closingDrops;
		}
		else if (rungIndex == rung)
		{
			to = rungDrops;
		}
		else
		{
			for (int i = results.size() - 1; i >= 0 && to == null; i--)
			{
				if (results.get(i).index == rungIndex)
				{
					to = results.get(i).drops;
					// it arrived after the next rung started counting: that rung began with it
					items.forEach((k, v) -> Money.add(rungStartItems, k, v));
				}
			}
		}
		if (to != null)
		{
			Map<Integer, Long> t = to;
			items.forEach((k, v) -> Money.add(t, k, v));
		}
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
		res.drops = closingDrops;
		if (owned != null)
		{
			res.used = used(closingStartItems, closingDrops, owned);
			rungStartItems = new HashMap<>(owned);
		}
		closingDrops = new HashMap<>();
		closingStartItems = new HashMap<>();
		results.add(res);
		closingRung = -1;
		rungStartTotal = total;
		rungStartedAt = closingKilledAt;
		return res;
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
