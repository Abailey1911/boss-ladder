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
		v.banked.add(item(995, "Coins", 44_076, 44_076, "", false));
		v.banked.add(item(385, "Shark", 20, 15_500, "", false));
		v.banked.add(item(7946, "Monkfish", 20, 2_900, "", false));
		v.banked.add(item(565, "Blood rune", 95, 28_100, "", false));
		v.banked.add(item(556, "Air rune", 475, 2_900, "", false));
		v.banked.add(item(0, "Prayer potion doses", 4, 0, "", false));
		v.banked.get(1).sellQty = 4;
		v.banked.get(1).sellGp = 3_100;
		v.bankedValue = 101_500;
		v.owed = 8_010;
		v.canPay = 68;
		v.splits.add(split("#1", "Brutus", "6:10", 12_300, 2_000, "140%"));
		v.splits.add(split("#2", "Obor", "14:52", 4_100, 9_800, "60%"));
		View.Split barrows = split("#3", "Barrows", "31:05", 210_000, 30_100, "91%");
		barrows.drops.add(item(4716, "Dharok's helm", 1, 150_000, "1/392", true));
		barrows.drops.add(item(560, "Death rune", 120, 24_000, "1/7.1", false));
		barrows.drops.add(item(995, "Coins", 36_000, 36_000, "", false));
		barrows.used.add(item(2434, "Prayer potion(4)", 3, 27_000, "", false));
		barrows.used.add(item(385, "Shark", 4, 3_100, "", false));
		v.splits.add(barrows);
		v.openFlags = 1;
		View.FlagRow f = new View.FlagRow();
		f.text = "Started with items outside the bank (inventory 0, worn 0): 0 counted against boss GP";
		v.flags.add(f);
		v.recent.add("Took from the starting bank: 1 x Saradomin sword (90.5k), counted against boss GP");
		v.recent.add("Bought 10 x Shark for 9.8k (GE)");
		for (int i = 13; i >= 6; i--)
		{
			v.recent.add("Boss #" + i + " Deranged Archaeologist: loot 0, supplies 0");
			v.recent.add("Skipped boss #" + i + " Deranged Archaeologist");
		}
		v.recent.add("Boss #3 Barrows: loot 210k, supplies 30.1k");

		BufferedImage[] img = new BufferedImage[1];
		LadderPanel[] lastPanel = new LadderPanel[1];
		SwingUtilities.invokeAndWait(() ->
		{
			LadderPanel p = new LadderPanel(null, null);
			lastPanel[0] = p;
			assertTrue("no Hide overlay button", button(p, "Hide overlay"));
			p.overlayShown(false);
			assertTrue("no Show overlay button", button(p, "Show overlay"));
			p.overlayShown(true);
			p.update(v);
			int closed = p.getPreferredSize().height;
			open(p, "▸ Run's bank");
			assertTrue("the bank list didn't open", p.getPreferredSize().height >= closed + 70);
			open(p, "▸ Log & flags");
			clickBoss(p, "#3");
			p.setSize(new Dimension(242, Math.max(500, p.getPreferredSize().height)));
			layout(p);
			img[0] = new BufferedImage(p.getWidth(), p.getHeight(), BufferedImage.TYPE_INT_RGB);
			Graphics2D g = img[0].createGraphics();
			p.printAll(g);
			g.dispose();
		});
		// every wrapped line must get the full height of its lines (they were squished in game)
		java.util.List<javax.swing.JTextArea> areas = new java.util.ArrayList<>();
		collect(lastPanel[0], areas);
		assertTrue("no wrapped text found", areas.size() > 10);
		for (javax.swing.JTextArea t : areas)
		{
			if (t.isShowing() || t.getWidth() > 0)
			{
				int lines = t.getUI().getRootView(t).getView(0).getViewCount();
				int need = lines * t.getFontMetrics(t.getFont()).getHeight();
				assertTrue("squished: '" + t.getText() + "' has " + t.getHeight() + "px for " + lines + " lines", t.getHeight() >= need - 1);
			}
		}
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

	/** The Dagannoth Kings: all three up at once, to build/panel-preview-dks.png. */
	@Test
	public void kingsPreview() throws Exception
	{
		View v = new View();
		v.loggedIn = true;
		v.hasAttempt = true;
		v.active = true;
		v.attempt = 3;
		v.number = "#20-22";
		v.title = "Prime · Supreme";
		v.combat = 303;
		v.next = "#23 Chaos Elemental";
		v.bossesDone = 20;
		v.bossCount = 52;
		v.elapsedMin = "2h 10m";
		String[][] kings = {{"Dagannoth Prime", "0/1"}, {"Dagannoth Rex", "1/1"}, {"Dagannoth Supreme", "0/1"}};
		for (String[] k : kings)
		{
			View.BossLine b = new View.BossLine();
			b.name = k[0];
			b.kills = k[1];
			b.done = k[1].equals("1/1");
			v.bossLines.add(b);
		}
		BufferedImage[] img = new BufferedImage[1];
		SwingUtilities.invokeAndWait(() ->
		{
			LadderPanel p = new LadderPanel(null, null);
			p.update(v);
			p.setSize(new Dimension(242, 330));
			layout(p);
			img[0] = new BufferedImage(p.getWidth(), p.getHeight(), BufferedImage.TYPE_INT_RGB);
			Graphics2D g = img[0].createGraphics();
			p.printAll(g);
			g.dispose();
		});
		ImageIO.write(img[0], "png", new File("build/panel-preview-dks.png"));
		BufferedImage o = new BufferedImage(260, 120, BufferedImage.TYPE_INT_ARGB);
		Graphics2D g = o.createGraphics();
		g.setColor(java.awt.Color.DARK_GRAY);
		g.fillRect(0, 0, 260, 120);
		LadderOverlay.draw(g, v, OverlaySize.SMALL);
		g.dispose();
		ImageIO.write(o, "png", new File("build/overlay-preview-dks.png"));
	}

	private static View.Item item(int id, String name, long qty, long value, String rate, boolean spoon)
	{
		View.Item it = new View.Item();
		it.id = id;
		it.name = name;
		it.qty = qty;
		it.value = value;
		it.rate = rate;
		it.spoon = spoon;
		return it;
	}

	/** Clicks the boss row whose name starts with this number. */
	private static boolean clickBoss(Container c, String number)
	{
		for (Component k : c.getComponents())
		{
			if (k instanceof javax.swing.JPanel && "Click for the drops and supplies".equals(((javax.swing.JPanel) k).getToolTipText()))
			{
				for (Component in : ((Container) k).getComponents())
				{
					if (in instanceof javax.swing.JLabel && ((javax.swing.JLabel) in).getText().contains(number + " "))
					{
						java.awt.event.MouseEvent e = new java.awt.event.MouseEvent(k, java.awt.event.MouseEvent.MOUSE_CLICKED, 0, 0, 1, 1, 1, false);
						for (java.awt.event.MouseListener l : k.getMouseListeners())
						{
							l.mouseClicked(e);
						}
						return true;
					}
				}
			}
			if (k instanceof Container && clickBoss((Container) k, number))
			{
				return true;
			}
		}
		return false;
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

	private static void collect(Container c, java.util.List<javax.swing.JTextArea> out)
	{
		for (Component k : c.getComponents())
		{
			if (k instanceof javax.swing.JTextArea)
			{
				out.add((javax.swing.JTextArea) k);
			}
			else if (k instanceof Container)
			{
				collect((Container) k, out);
			}
		}
	}

	private static boolean button(java.awt.Container in, String text)
	{
		for (java.awt.Component c : in.getComponents())
		{
			if (c instanceof javax.swing.JButton && text.equals(((javax.swing.JButton) c).getText())
				|| c instanceof java.awt.Container && button((java.awt.Container) c, text))
			{
				return true;
			}
		}
		return false;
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
