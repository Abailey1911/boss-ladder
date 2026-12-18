package com.bossladder;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.runelite.api.gameval.ItemID;
import org.junit.Test;

public class AttemptTest
{
	private static final int SHARK = 385, WHIP = 4151;
	private static final Attempt.Prices P = id -> id == ItemID.COINS ? 1 : id == SHARK ? 1_000 : id == WHIP ? 1_500_000 : 0;
	private static final Attempt.Names N = id -> "item" + id;

	private static Map<Integer, Long> m(Object... kv)
	{
		Map<Integer, Long> out = new HashMap<>();
		for (int i = 0; i < kv.length; i += 2)
		{
			out.put((Integer) kv[i], ((Number) kv[i + 1]).longValue());
		}
		return out;
	}

	private static Attempt start(Map<Integer, Long> bank)
	{
		Attempt a = new Attempt();
		a.bank = new HashMap<>(bank);
		a.stash = new HashMap<>(bank);
		a.rungStartTotal = a.currentTotal(bank, P);
		return a;
	}

	@Test
	public void startingBankIsNotCounted()
	{
		Attempt a = start(m(ItemID.COINS, 50_000_000, SHARK, 500));
		assertEquals(0, a.currentTotal(m(ItemID.COINS, 50_000_000, SHARK, 500), P));
		assertEquals(0, a.gp(m(ItemID.COINS, 50_000_000, SHARK, 500)));
	}

	@Test
	public void lootSoldThenSuppliesBoughtAndEaten()
	{
		Attempt a = start(m());
		// boss drops 200k of loot, sold for coins
		a.rungLoot = 200_000;
		Map<Integer, Long> owned = m(ItemID.COINS, 200_000);
		assertEquals(200_000, a.currentTotal(owned, P));
		assertEquals(0, a.supplies(200_000));
		// buy 5 sharks: total barely moves
		owned = m(ItemID.COINS, 195_000, SHARK, 5);
		assertEquals(200_000, a.currentTotal(owned, P));
		// eat 2: 2k of supplies
		owned = m(ItemID.COINS, 195_000, SHARK, 3);
		long total = a.currentTotal(owned, P);
		assertEquals(198_000, total);
		assertEquals(2_000, a.supplies(total));
		assertEquals(195_000, a.gp(owned));
	}

	@Test
	public void takingFromTheStartingBankCountsAgainstBossGp()
	{
		Attempt a = start(m(SHARK, 100, WHIP, 1));
		// deposit 10 sharks bought on the run, then take 10 back out: run sharks go first, no charge
		List<String> used = a.useStash(m(SHARK, 110, WHIP, 1), P, N);
		assertTrue(used.isEmpty());
		used = a.useStash(m(SHARK, 100, WHIP, 1), P, N);
		assertTrue(used.isEmpty());
		// take the whip out of the starting bank: charged at its price
		used = a.useStash(m(SHARK, 100), P, N);
		assertEquals(1, used.size());
		assertEquals(1_500_000, a.outside);
		Map<Integer, Long> owned = m(SHARK, 100, WHIP, 1, ItemID.COINS, 300_000);
		// holding the whip doesn't add to the total, and boss GP is down by its price
		assertEquals(300_000, a.currentTotal(owned, P));
		assertEquals(300_000 - 1_500_000, a.gp(owned));
		// eat 20 starting-bank sharks: charged once, then eaten = 20k of supplies
		a.useStash(m(SHARK, 80), P, N);
		assertEquals(1_520_000, a.outside);
		owned = m(SHARK, 80, WHIP, 1, ItemID.COINS, 300_000);
		assertEquals(300_000 - 20_000, a.currentTotal(owned, P));
	}

	@Test
	public void rungClosesAfterLootIsPickedUp()
	{
		Ladder l = Ladder.of(Ladder.pick(Ladder::onByDefault));
		Attempt a = start(m());
		a.killsPerBoss = 1;
		Ladder.Rung first = l.rungs().get(0);
		a.kills.put(first.bosses.get(0).name, 1);
		assertTrue(a.rungDone(first));
		a.rungLoot = 50_000;
		a.finishRung(first, 1000);
		assertEquals(1, a.rung);
		// loot still on the floor: supplies would look high, so the rung stays open until it's picked up
		a.closingLoot += 10_000;
		Attempt.RungResult r = a.closeRung(l, 58_000);
		assertEquals(60_000, r.loot);
		assertEquals(2_000, r.supplies);
		assertEquals(58_000, a.rungStartTotal);
		assertEquals(-1, a.closingRung);
		// a raid chest opened minutes later still counts for that boss, not as an unexplained gain
		assertTrue(a.lateLoot(0, 5_000, 1000 + 60_000));
		assertEquals(65_000, a.results.get(0).loot);
		assertEquals(63_000, a.rungStartTotal);
	}

	/** A whole two-boss run: kill, loot, sell, buy, eat, bank withdrawal, splits and luck. */
	@Test
	public void simulatedRun()
	{
		Ladder l = Ladder.of(Arrays.asList("Brutus", "Obor"));
		Attempt a = start(m(ItemID.COINS, 10_000_000, WHIP, 1));
		a.ladder.addAll(Arrays.asList("Brutus", "Obor"));
		Map<Integer, Long> bank = m(ItemID.COINS, 10_000_000, WHIP, 1);

		// Brutus: kill, 30k of loot lands
		a.kills.put("Brutus", 1);
		assertTrue(a.rungDone(l.rungs().get(0)));
		a.rungLoot += 30_000;
		a.lootTotal += 30_000;
		a.finishRung(l.rungs().get(0), 1_000);
		assertEquals(1, a.rung);
		// pick up the loot (worth 30k as coins after selling), eat nothing
		Map<Integer, Long> owned = Money.sum(bank, m(ItemID.COINS, 30_000));
		long total = a.currentTotal(owned, P);
		assertEquals(30_000, total);
		Attempt.RungResult brutus = a.closeRung(l, total);
		brutus.expected = 20_000;
		assertEquals(0, brutus.supplies);

		// Obor: buy 10 sharks with boss GP, eat 7, get 5k loot
		owned = Money.sum(bank, m(ItemID.COINS, 20_000, SHARK, 10));
		assertEquals(30_000, a.currentTotal(owned, P));
		owned = Money.sum(bank, m(ItemID.COINS, 20_000, SHARK, 3));
		a.kills.put("Obor", 1);
		a.rungLoot += 5_000;
		a.lootTotal += 5_000;
		a.finishRung(l.rungs().get(1), 2_000);
		owned = Money.sum(bank, m(ItemID.COINS, 25_000, SHARK, 3));
		total = a.currentTotal(owned, P);
		assertEquals(28_000, total);
		assertEquals(7_000, a.supplies(total));
		Attempt.RungResult obor = a.closeRung(l, total);
		obor.expected = 10_000;
		assertEquals(7_000, obor.supplies);
		assertEquals(5_000, obor.loot);

		// then the whip comes out of the starting bank: GP from bosses goes negative
		bank = m(ItemID.COINS, 10_000_000);
		assertEquals(1, a.useStash(bank, P, N).size());
		owned = Money.sum(bank, m(WHIP, 1, ItemID.COINS, 25_000, SHARK, 3));
		assertEquals(25_000 - 1_500_000, a.gp(owned));
		assertEquals(28_000, a.currentTotal(owned, P));

		long[] lk = a.luck();
		assertEquals(35_000, lk[0]);
		assertEquals(30_000, lk[1]);
		assertEquals("117%", Luck.percent(lk[0], lk[1]));
		assertEquals(2, a.results.size());
		assertEquals(35_000, a.lootTotal);
	}

	private static final int MAPLE = 1517;

	/** A GE buy left up from before the run: no part of the totals, and its fill joins the starting bank. */
	@Test
	public void preRunBuyOfferJoinsTheStartingBank()
	{
		Attempt a = start(m(ItemID.COINS, 1_000_000));
		// 200k maple logs at 50 each, 1000 already bought for 50k
		a.preGe.put(3, Attempt.preOffer(MAPLE, MAPLE, true, 50, 200_000, 1_000, 50_000));
		assertTrue(a.isPreOffer(3, MAPLE, false));
		// more fills: still the same offer, nothing released
		assertNull(a.preOfferUpdate(3, MAPLE, false, 5_000, 250_000));
		// collected: 5000 logs bought and the 9.75M of unspent coins go back to the starting bank
		Map<Integer, Long> out = a.preOfferUpdate(3, 0, true, 0, 0);
		assertEquals(5_000L, (long) out.get(MAPLE));
		assertEquals(50L * 200_000 - 250_000, (long) out.get(ItemID.COINS));
		assertEquals(5_000L, (long) a.stash.get(MAPLE));
		assertEquals(1_000_000L + 9_750_000L, (long) a.stash.get(ItemID.COINS));
		assertTrue(a.preGe.isEmpty());
		// once it is sitting in the bank it is not counted as run wealth, and nothing is charged
		Map<Integer, Long> bank = m(ItemID.COINS, 10_750_000, MAPLE, 5_000);
		assertEquals(0, a.currentTotal(bank, P));
		assertTrue(a.useStash(bank, P, N).isEmpty());
	}

	@Test
	public void preRunSellOfferJoinsTheStartingBank()
	{
		Attempt a = start(m());
		a.preGe.put(0, Attempt.preOffer(WHIP, WHIP, false, 1_500_000, 2, 0, 0));
		assertNull(a.preOfferUpdate(0, WHIP, false, 1, 1_480_000));
		// slot reused for a run offer of something else: the old one was collected
		Map<Integer, Long> out = a.preOfferUpdate(0, SHARK, false, 0, 0);
		assertEquals(1L, (long) out.get(WHIP));
		assertEquals(1_480_000L - 29_600, (long) out.get(ItemID.COINS)); // after the 2% GE tax
		assertTrue(!a.isPreOffer(0, SHARK, false));
		assertNull(a.preOfferUpdate(0, SHARK, false, 0, 0));
	}

	/** A boss's breakdown: what it dropped, and what went down in what you own while fighting it. */
	@Test
	public void bossBreakdownItemises()
	{
		Ladder l = Ladder.of(Ladder.pick(Ladder::onByDefault));
		Attempt a = start(m());
		a.killsPerBoss = 1;
		a.rungStartItems = m(SHARK, 20, ItemID.COINS, 100_000);
		Ladder.Rung first = l.rungs().get(0);
		a.addDrops(first.index, "Brutus", m(WHIP, 1));
		a.kills.put(first.bosses.get(0).name, 1);
		a.finishRung(first, 1_000);
		// loot that lands while the rung is closing still counts for it
		a.addDrops(first.index, "Brutus", m(ItemID.COINS, 500));
		// ate 6 sharks, kept the whip and the coins
		Map<Integer, Long> now = m(SHARK, 14, ItemID.COINS, 100_500, WHIP, 1);
		Attempt.RungResult r = a.closeRung(l, 0, now);
		assertEquals(1L, (long) r.drops.get(WHIP));
		assertEquals(500L, (long) r.drops.get(ItemID.COINS));
		assertEquals(6L, (long) r.used.get(SHARK));
		assertEquals(1, r.used.size());
		// the next boss starts from what you had then
		assertEquals(14L, (long) a.rungStartItems.get(SHARK));
		assertTrue(a.rungDropsBy.isEmpty());
		assertEquals(1L, (long) r.dropsBy.get("Brutus").get(WHIP));
	}

	/** Taking a starting-bank item out is charged; putting it back refunds the charge. */
	@Test
	public void puttingItBackRefunds()
	{
		Attempt a = start(m(WHIP, 1, ItemID.COINS, 1_000));
		assertEquals(1, a.useStash(m(ItemID.COINS, 1_000), P, N).size());
		assertEquals(P.of(WHIP), a.outside);
		assertTrue(a.returnStash(m(ItemID.COINS, 1_000)).isEmpty());
		java.util.List<long[]> back = a.returnStash(m(WHIP, 1, ItemID.COINS, 1_000));
		assertEquals(1, back.size());
		assertEquals(P.of(WHIP), back.get(0)[2]);
		assertEquals(0, a.outside);
		assertEquals(1L, (long) a.stash.get(WHIP));
		assertTrue(a.taken.isEmpty());
		// nothing more to refund the second time
		assertTrue(a.returnStash(m(WHIP, 2, ItemID.COINS, 1_000)).isEmpty());
	}

	/** Supplies taken from the starting bank are owed; banked coins pay it back without moving the totals. */
	@Test
	public void payingTheBankBack()
	{
		Attempt a = start(m(SHARK, 10, ItemID.COINS, 50_000));
		a.bank = m(SHARK, 6, ItemID.COINS, 50_000);
		Map<Integer, Long> owned = m(SHARK, 10, ItemID.COINS, 50_000);

		assertEquals(1, a.useStash(a.bank, P, N).size());
		assertEquals(4_000, a.owed);
		long total = a.currentTotal(owned, P);
		// nothing to pay with yet: the run has no coins in the bank
		assertEquals(0, a.payBack());
		// part of it isn't enough: nothing is paid, and putting the sharks back would still clear it
		a.bank = m(SHARK, 6, ItemID.COINS, 50_034);
		assertEquals(0, a.payBack());
		assertEquals(4_000, a.owed);
		assertEquals(1, a.taken.size());
		// deposit 4k of run coins, then pay
		a.bank = m(SHARK, 6, ItemID.COINS, 54_000);
		owned = m(SHARK, 10, ItemID.COINS, 54_000);
		total = a.currentTotal(owned, P);
		long gp = a.gp(owned);
		assertEquals(4_000, a.payBack());
		assertEquals(0, a.owed);
		assertEquals(total, a.currentTotal(owned, P));
		assertEquals(gp, a.gp(owned));
	}

	/** Untradeables have no price, but taking them from the starting bank is still reported. */
	@Test
	public void untradeablesAreReported()
	{
		int masori = 27235;
		Attempt a = start(m(masori, 1));
		java.util.List<String> used = a.useStash(m(), P, N);
		assertEquals(1, used.size());
		assertTrue(used.get(0), used.get(0).contains("no GE price"));
	}

	/** Potion storage: the run's own doses come back free; doses stored before the run are charged and owed. */
	@Test
	public void potionStorage()
	{
		Attempt a = start(m());
		// 8 doses out that were there before the run: charged and owed
		assertArrayEquals(new long[]{8_000, 0, 8, 0}, a.potionMoved("Super combat potion", 8, 1_000));
		assertEquals(8_000, a.outside);
		assertEquals(8_000, a.owed);
		// 4 back in: refunded
		assertArrayEquals(new long[]{0, 4_000, 0, 0}, a.potionMoved("Super combat potion", -4, 1_000));
		assertEquals(4_000, a.owed);
		// 6 more in: 4 refund the rest, 2 are the run's own, still counted in the total
		Map<Integer, Long> none = m();
		long before = a.currentTotal(none, P);
		a.potionMoved("Super combat potion", -6, 1_000);
		assertEquals(0, a.owed);
		assertEquals(0, a.outside);
		assertEquals(2_000, a.potionValue);
		assertEquals(before + 4_000 + 2_000, a.currentTotal(none, P));
		// the run's own 2 come out free, the next 1 is charged
		assertArrayEquals(new long[]{1_000, 0, 1, 2}, a.potionMoved("Super combat potion", 3, 1_000));
		assertEquals(0, a.potionValue);
		assertEquals(1_000, a.owed);
	}

	/** A banking trip's withdrawals are flagged once, together, and only what's still taken. */
	@Test
	public void withdrawalsFlaggedTogetherOnClose()
	{
		Attempt a = start(m(SHARK, 10, ItemID.COINS, 50_000));
		a.useStash(m(SHARK, 6, ItemID.COINS, 50_000), P, N);
		a.potionMoved("Super combat potion", 4, 1_000);
		long[] gp = new long[1];
		java.util.List<String> lines = a.unflaggedWithdrawals(N, gp);
		assertEquals(2, lines.size());
		assertEquals(4_000 + 4_000, gp[0]);
		// nothing new: no second flag
		assertTrue(a.unflaggedWithdrawals(N, gp).isEmpty());
		// two more sharks out, one put back before closing: one shark flagged
		a.useStash(m(SHARK, 4, ItemID.COINS, 50_000), P, N);
		a.returnStash(m(SHARK, 5, ItemID.COINS, 50_000));
		lines = a.unflaggedWithdrawals(N, gp);
		assertEquals(1, lines.size());
		assertEquals(1_000, gp[0]);
	}

	@Test
	public void freeTeleportsLeaveTheStartingBankUnflagged()
	{
		int tab = 8013;
		Attempt a = start(m(tab, 5, SHARK, 2));
		List<String> taken = a.useStash(m(tab, 4, SHARK, 2), P, N, id -> id == tab);
		assertTrue(taken.isEmpty());
		assertTrue(a.taken.isEmpty());
		assertEquals(0, a.owed);
		assertEquals(4L, (long) a.stash.get(tab));
		// putting it back isn't a refund of anything either
		assertTrue(a.returnStash(m(tab, 5, SHARK, 2)).isEmpty());
	}

	@Test
	public void pickedUpItemsCountForNothing()
	{
		Attempt a = start(m(ItemID.COINS, 1_000));
		long before = a.currentTotal(m(ItemID.COINS, 1_000), P);
		Money.add(a.found, WHIP, 1);
		Money.add(a.found, ItemID.COINS, 500);
		Map<Integer, Long> withThem = m(ItemID.COINS, 1_500, WHIP, 1);
		assertEquals(before, a.currentTotal(withThem, P));
		assertEquals(0, a.gp(withThem));
		// lost again (dropped, given away): still nothing
		assertEquals(before, a.currentTotal(m(ItemID.COINS, 1_000), P));
		// sold: the coins they made don't count either
		long[] r = a.realizeSale(WHIP, 1, 2_000_000, 1_500_000);
		assertEquals(1, r[1]);
		assertTrue(!a.found.containsKey(WHIP));
		assertEquals(before, a.currentTotal(m(ItemID.COINS, 2_001_500), P));
	}

	@Test
	public void soldDropsCountAtWhatTheySoldFor()
	{
		Attempt a = start(m(ItemID.COINS, 0));
		Attempt.RungResult past = new Attempt.RungResult();
		past.drops = m(SHARK, 5);
		past.loot = 5_000;
		a.results.add(past);
		a.lootTotal = 5_000;
		a.rungDropsBy.put("Boss", m(SHARK, 10));
		a.rungLoot = 10_000;
		a.lootTotal += 10_000;
		// 12 sharks sold at 800 each: the current boss's 10 first, then 2 of the last boss's
		long[] r = a.realizeSale(SHARK, 12, 9_600, 1_000);
		assertEquals(12, r[1]);
		assertEquals(8_000, a.rungLoot);
		assertEquals(4_600, past.loot);
		assertEquals(-400, r[0]);
		assertEquals(12_600, a.lootTotal);
		// the rest of the last boss's 5; anything beyond the drops isn't loot
		r = a.realizeSale(SHARK, 5, 6_000, 1_000);
		assertEquals(3, r[1]);
		assertEquals(5_200, past.loot);
	}

	@Test
	public void geSalesPayOutAfterTax()
	{
		assertEquals(272_538, Money.afterTax(WHIP, 278_100, 6)); // 46,350 each: 927 tax each
		assertEquals(49 * 3, Money.afterTax(SHARK, 49 * 3, 3)); // under 50 gp: no tax
		assertEquals(100 - 2, Money.afterTax(SHARK, 100, 1));
		assertEquals(1_000_000_000L - 5_000_000, Money.afterTax(WHIP, 1_000_000_000L, 1)); // capped
		assertEquals(5_000_000, Money.afterTax(ItemID.OSRS_BOND, 5_000_000, 1));
	}

	/** Selling the last boss's loot and buying gear before the next boss isn't supplies used. */
	@Test
	public void tradesAreNotSuppliesUsed()
	{
		Ladder l = Ladder.of(Ladder.pick(Ladder::onByDefault));
		Attempt a = start(m());
		a.killsPerBoss = 1;
		a.rungStartItems = m(WHIP, 1, SHARK, 10, ItemID.COINS, 1_000);
		// sold the whip, bought a helm with some of it, ate 3 sharks
		a.trade(WHIP, -1);
		a.trade(ItemID.COINS, 1_470_000);
		a.trade(1163, 1);
		a.trade(ItemID.COINS, -20_000);
		Ladder.Rung first = l.rungs().get(0);
		a.kills.put(first.bosses.get(0).name, 1);
		a.finishRung(first, 0);
		Attempt.RungResult r = a.closeRung(l, 0, m(SHARK, 7, ItemID.COINS, 1_451_000, 1163, 1));
		assertEquals(3L, (long) r.used.get(SHARK));
		assertEquals(1, r.used.size());
		assertTrue(a.rungTrade.isEmpty() && a.closingTrade.isEmpty());
	}

	/** Paying the bank back covers priced items; an untradeable put back later still goes to the starting bank. */
	@Test
	public void unpricedItemsStayTheStartingBanks()
	{
		int rock = 3695;
		Attempt a = start(m(rock, 1, SHARK, 5, ItemID.COINS, 1_000));
		a.bank = m(SHARK, 4, ItemID.COINS, 10_000);
		a.useStash(a.bank, id -> id == rock ? 0 : P.of(id), N);
		assertTrue(a.payBack() > 0);
		assertTrue(a.taken.isEmpty());
		a.bank = m(rock, 1, SHARK, 4, ItemID.COINS, 10_000);
		assertEquals(1, a.returnStash(a.bank).size());
		assertTrue(!a.runInBank().containsKey(rock));
		assertTrue(a.unpriced.isEmpty());
	}

	/** A GE buy paid from the bank comes off the bank; one paid from the inventory doesn't. */
	@Test
	public void geOffersPutUpFromTheBank()
	{
		assertEquals(39_000, BossLadderPlugin.fromBank(39_000, 0, 0, 74_000));
		assertEquals(0, BossLadderPlugin.fromBank(39_000, 50_000, 11_000, 74_000));
		assertEquals(29_000, BossLadderPlugin.fromBank(39_000, 10_000, 0, 74_000));
		assertEquals(20_000, BossLadderPlugin.fromBank(39_000, 0, 0, 20_000));
	}

	/** Charging a trident takes coins and runes and gives a charged one: not a shop purchase. */
	@Test
	public void chargingAnItemIsNotAPurchase()
	{
		assertTrue(BossLadderPlugin.usedUp(m(11908, 1, 560, 100, ItemID.COINS, 10_000), m(11907, 1, ItemID.COINS, 9_000)));
		assertTrue(!BossLadderPlugin.usedUp(m(SHARK, 2, ItemID.COINS, 10_000), m(SHARK, 2, WHIP, 1, ItemID.COINS, 9_000)));
	}

	/** Uncharging a starting-bank trident: the runes inside aren't the run's, and all of it can be put back. */
	@Test
	public void whatComesOutOfAChargedItemIsTheStartingBanks()
	{
		int full = 11907, empty = 11908, death = 560;
		Attempt.Prices p = id -> id == full ? 41_000 : id == empty ? 40_000 : id == death ? 200 : P.of(id);
		Attempt a = start(m(full, 1, death, 100, ItemID.COINS, 1_000));
		a.bank = m(death, 100, ItemID.COINS, 1_000);
		a.useStash(a.bank, p, N);
		long before = a.currentTotal(m(full, 1, death, 100, ItemID.COINS, 1_000), p);

		Map<Integer, Long> owned = m(empty, 1, death, 1_038, ItemID.COINS, 1_000);
		assertEquals(2, a.emptied(full, "Uncharge", 1, m(empty, 1, death, 938), id -> id == death, p).size());
		assertEquals(before, a.currentTotal(owned, p));
		assertEquals(40_000 + 938 * 200, a.owed);
		// all of it back in the bank: nothing owed, nothing gained
		a.bank = m(empty, 1, death, 1_038, ItemID.COINS, 1_000);
		a.returnStash(a.bank);
		assertEquals(0, a.owed);
		assertEquals(0, a.outside);
		assertTrue(a.runInBank().isEmpty());
		// runes the run put in afterwards are the run's
		assertTrue(a.emptied(full, "Uncharge", 1, m(empty, 1, death, 50), id -> id == death, p).isEmpty());
	}

	/** A trident that's been paid for is the run's, but the runes it came with still aren't. */
	@Test
	public void aPaidForItemStillHoldsTheStartingBanksCharges()
	{
		int full = 11907, empty = 11908, death = 560;
		Attempt.Prices p = id -> id == full ? 41_000 : id == empty ? 40_000 : id == death ? 200 : P.of(id);
		Attempt a = start(m(full, 1, ItemID.COINS, 1_000));
		a.bank = m(ItemID.COINS, 100_000);
		a.useStash(a.bank, p, N);
		assertEquals(41_000, a.payBack());
		Map<Integer, Long> out = a.emptied(full, "Uncharge", 1, m(empty, 1, death, 10), id -> id == death, p);
		assertEquals(m(death, 10), out);
		assertEquals(2_000, a.owed);
	}

	/** Something paid for goes back to the starting bank for the same coins; only what was bought from it can. */
	@Test
	public void sellingBack()
	{
		Attempt a = start(m(SHARK, 10, ItemID.COINS, 50_000));
		a.bank = m(SHARK, 6, ItemID.COINS, 54_000);
		a.useStash(a.bank, P, N);
		assertEquals(0, a.canSellBack(SHARK));
		assertEquals(4_000, a.payBack());
		assertEquals(0, a.runCoinsInBank());
		// one eaten, three banked along with a looted whip
		a.bank = m(SHARK, 9, WHIP, 1, ItemID.COINS, 54_000);
		long total = a.currentTotal(a.bank, P);
		assertArrayEquals(new long[]{0, 0}, a.sellBack(WHIP, 1, P));
		assertArrayEquals(new long[]{1, 1_000}, a.sellBack(SHARK, 1, P));
		assertArrayEquals(new long[]{2, 2_000}, a.sellBack(SHARK, 99, P));
		assertArrayEquals(new long[]{0, 0}, a.sellBack(SHARK, 1, P));
		assertEquals(3_000, a.runCoinsInBank());
		assertEquals(9L, (long) a.stash.get(SHARK));
		assertEquals(total, a.currentTotal(a.bank, P));
		assertEquals(0, a.owed);
	}

	@Test
	public void junkIsLeftOutOfTheRunsBank()
	{
		assertTrue(BossLadderPlugin.junk("Burnt shark") && BossLadderPlugin.junk("Pet rock"));
		assertTrue(!BossLadderPlugin.junk("Shark") && !BossLadderPlugin.junk("Rune crossbow"));
	}

	/** What the run banked is what the bank holds beyond the starting bank. */
	@Test
	public void runInBankIsBeyondTheStartingBank()
	{
		Attempt a = start(m(SHARK, 5, ItemID.COINS, 1_000));
		a.bank = m(SHARK, 25, ItemID.COINS, 45_076, WHIP, 1);
		Map<Integer, Long> r = a.runInBank();
		assertEquals(20L, (long) r.get(SHARK));
		assertEquals(44_076L, (long) r.get(ItemID.COINS));
		assertEquals(1L, (long) r.get(WHIP));
		assertEquals(3, r.size());
	}
}
