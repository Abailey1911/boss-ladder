package com.bossladder;

import java.awt.BasicStroke;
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
	private static final int W = 118, H = 32, GAP = 3;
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
		return draw(g, v);
	}

	/** Draws the four boxes; static so a test can render it to an image. */
	static Dimension draw(Graphics2D g, View v)
	{
		Font big = FontManager.getRunescapeBoldFont();
		Font small = FontManager.getRunescapeSmallFont();

		String boss = v.active ? "Boss " + v.number : "#" + v.attempt + " over";
		String bossSub = v.active ? v.title + (v.closing ? " - loot up!" : "") : (v.endReason == null ? "" : v.endReason);
		box(g, 0, 0, "", boss, LABEL, bossSub, big, small);
		box(g, W + GAP, 0, "Total", Money.gp(v.total), YELLOW, "GP " + Money.gp(v.gp) + (v.outside > 0 ? " · out " + Money.gp(v.outside) : ""), big, small);
		box(g, 0, H + GAP, v.lootIsLast ? "Last loot" : "Loot", Money.gp(v.loot), GREEN, (v.luck.isEmpty() ? "Attempt #" + v.attempt : "Luck " + v.luck) + " · " + v.bossesDone + "/" + v.bossCount, big, small);
		box(g, W + GAP, H + GAP, "Supplies", Money.gp(Math.max(0, v.supplies)), RED, v.openFlags > 0 ? v.openFlags + " flag" + (v.openFlags == 1 ? "" : "s") : v.elapsed, big, small);
		return new Dimension(2 * W + GAP, 2 * H + GAP);
	}

	private static void box(Graphics2D g, int x, int y, String label, String value, Color valueColor, String sub, Font big, Font small)
	{
		g.setColor(FILL);
		g.fillRect(x, y, W, H);
		g.setStroke(new BasicStroke(1f));
		g.setColor(EDGE_DARK);
		g.drawRect(x, y, W - 1, H - 1);
		g.setColor(EDGE);
		g.drawRect(x + 1, y + 1, W - 3, H - 3);

		int tx = x + 5;
		if (!label.isEmpty())
		{
			g.setFont(small);
			shadow(g, label, tx, y + 14, LABEL);
		}
		g.setFont(big);
		FontMetrics fm = g.getFontMetrics();
		String val = value;
		int vx = label.isEmpty() ? tx : x + W - 5 - fm.stringWidth(val);
		shadow(g, val, vx, y + 14, valueColor);
		if (sub != null && !sub.isEmpty())
		{
			g.setFont(small);
			FontMetrics sm = g.getFontMetrics();
			String s = sub;
			while (s.length() > 3 && sm.stringWidth(s) > W - 12)
			{
				s = s.substring(0, s.length() - 2);
			}
			if (!s.equals(sub))
			{
				s = s + "…";
			}
			shadow(g, s, tx, y + H - 5, MUTED);
		}
	}

	private static void shadow(Graphics2D g, String s, int x, int y, Color c)
	{
		g.setColor(Color.BLACK);
		g.drawString(s, x + 1, y + 1);
		g.setColor(c);
		g.drawString(s, x, y);
	}
}
