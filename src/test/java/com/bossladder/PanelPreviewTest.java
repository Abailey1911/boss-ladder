package com.bossladder;

import static org.junit.Assert.assertTrue;
import com.google.gson.Gson;
import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.Map;
import javax.imageio.ImageIO;
import javax.swing.SwingUtilities;
import org.junit.Test;

public class PanelPreviewTest
{
	@Test
	public void everyLadderBossHasAnIcon()
	{
		Map<String, Integer> icons = Luck.icons(new Gson());
		for (Ladder.Boss b : Ladder.ALL)
		{
			assertTrue(b.name, icons.getOrDefault(b.name, 0) > 0);
		}
	}

	/** Renders the side panel (without item pictures, which need the game) to build/panel-preview.png. */
	@Test
	public void preview() throws Exception
	{
		View v = new View();
		v.loggedIn = true;
		v.hasAttempt = true;
		v.active = true;
		v.attempt = 2;
		v.nextAttempt = 3;
		v.number = "#4";
		v.title = "Bryophyta";
		v.combat = 128;
		v.kills = "0/1";
		v.next = "#5 Gemstone Crab";
		v.bossesDone = 3;
		v.bossCount = 62;
		v.elapsedMin = "41m";
		v.total = 182_400;
		v.gp = 150_000;
		v.loot = 0;
		v.lootIsLast = false;
		v.supplies = 4_200;
		v.luck = "88%";
		v.luckLoot = 88_000;
		v.luckExpected = 100_000;
		v.splits.add(split("#1", "Brutus", "6:10", 12_300, 2_000, "140%"));
		v.splits.add(split("#2", "Obor", "14:52", 4_100, 9_800, "60%"));
		v.splits.add(split("#3", "Barrows", "31:05", 210_000, 30_100, "91%"));
		v.openFlags = 1;
		View.FlagRow f = new View.FlagRow();
		f.text = "Started with items outside the bank (inventory 0, worn 0): 0 counted against boss GP";
		v.flags.add(f);
		v.recent.add("Took from the starting bank: 1 x Saradomin sword (90.5k), counted against boss GP");
		v.recent.add("Bought 10 x Shark for 9.8k (GE)");
		v.recent.add("Boss #3 Barrows: loot 210k, supplies 30.1k");

		BufferedImage[] img = new BufferedImage[1];
		SwingUtilities.invokeAndWait(() ->
		{
			LadderPanel p = new LadderPanel(null, null);
			p.update(v);
			open(p, "▸ Log");
			p.setSize(new Dimension(242, Math.max(500, p.getPreferredSize().height)));
			layout(p);
			img[0] = new BufferedImage(p.getWidth(), p.getHeight(), BufferedImage.TYPE_INT_RGB);
			Graphics2D g = img[0].createGraphics();
			p.printAll(g);
			g.dispose();
		});
		File out = new File("build/panel-preview.png");
		out.getParentFile().mkdirs();
		ImageIO.write(img[0], "png", out);
	}

	private static View.Split split(String n, String t, String time, long loot, long supplies, String luck)
	{
		View.Split s = new View.Split();
		s.number = n;
		s.title = t;
		s.time = time;
		s.loot = loot;
		s.supplies = supplies;
		s.net = loot - supplies;
		s.luck = luck;
		return s;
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
}
