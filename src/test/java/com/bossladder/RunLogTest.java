package com.bossladder;

import static org.junit.Assert.assertEquals;
import java.util.ArrayList;
import java.util.List;
import org.junit.Test;

public class RunLogTest
{
	@Test
	public void chainChecksOutAndCatchesEdits()
	{
		Attempt a = new Attempt();
		List<RunLog.Entry> l = new ArrayList<>();
		l.add(RunLog.next(a, 1, "START", "Attempt #1 started", null, null));
		l.add(RunLog.next(a, 2, "DROP", "Vorkath: 435.9k", null, null));
		l.add(RunLog.next(a, 3, "SHOT", "drop", "x.png", "abc"));
		l.add(RunLog.next(a, 4, "KILL", "Killed Zulrah (1/1)", null, null));
		assertEquals(-1, RunLog.verify(l));

		l.get(1).text = "Vorkath: 43.59M";
		assertEquals(2, RunLog.verify(l));
		l.get(1).text = "Vorkath: 435.9k";

		List<RunLog.Entry> cut = new ArrayList<>(l);
		cut.remove(2);
		assertEquals(4, RunLog.verify(cut));
	}
}
