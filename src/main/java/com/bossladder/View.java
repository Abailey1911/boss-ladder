package com.bossladder;

import java.util.ArrayList;
import java.util.List;

/** A read-only snapshot of the run for the overlay and the side panel, built on the client thread. */
final class View
{
	static final class Split
	{
		String number;
		String title;
		String time;
		String delta;
		boolean ahead;
		long loot;
		long supplies;
		String luck = "";
		/** Item whose picture stands for the boss (its pet); 0 for none. */
		int icon;
		/** Loot minus supplies: what the boss was worth. */
		long net;
		/** Drops and supplies item by item (biggest first), and what the items don't explain (GE trades, prices). */
		List<Item> drops = new ArrayList<>();
		List<Item> used = new ArrayList<>();
		long other;
	}

	static final class Item
	{
		int id;
		String name;
		long qty;
		long value;
		String rate = "";
		boolean spoon;
		/** In the run's bank: how many can be sold back to the starting bank, and for how much in all. */
		long sellQty;
		long sellGp;
		/** Which boss on a shared rung dropped it (the Dagannoth Kings); "" when there's only one. */
		String from = "";
	}

	static final class FlagRow
	{
		int index;
		String text;
		boolean approved;
	}

	static final class Past
	{
		int number;
		String line;
	}

	boolean loggedIn;
	boolean hasAttempt;
	boolean active;
	int attempt;
	String endReason;
	String number = "";
	String title = "";
	int combat;
	String kills = "";
	/** Owed to the starting bank for things taken out, and how much of it the run's banked coins can pay now. */
	long owed;
	long canPay;
	/** A shared rung (the Dagannoth Kings): each boss on its own line, all up at once. */
	List<BossLine> bossLines = new ArrayList<>();

	static final class BossLine
	{
		String name;
		String kills;
		boolean done;
	}
	String next = "";
	int bossesDone;
	/** The bosses still to go, in order, one per line (hover text for the bosses count). */
	String toGo;
	/** The run's own things in the bank and potion storage (quantity in doses, named "... doses"), and what they're worth. */
	List<Item> banked = new ArrayList<>();
	long bankedValue;
	int bossCount;
	/** Run time with seconds, for the overlay; left out of the panel's change check so it doesn't redraw every tick. */
	transient String elapsed = "";
	/** Run time to the minute, for the panel. */
	String elapsedMin = "";
	int nextAttempt = 1;
	/** Why the last button press didn't work, shown under the buttons. */
	String hint = "";
	/** Before an attempt: what still has to be deposited or collected. Empty when ready to start. */
	List<String> ready = new ArrayList<>();
	/** GE slots in use before an attempt ("120 x Monkfish buy, ..."), and whether the player agreed to leave them up. */
	String geOffers = "";
	boolean geAck;
	long total;
	long loot;
	boolean lootIsLast;
	long supplies;
	long gp;
	long outside;
	int openFlags;
	boolean closing;
	List<FlagRow> flags = new ArrayList<>();
	List<Split> splits = new ArrayList<>();
	List<String> recent = new ArrayList<>();
	/** How many lines the log has in all (recent holds only the newest the panel shows). */
	int recentTotal;
	List<Past> history = new ArrayList<>();
	String pb = "";
	/** Luck over finished bosses: loot vs what the wiki drop tables expect. Empty until one counts. */
	String luck = "";
	long luckLoot;
	long luckExpected;
}
