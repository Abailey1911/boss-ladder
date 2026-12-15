package com.bossladder;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import javax.inject.Inject;
import net.runelite.client.ui.FontManager;
import net.runelite.client.ui.overlay.Overlay;
import net.runelite.client.ui.overlay.OverlayPosition;

/** Four boxes: boss number, current total, loot and supplies. Drawn from the plugin's last snapshot. */
class LadderOverlay extends Overlay
{
	private static final int W = 190, H = 54, GAP = 6;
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
		g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
		g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
		Font big = FontManager.getRunescapeBoldFont().deriveFont(28f);
		Font small = FontManager.getRunescapeSmallFont().deriveFont(16f);

		String boss = v.active ? "Boss " + v.number : "Attempt #" + v.attempt;
		String bossSub = v.active ? v.title + (v.closing ? " - loot up!" : "") : (v.endReason == null ? "" : v.endReason);
		box(g, 0, 0, "", boss, LABEL, bossSub, big, small);
		box(g, W + GAP, 0, "Current total", Money.gp(v.total), YELLOW, "GP " + Money.gp(v.gp) + (v.outside > 0 ? " · outside " + Money.gp(v.outside) : ""), big, small);
		box(g, 0, H + GAP, v.lootIsLast ? "Last loot" : "Loot", Money.gp(v.loot), GREEN, (v.luck.isEmpty() ? "Attempt #" + v.attempt : "Luck " + v.luck) + " · " + v.bossesDone + "/" + v.bossCount, big, small);
		box(g, W + GAP, H + GAP, "Cost of supplies", Money.gp(Math.max(0, v.supplies)), RED, v.openFlags > 0 ? v.openFlags + " flag" + (v.openFlags == 1 ? "" : "s") : v.elapsed, big, small);
		return new Dimension(2 * W + GAP, 2 * H + GAP);
	}

	private static void box(Graphics2D g, int x, int y, String label, String value, Color valueColor, String sub, Font big, Font small)
	{
		g.setColor(FILL);
		g.fillRoundRect(x, y, W, H, 8, 8);
		g.setStroke(new BasicStroke(3f));
		g.setColor(EDGE_DARK);
		g.drawRoundRect(x + 1, y + 1, W - 2, H - 2, 8, 8);
		g.setStroke(new BasicStroke(1.5f));
		g.setColor(EDGE);
		g.drawRoundRect(x + 3, y + 3, W - 6, H - 6, 6, 6);

		int tx = x + 10;
		if (!label.isEmpty())
		{
			g.setFont(small);
			shadow(g, label, tx, y + 18, LABEL);
		}
		g.setFont(big);
		FontMetrics fm = g.getFontMetrics();
		String val = value;
		int vx = label.isEmpty() ? tx : x + W - 10 - fm.stringWidth(val);
		shadow(g, val, vx, y + (label.isEmpty() ? 28 : 34), valueColor);
		if (sub != null && !sub.isEmpty())
		{
			g.setFont(small);
			FontMetrics sm = g.getFontMetrics();
			String s = sub;
			while (s.length() > 3 && sm.stringWidth(s) > W - 20)
			{
				s = s.substring(0, s.length() - 2);
			}
			if (!s.equals(sub))
			{
				s = s + "…";
			}
			shadow(g, s, tx, y + H - 8, MUTED);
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
