package com.bossladder;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import com.google.gson.Gson;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;
import org.junit.Test;

public class OverlayPreviewTest
{
	/** Renders the overlay to build/overlay-preview.png (on a game-ish background) and checks its size. */
	@Test
	public void compactOverlay() throws Exception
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

		BufferedImage img = new BufferedImage(290, 150, BufferedImage.TYPE_INT_ARGB);
		Graphics2D g = img.createGraphics();
		g.setColor(new Color(70, 90, 50));
		g.fillRect(0, 0, 290, 150);
		g.translate(10, 10);
		Dimension small = LadderOverlay.draw(g, v, LadderOverlay.Size.SMALL);
		g.translate(0, 60);
		v.outside = 1_210_000;
		v.closing = true;
		Dimension medium = LadderOverlay.draw(g, v, LadderOverlay.Size.MEDIUM);
		g.dispose();
		File out = new File("build/overlay-preview.png");
		out.getParentFile().mkdirs();
		ImageIO.write(img, "png", out);
		assertTrue("small is " + small, small.width <= 205 && small.height <= 50);
		assertTrue("medium is " + medium, medium.width <= 255 && medium.height <= 70);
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
			"Skills necklace(6)", "Royal seed pod", "Ectophial", "Xeric's talisman", "Lumberyard teleport", "Eternal teleport crystal"})
		{
			assertTrue(t, Teleports.is(t));
		}
		for (String t : new String[]{"Shark", "Abyssal whip", "Prayer potion(4)", "Law rune", "Dragon bones", null})
		{
			assertTrue(String.valueOf(t), !Teleports.is(t));
		}
	}
}
