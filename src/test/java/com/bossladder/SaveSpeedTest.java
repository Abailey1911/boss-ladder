package com.bossladder;

import static org.junit.Assert.assertTrue;
import com.google.gson.Gson;
import org.junit.Test;

/**
 * The save turns the whole state into JSON on the client thread (it has to: the game changes it there).
 * A full run with a big starting bank must still serialize well inside a frame.
 */
public class SaveSpeedTest
{
	static LadderStore.State fullState()
	{
		LadderStore.State s = new LadderStore.State();
		Attempt a = new Attempt();
		for (int i = 0; i < 1200; i++)
		{
			a.stash.put(1000 + i, (long) (i * 37 % 5000 + 1));
			a.bank.put(1000 + i, (long) (i * 37 % 5000 + 1));
		}
		for (int i = 0; i < 2500; i++)
		{
			a.prices.put(1000 + i, (long) i * 113);
		}
		for (int r = 0; r < 62; r++)
		{
			Attempt.RungResult res = new Attempt.RungResult();
			res.index = r;
			res.number = "#" + (r + 1);
			for (int i = 0; i < 12; i++)
			{
				res.drops.put(5000 + r * 20 + i, 3L + i);
				res.used.put(6000 + i, 2L + i);
			}
			res.dropsBy.put("Boss " + r, res.drops);
			a.results.add(res);
		}
		for (int i = 0; i < 500; i++)
		{
			a.recent.add("Boss #" + (i % 62) + " Deranged Archaeologist: loot 12.3k, supplies 4.1k, a line of about this length " + i);
		}
		for (int i = 0; i < 60; i++)
		{
			a.flag("outside", "Taken from the starting bank: 3 x Shark (2.4k), counted against boss GP " + i, 2400, i);
		}
		s.current = a;
		for (int i = 0; i < 30; i++)
		{
			s.history.add(new LadderStore.Summary());
		}
		return s;
	}

	@Test
	public void fullRunSavesWithinAFrame()
	{
		Gson gson = new Gson();
		LadderStore.State s = fullState();
		long worst = 0;
		int size = 0;
		for (int round = 0; round < 12; round++)
		{
			long t0 = System.nanoTime();
			String json = gson.toJson(s);
			long us = (System.nanoTime() - t0) / 1000;
			size = json.length();
			if (round >= 4)
			{
				worst = Math.max(worst, us);
			}
		}
		System.out.println("SAVE_JSON_KB " + size / 1024 + " SAVE_WORST_US " + worst);
		assertTrue("saving a full run took " + worst / 1000 + " ms on the client thread", worst < 8_000);
	}
}
