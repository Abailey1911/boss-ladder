package com.bossladder;

import com.google.gson.Gson;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.Map;
import lombok.extern.slf4j.Slf4j;

/**
 * The luck meter: what a boss is expected to drop per kill, from the OSRS Wiki drop tables bundled in
 * expected.json, valued at the attempt's prices. Luck = loot actually received / loot expected.
 */
@Slf4j
final class Luck
{
	static final class Data
	{
		Map<String, double[][]> items;
		Map<String, Long> fixed;
		/** Boss -> [item id, chance of that item per kill]. */
		Map<String, double[][]> rates;
	}

	private final Map<String, double[][]> items;
	private final Map<String, Long> fixed;
	private final Map<String, Map<Integer, Double>> chances = new java.util.HashMap<>();

	Luck(Data d)
	{
		items = d == null || d.items == null ? Collections.emptyMap() : d.items;
		fixed = d == null || d.fixed == null ? Collections.emptyMap() : d.fixed;
		if (d != null && d.rates != null)
		{
			d.rates.forEach((boss, rows) ->
			{
				Map<Integer, Double> m = new java.util.HashMap<>();
				for (double[] row : rows)
				{
					m.put((int) row[0], row[1]);
				}
				chances.put(boss, m);
			});
		}
	}

	/** The chance per kill of this boss dropping this item (0 when not on its table, or untradeable). */
	double chance(String boss, int itemId)
	{
		Map<Integer, Double> m = chances.get(boss);
		return m == null ? 0 : m.getOrDefault(itemId, 0d);
	}

	/** "1/5,000", "1/2.5" or "always"; "" when unknown. */
	static String rate(double chance)
	{
		if (chance <= 0)
		{
			return "";
		}
		if (chance >= 0.999)
		{
			return "always";
		}
		double n = 1 / chance;
		return "1/" + (n < 10 ? String.format(java.util.Locale.ROOT, "%.1f", n).replace(".0", "") : String.format(java.util.Locale.ROOT, "%,d", Math.round(n)));
	}

	/** A drop rare enough to call a spoon: 1 in 100 kills or rarer. */
	static boolean spoon(double chance)
	{
		return chance > 0 && chance <= 0.01;
	}

	static Luck load(Gson gson)
	{
		try (InputStream in = Luck.class.getResourceAsStream("expected.json"))
		{
			if (in == null)
			{
				return new Luck(null);
			}
			try (Reader r = new InputStreamReader(in, StandardCharsets.UTF_8))
			{
				return new Luck(gson.fromJson(r, Data.class));
			}
		}
		catch (Exception e)
		{
			log.warn("Boss Ladder: couldn't read expected drops", e);
			return new Luck(null);
		}
	}

	/** Boss name -> item id of its pet (or a signature drop) for the panel icons. */
	static Map<String, Integer> icons(Gson gson)
	{
		try (InputStream in = Luck.class.getResourceAsStream("icons.json"))
		{
			if (in == null)
			{
				return Collections.emptyMap();
			}
			try (Reader r = new InputStreamReader(in, StandardCharsets.UTF_8))
			{
				Map<String, Integer> m = gson.fromJson(r, new com.google.gson.reflect.TypeToken<Map<String, Integer>>()
				{
				}.getType());
				return m == null ? Collections.emptyMap() : m;
			}
		}
		catch (Exception e)
		{
			log.warn("Boss Ladder: couldn't read boss icons", e);
			return Collections.emptyMap();
		}
	}

	boolean knows(String boss)
	{
		return items.containsKey(boss) || fixed.containsKey(boss);
	}

	/** Expected loot from one kill, or 0 when the boss has no usable drop table. */
	long perKill(String boss, Attempt.Prices p)
	{
		Long f = fixed.get(boss);
		if (f != null)
		{
			return f;
		}
		double[][] lines = items.get(boss);
		if (lines == null)
		{
			return 0;
		}
		double v = 0;
		for (double[] l : lines)
		{
			if (l.length >= 2)
			{
				v += p.of((int) l[0]) * l[1];
			}
		}
		return Math.round(v);
	}

	/** Expected loot for a whole rung (every boss on it, kills times each); 0 if any boss is unknown. */
	long rung(Ladder.Rung r, int kills, Attempt.Prices p)
	{
		long sum = 0;
		for (Ladder.Boss b : r.bosses)
		{
			if (!knows(b.name))
			{
				return 0;
			}
			sum += perKill(b.name, p) * kills;
		}
		return sum;
	}

	/** " · Luck 167% (run 137%)" for a Discord post; leaves out whichever has nothing to compare against. */
	static String post(String boss, String run)
	{
		return boss.isEmpty() ? run.isEmpty() ? "" : " · Run luck " + run : " · Luck " + boss + (run.isEmpty() ? "" : " (run " + run + ")");
	}

	/** "132%", or "" when nothing to compare against. */
	static String percent(long loot, long expected)
	{
		return expected <= 0 ? "" : Math.round(100.0 * loot / expected) + "%";
	}
}
