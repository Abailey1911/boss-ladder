package com.bossladder;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.geom.Rectangle2D;
import javax.inject.Inject;
import net.runelite.client.ui.FontManager;
import net.runelite.client.ui.overlay.Overlay;
import net.runelite.client.ui.overlay.OverlayPosition;

/**
 * Four boxes: boss number, current total, loot and supplies. Drawn from the plugin's last snapshot.
 * Box sizes come from the text actually drawn, so nothing touches an edge or another piece of text.
 */
class LadderOverlay extends Overlay
{
	enum Size
	{
		SMALL("Small"),
		MEDIUM("Medium"),
		LARGE("Large");

		private final String label;

		Size(String label)
		{
			this.label = label;
		}

		@Override
		public String toString()
		{
			return label;
		}

		Font labelFont()
		{
			return this == LARGE ? FontManager.getRunescapeFont() : FontManager.getRunescapeSmallFont();
		}

		Font valueFont()
		{
			switch (this)
			{
				case SMALL:
					return FontManager.getRunescapeSmallFont();
				case MEDIUM:
					return FontManager.getRunescapeBoldFont();
				default:
					return FontManager.getRunescapeBoldFont().deriveFont(22f);
			}
		}

		Font detailFont()
		{
			return this == LARGE ? FontManager.getRunescapeFont() : FontManager.getRunescapeSmallFont();
		}

		/** Space between text and the inside of the border, left/right and top/bottom. */
		int padX()
		{
			return this == SMALL ? 5 : this == MEDIUM ? 7 : 9;
		}

		int padY()
		{
			return this == SMALL ? 4 : this == MEDIUM ? 5 : 6;
		}

		int gap()
		{
			return this == SMALL ? 2 : 3;
		}

		/** Narrowest box, so the grid doesn't jump around as numbers change. */
		int minWidth()
		{
			return this == SMALL ? 96 : this == MEDIUM ? 124 : 168;
		}

		/** Widest box: longer detail text is shortened with "…". */
		int maxWidth()
		{
			return this == SMALL ? 130 : this == MEDIUM ? 165 : 220;
		}
	}

	/** The border is two pixels thick. */
	static final int BORDER = 2;
	/** Least space between a label and its number on the same line. */
	static final int LABEL_GAP = 8;
	/** Space between the two lines of a box. */
	static final int LINE_GAP = 3;

	static final Color FILL = new Color(38, 32, 25, 225);
	static final Color EDGE = new Color(122, 104, 76);
	static final Color EDGE_DARK = new Color(20, 16, 12);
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

	private static final class Box
	{
		final String label, value, detail;
		final Color color;

		Box(String label, String value, Color color, String detail)
		{
			this.label = label;
			this.value = value;
			this.color = color;
			this.detail = detail == null ? "" : detail;
		}
	}

	/** Pixels a string really covers above and below its baseline (font ascent includes empty space). */
	private static int[] ink(Graphics2D g, Font f)
	{
		Rectangle2D b = f.createGlyphVector(g.getFontRenderContext(), "Bg#9%y|").getVisualBounds();
		int above = (int) Math.ceil(-b.getY()), below = (int) Math.ceil(b.getY() + b.getHeight());
		return new int[]{above, Math.max(0, below)};
	}

	/** Draws the four boxes; static so a test can render it to an image. */
	static Dimension draw(Graphics2D g, View v, Size z)
	{
		Box[] boxes = {
			new Box("", v.active ? "Boss " + v.number : "#" + v.attempt + " over", LABEL,
				v.active ? v.title + (v.closing ? " - loot up!" : "") : v.endReason),
			new Box("Total", Money.gp(v.total), YELLOW, "GP " + Money.gp(v.gp) + (v.outside > 0 ? " · out " + Money.gp(v.outside) : "")),
			new Box(v.lootIsLast ? "Last loot" : "Loot", Money.gp(v.loot), GREEN, (v.luck.isEmpty() ? "" : "Luck " + v.luck + " · ") + v.bossesDone + "/" + v.bossCount),
			new Box("Supplies", Money.gp(Math.max(0, v.supplies)), RED, v.openFlags > 0 ? v.openFlags + " flag" + (v.openFlags == 1 ? "" : "s") : v.elapsed),
		};

		Font lf = z.labelFont(), vf = z.valueFont(), df = z.detailFont();
		FontMetrics lm = g.getFontMetrics(lf), vm = g.getFontMetrics(vf), dm = g.getFontMetrics(df);
		int inset = BORDER + z.padX();

		// One width for all four boxes: the widest content (+1 for the shadow), kept between the size's min and max.
		int w = z.minWidth();
		for (Box b : boxes)
		{
			int line1 = b.label.isEmpty() ? vm.stringWidth(b.value) : lm.stringWidth(b.label) + LABEL_GAP + vm.stringWidth(b.value);
			w = Math.max(w, 2 * inset + 1 + Math.max(line1, dm.stringWidth(b.detail)));
		}
		w = Math.min(w, z.maxWidth());

		int[] li = ink(g, lf), vi = ink(g, vf), di = ink(g, df);
		int top = Math.max(li[0], vi[0]), drop = Math.max(li[1], vi[1]) + 1;
		int base1 = BORDER + z.padY() + top;
		int base2 = base1 + drop + LINE_GAP + di[0];
		int h = base2 + di[1] + 1 + z.padY() + BORDER;

		int gap = z.gap();
		for (int i = 0; i < boxes.length; i++)
		{
			box(g, boxes[i], (i % 2) * (w + gap), (i / 2) * (h + gap), w, h, inset, base1, base2, lf, vf, df);
		}
		return new Dimension(2 * w + gap, 2 * h + gap);
	}

	private static void box(Graphics2D g, Box b, int x, int y, int w, int h, int inset, int base1, int base2, Font lf, Font vf, Font df)
	{
		g.setColor(FILL);
		g.fillRect(x, y, w, h);
		g.setColor(EDGE_DARK);
		g.drawRect(x, y, w - 1, h - 1);
		g.setColor(EDGE);
		g.drawRect(x + 1, y + 1, w - 3, h - 3);

		int left = x + inset, right = x + w - inset;
		g.setFont(vf);
		FontMetrics vm = g.getFontMetrics();
		String value = fit(vm, b.value, right - left);
		if (b.label.isEmpty())
		{
			shadow(g, value, left, y + base1, b.color);
		}
		else
		{
			int vx = right - 1 - vm.stringWidth(value);
			shadow(g, value, vx, y + base1, b.color);
			g.setFont(lf);
			// The label gets whatever room the number leaves, minus the gap between them.
			String label = fit(g.getFontMetrics(), b.label, vx - LABEL_GAP - left);
			if (!label.isEmpty())
			{
				shadow(g, label, left, y + base1, LABEL);
			}
		}
		if (!b.detail.isEmpty())
		{
			g.setFont(df);
			shadow(g, fit(g.getFontMetrics(), b.detail, right - left), left, y + base2, MUTED);
		}
	}

	/** The string, shortened with "…" so its drawn width (shadow included) fits. */
	static String fit(FontMetrics fm, String s, int width)
	{
		width -= 1; // the shadow sits one pixel to the right
		if (fm.stringWidth(s) <= width)
		{
			return s;
		}
		while (!s.isEmpty() && fm.stringWidth(s.trim() + "…") > width)
		{
			s = s.substring(0, s.length() - 1);
		}
		return s.isEmpty() ? "" : s.trim() + "…";
	}

	private static void shadow(Graphics2D g, String s, int x, int y, Color c)
	{
		g.setColor(Color.BLACK);
		g.drawString(s, x + 1, y + 1);
		g.setColor(c);
		g.drawString(s, x, y);
	}
}
