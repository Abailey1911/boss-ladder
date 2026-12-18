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
		return Ladder.of(Ladder.pick(n -> true));
	}

	@Test
	public void climbsInCombatOrder()
	{
		Ladder l = all();
		int prev = 0;
		for (Ladder.Rung r : l.rungs())
		{
			// Doom of Mokhaiotl is placed late on purpose
			if (!r.title().equals("Doom of Mokhaiotl"))
			{
				assertTrue(r.title() + " out of order", r.combat() >= prev);
				prev = r.combat();
			}
		}
		List<String> names = Ladder.pick(n -> true);
		assertTrue(names.indexOf("Doom of Mokhaiotl") > names.indexOf("Chambers of Xeric"));
		assertTrue(names.indexOf("Theatre of Blood: Entry Mode") > names.indexOf("Royal Titans"));
		assertTrue(names.indexOf("Theatre of Blood: Entry Mode") < names.indexOf("Alchemical Hydra"));
		assertTrue(names.indexOf("Tombs of Amascut: Expert Mode") > names.indexOf("Tombs of Amascut"));
		assertEquals("Tombs of Amascut (150 invocation)", l.rungOf("Tombs of Amascut").title());
		assertEquals("Tombs of Amascut (300 invocation)", l.rungOf("Tombs of Amascut: Expert Mode").title());
		assertEquals("Brutus", l.rungs().get(0).title());
		assertEquals("Sol Heredit", l.rungs().get(l.rungs().size() - 1).title());
	}

	@Test
	public void dagannothKingsAreUpTogetherEachOnHisOwnRung()
	{
		Ladder l = all();
		Ladder.Rung prime = l.rungOf("Dagannoth Prime");
		assertEquals(1, prime.bosses.size());
		assertEquals("Dagannoth Prime", prime.title());
		assertEquals(l.rungOf("Spindel").index + 1, prime.index);
		List<Ladder.Rung> w = l.window(prime.index);
		assertEquals(3, w.size());
		assertEquals("Dagannoth Supreme", w.get(2).title());
		assertEquals(1, l.window(l.rungOf("Vorkath").index).size());
		// Rex killed first takes the first number
		List<String> names = Ladder.pick(n -> true);
		List<String> moved = Ladder.promote(names, "Dagannoth Prime", "Dagannoth Rex");
		Ladder m = Ladder.of(moved);
		assertEquals(prime.index, m.rungOf("Dagannoth Rex").index);
		assertEquals(prime.index + 1, m.rungOf("Dagannoth Prime").index);
		assertEquals(names.size(), moved.size());
	}

	@Test
	public void raidLootGoesToTheModeBeingFought()
	{
		Ladder l = all();
		Ladder.Rung entry = l.rungOf("Theatre of Blood: Entry Mode");
		assertEquals("Theatre of Blood: Entry Mode", Ladder.lootBoss(entry, "Theatre of Blood").name);
		assertEquals("Tombs of Amascut: Expert Mode", Ladder.lootBoss(l.rungOf("Tombs of Amascut: Expert Mode"), "Tombs of Amascut").name);
		assertNull(Ladder.lootBoss(l.rungOf("Vorkath"), "Theatre of Blood"));
		assertEquals("Theatre of Blood", l.bossOf("Theatre of Blood").name);
	}

	/** Either corpse is the Royal Titans' loot, and looting it late isn't another kill. */
	@Test
	public void titansAreLootedByHand()
	{
		Ladder l = all();
		Ladder.Rung titans = l.rungOf("Royal Titans");
		for (String corpse : new String[]{"Branda the Fire Queen", "Eldric the Ice King"})
		{
			assertEquals(titans.index, l.rungOf(corpse).index);
			assertEquals("Royal Titans", Ladder.lootBoss(titans, corpse).name);
			assertTrue(l.bossOf(corpse).lootedByHand());
		}
		assertFalse(l.bossOf("Vorkath").lootedByHand());
	}

	@Test
	public void defaultsAndToggles()
	{
		List<String> def = Ladder.pick(Ladder::onByDefault);
		for (String off : new String[]{"Mimic", "Hespori", "Skotizo", "Shellbane Gryphon", "Kraken", "Cerberus", "Grotesque Guardians",
			"Abyssal Sire", "Alchemical Hydra", "Araxxor", "Corporeal Beast", "Phosani's Nightmare", "Nex", "Zalcano"})
		{
			assertFalse(off, def.contains(off));
		}
		for (String on : new String[]{"Obor", "Callisto", "Tombs of Amascut", "Tombs of Amascut: Expert Mode", "Theatre of Blood: Entry Mode", "Theatre of Blood",
			"Chambers of Xeric", "The Nightmare", "Doom of Mokhaiotl", "Dagannoth Prime", "Vorkath"})
		{
			assertTrue(on, def.contains(on));
		}
		assertFalse(Ladder.pick(n -> !n.equals("Vorkath")).contains("Vorkath"));
	}

	@Test
	public void everyBossHasASetting()
	{
		java.util.Map<String, java.util.function.BooleanSupplier> t = BossToggles.of((BossLadderConfig) java.lang.reflect.Proxy.newProxyInstance(
			BossLadderConfig.class.getClassLoader(), new Class<?>[]{BossLadderConfig.class}, (proxy, m, args) -> false));
		for (Ladder.Boss b : Ladder.ALL)
		{
			assertTrue(b.name, t.containsKey(b.name));
		}
		assertEquals(Ladder.ALL.size(), t.size());
	}

	@Test
	public void namesFromChatAndLootMatch()
	{
		Ladder l = all();
		assertEquals("Kree'arra", l.bossOf("Kree'arra").name);
		assertEquals("The Hueycoatl", l.bossOf("Hueycoatl").name);
		assertEquals("Moons of Peril", l.bossOf("Lunar Chest").name);
		assertEquals("Tombs of Amascut: Expert Mode", l.bossOf("Tombs of Amascut: Expert Mode").name);
		assertEquals("Royal Titans", l.bossOf("Branda the Fire Queen").name);
		assertNull(l.bossOf("Goblin"));
		assertNull(Ladder.of(Ladder.pick(n -> !n.equals("Callisto"))).bossOf("Callisto"));
		assertNull(l.bossOf("Tombs of Amascut: Entry Mode"));
		assertEquals("Theatre of Blood: Entry Mode", l.bossOf("Theatre of Blood: Entry Mode").name);
		assertEquals("Theatre of Blood", l.bossOf("Theatre of Blood: Hard Mode").name);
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
		assertNull("entry ToA is below raid level 150", l.bossOf("Tombs of Amascut: Entry Mode"));
		for (String m : new String[]{"Vorkath", "Chambers of Xeric", "Barrows", "Gauntlet", "Lunar", "Tombs of Amascut", "TzTok-Jad"})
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

	/** An attempt saved while the kings shared one rung still loads with that layout. */
	@Test
	public void sharedRungAttemptsKeepTheirLayout()
	{
		Attempt a = new Attempt();
		a.ladder = Ladder.pick(Ladder::onByDefault);
		Ladder apart = Ladder.forAttempt(a);
		assertEquals(1, apart.rungOf("Dagannoth Prime").bosses.size());
		Attempt.RungResult r = new Attempt.RungResult();
		r.title = "Dagannoth Kings";
		a.results.add(r);
		Ladder shared = Ladder.forAttempt(a);
		assertEquals(3, shared.rungOf("Dagannoth Prime").bosses.size());
		assertEquals("Dagannoth Prime, Rex & Supreme", shared.rungOf("Dagannoth Rex").shownTitle());
		assertEquals(apart.rungs().size() - 2, shared.rungs().size());
	}
}
