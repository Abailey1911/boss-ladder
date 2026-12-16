package com.bossladder;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import java.util.List;
import org.junit.Test;

public class LadderTest
{
	private static Ladder all()
	{
		return Ladder.of(Ladder.pick(true, true, false, false, true));
	}

	@Test
	public void climbsInCombatOrder()
	{
		Ladder l = all();
		int prev = 0;
		for (Ladder.Rung r : l.rungs())
		{
			assertTrue(r.title() + " out of order", r.combat() >= prev);
			prev = r.combat();
		}
		assertEquals("Brutus", l.rungs().get(0).title());
		assertEquals("Sol Heredit", l.rungs().get(l.rungs().size() - 1).title());
	}

	@Test
	public void dagannothKingsAreOneRung()
	{
		Ladder l = all();
		Ladder.Rung dks = l.rungOf("Dagannoth Rex");
		assertEquals("Dagannoth Kings", dks.title());
		assertEquals(3, dks.bosses.size());
		assertEquals(dks, l.rungOf("Dagannoth Supreme"));
		assertTrue(dks.number().matches("#\\d+-\\d+"));
		int last = l.rungs().get(l.rungs().size() - 1).firstNumber;
		assertEquals(l.bossCount(), last);
	}

	@Test
	public void togglesDropBosses()
	{
		List<String> none = Ladder.pick(false, false, false, false, false);
		assertFalse(none.contains("Callisto"));
		assertFalse(none.contains("Chambers of Xeric"));
		assertFalse(none.contains("Nex"));
		assertFalse(none.contains("Zalcano"));
		assertFalse(none.contains("Cerberus"));
		assertTrue(none.contains("Vorkath"));
		assertTrue(Ladder.pick(true, true, true, true, true).contains("Nex"));
	}

	@Test
	public void namesFromChatAndLootMatch()
	{
		Ladder l = all();
		assertEquals("Kree'arra", l.bossOf("Kree'arra").name);
		assertEquals("The Hueycoatl", l.bossOf("Hueycoatl").name);
		assertEquals("Moons of Peril", l.bossOf("Lunar Chest").name);
		assertEquals("Tombs of Amascut", l.bossOf("Tombs of Amascut: Expert Mode").name);
		assertEquals("Royal Titans", l.bossOf("Branda the Fire Queen").name);
		assertNull(l.bossOf("Goblin"));
		assertNull(Ladder.of(Ladder.pick(false, true, false, false, true)).bossOf("Callisto"));
	}

	@Test
	public void killCountMessages()
	{
		assertEquals("Vorkath", Money.killCountBoss("Your Vorkath kill count is: 12."));
		assertEquals("Chambers of Xeric", Money.killCountBoss("Your completed Chambers of Xeric count is: 5."));
		assertEquals("Barrows", Money.killCountBoss("Your Barrows chest count is: 3."));
		assertEquals("Gauntlet", Money.killCountBoss("Your Gauntlet completion count is: 7."));
		assertEquals("Lunar", Money.killCountBoss("Your Lunar Chest count is: 4."));
		assertEquals("Tombs of Amascut: Entry Mode", Money.killCountBoss("Your completed Tombs of Amascut: Entry Mode count is: 2."));
		assertEquals("TzTok-Jad", Money.killCountBoss("Your TzTok-Jad kill count is: 1."));
		Ladder l = all();
		for (String m : new String[]{"Vorkath", "Chambers of Xeric", "Barrows", "Gauntlet", "Lunar", "Tombs of Amascut: Entry Mode", "TzTok-Jad"})
		{
			assertTrue(m, l.bossOf(m) != null);
		}
		assertNull(Money.killCountBoss("Your reward is: 3 x Coins."));
	}

	@Test
	public void gpFormat()
	{
		assertEquals("435.9k", Money.gp(435_929));
		assertEquals("1.69M", Money.gp(1_690_000));
		assertEquals("35.9k", Money.gp(35_900));
		assertEquals("2M", Money.gp(2_000_000));
		assertEquals("-12.5k", Money.gp(-12_500));
		assertEquals("950", Money.gp(950));
		assertEquals("-5.7k", Money.gp(-5_700));
		assertEquals("4.2k", Money.gp(4_200));
		assertEquals("1k", Money.gp(1_000));
	}

	/** Bosses that need something first (a casket, a grown seed, a Slayer task) are not on the default ladder. */
	@Test
	public void defaultLadderLeavesOutBossesThatNeedSomethingFirst()
	{
		java.util.List<String> names = Ladder.pick(true, true, false, false, false);
		for (String n : new String[]{"Mimic", "Hespori", "Shellbane Gryphon", "Kraken", "Cerberus"})
		{
			assertTrue(n, !names.contains(n));
		}
		assertTrue(names.contains("Obor"));
	}
}
