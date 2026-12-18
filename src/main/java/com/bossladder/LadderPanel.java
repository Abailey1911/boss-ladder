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
import javax.swing.JCheckBox;
import javax.swing.JLabel;
import javax.swing.JMenuItem;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.Scrollable;
import java.awt.Rectangle;
import javax.swing.SwingUtilities;
import java.awt.Cursor;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;
import net.runelite.client.game.ItemManager;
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
	/** Turns the on-screen boxes on and off: the same setting as "Show the run boxes". */
	private final JButton overlay = new JButton("Hide overlay");
	private final ItemManager itemManager;
	/** The Log & flags section: open or not, which tab, and how far the log is scrolled. */
	private boolean bottomOpen;
	private boolean flagsTab;
	private int logScroll;
	/** The run's items in the bank: open or not. */
	private boolean bankOpen;
	/** Boss rows opened to show their breakdown, by number ("#4"). */
	private final Set<String> openBosses = new HashSet<>();
	private View last = new View();
	/**
	 * The slow parts of the panel (boss rows, flags, the log, past attempts), kept between updates and
	 * built again only when what they show changed. Rebuilding them all on every update (eating changes
	 * the supplies line) froze the client's Swing thread for ~90 ms with a full log: the game stuttered.
	 */
	private final Map<String, Object[]> parts = new HashMap<>();
	/** The log shows this many of the newest lines; the full log stays in the attempt's file. */
	static final int LOG_SHOWN = 100;
	private static final int BANK_COLUMNS = 5;

	LadderPanel(BossLadderPlugin plugin, ItemManager itemManager)
	{
		this.plugin = plugin;
		this.itemManager = itemManager;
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
		overlay.setToolTipText("Show or hide the run's boxes on the game screen");
		overlay.addActionListener(e -> plugin.toggleOverlay());
		JPanel buttons = new JPanel(new BorderLayout(0, 6));
		buttons.add(top, BorderLayout.NORTH);
		buttons.add(overlay, BorderLayout.SOUTH);
		add(buttons, BorderLayout.NORTH);

		body.setLayout(new BoxLayout(body, BoxLayout.Y_AXIS));
		add(body, BorderLayout.CENTER);
		update(new View());
	}

	@Override
	public void onActivate()
	{
		if (plugin != null)
		{
			plugin.panelShown(true);
		}
	}

	@Override
	public void onDeactivate()
	{
		if (plugin != null)
		{
			plugin.panelShown(false);
		}
	}

	void overlayShown(boolean shown)
	{
		overlay.setText(shown ? "Hide overlay" : "Show overlay");
	}

	void update(View v)
	{
		last = v;
		start.setEnabled(v.loggedIn && !v.active);
		start.setText(v.loggedIn && !v.active ? "Start #" + v.nextAttempt : "Start attempt");
		end.setEnabled(v.active);
		body.removeAll();
		body.add(Box.createVerticalStrut(8));
		if (v.loggedIn && !v.active && !v.ready.isEmpty())
		{
			StringBuilder sb = new StringBuilder("<html><b>Before you start:</b>");
			for (String r : v.ready)
			{
				sb.append("<br>• ").append(esc(r));
			}
			sb.append("<br><font color='#999999'>Everything you own goes in the bank first: it's set aside, and anything taken back out counts against boss GP.</font></html>");
			body.add(text(sb.toString(), new Color(240, 160, 60)));
			body.add(Box.createVerticalStrut(6));
		}
		if (v.loggedIn && !v.active && !v.geOffers.isEmpty())
		{
			JCheckBox ack = new JCheckBox("<html>Leave my GE offers up (" + esc(v.geOffers) + "). I won't use them in the run: "
				+ "what they make is set aside with my starting bank when I collect it.</html>", v.geAck);
			ack.setFont(FontManager.getRunescapeSmallFont());
			ack.setAlignmentX(Component.LEFT_ALIGNMENT);
			ack.setMaximumSize(new Dimension(PluginPanel.PANEL_WIDTH, Integer.MAX_VALUE));
			ack.addActionListener(e -> plugin.setGeAck(ack.isSelected()));
			body.add(ack);
			body.add(Box.createVerticalStrut(6));
		}
		else if (!v.hint.isEmpty() && !v.active)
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
				if (v.bossLines.size() > 1)
				{
					// all of them are up at once, kill them in any order
					body.add(text("<html><b>Bosses " + v.number + "</b>" + (v.combat > 0 ? " (lvl " + v.combat + ")" : "") + " · any order</html>", Color.WHITE));
					for (View.BossLine b : v.bossLines)
					{
						body.add(text("<html>&nbsp;&nbsp;" + (b.done ? "<font color='#50c85a'>" : "") + esc(b.name) + " " + b.kills
							+ (b.done ? " done</font>" : "") + "</html>", b.done ? GREEN : Color.WHITE));
					}
				}
				else
				{
					body.add(text("<html><b>Boss " + v.number + "</b> " + v.title + (v.combat > 0 ? " (lvl " + v.combat + ")" : "") + "</html>", Color.WHITE));
				}
				if (!v.kills.isEmpty() && v.bossLines.size() <= 1)
				{
					body.add(text("Kills: " + v.kills, Color.LIGHT_GRAY));
				}
				if (!v.next.isEmpty())
				{
					body.add(text("Next: " + v.next, Color.GRAY));
				}
			}
			JLabel count = text(v.bossesDone + "/" + v.bossCount + " bosses · " + v.elapsedMin, Color.LIGHT_GRAY);
			if (v.toGo != null && !v.toGo.isEmpty())
			{
				// hover for the bosses still to go, in order
				count.setToolTipText("<html><b>Still to go</b><br>" + v.toGo.replace("&", "&amp;").replace("<", "&lt;").replace("\n", "<br>") + "</html>");
			}
			body.add(count);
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
			if (v.active && v.owed > 0)
			{
				// the run's coins in the bank cover it, or the player has to deposit the rest
				boolean covered = v.canPay >= v.owed;
				JPanel owe = row(covered ? "Set aside for your bank" : "Owed to your bank", Money.exact(v.owed), covered ? Color.LIGHT_GRAY : RED);
				owe.setToolTipText("For what you took from your starting bank. It comes out of the run's coins in the bank when you start the next boss; putting the items back before then clears it.");
				body.add(owe);
				if (!covered)
				{
					body.add(text("Deposit " + Money.exact(v.owed - v.canPay) + (v.canPay > 0 ? " more" : "") + " coins to cover it", new Color(240, 160, 60)));
				}
			}
			if (!v.banked.isEmpty())
			{
				// the run's own supplies and gp sitting in the bank: free to take out or sell
				body.add(toggle("Run's bank · " + v.banked.size() + " item" + (v.banked.size() == 1 ? "" : "s") + " · " + Money.gp(v.bankedValue), bankOpen, Color.LIGHT_GRAY, () -> bankOpen = !bankOpen));
				if (bankOpen)
				{
					StringBuilder bk = new StringBuilder();
					for (View.Item it : v.banked)
					{
						bk.append(it.id).append(it.name).append('x').append(it.qty).append('=').append(it.value).append('s').append(it.sellQty).append('=').append(it.sellGp).append('\n');
					}
					body.add(part("banked", bk.toString(), () -> banked(v)));
				}
				body.add(Box.createVerticalStrut(4));
			}
			if (v.active)
			{
				JButton skip = new JButton("Skip boss (logged)");
				skip.addActionListener(e ->
				{
					if (JOptionPane.showConfirmDialog(skip, "Skip boss " + v.number + " " + v.title + "? The skip is logged and flagged.", "Boss Ladder", JOptionPane.YES_NO_OPTION) == JOptionPane.YES_OPTION)
					{
						plugin.skipBoss();
					}
				});
				body.add(left(skip));
			}

			if (!v.splits.isEmpty())
			{
				body.add(part("splits", splitsKey(v), () -> splits(v)));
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
			StringBuilder hk = new StringBuilder();
			for (View.Past p : v.history)
			{
				hk.append(p.line).append('\n');
			}
			body.add(part("history", hk.toString(), () ->
			{
				JPanel h = column();
				h.add(heading("Past attempts"));
				for (View.Past p : v.history)
				{
					h.add(text("<html>" + esc(p.line) + "</html>", Color.LIGHT_GRAY));
				}
				return h;
			}));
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
		if (v.hasAttempt && (!v.recent.isEmpty() || !v.flags.isEmpty()))
		{
			body.add(toggle("Log & flags" + (v.openFlags > 0 ? " · " + v.openFlags + " flag" + (v.openFlags == 1 ? "" : "s") + " to check" : ""), bottomOpen,
				v.openFlags > 0 ? new Color(240, 160, 60) : Color.LIGHT_GRAY, () -> bottomOpen = !bottomOpen));
			if (bottomOpen)
			{
				JPanel tabs = new JPanel(new GridLayout(1, 2, 4, 0));
				tabs.setAlignmentX(Component.LEFT_ALIGNMENT);
				tabs.setMaximumSize(new Dimension(PluginPanel.PANEL_WIDTH, 30));
				tabs.add(tab("Log (" + Math.max(v.recentTotal, v.recent.size()) + ")", !flagsTab, () -> flagsTab = false));
				tabs.add(tab("Flags (" + v.openFlags + "/" + v.flags.size() + ")", flagsTab, () -> flagsTab = true));
				body.add(tabs);
				body.add(Box.createVerticalStrut(4));
				if (flagsTab)
				{
					StringBuilder fk = new StringBuilder(v.active ? "a" : "-");
					for (View.FlagRow f : v.flags)
					{
						fk.append(f.index).append(f.approved).append(f.text).append('\n');
					}
					body.add(part("flags", fk.toString(), () -> flags(v)));
				}
				else
				{
					body.add(log(v));
				}
			}
		}
		body.revalidate();
		body.repaint();
	}

	/** Reuses the part built for this key, or builds it again (and keeps it) if what it shows changed. */
	private Component part(String name, String key, Supplier<Component> build)
	{
		Object[] had = parts.get(name);
		if (had != null && had[0].equals(key))
		{
			return (Component) had[1];
		}
		Component c = build.get();
		parts.put(name, new Object[]{key, c});
		return c;
	}

	private static JPanel column()
	{
		JPanel p = new JPanel();
		p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
		p.setAlignmentX(Component.LEFT_ALIGNMENT);
		return p;
	}

	/** Everything the boss rows and any open breakdown show, so they're only rebuilt when that changes. */
	private String splitsKey(View v)
	{
		StringBuilder k = new StringBuilder(v.pb).append('\n');
		for (View.Split sp : v.splits)
		{
			k.append(sp.number).append('|').append(sp.title).append('|').append(sp.time).append('|').append(sp.delta).append('|').append(sp.ahead)
				.append('|').append(sp.luck).append('|').append(sp.net).append('|').append(sp.icon);
			if (openBosses.contains(sp.number))
			{
				k.append("|open|").append(sp.loot).append('|').append(sp.supplies).append('|').append(sp.other);
				for (View.Item it : sp.drops)
				{
					k.append(';').append(it.id).append('x').append(it.qty).append('=').append(it.value).append(it.rate).append(it.spoon).append(it.from);
				}
				for (View.Item it : sp.used)
				{
					k.append(';').append(it.id).append('x').append(it.qty).append('=').append(it.value);
				}
			}
			k.append('\n');
		}
		return k.toString();
	}

	private JPanel splits(View v)
	{
		JPanel c = column();
		c.add(heading("Bosses done" + (v.pb.isEmpty() ? "" : " · " + v.pb)));
		for (int i = v.splits.size() - 1; i >= 0; i--)
		{
			View.Split sp = v.splits.get(i);
			c.add(bossRow(sp));
			if (openBosses.contains(sp.number))
			{
				c.add(breakdown(sp));
			}
			c.add(Box.createVerticalStrut(2));
		}
		return c;
	}

	/** The run's items in the bank as a grid of pictures, like the bank itself; hover for the name and value. */
	private JPanel banked(View v)
	{
		JPanel g = new JPanel(new GridLayout(0, BANK_COLUMNS, 1, 1));
		g.setAlignmentX(Component.LEFT_ALIGNMENT);
		for (View.Item it : v.banked)
		{
			JLabel c = new JLabel();
			c.setOpaque(true);
			c.setBackground(ColorScheme.DARKER_GRAY_COLOR);
			c.setHorizontalAlignment(JLabel.CENTER);
			c.setPreferredSize(new Dimension(40, 36));
			c.setToolTipText(Money.exact(it.qty) + " x " + it.name + (it.value > 0 ? " (" + Money.gp(it.value) + ")" : "") + (v.active && it.sellQty > 0 ? ". Click to sell back to your bank" : ""));
			if (v.active && it.sellQty > 0)
			{
				sellable(c, it);
			}
			if (it.id > 0 && itemManager != null)
			{
				itemManager.getImage(it.id, (int) Math.min(Integer.MAX_VALUE, it.qty), it.qty > 1).addTo(c);
			}
			else
			{
				c.setFont(FontManager.getRunescapeSmallFont());
				c.setText(it.name);
			}
			g.add(c);
		}
		g.setMaximumSize(new Dimension(PluginPanel.PANEL_WIDTH, g.getPreferredSize().height));
		return g;
	}

	/** An item bought from the starting bank: outlined, and a click (either button) offers to sell it back. */
	private void sellable(JLabel c, View.Item it)
	{
		c.setBorder(BorderFactory.createLineBorder(GOLD));
		c.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
		JPopupMenu menu = new JPopupMenu();
		if (it.sellQty > 1)
		{
			menu.add(sellItem("Sell back 1 for " + Money.exact(it.sellGp / it.sellQty), it.id, 1));
		}
		menu.add(sellItem("Sell back " + (it.sellQty > 1 ? "all " + Money.exact(it.sellQty) : it.name) + " for " + Money.exact(it.sellGp), it.id, it.sellQty));
		c.addMouseListener(new MouseAdapter()
		{
			@Override
			public void mousePressed(MouseEvent e)
			{
				menu.show(c, e.getX(), e.getY());
			}
		});
	}

	private JMenuItem sellItem(String label, int id, long n)
	{
		JMenuItem m = new JMenuItem(label);
		m.addActionListener(e -> plugin.sellBack(id, n));
		return m;
	}

	private JPanel flags(View v)
	{
		JPanel c = column();
		if (v.flags.isEmpty())
		{
			c.add(text("No flags this attempt.", Color.GRAY));
		}
		for (View.FlagRow f : v.flags)
		{
			JPanel p = new JPanel(new BorderLayout(4, 0));
			p.setAlignmentX(Component.LEFT_ALIGNMENT);
			boolean canApprove = !f.approved && v.active;
			p.add(wrap(f.text, f.approved ? Color.GRAY : new Color(240, 160, 60), PluginPanel.PANEL_WIDTH - (canApprove ? 70 : 16)), BorderLayout.CENTER);
			if (canApprove)
			{
				JButton ok = new JButton("OK");
				ok.setToolTipText("Approve: it was allowed (the approval is logged)");
				ok.addActionListener(e -> plugin.approveFlag(f.index));
				p.add(ok, BorderLayout.EAST);
			}
			p.setMaximumSize(new Dimension(PluginPanel.PANEL_WIDTH, p.getPreferredSize().height));
			c.add(p);
			c.add(Box.createVerticalStrut(4));
		}
		return c;
	}

	/** The log part: its scroll pane, its list and the lines in it (newest first), kept between updates. */
	private JScrollPane logPane;
	private JPanel logLines;
	private List<String> logShown = new ArrayList<>();
	private JLabel logMore;

	/**
	 * The newest log lines in a scroll pane that keeps its place. New lines come in at the top, so they're
	 * added there and the oldest shown ones dropped; the list is only built from scratch when it changed
	 * some other way (a different attempt).
	 */
	private Component log(View v)
	{
		List<String> want = new ArrayList<>(v.recent.subList(0, Math.min(LOG_SHOWN, v.recent.size())));
		if (logPane != null && !want.equals(logShown))
		{
			int added = -1;
			for (int k = 1; k <= Math.min(20, want.size()); k++)
			{
				int keep = Math.min(logShown.size(), want.size() - k);
				if (keep > 0 && want.subList(k, k + keep).equals(logShown.subList(0, keep)))
				{
					added = k;
					break;
				}
			}
			if (added < 0)
			{
				logPane = null;
			}
			else
			{
				if (logMore != null)
				{
					logLines.remove(logMore);
				}
				for (int i = added - 1; i >= 0; i--)
				{
					logLines.add(Box.createVerticalStrut(3), 0);
					logLines.add(logLine(want.get(i)), 0);
				}
				while (logLines.getComponentCount() > 2 * want.size())
				{
					logLines.remove(logLines.getComponentCount() - 1);
				}
				addLogMore(Math.max(v.recentTotal, v.recent.size()), want.size());
				logShown = want;
				fitLog();
				logLines.revalidate();
			}
		}
		if (logPane != null)
		{
			return logPane;
		}
		logShown = want;
		JPanel lines = new LogList();
		logLines = lines;
		lines.setLayout(new BoxLayout(lines, BoxLayout.Y_AXIS));
		for (String line : want)
		{
			lines.add(logLine(line));
			lines.add(Box.createVerticalStrut(3));
		}
		addLogMore(Math.max(v.recentTotal, v.recent.size()), want.size());
		JScrollPane sp = new JScrollPane(lines, JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED, JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
		logPane = sp;
		sp.setBorder(BorderFactory.createEmptyBorder());
		sp.getVerticalScrollBar().setUnitIncrement(16);
		sp.setAlignmentX(Component.LEFT_ALIGNMENT);
		fitLog();
		// a rebuild keeps the place you scrolled to
		int keep = logScroll;
		SwingUtilities.invokeLater(() -> sp.getVerticalScrollBar().setValue(keep));
		sp.getVerticalScrollBar().addAdjustmentListener(e -> logScroll = e.getValue());
		return sp;
	}

	/** "Showing the newest 100" under the list when the log has more. */
	private void addLogMore(int total, int shown)
	{
		logMore = total > shown ? text("<html>Showing the newest " + shown + ". Every line stays in the attempt's log file.</html>", Color.GRAY) : null;
		if (logMore != null)
		{
			logLines.add(logMore);
		}
	}

	/** The log pane is as tall as its lines, up to 280 px. */
	private void fitLog()
	{
		int h = Math.min(280, logLines.getPreferredSize().height + 6);
		logPane.setPreferredSize(new Dimension(PluginPanel.PANEL_WIDTH - 16, h));
		logPane.setMaximumSize(new Dimension(PluginPanel.PANEL_WIDTH, h));
	}

	/** A boss you've done: its icon, name, time and luck, and what it was worth (loot minus supplies). */
	private JPanel bossRow(View.Split s)
	{
		JPanel row = new JPanel(new BorderLayout(6, 0));
		row.setBackground(ColorScheme.DARKER_GRAY_COLOR);
		row.setBorder(BorderFactory.createEmptyBorder(2, 4, 2, 8));
		row.setAlignmentX(Component.LEFT_ALIGNMENT);
		row.setMaximumSize(new Dimension(PluginPanel.PANEL_WIDTH, 40));

		JLabel icon = new JLabel();
		icon.setPreferredSize(new Dimension(36, 32));
		if (s.icon > 0 && itemManager != null)
		{
			itemManager.getImage(s.icon).addTo(icon);
		}
		row.add(icon, BorderLayout.WEST);

		String delta = s.delta == null ? "" : " <font color='" + (s.ahead ? "#50c85a" : "#e65046") + "'>" + s.delta + "</font>";
		JLabel name = new JLabel("<html><font color='#ffffff'>" + esc(s.number) + " " + esc(s.title) + "</font><br><font color='#999999'>"
			+ s.time + delta + (s.luck.isEmpty() ? "" : " · luck " + s.luck) + "</font></html>");
		name.setFont(FontManager.getRunescapeSmallFont());
		row.add(name, BorderLayout.CENTER);

		JLabel net = new JLabel((s.net > 0 ? "+" : "") + Money.gp(s.net));
		net.setFont(FontManager.getRunescapeBoldFont());
		net.setForeground(s.net >= 0 ? GREEN : RED);
		row.add(net, BorderLayout.EAST);

		row.setToolTipText("Click for the drops and supplies");
		row.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
		row.addMouseListener(new MouseAdapter()
		{
			@Override
			public void mouseClicked(MouseEvent e)
			{
				if (!openBosses.remove(s.number))
				{
					openBosses.add(s.number);
				}
				update(last);
			}
		});
		return row;
	}

	/** Under an opened boss row: each drop with its picture, value and drop rate, then the supplies. */
	private JPanel breakdown(View.Split s)
	{
		JPanel p = new JPanel();
		p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
		p.setBackground(ColorScheme.DARK_GRAY_COLOR);
		p.setBorder(BorderFactory.createEmptyBorder(4, 6, 6, 8));
		p.setAlignmentX(Component.LEFT_ALIGNMENT);
		p.add(text("<html><b>Loot " + Money.gp(s.loot) + "</b>" + (s.luck.isEmpty() ? "" : " · luck " + s.luck) + "</html>", GOLD));
		if (s.drops.isEmpty())
		{
			p.add(text(s.loot > 0 ? "Items weren't recorded for this boss." : "No drops.", Color.GRAY));
		}
		String group = "";
		for (View.Item it : s.drops)
		{
			if (!it.from.equals(group))
			{
				group = it.from;
				p.add(text(group, Color.WHITE));
			}
			String rate = it.rate.isEmpty() ? "" : (it.spoon ? "<font color='#f0a03c'>SPOON " + it.rate + "</font>" : it.rate);
			p.add(itemRow(it, rate, "+" + Money.gp(it.value), GREEN));
		}
		p.add(Box.createVerticalStrut(4));
		p.add(text("<html><b>Supplies " + Money.gp(s.supplies) + "</b></html>", GOLD));
		for (View.Item it : s.used)
		{
			p.add(itemRow(it, "", "-" + Money.gp(it.value), RED));
		}
		if (s.other != 0 && !s.used.isEmpty())
		{
			p.add(text("<html><body style='width:170px'>" + (s.other > 0 ? "Other costs" : "Other gains") + " (GE trades, price moves): "
				+ Money.gp(Math.abs(s.other)) + "</body></html>", Color.GRAY));
		}
		p.setMaximumSize(new Dimension(PluginPanel.PANEL_WIDTH, p.getPreferredSize().height));
		return p;
	}

	private JPanel itemRow(View.Item it, String rate, String value, Color valueColor)
	{
		JPanel row = new JPanel(new BorderLayout(4, 0));
		row.setOpaque(false);
		row.setAlignmentX(Component.LEFT_ALIGNMENT);
		JLabel icon = new JLabel();
		icon.setPreferredSize(new Dimension(36, 32));
		if (itemManager != null)
		{
			itemManager.getImage(it.id, (int) Math.min(Integer.MAX_VALUE, it.qty), it.qty > 1).addTo(icon);
		}
		row.add(icon, BorderLayout.WEST);
		JLabel name = new JLabel("<html><body style='width:100px'><font color='#ffffff'>" + (it.qty > 1 ? (it.qty >= 10_000 ? Money.gp(it.qty) : String.valueOf(it.qty)) + " x " : "") + esc(it.name) + "</font>"
			+ (rate.isEmpty() ? "" : "<br><font color='#999999'>" + rate + "</font>") + "</body></html>");
		name.setFont(FontManager.getRunescapeSmallFont());
		row.add(name, BorderLayout.CENTER);
		JLabel v = new JLabel(value);
		v.setFont(FontManager.getRunescapeSmallFont());
		v.setForeground(valueColor);
		row.add(v, BorderLayout.EAST);
		row.setMaximumSize(new Dimension(PluginPanel.PANEL_WIDTH, Math.max(34, row.getPreferredSize().height)));
		return row;
	}

	/** One of the two tabs under Log & flags. */
	private JButton tab(String label, boolean selected, Runnable pick)
	{
		JButton b = new JButton(label);
		b.setFont(selected ? FontManager.getRunescapeBoldFont() : FontManager.getRunescapeSmallFont());
		b.setForeground(selected ? Color.WHITE : Color.GRAY);
		b.addActionListener(e ->
		{
			pick.run();
			update(last);
		});
		return b;
	}

	/** One log entry: a bullet, then the text wrapping beside it so each entry reads as its own block. */
	private static JPanel logLine(String line)
	{
		JPanel p = new JPanel(new BorderLayout(4, 0));
		p.setOpaque(false);
		p.setAlignmentX(Component.LEFT_ALIGNMENT);
		JLabel dot = text("•", Color.LIGHT_GRAY);
		dot.setVerticalAlignment(JLabel.TOP);
		p.add(dot, BorderLayout.WEST);
		// the log list sits in a scroll pane with a scroll bar: about 190px for the text
		p.add(wrap(line, Color.LIGHT_GRAY, PluginPanel.PANEL_WIDTH - 50), BorderLayout.CENTER);
		return p;
	}

	/**
	 * Text that wraps at the width it's given and is always as tall as its lines. Sized up front at a
	 * likely width, so the first layout is already right; a different real width just rewraps it.
	 */
	private static JTextArea wrap(String s, Color c, int width)
	{
		JTextArea t = new JTextArea(s);
		t.setFont(FontManager.getRunescapeSmallFont());
		t.setForeground(c);
		t.setOpaque(false);
		t.setEditable(false);
		t.setFocusable(false);
		t.setLineWrap(true);
		t.setWrapStyleWord(true);
		t.setBorder(BorderFactory.createEmptyBorder());
		t.setSize(new Dimension(width, 1));
		t.setAlignmentX(Component.LEFT_ALIGNMENT);
		return t;
	}

	/** The log list: as wide as its scroll pane (so lines wrap to it), as tall as its lines. */
	private static final class LogList extends JPanel implements Scrollable
	{
		@Override
		public Dimension getPreferredScrollableViewportSize()
		{
			return getPreferredSize();
		}

		@Override
		public int getScrollableUnitIncrement(Rectangle r, int orientation, int direction)
		{
			return 16;
		}

		@Override
		public int getScrollableBlockIncrement(Rectangle r, int orientation, int direction)
		{
			return Math.max(16, r.height - 16);
		}

		@Override
		public boolean getScrollableTracksViewportWidth()
		{
			return true;
		}

		@Override
		public boolean getScrollableTracksViewportHeight()
		{
			return false;
		}
	}

	/** A one-line button that opens and closes the section under it. */
	private JPanel toggle(String label, boolean open, Color color, Runnable flip)
	{
		JButton b = new JButton((open ? "▾ " : "▸ ") + label);
		b.setHorizontalAlignment(JButton.LEFT);
		b.setForeground(color);
		b.addActionListener(e ->
		{
			flip.run();
			update(last);
		});
		JPanel p = new JPanel(new BorderLayout());
		p.setAlignmentX(Component.LEFT_ALIGNMENT);
		p.setBorder(BorderFactory.createEmptyBorder(8, 0, 2, 0));
		p.setMaximumSize(new Dimension(PluginPanel.PANEL_WIDTH, 40));
		p.add(b, BorderLayout.CENTER);
		return p;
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
