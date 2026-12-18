package com.bossladder;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.runelite.api.gameval.ItemID;

/** Small pure helpers: GP formatting, kill-count messages and item maps. */
final class Money
{
	private static final Pattern KC = Pattern.compile(
		"^Your (?:completed )?(.+?) (?:kill |chest |completion |success )?count is: ?([0-9,]+)", Pattern.CASE_INSENSITIVE);

	private Money()
	{
	}

	/** 435.9k, 1.69M, 2.4B; whole numbers under 10k. */
	static String gp(long v)
	{
		String sign = v < 0 ? "-" : "";
		long a = Math.abs(v);
		if (a < 1_000)
		{
			return sign + a;
		}
		if (a < 1_000_000)
		{
			return sign + trim(String.format(Locale.ROOT, "%.1f", a / 1_000d)) + "k";
		}
		if (a < 1_000_000_000)
		{
			return sign + trim(String.format(Locale.ROOT, "%.2f", a / 1_000_000d)) + "M";
		}
		return sign + trim(String.format(Locale.ROOT, "%.2f", a / 1_000_000_000d)) + "B";
	}

	/** To the coin: 7,980. For amounts the player has to type into a deposit box. */
	static String exact(long v)
	{
		return String.format(Locale.ROOT, "%,d", v);
	}

	private static String trim(String s)
	{
		return s.contains(".") ? s.replaceAll("0+$", "").replaceAll("\\.$", "") : s;
	}

	/** The boss name in a kill-count message ("Your Vorkath kill count is: 12."), or null. */
	static String killCountBoss(String plain)
	{
		Matcher m = KC.matcher(plain);
		return m.find() ? m.group(1).trim() : null;
	}

	/**
	 * What a GE sale of qty items for gross coins in all actually pays out: the GE keeps 2% of each item's price
	 * (rounded down, nothing under 50 gp, at most 5M an item). Bonds are tax-free. The game reports sales before tax.
	 */
	static long afterTax(int id, long gross, long qty)
	{
		if (qty <= 0 || gross <= 0 || id == ItemID.OSRS_BOND || id == ItemID.BOUGHT_OSRS_BOND)
		{
			return Math.max(0, gross);
		}
		long perItem = Math.min(gross / qty / 50, 5_000_000);
		return gross - perItem * qty;
	}

	static void add(Map<Integer, Long> m, int id, long qty)
	{
		if (qty == 0)
		{
			return;
		}
		long v = m.getOrDefault(id, 0L) + qty;
		if (v == 0)
		{
			m.remove(id);
		}
		else
		{
			m.put(id, v);
		}
	}

	@SafeVarargs
	static Map<Integer, Long> sum(Map<Integer, Long>... maps)
	{
		Map<Integer, Long> out = new HashMap<>();
		for (Map<Integer, Long> m : maps)
		{
			if (m != null)
			{
				m.forEach((k, v) -> add(out, k, v));
			}
		}
		return out;
	}

	/** "47m", "2h 05m". */
	static String minutes(long ms)
	{
		long m = Math.max(0, ms / 60_000);
		return m >= 60 ? String.format(Locale.ROOT, "%dh %02dm", m / 60, m % 60) : m + "m";
	}

	static String duration(long ms)
	{
		long s = Math.max(0, ms / 1000);
		long h = s / 3600, m = (s % 3600) / 60;
		return h > 0 ? String.format(Locale.ROOT, "%d:%02d:%02d", h, m, s % 60) : String.format(Locale.ROOT, "%d:%02d", m, s % 60);
	}
}
