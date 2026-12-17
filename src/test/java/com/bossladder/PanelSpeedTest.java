package com.bossladder;

import static org.junit.Assert.assertTrue;
import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import javax.swing.SwingUtilities;
import org.junit.Test;

/**
 * The panel is rebuilt on the Swing thread while the game runs; a slow rebuild freezes the client's input and
 * shows as stutter (Alex 2026-12-16). A full run's panel (500 log lines, the Log tab open) must rebuild fast.
 */
public class PanelSpeedTest
{
	static View fullRun()
	{
		View v = new View();
		v.loggedIn = true;
		v.hasAttempt = true;
		v.active = true;
		v.attempt = 5;
		v.nextAttempt = 6;
		v.number = "#30";
		v.title = "Vorkath";
		v.kills = "0/1";
		v.bossesDone = 29;
		v.bossCount = 62;
		v.elapsedMin = "3h 12m";
		v.total = 4_182_400;
		v.gp = 1_150_000;
		v.supplies = 420_000;
		for (int i = 0; i < 29; i++)
		{
			View.Split s = new View.Split();
			s.number = "#" + (i + 1);
			s.title = "Boss " + (i + 1);
			s.time = "1:" + (10 + i);
			s.loot = 10_000L * i;
			s.supplies = 2_000L * i;
			s.net = s.loot - s.supplies;
			s.luck = "90%";
			v.splits.add(s);
		}
		for (int i = 0; i < 40; i++)
		{
			View.FlagRow f = new View.FlagRow();
			f.index = i;
			f.text = "Taken from the starting bank: 3 x Shark (2.4k), counted against boss GP. Flag number " + i;
			v.flags.add(f);
		}
		v.openFlags = 40;
		for (int i = 0; i < 500; i++)
		{
			v.recent.add("Boss #" + (i % 62) + " Deranged Archaeologist: loot 12.3k, supplies 4.1k, a line long enough to wrap onto a second line " + i);
		}
		return v;
	}

	private static void open(Container c, String prefix)
	{
		for (Component k : c.getComponents())
		{
			if (k instanceof javax.swing.JButton && ((javax.swing.JButton) k).getText().startsWith(prefix))
			{
				((javax.swing.JButton) k).doClick();
				return;
			}
			if (k instanceof Container)
			{
				open((Container) k, prefix);
			}
		}
	}

	private static void layout(Component c)
	{
		c.doLayout();
		if (c instanceof Container)
		{
			for (Component k : ((Container) c).getComponents())
			{
				layout(k);
			}
		}
	}

	private static void logTexts(Container c, java.util.List<String> out)
	{
		for (Component k : c.getComponents())
		{
			if (k instanceof javax.swing.JTextArea)
			{
				out.add(((javax.swing.JTextArea) k).getText());
			}
			else if (k instanceof Container)
			{
				logTexts((Container) k, out);
			}
		}
	}

	/** New log lines go in at the top of the kept list: it must read exactly like a list built from scratch. */
	@Test
	public void newLogLinesShowNewestFirst() throws Exception
	{
		SwingUtilities.invokeAndWait(() ->
		{
			LadderPanel p = new LadderPanel(null, null);
			View v = fullRun();
			p.update(v);
			open(p, "▸ Log & flags");
			for (int round = 1; round <= 3; round++)
			{
				View w = fullRun();
				for (int i = 1; i <= round * 2; i++)
				{
					w.recent.add(0, "new line " + i);
				}
				p.update(w);
				java.util.List<String> got = new java.util.ArrayList<>();
				logTexts(p, got);
				java.util.List<String> want = w.recent.subList(0, LadderPanel.LOG_SHOWN);
				org.junit.Assert.assertEquals("round " + round, want, got);
			}
		});
	}

	@Test
	public void fullRunRebuildIsFast() throws Exception
	{
		long[] worst = new long[1];
		SwingUtilities.invokeAndWait(() ->
		{
			LadderPanel p = new LadderPanel(null, null);
			p.update(fullRun());
			open(p, "▸ Log & flags");
			BufferedImage img = new BufferedImage(242, 2000, BufferedImage.TYPE_INT_RGB);
			for (int round = 0; round < 10; round++)
			{
				// refresh() hands the panel a new View each time: eating changes the money lines,
				// and round 6 also brings a new log line (the log part has to be rebuilt then)
				View v = fullRun();
				v.supplies += 1_000L * round;
				v.total -= 1_000L * round;
				for (int r = 6; r <= round; r++)
				{
					v.recent.add(0, "Boss #30 Vorkath: new log line " + r);   // lines pile up, newest first
				}
				long t0 = System.nanoTime();
				p.update(v);                      // what refresh() triggers when anything on the panel changes
				p.setSize(new Dimension(242, Math.max(500, p.getPreferredSize().height)));
				layout(p);
				Graphics2D g = img.createGraphics();
				p.printAll(g);
				g.dispose();
				long ms = (System.nanoTime() - t0) / 1_000_000;
				System.out.println("panel rebuild round " + round + ": " + ms + " ms");
				if (round >= 2)
				{
					worst[0] = Math.max(worst[0], ms);
				}
			}
		});
		System.out.println("PANEL_REBUILD_WORST_MS " + worst[0]);
		assertTrue("panel rebuild took " + worst[0] + " ms (a frame is 16 ms; the game stutters past ~30)", worst[0] < 30);
	}
}
