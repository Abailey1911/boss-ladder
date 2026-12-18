package com.bossladder;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import com.google.gson.Gson;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import javax.imageio.ImageIO;
import org.junit.Test;

public class OverlayPreviewTest
{
	/** Least clear space between any text pixel and the box's outer edge: the 2px border plus 3px. */
	private static final int CLEAR = LadderOverlay.BORDER + 3;
	private static final Color LABEL = new Color(255, 152, 31);
	private static final Color[] VALUES = {LABEL, new Color(255, 230, 60), new Color(80, 230, 90), new Color(240, 60, 50)};

	private static View typical()
	{
		View v = new View();
		v.hasAttempt = true;
		v.active = true;
		v.attempt = 2;
		v.number = "#12-14";
		v.title = "Dagannoth Kings";
		v.total = 1_690_000;
		v.gp = 1_250_000;
		v.loot = 435_900;
		v.supplies = 35_900;
		v.luck = "132%";
		v.bossesDone = 11;
		v.bossCount = 62;
		v.elapsed = "1:12:09";
		return v;
	}

	/** Worst cases: long numbers, negative GP, outside items, long titles and an attempt that's over. */
	private static List<View> awkward()
	{
		List<View> out = new ArrayList<>();
		out.add(typical());
		View a = typical();
		a.number = "#59";
		a.title = "Thermonuclear Smoke Devil";
		a.closing = true;
		a.total = -12_345_678;
		a.gp = -999_999_999;
		a.outside = 1_210_000_000;
		a.loot = 1_999_999_999;
		a.lootIsLast = true;
		a.supplies = 888_888_888;
		a.luck = "10000%";
		a.openFlags = 12;
		out.add(a);
		View b = typical();
		b.active = false;
		b.attempt = 123;
		b.endReason = "Died to Phosani's Nightmare (PvM death ends the attempt)";
		b.elapsed = "123:59:59";
		out.add(b);
		return out;
	}

	@Test
	public void noTextTouchesAnEdgeAtAnySize() throws Exception
	{
		for (OverlaySize z : OverlaySize.values())
		{
			for (View v : awkward())
			{
				BufferedImage img = new BufferedImage(600, 200, BufferedImage.TYPE_INT_ARGB);
				Graphics2D g = img.createGraphics();
				Dimension d = LadderOverlay.draw(g, v, z);
				g.dispose();
				int gap = z.gap(), w = (d.width - gap) / 2, h = (d.height - gap) / 2;
				for (int i = 0; i < 4; i++)
				{
					int x0 = (i % 2) * (w + gap), y0 = (i / 2) * (h + gap);
					int text = 0;
					for (int y = y0; y < y0 + h; y++)
					{
						for (int x = x0; x < x0 + w; x++)
						{
							if (!isText(img.getRGB(x, y)))
							{
								continue;
							}
							text++;
							int edge = Math.min(Math.min(x - x0, x0 + w - 1 - x), Math.min(y - y0, y0 + h - 1 - y));
							assertTrue(z + " box " + i + " text at (" + (x - x0) + "," + (y - y0) + ") is " + edge + "px from the edge of a " + w + "x" + h + " box",
								edge >= CLEAR);
						}
					}
					assertTrue(z + " box " + i + " has text", text > 0);
					if (i > 0)
					{
						// label (orange) and number (its own color) on line one keep apart
						int labelRight = -1, valueLeft = Integer.MAX_VALUE;
						for (int y = y0; y < y0 + (z.stacked() ? h : h / 2); y++)
						{
							for (int x = x0; x < x0 + w; x++)
							{
								int rgb = img.getRGB(x, y) & 0xFFFFFF;
								if (rgb == (LABEL.getRGB() & 0xFFFFFF))
								{
									labelRight = Math.max(labelRight, x);
								}
								else if (rgb == (VALUES[i].getRGB() & 0xFFFFFF))
								{
									valueLeft = Math.min(valueLeft, x);
								}
							}
						}
						assertTrue(z + " box " + i + " lost its number", valueLeft != Integer.MAX_VALUE);
						assertTrue(z + " box " + i + " label ends at " + labelRight + ", number starts at " + valueLeft, z.stacked() || labelRight < 0 || valueLeft - labelRight >= 4);
					}
				}
				// nothing drawn outside the reported size
				for (int y = 0; y < img.getHeight(); y++)
				{
					for (int x = 0; x < img.getWidth(); x++)
					{
						if (x >= d.width || y >= d.height)
						{
							assertEquals(z + " drew outside its size at " + x + "," + y, 0, img.getRGB(x, y) >>> 24);
						}
					}
				}
			}
		}
	}

	@Test
	public void smallBoxesAreNarrowAndHoverHasTheRest() throws Exception
	{
		for (View v : awkward())
		{
			Graphics2D g = new BufferedImage(600, 200, BufferedImage.TYPE_INT_ARGB).createGraphics();
			assertEquals(2 * 65 + OverlaySize.SMALL.gap(), LadderOverlay.draw(g, v, OverlaySize.SMALL).width);
			g.dispose();
		}
		String tip = LadderOverlay.hover(typical());
		for (String s : new String[]{"Boss #12-14", "Dagannoth Kings", "GP 1.25M", "Luck 132%", "11/62", "1:12:09"})
		{
			assertTrue(s + " in " + tip, tip.contains(s));
		}
	}

	/** Text and its shadow are opaque; the box fill is see-through and the border has its own two colors. */
	private static boolean isText(int argb)
	{
		if ((argb >>> 24) != 255)
		{
			return false;
		}
		int rgb = argb & 0xFFFFFF;
		return rgb != (LadderOverlay.EDGE.getRGB() & 0xFFFFFF) && rgb != (LadderOverlay.EDGE_DARK.getRGB() & 0xFFFFFF);
	}

	/** Renders all three sizes to build/overlay-preview.png, on a game-ish background, for a look. */
	@Test
	public void preview() throws Exception
	{
		BufferedImage img = new BufferedImage(560, 250, BufferedImage.TYPE_INT_ARGB);
		Graphics2D g = img.createGraphics();
		g.setColor(new Color(70, 90, 50));
		g.fillRect(0, 0, img.getWidth(), img.getHeight());
		g.translate(8, 8);
		Dimension s = LadderOverlay.draw(g, typical(), OverlaySize.SMALL);
		g.translate(s.width + 12, 0);
		Dimension m = LadderOverlay.draw(g, typical(), OverlaySize.MEDIUM);
		g.translate(-(s.width + 12), Math.max(s.height, m.height) + 12);
		Dimension l = LadderOverlay.draw(g, typical(), OverlaySize.LARGE);
		g.dispose();
		File out = new File("build/overlay-preview.png");
		out.getParentFile().mkdirs();
		ImageIO.write(img, "png", out);
		assertTrue("small " + s, s.width < m.width && s.height < m.height);
		assertTrue("medium " + m, m.width < l.width && m.height < l.height);
	}

	@Test
	public void elapsedSecondsDontChangeThePanel()
	{
		Gson gson = new Gson();
		View a = new View(), b = new View();
		a.elapsed = "1:00";
		b.elapsed = "1:01";
		assertEquals(gson.toJson(a), gson.toJson(b));
		b.elapsedMin = "2m";
		assertTrue(!gson.toJson(a).equals(gson.toJson(b)));
	}

	@Test
	public void teleportItems()
	{
		for (String t : new String[]{"Teleport to house", "Varrock teleport", "Ring of dueling(8)", "Games necklace(8)", "Amulet of glory(4)",
			"Skills necklace(6)", "Royal seed pod", "Ectophial", "Xeric's talisman", "Lumberyard teleport", "Eternal teleport crystal",
			"Cowbell amulet", "Ring of shadows", "Ardougne cloak 4", "Pharaoh's sceptre (3)", "Max cape"})
		{
			assertTrue(t, Teleports.is(t));
		}
		for (String t : new String[]{"Shark", "Abyssal whip", "Prayer potion(4)", "Law rune", "Dragon bones", null})
		{
			assertTrue(String.valueOf(t), !Teleports.is(t));
		}
	}
}
