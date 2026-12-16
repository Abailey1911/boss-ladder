package com.bossladder;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import net.runelite.client.ui.ColorScheme;
import net.runelite.client.ui.FontManager;
import net.runelite.client.ui.PluginPanel;

/** Side panel: start/end, the current boss and money, flags, splits, the log and past attempts. */
class LadderPanel extends PluginPanel
{
	private static final Color GOLD = new Color(0xE0B84A);
	private static final Color GREEN = new Color(80, 200, 90);
	private static final Color RED = new Color(230, 80, 70);

	private final BossLadderPlugin plugin;
	private final JPanel body = new JPanel();
	private final JButton start = new JButton("Start attempt");
	private final JButton end = new JButton("End attempt");
	private boolean flagsOpen;
	private View last = new View();

	LadderPanel(BossLadderPlugin plugin)
	{
		this.plugin = plugin;
		setLayout(new BorderLayout());
		setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));

		JPanel top = new JPanel(new GridLayout(1, 2, 6, 0));
		top.add(start);
		top.add(end);
		start.addActionListener(e -> plugin.startAttempt());
		end.addActionListener(e ->
		{
			if (JOptionPane.showConfirmDialog(this, "End this attempt? It can't be resumed.", "Boss Ladder", JOptionPane.YES_NO_OPTION) == JOptionPane.YES_OPTION)
			{
				plugin.endAttempt();
			}
		});
		add(top, BorderLayout.NORTH);

		body.setLayout(new BoxLayout(body, BoxLayout.Y_AXIS));
		add(body, BorderLayout.CENTER);
		update(new View());
	}

	void update(View v)
	{
		last = v;
		start.setEnabled(v.loggedIn && !v.active);
		start.setText(v.loggedIn && !v.active ? "Start #" + v.nextAttempt : "Start attempt");
		end.setEnabled(v.active);
		body.removeAll();
		body.add(Box.createVerticalStrut(8));
		if (!v.hint.isEmpty() && !v.active)
		{
			body.add(text("<html>" + esc(v.hint) + "</html>", new Color(240, 160, 60)));
			body.add(Box.createVerticalStrut(6));
		}
		if (!v.loggedIn)
		{
			body.add(text("Log in to start or see your attempts.", Color.LIGHT_GRAY));
		}
		else if (!v.hasAttempt)
		{
			body.add(text("<html>No attempt yet. Bank everything, open your bank and press <b>Start attempt</b>. The bank you start with is set aside; anything taken out of it is counted against the GP the bosses give.</html>", Color.LIGHT_GRAY));
		}
		else
		{
			body.add(heading("Attempt #" + v.attempt + (v.active ? "" : " (over)")));
			if (!v.active && v.endReason != null)
			{
				body.add(text(v.endReason, RED));
				body.add(text("<html>Press <b>Start #" + v.nextAttempt + "</b> to go again (open your bank once first if you haven't this login).</html>", Color.LIGHT_GRAY));
			}
			if (v.active)
			{
				body.add(text("<html><b>Boss " + v.number + "</b> " + v.title + (v.combat > 0 ? " (lvl " + v.combat + ")" : "") + "</html>", Color.WHITE));
				if (!v.kills.isEmpty())
				{
					body.add(text("Kills: " + v.kills, Color.LIGHT_GRAY));
				}
				if (!v.next.isEmpty())
				{
					body.add(text("Next: " + v.next, Color.GRAY));
				}
			}
			body.add(text(v.bossesDone + "/" + v.bossCount + " bosses · " + v.elapsedMin, Color.LIGHT_GRAY));
			body.add(Box.createVerticalStrut(6));
			body.add(row("Current total", Money.gp(v.total), GOLD));
			body.add(row("GP from bosses", Money.gp(v.gp), v.gp < 0 ? RED : Color.WHITE));
			body.add(row(v.lootIsLast ? "Last boss loot" : "This boss loot", Money.gp(v.loot), GREEN));
			body.add(row("Supplies this boss", Money.gp(v.supplies), RED));
			if (!v.luck.isEmpty())
			{
				JPanel l = row("Luck", v.luck, v.luckLoot >= v.luckExpected ? GREEN : RED);
				l.setToolTipText("Loot " + Money.gp(v.luckLoot) + " vs " + Money.gp(v.luckExpected) + " expected from OSRS Wiki drop rates (bosses with a drop table)");
				body.add(l);
			}
			if (v.outside > 0)
			{
				body.add(row("Outside items", Money.gp(v.outside), RED));
			}
			if (v.active)
			{
				JButton skip = new JButton("Skip boss (logged)");
				skip.addActionListener(e ->
				{
					if (JOptionPane.showConfirmDialog(this, "Skip boss " + v.number + " " + v.title + "? The skip is logged and flagged.", "Boss Ladder", JOptionPane.YES_NO_OPTION) == JOptionPane.YES_OPTION)
					{
						plugin.skipBoss();
					}
				});
				body.add(left(skip));
			}

			if (!v.splits.isEmpty())
			{
				body.add(heading("Splits" + (v.pb.isEmpty() ? "" : " · " + v.pb)));
				for (View.Split s : v.splits)
				{
					String delta = s.delta == null ? "" : " <font color='" + (s.ahead ? "#50c85a" : "#e65046") + "'>" + s.delta + "</font>";
					body.add(text("<html>" + s.number + " " + esc(s.title) + ": " + s.time + delta + "<br><font color='#999999'>loot " + Money.gp(s.loot)
						+ ", supplies " + Money.gp(s.supplies) + (s.luck.isEmpty() ? "" : ", luck " + s.luck) + "</font></html>", Color.WHITE));
				}
			}

			if (!v.recent.isEmpty())
			{
				body.add(heading("Log"));
				int n = 0;
				for (String r : v.recent)
				{
					if (n++ >= 15)
					{
						break;
					}
					body.add(text("<html>" + esc(r) + "</html>", Color.LIGHT_GRAY));
				}
			}
			JPanel tools = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 4));
			tools.setAlignmentX(Component.LEFT_ALIGNMENT);
			JButton verify = new JButton("Check log");
			verify.setToolTipText("Checks no line of this attempt's log was changed or removed");
			verify.addActionListener(e -> plugin.verifyLog());
			JButton folder = new JButton("Screenshots");
			folder.addActionListener(e -> plugin.openFolder());
			tools.add(verify);
			tools.add(Box.createHorizontalStrut(6));
			tools.add(folder);
			body.add(tools);
		}

		if (!v.history.isEmpty())
		{
			body.add(heading("Past attempts"));
			for (View.Past p : v.history)
			{
				body.add(text("<html>" + esc(p.line) + "</html>", Color.LIGHT_GRAY));
			}
		}
		if (v.loggedIn && (v.hasAttempt || !v.history.isEmpty()))
		{
			JButton reset = new JButton("Reset all attempts");
			reset.setToolTipText("Start over from attempt #1. Old attempts and screenshots are moved aside, not deleted.");
			reset.addActionListener(e ->
			{
				String msg = (v.active ? "This ends attempt #" + v.attempt + " and clears" : "This clears") + " every attempt, so the next one is #1."
					+ "\nThe old attempts, logs and screenshots are moved to a backup folder, not deleted.";
				if (JOptionPane.showConfirmDialog(this, msg, "Reset all attempts?", JOptionPane.OK_CANCEL_OPTION, JOptionPane.WARNING_MESSAGE) == JOptionPane.OK_OPTION)
				{
					plugin.resetAll();
				}
			});
			body.add(Box.createVerticalStrut(10));
			body.add(left(reset));
		}
		if (v.hasAttempt && !v.flags.isEmpty())
		{
			JButton toggle = new JButton((flagsOpen ? "▾ " : "▸ ") + "Flags: " + v.openFlags + " open, " + (v.flags.size() - v.openFlags) + " approved");
			toggle.setHorizontalAlignment(JButton.LEFT);
			toggle.setForeground(v.openFlags > 0 ? new Color(240, 160, 60) : Color.LIGHT_GRAY);
			toggle.addActionListener(e ->
			{
				flagsOpen = !flagsOpen;
				update(last);
			});
			JPanel tp = new JPanel(new BorderLayout());
			tp.setAlignmentX(Component.LEFT_ALIGNMENT);
			tp.setBorder(BorderFactory.createEmptyBorder(10, 0, 4, 0));
			tp.add(toggle, BorderLayout.CENTER);
			body.add(tp);
			if (flagsOpen)
			{
				for (View.FlagRow f : v.flags)
				{
					JPanel p = new JPanel(new BorderLayout(4, 0));
					p.setAlignmentX(Component.LEFT_ALIGNMENT);
					p.add(text("<html>" + esc(f.text) + "</html>", f.approved ? Color.GRAY : new Color(240, 160, 60)), BorderLayout.CENTER);
					if (!f.approved && v.active)
					{
						JButton ok = new JButton("OK");
						ok.setToolTipText("Approve: it was allowed (the approval is logged)");
						ok.addActionListener(e -> plugin.approveFlag(f.index));
						p.add(ok, BorderLayout.EAST);
					}
					body.add(p);
				}
			}
		}
		body.revalidate();
		body.repaint();
	}

	private static JLabel heading(String s)
	{
		JLabel l = new JLabel(s);
		l.setFont(FontManager.getRunescapeBoldFont());
		l.setForeground(GOLD);
		l.setBorder(BorderFactory.createEmptyBorder(10, 0, 4, 0));
		l.setAlignmentX(Component.LEFT_ALIGNMENT);
		return l;
	}

	private static JLabel text(String s, Color c)
	{
		JLabel l = new JLabel(s);
		l.setFont(FontManager.getRunescapeSmallFont());
		l.setForeground(c);
		l.setAlignmentX(Component.LEFT_ALIGNMENT);
		l.setMaximumSize(new Dimension(PluginPanel.PANEL_WIDTH, Integer.MAX_VALUE));
		return l;
	}

	private static JPanel row(String label, String value, Color c)
	{
		JPanel p = new JPanel(new BorderLayout());
		p.setBackground(ColorScheme.DARKER_GRAY_COLOR);
		p.setBorder(BorderFactory.createEmptyBorder(3, 6, 3, 6));
		p.setAlignmentX(Component.LEFT_ALIGNMENT);
		p.setMaximumSize(new Dimension(PluginPanel.PANEL_WIDTH, 24));
		JLabel l = new JLabel(label);
		l.setForeground(Color.LIGHT_GRAY);
		JLabel r = new JLabel(value);
		r.setForeground(c);
		r.setFont(FontManager.getRunescapeBoldFont());
		p.add(l, BorderLayout.WEST);
		p.add(r, BorderLayout.EAST);
		return p;
	}

	private static JPanel left(Component c)
	{
		JPanel p = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 4));
		p.setAlignmentX(Component.LEFT_ALIGNMENT);
		p.add(c);
		return p;
	}

	private static String esc(String s)
	{
		return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
	}
}
