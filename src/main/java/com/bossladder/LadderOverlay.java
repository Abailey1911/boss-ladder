package com.bossladder;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import javax.inject.Inject;
import net.runelite.client.ui.FontManager;
import net.runelite.client.ui.overlay.Overlay;
import net.runelite.client.ui.overlay.OverlayPosition;

/** Four boxes: boss number, current total, loot and supplies. Drawn from the plugin's last snapshot. */
class LadderOverlay extends Overlay
{
	enum Size
	{
		SMALL("Small", 100, 24, 2, false),
		MEDIUM("Medium", 126, 32, 3, true);

		private final String label;
		final int w, h, gap;
		/** Bold, larger numbers. */
		final boolean bold;

		Size(String label, int w, int h, int gap, boolean bold)
		{
			this.label = label;
			this.w = w;
			this.h = h;
			this.gap = gap;
			this.bold = bold;
		}

		@Override
		public String toString()
		{
			return label;
		}
	}

	/** Space between the text and the box edge. */
	private static final int PAD = 6;
	private static final Color FILL = new Color(38, 32, 25, 225);
	private static final Color EDGE = new Color(122, 104, 76);
	private static final Color EDGE_DARK = new Color(20, 16, 12);
	private static final Color LABEL = new Color(255, 152, 31);
	private static final Color YELLOW = new Color(255, 230, 60);
	private static final Color GREEN = new Color(80, 230, 90);
	private static final Color RED = new Color(240, 60, 50);
	private static final Color MUTED = new Color(200, 190, 170);

	private final BossLadderPlugin plugin;
	private final BossLadderConfig config;

	@Inject
	LadderOverlay(BossLadderPlugin plugin, BossLadderConfig config)
	{
		this.plugin = plugin;
		this.config = config;
		setPosition(OverlayPosition.BOTTOM_RIGHT);
		setMovable(true);
	}

	@Override
	public Dimension render(Graphics2D g)
	{
		View v = plugin.getView();
		if (!config.showOverlay() || !v.hasAttempt)
		{
			return null;
		}
		return draw(g, v, config.overlaySize());
	}

	/** Draws the four boxes; static so a test can render it to an image. */
	static Dimension draw(Graphics2D g, View v, Size z)
	{
		Font value = z.bold ? FontManager.getRunescapeBoldFont() : FontManager.getRunescapeSmallFont();
		Font small = FontManager.getRunescapeSmallFont();
		int w = z.w, h = z.h, gap = z.gap;

		String boss = v.active ? "Boss " + v.number : "#" + v.attempt + " over";
		String bossSub = v.active ? v.title + (v.closing ? " - loot up!" : "") : (v.endReason == null ? "" : v.endReason);
		box(g, z, 0, 0, "", boss, LABEL, bossSub, value, small);
		box(g, z, w + gap, 0, "Total", Money.gp(v.total), YELLOW, "GP " + Money.gp(v.gp) + (v.outside > 0 ? " · out " + Money.gp(v.outside) : ""), value, small);
		box(g, z, 0, h + gap, v.lootIsLast ? "Last loot" : "Loot", Money.gp(v.loot), GREEN, (v.luck.isEmpty() ? "" : "Luck " + v.luck + " · ") + v.bossesDone + "/" + v.bossCount, value, small);
		box(g, z, w + gap, h + gap, "Supplies", Money.gp(Math.max(0, v.supplies)), RED, v.openFlags > 0 ? v.openFlags + " flag" + (v.openFlags == 1 ? "" : "s") : v.elapsed, value, small);
		return new Dimension(2 * w + gap, 2 * h + gap);
	}

	private static void box(Graphics2D g, Size z, int x, int y, String label, String val, Color valueColor, String sub, Font value, Font small)
	{
		int w = z.w, h = z.h;
		g.setColor(FILL);
		g.fillRect(x, y, w, h);
		g.setColor(EDGE_DARK);
		g.drawRect(x, y, w - 1, h - 1);
		g.setColor(EDGE);
		g.drawRect(x + 1, y + 1, w - 3, h - 3);

		// Line one: label on the left, value on the right; line two: the detail.
		int line1 = y + (z.bold ? 14 : 11), line2 = y + h - (z.bold ? 5 : 4);
		int left = x + PAD, right = x + w - PAD;
		if (!label.isEmpty())
		{
			g.setFont(small);
			shadow(g, label, left, line1, LABEL);
		}
		g.setFont(value);
		FontMetrics fm = g.getFontMetrics();
		shadow(g, val, label.isEmpty() ? left : right - fm.stringWidth(val), line1, valueColor);
		if (sub != null && !sub.isEmpty())
		{
			g.setFont(small);
			shadow(g, fit(g.getFontMetrics(), sub, right - left), left, line2, MUTED);
		}
	}

	private static String fit(FontMetrics fm, String s, int width)
	{
		if (fm.stringWidth(s) <= width)
		{
			return s;
		}
		while (s.length() > 1 && fm.stringWidth(s + "…") > width)
		{
			s = s.substring(0, s.length() - 1);
		}
		return s.trim() + "…";
	}

	private static void shadow(Graphics2D g, String s, int x, int y, Color c)
	{
		g.setColor(Color.BLACK);
		g.drawString(s, x + 1, y + 1);
		g.setColor(c);
		g.drawString(s, x, y);
	}
}
