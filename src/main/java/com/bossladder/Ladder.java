package com.bossladder;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;

/**
 * The bosses, in combat-level order (Doom of Mokhaiotl is placed late on purpose). The Dagannoth
 * Kings are one rung of three bosses, each tracked on its own. Combat levels are from the OSRS Wiki infoboxes; bosses with several fighters use the main
 * one (Barrows: Dharok, Grotesque Guardians: Dusk, Moons of Peril: Blue Moon, Royal Titans: Branda).
 */
final class Ladder
{
	enum Kind
	{
		STANDARD, WILDERNESS, RAID, GROUP, SKILLING, SLAYER,
		/** Needs an item or some setup before it can be fought (a casket, a seed, a totem). */
		EXTRA
	}

	static final class Boss
	{
		final String name;
		final int combat;
		final Kind kind;
		final String group;
		final Set<String> keys = new LinkedHashSet<>();
		/** Shown instead of the name, when set ("Tombs of Amascut (150 invocation)"). */
		String label;
		/** Loot-event names that can also mean this boss while it's the one being fought (raids share one). */
		final Set<String> lootKeys = new LinkedHashSet<>();

		Boss(String name, int combat, Kind kind, String group, String... aliases)
		{
			this.name = name;
			this.combat = combat;
			this.kind = kind;
			this.group = group;
			keys.add(norm(name));
			for (String a : aliases)
			{
				keys.add(norm(a));
			}
		}

		/** The corpse is looted when the player likes, so its loot can come long after the kill and isn't another kill. */
		boolean lootedByHand()
		{
			return "Royal Titans".equals(name);
		}

		Boss label(String l)
		{
			label = l;
			return this;
		}

		Boss loot(String... names)
		{
			for (String n : names)
			{
				lootKeys.add(norm(n));
			}
			return this;
		}

		String shown()
		{
			return label != null ? label : name;
		}
	}

	static final class Rung
	{
		final int index;
		final int firstNumber;
		final List<Boss> bosses;

		Rung(int index, int firstNumber, List<Boss> bosses)
		{
			this.index = index;
			this.firstNumber = firstNumber;
			this.bosses = bosses;
		}

		String number()
		{
			return bosses.size() == 1 ? "#" + firstNumber : "#" + firstNumber + "-" + (firstNumber + bosses.size() - 1);
		}

		String title()
		{
			Boss b = bosses.get(0);
			return bosses.size() > 1 && b.group != null ? b.group : b.shown();
		}

		/** For the screen: a shared rung lists its bosses ("Dagannoth Prime, Rex & Supreme"); saved results keep title(). */
		String shownTitle()
		{
			if (bosses.size() == 1)
			{
				return title();
			}
			StringBuilder sb = new StringBuilder(bosses.get(0).shown());
			String family = bosses.get(0).shown().contains(" ") ? bosses.get(0).shown().substring(0, bosses.get(0).shown().indexOf(' ') + 1) : "";
			for (int i = 1; i < bosses.size(); i++)
			{
				String n = bosses.get(i).shown();
				sb.append(i == bosses.size() - 1 ? " & " : ", ").append(!family.isEmpty() && n.startsWith(family) ? n.substring(family.length()) : n);
			}
			return sb.toString();
		}

		int combat()
		{
			return bosses.get(0).combat;
		}
	}

	private static final Kind S = Kind.STANDARD;
	private static final Kind W = Kind.WILDERNESS;
	/** Only fought on a Slayer task. */
	private static final Kind T = Kind.SLAYER;

	static final List<Boss> ALL = Collections.unmodifiableList(Arrays.asList(
		new Boss("Brutus", 30, S, null),
		new Boss("Obor", 106, S, null),
		new Boss("Barrows", 115, S, null, "Barrows chest", "Barrows chests"),
		new Boss("Bryophyta", 128, S, null),
		new Boss("Gemstone Crab", 160, S, null),
		new Boss("Mimic", 186, Kind.EXTRA, null, "The Mimic"),
		new Boss("Chaos Fanatic", 202, W, null),
		new Boss("Crazy Archaeologist", 204, W, null),
		new Boss("Scorpia", 225, W, null),
		new Boss("Giant Mole", 230, S, null),
		new Boss("Shellbane Gryphon", 235, T, null),
		new Boss("Scurrius", 250, S, null),
		new Boss("Amoxliatl", 263, S, null),
		new Boss("Calvar'ion", 264, W, null, "Calvarion"),
		new Boss("Deranged Archaeologist", 276, S, null),
		new Boss("King Black Dragon", 276, S, null),
		new Boss("Hespori", 284, Kind.EXTRA, null),
		new Boss("Kraken", 291, T, null, "Cave kraken boss"),
		new Boss("Thermonuclear Smoke Devil", 301, T, null),
		new Boss("Spindel", 302, W, null),
		new Boss("Dagannoth Prime", 303, S, "Dagannoth Kings"),
		new Boss("Dagannoth Rex", 303, S, "Dagannoth Kings"),
		new Boss("Dagannoth Supreme", 303, S, "Dagannoth Kings"),
		new Boss("Chaos Elemental", 305, W, null),
		new Boss("Cerberus", 318, T, null),
		new Boss("Sarachnis", 318, S, null),
		new Boss("Artio", 320, W, null),
		new Boss("Skotizo", 321, Kind.EXTRA, null),
		new Boss("Grotesque Guardians", 328, T, null, "Dusk", "Dawn"),
		new Boss("Moons of Peril", 329, S, null, "Lunar Chest", "Lunar Chests", "Lunar"),
		new Boss("Kalphite Queen", 333, S, null),
		new Boss("Zalcano", 336, Kind.SKILLING, null),
		new Boss("Abyssal Sire", 350, T, null),
		new Boss("Royal Titans", 350, S, null, "Royal Titan", "The Royal Titans", "Branda the Fire Queen", "Eldric the Ice King"),
		// Entry mode monsters are far weaker (Maiden 324, Verzik 425 against 940 and 1040 in normal mode).
		new Boss("Theatre of Blood: Entry Mode", 425, Kind.RAID, null, "Theatre of Blood Entry Mode").label("Theatre of Blood (entry)").loot("Theatre of Blood"),
		new Boss("Alchemical Hydra", 426, T, null),
		new Boss("Vet'ion", 454, W, null, "Vetion"),
		new Boss("Venenatis", 464, W, null),
		new Boss("Callisto", 470, W, null),
		// Raid level 150-299 is the normal kill count; entry mode doesn't count. 300+ (expert) is its own rung later.
		new Boss("Tombs of Amascut", 544, Kind.RAID, null).label("Tombs of Amascut (150 invocation)"),
		new Boss("Kree'arra", 580, S, null, "Kreearra"),
		new Boss("Commander Zilyana", 596, S, null),
		new Boss("General Graardor", 624, S, null),
		new Boss("The Hueycoatl", 642, S, null, "Hueycoatl"),
		new Boss("K'ril Tsutsaroth", 650, S, null, "Kril Tsutsaroth"),
		new Boss("The Gauntlet", 674, S, null, "Gauntlet", "Crystalline Hunllef"),
		new Boss("TzTok-Jad", 702, S, null, "Fight Caves", "TzHaar Fight Cave"),
		new Boss("Zulrah", 725, S, null),
		new Boss("Vorkath", 732, S, null),
		new Boss("Phantom Muspah", 741, S, null),
		new Boss("Duke Sucellus", 758, S, null),
		new Boss("Vardorvis", 784, S, null),
		new Boss("Corporeal Beast", 785, S, null),
		new Boss("The Whisperer", 791, S, null, "Whisperer"),
		new Boss("The Leviathan", 798, S, null, "Leviathan"),
		new Boss("The Nightmare", 814, S, null, "Nightmare"),
		new Boss("Araxxor", 890, T, null),
		new Boss("The Corrupted Gauntlet", 894, S, null, "Corrupted Gauntlet", "Corrupted Hunllef"),
		new Boss("Tombs of Amascut: Expert Mode", 900, Kind.RAID, null, "Tombs of Amascut Expert Mode").label("Tombs of Amascut (300 invocation)").loot("Tombs of Amascut"),
		new Boss("Nex", 1001, Kind.GROUP, null),
		new Boss("Phosani's Nightmare", 1024, S, null),
		new Boss("Theatre of Blood", 1040, Kind.RAID, null, "Theatre of Blood: Hard Mode", "Theatre of Blood Hard Mode"),
		new Boss("Chambers of Xeric", 1043, Kind.RAID, null, "Chambers of Xeric: Challenge Mode", "Chambers of Xeric Challenge Mode"),
		// Placed late on purpose: its combat level is the first delve, the loot is much deeper.
		new Boss("Doom of Mokhaiotl", 558, S, null),
		new Boss("Yama", 1238, S, null),
		new Boss("TzKal-Zuk", 1400, S, null, "Inferno", "The Inferno"),
		new Boss("Sol Heredit", 1563, S, null, "Fortis Colosseum", "Colosseum")
	));

	private static final Map<String, Boss> BY_NAME = new HashMap<>();

	static
	{
		for (Boss b : ALL)
		{
			BY_NAME.put(b.name, b);
		}
	}

	private final List<Rung> rungs;
	private final Map<String, Rung> byKey = new HashMap<>();

	private Ladder(List<Rung> rungs)
	{
		this.rungs = Collections.unmodifiableList(rungs);
		for (Rung r : rungs)
		{
			for (Boss b : r.bosses)
			{
				for (String k : b.keys)
				{
					byKey.putIfAbsent(k, r);
				}
			}
		}
	}

	/** Off unless turned on: bosses most ladders skip (hard to reach, or a group fight). */
	private static final Set<String> SKIPPED = new LinkedHashSet<>(Arrays.asList(
		"Corporeal Beast", "Phosani's Nightmare", "Nex", "Zalcano"));

	/** Whether a boss is on the ladder before the player changes anything. */
	static boolean onByDefault(String name)
	{
		Boss b = BY_NAME.get(name);
		return b != null && b.kind != T && b.kind != Kind.EXTRA && !SKIPPED.contains(name);
	}

	/** The bosses the player has on, by name, in ladder order (saved with each attempt). */
	static List<String> pick(Predicate<String> on)
	{
		List<String> names = new ArrayList<>();
		for (Boss b : ALL)
		{
			if (on.test(b.name))
			{
				names.add(b.name);
			}
		}
		return names;
	}

	/** Rebuilds a ladder from saved boss names (unknown names are skipped), one boss per rung. */
	static Ladder of(List<String> names)
	{
		return of(names, false);
	}

	/**
	 * The ladder an attempt was played on. Every boss is its own rung; the Dagannoth Kings are a group
	 * that is up all at once (see window). Attempts from the build that put the kings on one shared rung
	 * finished it as "Dagannoth Kings", and their saved rung numbers only fit that layout.
	 */
	static Ladder forAttempt(Attempt a)
	{
		boolean shared = false;
		for (Attempt.RungResult r : a.results)
		{
			shared |= "Dagannoth Kings".equals(r.title);
		}
		return of(a.ladder, shared);
	}

	/** The rungs up at once from this one: a run of grouped bosses (the Dagannoth Kings), or just this rung. */
	List<Rung> window(int from)
	{
		List<Rung> out = new ArrayList<>();
		if (from < 0 || from >= rungs.size())
		{
			return out;
		}
		out.add(rungs.get(from));
		String g = rungs.get(from).bosses.size() == 1 ? rungs.get(from).bosses.get(0).group : null;
		for (int i = from + 1; g != null && i < rungs.size(); i++)
		{
			Rung r = rungs.get(i);
			if (r.bosses.size() != 1 || !g.equals(r.bosses.get(0).group))
			{
				break;
			}
			out.add(r);
		}
		return out;
	}

	/** The saved names with this boss moved to the given place (a king killed first takes the first number). */
	static List<String> promote(List<String> names, String atName, String boss)
	{
		List<String> out = new ArrayList<>(names);
		int at = out.indexOf(atName);
		if (at < 0 || !out.remove(boss))
		{
			return names;
		}
		out.add(out.indexOf(atName) < 0 ? at : out.indexOf(atName), boss);
		return out;
	}

	static Ladder of(List<String> names, boolean mergeGroups)
	{
		List<Rung> rungs = new ArrayList<>();
		List<Boss> cur = null;
		int number = 1, first = 1;
		for (String n : names)
		{
			Boss b = BY_NAME.get(n);
			if (b == null)
			{
				continue;
			}
			if (mergeGroups && cur != null && b.group != null && b.group.equals(cur.get(0).group))
			{
				cur.add(b);
			}
			else
			{
				if (cur != null)
				{
					rungs.add(new Rung(rungs.size(), first, cur));
				}
				cur = new ArrayList<>();
				cur.add(b);
				first = number;
			}
			number++;
		}
		if (cur != null)
		{
			rungs.add(new Rung(rungs.size(), first, cur));
		}
		return new Ladder(rungs);
	}

	List<Rung> rungs()
	{
		return rungs;
	}

	int bossCount()
	{
		int n = 0;
		for (Rung r : rungs)
		{
			n += r.bosses.size();
		}
		return n;
	}

	/**
	 * The boss on this rung a loot event means: raids of different modes share one loot name, so a loot
	 * name can mean the rung being fought even when it's another rung's main name. Null if none.
	 */
	static Boss lootBoss(Rung r, String name)
	{
		if (r == null || name == null)
		{
			return null;
		}
		String k = norm(name);
		for (Boss b : r.bosses)
		{
			if (b.keys.contains(k) || b.lootKeys.contains(k))
			{
				return b;
			}
		}
		return null;
	}

	/** The rung a kill-count, loot or NPC name belongs to, or null if that boss isn't on this ladder. */
	Rung rungOf(String name)
	{
		return name == null ? null : byKey.get(norm(name));
	}

	/** The boss on this ladder a name means. */
	Boss bossOf(String name)
	{
		Rung r = rungOf(name);
		if (r == null)
		{
			return null;
		}
		String k = norm(name);
		for (Boss b : r.bosses)
		{
			if (b.keys.contains(k))
			{
				return b;
			}
		}
		return null;
	}

	static String norm(String s)
	{
		String t = s.toLowerCase(Locale.ROOT).replace("'", "").replaceAll("[^a-z0-9]+", " ").trim();
		return t.startsWith("the ") ? t.substring(4) : t;
	}
}
