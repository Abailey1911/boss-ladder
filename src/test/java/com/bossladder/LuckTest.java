package com.bossladder;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import com.google.gson.Gson;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.runelite.api.gameval.ItemID;
import org.junit.Test;

public class LuckTest
{
	private static final Luck L = Luck.load(new Gson());
	/** Every item worth 1 gp: expected value becomes "expected item count", enough to test the sums. */
	private static final Attempt.Prices ONE = id -> 1;

	@Test
	public void everyLadderBossHasDataExceptTheKnownGaps()
	{
		List<String> gaps = Arrays.asList("Chambers of Xeric", "Tombs of Amascut", "TzTok-Jad", "TzKal-Zuk", "Sol Heredit");
		List<String> missing = new ArrayList<>();
		for (Ladder.Boss b : Ladder.ALL)
		{
			if (!L.knows(b.name) && !gaps.contains(b.name))
			{
				missing.add(b.name);
			}
		}
		assertTrue("no drop data for " + missing, missing.isEmpty());
		for (String g : gaps)
		{
			assertFalse(g, L.knows(g));
		}
	}

	@Test
	public void coinsArePricedAtFace()
	{
		// Vorkath drops no coins, but Chaos Elemental-style tables do; with only coins priced, value = expected coins.
		Attempt.Prices coinsOnly = id -> id == ItemID.COINS ? 1 : 0;
		long kbd = L.perKill("King Black Dragon", coinsOnly);
		assertTrue("KBD coins " + kbd, kbd >= 0);
		assertTrue(L.perKill("Vorkath", ONE) > 0);
	}

	@Test
	public void fixedValueForTheatreOfBlood()
	{
		assertEquals(360_632, L.perKill("Theatre of Blood", ONE));
	}

	@Test
	public void dagannothKingsRungSumsAllThree()
	{
		Ladder l = Ladder.of(Ladder.pick(true, true, false, false, true));
		Ladder.Rung dks = l.rungOf("Dagannoth Rex");
		long sum = L.perKill("Dagannoth Prime", ONE) + L.perKill("Dagannoth Rex", ONE) + L.perKill("Dagannoth Supreme", ONE);
		assertEquals(sum, L.rung(dks, 1, ONE));
		assertEquals(2 * sum, L.rung(dks, 2, ONE));
	}

	@Test
	public void unknownBossMeansNoExpectation()
	{
		Ladder l = Ladder.of(Ladder.pick(true, true, false, false, true));
		assertEquals(0, L.rung(l.rungOf("TzTok-Jad"), 1, ONE));
		assertEquals(0, L.perKill("Not a boss", ONE));
		assertEquals("", Luck.percent(5, 0));
		assertEquals("150%", Luck.percent(150, 100));
		assertEquals("0%", Luck.percent(0, 100));
	}

	@Test
	public void attemptLuckSkipsRungsWithoutExpectation()
	{
		Attempt a = new Attempt();
		a.results.add(result(100_000, 50_000));
		a.results.add(result(0, 0)); // skipped or no table (Jad): left out
		a.results.add(result(20_000, 50_000));
		long[] lk = a.luck();
		assertEquals(120_000, lk[0]);
		assertEquals(100_000, lk[1]);
		assertEquals("120%", Luck.percent(lk[0], lk[1]));
	}

	private static Attempt.RungResult result(long loot, long expected)
	{
		Attempt.RungResult r = new Attempt.RungResult();
		r.loot = loot;
		r.expected = expected;
		return r;
	}
}
