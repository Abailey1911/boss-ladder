package com.bossladder;

import com.google.gson.Gson;
import com.google.inject.Provides;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.imageio.ImageIO;
import javax.inject.Inject;
import javax.swing.ImageIcon;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JScrollPane;
import javax.swing.SwingUtilities;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import net.runelite.api.ChatMessageType;
import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.GrandExchangeOffer;
import net.runelite.api.GrandExchangeOfferState;
import net.runelite.api.Item;
import net.runelite.api.ItemContainer;
import net.runelite.api.MenuAction;
import net.runelite.api.NPC;
import net.runelite.api.Player;
import net.runelite.api.Tile;
import net.runelite.api.TileItem;
import net.runelite.api.WorldType;
import net.runelite.api.WorldView;
import net.runelite.api.coords.LocalPoint;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.events.ActorDeath;
import net.runelite.api.events.ChatMessage;
import net.runelite.api.events.GameStateChanged;
import net.runelite.api.events.GameTick;
import net.runelite.api.events.GrandExchangeOfferChanged;
import net.runelite.api.events.InteractingChanged;
import net.runelite.api.events.ItemContainerChanged;
import net.runelite.api.events.MenuOptionClicked;
import net.runelite.api.events.WidgetClosed;
import net.runelite.api.events.WidgetLoaded;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.gameval.InventoryID;
import net.runelite.api.gameval.ItemID;
import net.runelite.api.gameval.VarbitID;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.chat.ChatMessageManager;
import net.runelite.client.chat.QueuedMessage;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.events.ConfigChanged;
import net.runelite.client.events.ProfileChanged;
import net.runelite.client.events.ServerNpcLoot;
import net.runelite.client.game.ItemManager;
import net.runelite.http.api.item.ItemPrice;
import net.runelite.client.game.ItemStack;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginDescriptor;
import net.runelite.client.plugins.loottracker.LootReceived;
import net.runelite.client.ui.ClientToolbar;
import net.runelite.client.ui.DrawManager;
import net.runelite.client.ui.NavigationButton;
import net.runelite.client.ui.overlay.OverlayManager;
import net.runelite.client.util.Filepath;
import net.runelite.client.util.ImageUtil;
import net.runelite.client.util.Text;
import net.runelite.http.api.loottracker.LootRecordType;
import okhttp3.OkHttpClient;

@Slf4j
@PluginDescriptor(
	name = "Boss Ladder",
	internalName = "boss-ladder",
	// saves from before the Hub's Filepath rule lived in .runelite/boss-ladder; RuneLite moves them over
	legacyDataDirectory = "boss-ladder",
	description = "From-scratch bossing ladder: every boss in combat-level order, geared only by what they drop. Tracks attempts, loot, buys and supplies, with screenshot proof",
	tags = {"boss", "ladder", "scratch", "challenge", "loot", "pvm", "attempt"}
)
public class BossLadderPlugin extends Plugin
{
	/** Ticks after a boss's last kill to pick up the loot before its supplies are totted up (~30s). */
	private static final int GRACE_TICKS = 50;
	/** Right after a login or hop the GE slots read empty until the game sends the offers: how long to not believe it. */
	private static final int GE_SETTLE_TICKS = 10;
	/** Ticks a kill-count message and a loot event for the same kill can be apart. */
	private static final int SAME_KILL_TICKS = 15;
	/** Fight Caves, Inferno, Gauntlet, Corrupted Gauntlet, Fortis Colosseum: deaths there lose nothing. */
	private static final Set<Integer> SAFE_DEATH_REGIONS = new HashSet<>(Arrays.asList(9551, 9043, 7512, 7768, 7216));
	private static final Pattern CLUE = Pattern.compile("(?:clue scroll|scroll box) \\((beginner|easy|medium|hard|elite|master)\\)", Pattern.CASE_INSENSITIVE);
	private static final Color GOLD = new Color(0xE0B84A);

	@Inject
	private Client client;
	@Inject
	private ClientThread clientThread;
	@Inject
	private BossLadderConfig config;
	@Inject
	private ItemManager itemManager;
	@Inject
	private OverlayManager overlayManager;
	@Inject
	private ConfigManager configManager;
	@Inject
	private ClientToolbar clientToolbar;
	@Inject
	private DrawManager drawManager;
	@Inject
	private ChatMessageManager chatMessageManager;
	@Inject
	private Gson gson;
	@Inject
	private OkHttpClient okHttpClient;
	@Inject
	private LadderOverlay overlay;

	private LadderPanel panel;
	private NavigationButton navButton;
	private ExecutorService io;
	private DiscordPoster poster;

	private LadderStore store;
	/** The plugin's data directory, found on the io thread at start-up (it can move legacy saves). */
	private volatile Filepath dataDir;
	private LadderStore.State state;
	private long account = -1;
	private Ladder ladder;

	private Map<Integer, Long> inv = new HashMap<>();
	private Map<Integer, Long> worn = new HashMap<>();
	private int tick;
	private int closeAtTick = -1;
	/** From this tick an empty GE slot really is empty (see GE_SETTLE_TICKS); MAX_VALUE while logged out. */
	private int geTrustTick = GE_SETTLE_TICKS;
	private int lastPkTick = -1000;
	private int lastSaveTick;
	private boolean saveDue;
	private boolean dirty;
	private final Map<String, Integer> lastKillTick = new HashMap<>();
	private Luck luck;
	private Map<String, Integer> icons = new HashMap<>();
	private final Map<Integer, Boolean> teleportItems = new HashMap<>();
	private String hint = "";
	/** The player said their GE offers can stay up through the run (set before Start). */
	private boolean geAck;
	private String lastPanelKey = "";
	private final List<Shot> shots = new ArrayList<>();

	@Getter
	private volatile View view = new View();

	private static final class Shot
	{
		int due;
		int attempt;
		String kind;
		String title;
		String text;
		int color;
		boolean post;
	}

	@Provides
	BossLadderConfig provideConfig(ConfigManager configManager)
	{
		return configManager.getConfig(BossLadderConfig.class);
	}

	@Override
	protected void startUp()
	{
		geTrustTick = tick + GE_SETTLE_TICKS;
		io = Executors.newSingleThreadExecutor();
		io.submit(() ->
		{
			try
			{
				dataDir = getPluginDirectory();
			}
			catch (IOException e)
			{
				log.warn("Boss Ladder: no data directory, attempts won't be saved", e);
			}
		});
		poster = new DiscordPoster(okHttpClient, gson);
		luck = Luck.load(gson);
		icons = Luck.icons(gson);
		overlayManager.add(overlay);
		panel = new LadderPanel(this, itemManager);
		panel.overlayShown(config.showOverlay());
		navButton = NavigationButton.builder().tooltip("Boss Ladder").icon(icon()).priority(7).panel(panel).build();
		clientToolbar.addNavigation(navButton);
		clientThread.invokeLater(() ->
		{
			if (client.getGameState() == GameState.LOGGED_IN)
			{
				readContainers();
				loadAccount();
			}
			refresh();
		});
	}

	@Override
	protected void shutDown()
	{
		saveNow();
		overlayManager.remove(overlay);
		clientToolbar.removeNavigation(navButton);
		io.shutdown();
		state = null;
		store = null;
		account = -1;
		ladder = null;
		shots.clear();
		view = new View();
	}

	// ---------------------------------------------------------------- loading and saving

	private void loadAccount()
	{
		long h = client.getAccountHash();
		if (h == -1 || h == account)
		{
			return;
		}
		saveNow();
		account = h;
		state = null;
		ladder = null;
		store = null;
		io.submit(() ->
		{
			Filepath root = dataDir;
			if (root == null)
			{
				return;
			}
			LadderStore s = new LadderStore(gson, root, h);
			LadderStore.State loaded = s.load();
			clientThread.invokeLater(() ->
			{
				if (account != h)
				{
					return;
				}
				store = s;
				state = loaded;
				Attempt a = state.current;
				ladder = a != null ? Ladder.forAttempt(a) : null;
				if (a != null && a.active())
				{
					reconcileGe();
					if (a.closingRung >= 0)
					{
						closeAtTick = tick + GRACE_TICKS;
					}
				}
				dirty = true;
				refresh();
			});
		});
	}

	private void requestSave()
	{
		saveDue = true;
	}

	private void saveNow()
	{
		if (state == null || store == null || io == null)
		{
			return;
		}
		String json = gson.toJson(state);
		LadderStore s = store;
		io.submit(() -> s.save(json));
		saveDue = false;
		lastSaveTick = tick;
	}

	private Attempt active()
	{
		Attempt a = state == null ? null : state.current;
		return a != null && a.active() && ladder != null ? a : null;
	}

	// ---------------------------------------------------------------- prices and what's owned

	private long price(Attempt a, int id)
	{
		if (id == ItemID.COINS)
		{
			return 1;
		}
		if (freeTeleport(id))
		{
			return 0;
		}
		Long f = a.prices.get(id);
		if (f != null)
		{
			return f;
		}
		long p = livePrice(id);
		if (p > 0)
		{
			a.prices.put(id, p);
		}
		return p;
	}

	private boolean freeTeleport(int id)
	{
		return config.freeTeleports() && teleportItems.computeIfAbsent(id, x -> Teleports.is(name(x)));
	}

	private long livePrice(int id)
	{
		if (freeTeleport(id))
		{
			return 0;
		}
		if (config.valueShards() && (id == ItemID.PRIF_CRYSTAL_SHARD || id == ItemID.PRIF_CRYSTAL_SHARD_CRUSHED))
		{
			// One dust turns one dose into a divine dose; a shard crushes into ten dust.
			long perDose = Math.max(0, itemManager.getItemPrice(ItemID._4DOSEDIVINECOMBAT) - itemManager.getItemPrice(ItemID._4DOSE2COMBAT)) / 4;
			return id == ItemID.PRIF_CRYSTAL_SHARD ? perDose * 10 : perDose;
		}
		return itemManager.getItemPrice(id);
	}

	private String name(int id)
	{
		return itemManager.getItemComposition(id).getName();
	}

	private Map<Integer, Long> canon(ItemContainer c)
	{
		return canon(c, null);
	}

	/**
	 * A container's items, noted and unnoted together. Bank placeholders are left out (they canonicalize
	 * to the real item, so taking the last of something would look like nothing happened); their items go
	 * in placeholders when that's given.
	 */
	private Map<Integer, Long> canon(ItemContainer c, Set<Integer> placeholders)
	{
		Map<Integer, Long> m = new HashMap<>();
		if (c == null)
		{
			return m;
		}
		for (Item it : c.getItems())
		{
			if (it.getId() <= 0 || it.getQuantity() <= 0)
			{
				continue;
			}
			if (itemManager.getItemComposition(it.getId()).getPlaceholderTemplateId() != -1)
			{
				if (placeholders != null)
				{
					placeholders.add(itemManager.canonicalize(it.getId()));
				}
				continue;
			}
			Money.add(m, itemManager.canonicalize(it.getId()), it.getQuantity());
		}
		return m;
	}

	private void readContainers()
	{
		inv = canon(client.getItemContainer(InventoryID.INV));
		worn = canon(client.getItemContainer(InventoryID.WORN));
	}

	/**
	 * What has to happen before an attempt can start: an empty inventory, nothing worn, nothing in the GE
	 * (all of it is wealth from before the run, which belongs in the starting bank) and the bank seen once.
	 */
	private List<String> notReady()
	{
		List<String> out = new ArrayList<>();
		readContainers();
		if (!worn.isEmpty())
		{
			out.add("Take off and bank your worn items: " + names(worn, false));
		}
		if (!inv.isEmpty())
		{
			// no amounts here: eating or skilling would change this line, and so the panel, every few ticks
			out.add("Bank your inventory: " + names(inv, false));
		}
		List<String> ge = geOffersText();
		if (!ge.isEmpty() && !geAck)
		{
			out.add("Collect or cancel your GE offers, or tick the box below to leave them up");
		}
		if (client.getItemContainer(InventoryID.BANK) == null)
		{
			out.add("Open your bank once (it can be closed again)");
		}
		return out;
	}

	/** "Dragon scimitar, 2 x Shark, +3 more" */
	private String names(Map<Integer, Long> items)
	{
		return names(items, true);
	}

	/** "Dragon scimitar, Shark, +3 more" without the amounts. */
	private String names(Map<Integer, Long> items, boolean amounts)
	{
		List<String> n = new ArrayList<>();
		for (Map.Entry<Integer, Long> e : items.entrySet())
		{
			if (n.size() == 3)
			{
				n.add("+" + (items.size() - 3) + " more");
				break;
			}
			n.add((amounts && e.getValue() > 1 ? e.getValue() + " x " : "") + name(e.getKey()));
		}
		return String.join(", ", n);
	}

	/** "120 x Monkfish (buy)" for each GE slot in use, or empty. */
	private List<String> geOffersText()
	{
		List<String> out = new ArrayList<>();
		GrandExchangeOffer[] offers = client.getGrandExchangeOffers();
		if (offers == null)
		{
			return out;
		}
		for (GrandExchangeOffer o : offers)
		{
			if (o != null && o.getState() != GrandExchangeOfferState.EMPTY)
			{
				out.add(o.getTotalQuantity() + " x " + name(o.getItemId()) + (isBuy(o.getState()) ? " buy" : " sell"));
			}
		}
		return out;
	}

	/** Coins and items sitting in GE offers, not yet collected. */
	private Map<Integer, Long> geItems(Attempt a)
	{
		Map<Integer, Long> m = new HashMap<>();
		GrandExchangeOffer[] offers = client.getGrandExchangeOffers();
		if (offers == null)
		{
			return m;
		}
		for (int slot = 0; slot < offers.length; slot++)
		{
			GrandExchangeOffer o = offers[slot];
			if (o == null || o.getState() == GrandExchangeOfferState.EMPTY)
			{
				continue;
			}
			if (a != null && a.isPreOffer(slot, o.getItemId(), false))
			{
				continue; // left up from before the run: not part of it
			}
			slotItems(o).forEach((k, v) -> Money.add(m, k, v));
		}
		return m;
	}

	/** What each GE slot holds (items and coins, offers from before the run too), and the inventory, as of last tick. */
	private Map<Integer, Map<Integer, Long>> lastGeSlots;
	private Map<Integer, Long> lastInvSeen;

	/**
	 * Collecting an offer "to bank" from the GE screen puts it in the bank while the bank is shut, and the bank can
	 * only be read while it's open: the plugin would see the offer vanish and count a loss. Whatever an emptied slot
	 * held that didn't turn up in the inventory went to the bank, so it's added to the plugin's copy of the bank
	 * (the next time the bank is open it's read again anyway).
	 */
	private void geToBank(Attempt a)
	{
		if (tick < geTrustTick)
		{
			return;
		}
		Map<Integer, Map<Integer, Long>> now = new HashMap<>();
		GrandExchangeOffer[] offers = client.getGrandExchangeOffers();
		if (offers != null)
		{
			for (int slot = 0; slot < offers.length; slot++)
			{
				GrandExchangeOffer o = offers[slot];
				if (o != null && o.getState() != GrandExchangeOfferState.EMPTY)
				{
					now.put(slot, slotItems(o));
				}
			}
		}
		if (a != null && !bankUp && lastGeSlots != null && lastInvSeen != null)
		{
			geFromBank(a, offers);
			Map<Integer, Long> left = new HashMap<>();
			for (Map.Entry<Integer, Map<Integer, Long>> e : lastGeSlots.entrySet())
			{
				if (!now.containsKey(e.getKey()))
				{
					e.getValue().forEach((k, v) -> Money.add(left, k, v));
				}
			}
			boolean moved = false;
			for (Map.Entry<Integer, Long> e : left.entrySet())
			{
				long toInv = Math.max(0, inv.getOrDefault(e.getKey(), 0L) - lastInvSeen.getOrDefault(e.getKey(), 0L));
				long toBank = e.getValue() - toInv;
				if (toBank > 0)
				{
					Money.add(a.bank, e.getKey(), toBank);
					moved = true;
				}
			}
			if (moved)
			{
				log.debug("Boss Ladder: GE offer collected to the bank");
				dirty = true;
				requestSave();
			}
		}
		lastGeSlots = now;
		lastInvSeen = inv;
	}

	/** New GE offers: {item put in, how many, how many were in the inventory before, tick to check}. */
	private final List<long[]> gePlaced = new ArrayList<>();

	/**
	 * An offer put up straight from the bank (the GE takes the coins or items from it): the bank's contents
	 * aren't sent again until it's opened, so what the inventory didn't give is taken off the bank here.
	 * Without this a buy counted the item and still had the coins. Checked a tick later, once both have updated.
	 */
	private void geFromBank(Attempt a, GrandExchangeOffer[] offers)
	{
		for (java.util.Iterator<long[]> i = gePlaced.iterator(); i.hasNext(); )
		{
			long[] p = i.next();
			if (tick < p[3])
			{
				continue;
			}
			i.remove();
			int id = (int) p[0];
			long n = fromBank(p[1], p[2], inv.getOrDefault(id, 0L), a.bank.getOrDefault(id, 0L));
			if (n > 0)
			{
				Map<Integer, Long> bank = new HashMap<>(a.bank);
				Money.add(bank, id, -n);
				a.bank = bank;
				log.debug("Boss Ladder: GE offer took {} x {} from the bank", n, id);
				dirty = true;
				requestSave();
			}
		}
		for (int slot = 0; offers != null && slot < offers.length; slot++)
		{
			GrandExchangeOffer o = offers[slot];
			if (o == null || o.getState() == GrandExchangeOfferState.EMPTY || lastGeSlots.containsKey(slot))
			{
				continue;
			}
			boolean buy = isBuy(o.getState());
			int id = buy ? ItemID.COINS : itemManager.canonicalize(o.getItemId());
			long n = buy ? (long) o.getPrice() * o.getTotalQuantity() : o.getTotalQuantity();
			gePlaced.add(new long[]{id, n, lastInvSeen.getOrDefault(id, 0L), tick + 1});
		}
	}

	/** Of what an offer needed, the part the inventory didn't give (at most what the bank has). */
	static long fromBank(long needed, long invBefore, long invAfter, long inBank)
	{
		return Math.min(inBank, Math.max(0, needed - Math.max(0, invBefore - invAfter)));
	}

	/** What one GE slot holds: bought items and unspent coins, or unsold items and coins made. */
	private Map<Integer, Long> slotItems(GrandExchangeOffer o)
	{
		Map<Integer, Long> m = new HashMap<>();
		int item = itemManager.canonicalize(o.getItemId());
		if (isBuy(o.getState()))
		{
			Money.add(m, ItemID.COINS, Math.max(0, (long) o.getPrice() * o.getTotalQuantity() - o.getSpent()));
			Money.add(m, item, o.getQuantitySold());
		}
		else
		{
			Money.add(m, item, o.getTotalQuantity() - o.getQuantitySold());
			Money.add(m, ItemID.COINS, Money.afterTax(item, o.getSpent(), o.getQuantitySold()));
		}
		return m;
	}

	private static boolean isBuy(GrandExchangeOfferState s)
	{
		return s == GrandExchangeOfferState.BUYING || s == GrandExchangeOfferState.BOUGHT || s == GrandExchangeOfferState.CANCELLED_BUY;
	}

	private boolean geBusy()
	{
		GrandExchangeOffer[] offers = client.getGrandExchangeOffers();
		if (offers != null)
		{
			for (GrandExchangeOffer o : offers)
			{
				if (o != null && o.getState() != GrandExchangeOfferState.EMPTY)
				{
					return true;
				}
			}
		}
		return false;
	}

	private Map<Integer, Long> owned(Attempt a)
	{
		return Money.sum(inv, worn, a.bank, a.lootingBag, geItems(a));
	}

	private boolean bankOpen()
	{
		return bankUp;
	}

	// ---------------------------------------------------------------- events

	@Subscribe
	public void onGameStateChanged(GameStateChanged e)
	{
		if (e.getGameState() != GameState.LOGGED_IN)
		{
			// GE slots can read empty while hopping or logging in: start comparing afresh once back in
			lastGeSlots = null;
			lastInvSeen = null;
			gePlaced.clear();
		}
		if (e.getGameState() != GameState.LOGGED_IN && e.getGameState() != GameState.LOADING)
		{
			geTrustTick = Integer.MAX_VALUE;
		}
		else if (e.getGameState() == GameState.LOGGED_IN && geTrustTick == Integer.MAX_VALUE)
		{
			geTrustTick = tick + GE_SETTLE_TICKS;
		}
		if (e.getGameState() == GameState.LOGGED_IN)
		{
			loadAccount();
		}
		else if (e.getGameState() == GameState.LOGIN_SCREEN)
		{
			saveNow();
		}
	}

	@Subscribe
	public void onItemContainerChanged(ItemContainerChanged e)
	{
		int id = e.getContainerId();
		if (id == InventoryID.INV)
		{
			Map<Integer, Long> now = canon(e.getItemContainer());
			Attempt a = active();
			if (a != null)
			{
				shopCheck(a, inv, now);
				foundCheck(a, inv, now);
				emptyCheck(a, inv, now);
				crabCheck(inv, now);
			}
			inv = now;
		}
		else if (id == InventoryID.WORN)
		{
			worn = canon(e.getItemContainer());
		}
		else if (id == InventoryID.BANK || id == InventoryID.LOOTING_BAG)
		{
			Attempt a = active();
			if (a == null)
			{
				return;
			}
			Set<Integer> placeholders = new HashSet<>();
			Map<Integer, Long> now = canon(e.getItemContainer(), placeholders);
			if (id == InventoryID.LOOTING_BAG)
			{
				a.lootingBag = now;
			}
			else
			{
				log.debug("Boss Ladder: bank changed, {} item kinds, {} placeholders (starting bank {})", now.size(), placeholders.size(), a.stash.size());
				if (a.bankVersion == 0)
				{
					// saved before placeholders were left out: drop them from the starting bank quietly
					int dropped = 0;
					for (Integer p : placeholders)
					{
						if (!now.containsKey(p) && a.stash.remove(p) != null)
						{
							dropped++;
						}
					}
					a.bankVersion = 1;
					log(a, "INFO", "Starting bank corrected: " + dropped + " bank placeholders had been counted as items");
				}
				Map<Integer, Long> runBefore = a.runInBank();
				a.bank = now;
				List<String> used = a.useStash(now, x -> price(a, x), this::name, this::freeTeleport);
				if (!used.isEmpty())
				{
					// logged only: carrying it into a boss is what gets flagged (see startCheck)
					log(a, "TAKEN", "Taken from the starting bank: " + String.join(", ", used));
				}
				for (long[] back : a.returnStash(now))
				{
					String what = back[1] + " x " + name((int) back[0]);
					log(a, "PUTBACK", "Put back in the starting bank: " + what + ", " + Money.gp(back[2]) + " no longer counted against boss GP");
					// the flag stays, with a note, so the withdrawal is still on record
					for (int i = a.flags.size() - 1; i >= 0; i--)
					{
						Attempt.Flag f = a.flags.get(i);
						if ("outside".equals(f.kind) && f.text.contains(name((int) back[0])) && !f.text.contains("Put back"))
						{
							f.text += ". Put back in the bank: " + what + " (" + Money.gp(back[2]) + " refunded)";
							f.amount = Math.max(0, f.amount - back[2]);
							break;
						}
					}
					dirty = true;
				}
				logRunBank(a, runBefore, a.runInBank());
				if (a.closingRung >= 0)
				{
					closeRung(a);
				}
			}
			requestSave();
		}
		else
		{
			return;
		}
		dirty = true;
	}

	/** Logs the run's own things going into and coming out of the bank. */
	private void logRunBank(Attempt a, Map<Integer, Long> before, Map<Integer, Long> after)
	{
		List<String> in = new ArrayList<>(), out = new ArrayList<>();
		Set<Integer> ids = new HashSet<>(before.keySet());
		ids.addAll(after.keySet());
		for (int id : ids)
		{
			long d = after.getOrDefault(id, 0L) - before.getOrDefault(id, 0L);
			if (d != 0)
			{
				(d > 0 ? in : out).add(id == ItemID.COINS ? Money.gp(Math.abs(d)) + " coins" : Math.abs(d) + " x " + name(id));
			}
		}
		if (!in.isEmpty())
		{
			log(a, "BANKED", "Banked the run's own: " + String.join(", ", in));
		}
		if (!out.isEmpty())
		{
			log(a, "UNBANKED", "Took the run's own out of the bank: " + String.join(", ", out));
		}
	}

	/**
	 * The run's own things in the bank and potion storage, worth most first. Leaves out what's no use to list:
	 * picked-up items (they don't count), free teleports, burnt food and the pet rock.
	 */
	private List<View.Item> banked(Attempt a)
	{
		List<View.Item> out = new ArrayList<>();
		a.runInBank().forEach((id, n) ->
		{
			long own = n - Math.min(n, a.found.getOrDefault(id, 0L));
			if (id == ItemID.COINS)
			{
				own -= Math.min(own, a.owed); // set aside for the starting bank: not the run's to take out
			}
			if (own > 0 && !freeTeleport(id) && !junk(name(id)))
			{
				View.Item it = item(a, id, own, 0);
				it.sellQty = a.canSellBack(id);
				it.sellGp = a.sellBackValue(id, it.sellQty);
				out.add(it);
			}
		});
		out.sort((x, y) -> Long.compare(y.value, x.value));
		a.potionDoses.forEach((potion, doses) ->
		{
			View.Item it = new View.Item();
			it.id = potionIcon(potion);
			it.name = potion + " doses";
			it.qty = doses;
			out.add(it);
		});
		return out;
	}

	static boolean junk(String name)
	{
		String n = name == null ? "" : name.toLowerCase(Locale.ROOT);
		return n.startsWith("burnt ") || n.equals("pet rock");
	}

	private final Map<String, Integer> potionIcons = new HashMap<>();

	/** The item whose picture stands for a potion in storage (its 4-dose version), or 0. */
	private int potionIcon(String potion)
	{
		return potionIcons.computeIfAbsent(potion, p ->
		{
			for (ItemPrice i : itemManager.search(p + "(4)"))
			{
				if (i.getName().equalsIgnoreCase(p + "(4)"))
				{
					return i.getId();
				}
			}
			return 0;
		});
	}

	private static final Pattern DOSE = Pattern.compile("^(.+?)\\s*\\(([1-6])\\)$");
	private Map<Integer, Long> lastHeld;
	private boolean bankWasOpen;
	/** The bank interface is up (its widget events; checking a component's visibility wasn't reliable). */
	private boolean bankUp;

	@Subscribe
	public void onWidgetLoaded(WidgetLoaded e)
	{
		if (e.getGroupId() == InterfaceID.BANKMAIN)
		{
			bankUp = true;
		}
	}

	@Subscribe
	public void onWidgetClosed(WidgetClosed e)
	{
		if (e.getGroupId() == InterfaceID.BANKMAIN)
		{
			bankUp = false;
		}
	}

	/**
	 * Potion storage isn't in the bank's item list, so while the bank is open a potion that turns up in
	 * (or leaves) the inventory without the bank changing came out of (or went into) potion storage.
	 * The bank interface is open, so nothing else (drinking, loot) can move it.
	 */
	private void potionStorageCheck(Attempt a)
	{
		if (client.getGameState() != GameState.LOGGED_IN)
		{
			bankUp = false;
		}
		boolean open = a != null && bankUp;
		// only needed while the bank is up: adding up the whole bank every tick of a run is wasted work
		Map<Integer, Long> held = open ? Money.sum(inv, worn, a.bank, a.lootingBag) : null;
		if (open && bankWasOpen && lastHeld != null)
		{
			Map<String, long[]> byPotion = new LinkedHashMap<>(); // potion -> {doses, gp per dose}
			Set<Integer> ids = new HashSet<>(held.keySet());
			ids.addAll(lastHeld.keySet());
			for (int id : ids)
			{
				long d = held.getOrDefault(id, 0L) - lastHeld.getOrDefault(id, 0L);
				if (d == 0)
				{
					continue;
				}
				Matcher m = DOSE.matcher(name(id));
				if (!m.matches())
				{
					continue;
				}
				int dose = Integer.parseInt(m.group(2));
				long[] p = byPotion.computeIfAbsent(m.group(1), k -> new long[2]);
				p[0] += d * dose;
				p[1] = Math.max(p[1], price(a, id) / dose);
			}
			for (Map.Entry<String, long[]> p : byPotion.entrySet())
			{
				long doses = p.getValue()[0];
				if (doses == 0)
				{
					continue;
				}
				long[] r = a.potionMoved(p.getKey(), doses, p.getValue()[1]);
				String potion = p.getKey();
				if (r[2] > 0)
				{
					log(a, "TAKEN", "Taken from potion storage (stored before the run): " + r[2] + " doses of " + potion + " (" + Money.gp(r[0]) + ")");
				}
				if (r[1] > 0)
				{
					log(a, "PUTBACK", "Put back in potion storage: " + potion + ", " + Money.gp(r[1]) + " no longer counted against boss GP");
				}
				if (r[3] > 0)
				{
					log(a, "POTIONS", (doses > 0 ? "Took the run's own " : "Stored the run's ") + r[3] + " doses of " + potion + (doses > 0 ? " from" : " in") + " potion storage");
				}
				dirty = true;
				requestSave();
			}
		}
		lastHeld = held;
		bankWasOpen = open;
	}

	private static final String CRAB = "Gemstone Crab";
	private static final String CRAB_DONE = "You gained enough understanding of the crab to mine from its remains";
	/** While the crab's shell is being mined: until which tick, the last tick something came in, and what did. */
	private int crabUntil = -1, crabLastGain = -1;
	private final Map<Integer, Long> crabGot = new HashMap<>();

	/** What mining the shell brings into the inventory is the crab's loot (gems put straight in an open gem bag aren't seen). */
	private void crabCheck(Map<Integer, Long> before, Map<Integer, Long> after)
	{
		if (crabUntil < 0 || bankOpen())
		{
			return;
		}
		for (Map.Entry<Integer, Long> e : after.entrySet())
		{
			long d = e.getValue() - before.getOrDefault(e.getKey(), 0L);
			if (d > 0 && e.getKey() != ItemID.COINS)
			{
				Money.add(crabGot, e.getKey(), d);
				crabLastGain = tick;
			}
		}
	}

	/** Mining's over (nothing new for a while, or the shell's long gone): the crab's loot goes in as one drop. */
	private void crabTick(Attempt a)
	{
		if (crabUntil < 0 || (tick < crabUntil && (crabLastGain < 0 || tick - crabLastGain < 25)))
		{
			return;
		}
		crabUntil = -1;
		List<ItemStack> items = new ArrayList<>();
		crabGot.forEach((k, v) -> items.add(new ItemStack(k, (int) Math.min(Integer.MAX_VALUE, v))));
		crabGot.clear();
		if (a != null)
		{
			onLoot(CRAB, items);
		}
	}

	/**
	 * A boss is starting (first attack on it, or its kill or loot if that comes first): carrying anything taken
	 * out of the starting bank into it is the one thing flagged (and posted). Taking things out and putting them
	 * back, or teleports, aren't.
	 */
	private void startCheck(Attempt a, Ladder.Rung r)
	{
		if (a.checkedRung == r.index)
		{
			return;
		}
		a.checkedRung = r.index;
		settle(a);
		Map<Integer, Long> carried = Money.sum(inv, worn, a.lootingBag);
		List<String> held = new ArrayList<>();
		long gp = 0;
		for (Map.Entry<Integer, long[]> e : a.taken.entrySet())
		{
			long n = Math.min(e.getValue()[0], carried.getOrDefault(e.getKey(), 0L));
			if (n <= 0 || e.getKey() == ItemID.COINS || freeTeleport(e.getKey()))
			{
				continue;
			}
			gp += n * e.getValue()[1];
			held.add(n + " x " + name(e.getKey()) + (e.getValue()[1] > 0 ? " (" + Money.gp(n * e.getValue()[1]) + ")" : ""));
		}
		if (held.isEmpty())
		{
			return;
		}
		String text = "Started Boss " + r.number() + " " + r.title() + " carrying items from the starting bank: " + String.join(", ", held);
		ruleFlag(a, "HELD", text, gp);
		if (webhookOn())
		{
			poster.post(config.webhookUrl(), who(a) + "Attempt #" + a.number + " · flagged", text + flagNote(a), 0xE67E22, null);
		}
		requestSave();
	}

	/** "Pho K · " before a post's title, once the player's name is known. */
	private static String who(Attempt a)
	{
		return a.player == null || a.player.isEmpty() ? "" : a.player + " · ";
	}

	/** Something other than coins went too: the coins were a fee (charging a trident, tanning, repairs), not a purchase. */
	static boolean usedUp(Map<Integer, Long> before, Map<Integer, Long> after)
	{
		for (Map.Entry<Integer, Long> e : before.entrySet())
		{
			if (e.getKey() != ItemID.COINS && after.getOrDefault(e.getKey(), 0L) < e.getValue())
			{
				return true;
			}
		}
		return false;
	}

	/** Coins went down and items came in, with the bank shut: a shop (or chest) purchase. */
	private void shopCheck(Attempt a, Map<Integer, Long> before, Map<Integer, Long> after)
	{
		long coins = after.getOrDefault(ItemID.COINS, 0L) - before.getOrDefault(ItemID.COINS, 0L);
		if (coins >= 0 || bankOpen() || usedUp(before, after))
		{
			return;
		}
		List<String> got = new ArrayList<>();
		for (Map.Entry<Integer, Long> e : after.entrySet())
		{
			long d = e.getValue() - before.getOrDefault(e.getKey(), 0L);
			if (d > 0 && e.getKey() != ItemID.COINS)
			{
				got.add(d + " x " + name(e.getKey()));
			}
		}
		if (got.isEmpty())
		{
			return;
		}
		// what was paid counts, not the GE guide: split the coins over what came in by guide value
		Map<Integer, Long> owned = owned(a);
		long guide = 0, adj = 0;
		Map<Integer, Long> gained = new HashMap<>();
		for (Map.Entry<Integer, Long> e : after.entrySet())
		{
			long d = e.getValue() - before.getOrDefault(e.getKey(), 0L);
			if (d > 0 && e.getKey() != ItemID.COINS)
			{
				gained.put(e.getKey(), d);
				guide += price(a, e.getKey()) * d;
			}
		}
		a.trade(ItemID.COINS, coins);
		gained.forEach(a::trade);
		for (Map.Entry<Integer, Long> e : gained.entrySet())
		{
			long share = guide > 0 ? -coins * price(a, e.getKey()) * e.getValue() / guide : -coins / gained.size();
			adj += paidFor(a, e.getKey(), e.getValue(), share, owned.getOrDefault(e.getKey(), 0L));
		}
		if (a.closingRung >= 0)
		{
			a.closingStartTotal += adj;
		}
		else
		{
			a.rungStartTotal += adj;
		}
		String text = "Bought " + String.join(", ", got) + " for " + Money.gp(-coins) + " (shop)";
		log(a, "BUY", text);
		if (config.shotPurchases() || config.postPurchases())
		{
			shot(a, "buy", "Attempt #" + a.number + " · purchase", text, 0x5B8DEF, config.postPurchases(), config.shotPurchases() ? 1 : 0);
		}
	}

	/**
	 * Bought qty of an item for paid in all, holding heldBefore of it (all of it, starting bank too) before. What the
	 * run holds of it is valued at the average price paid from now on, so using it costs what it cost. Returns the
	 * change to the boss's start total that keeps the buy itself out of loot and supplies.
	 */
	private long paidFor(Attempt a, int id, long qty, long paid, long heldBefore)
	{
		long old = price(a, id);
		if (qty <= 0 || freeTeleport(id) || id == ItemID.COINS)
		{
			return old * qty - paid;
		}
		long held = Math.max(0, heldBefore - a.stash.getOrDefault(id, 0L) - a.found.getOrDefault(id, 0L));
		long now = Math.round((held * (double) old + paid) / (held + qty));
		a.prices.put(id, now);
		return (held + qty) * now - held * old - paid;
	}

	/** Ground items you went to pick up that weren't yours: item -> {quantity on the ground, tick the click expires}. */
	private final Map<Integer, long[]> pendingFound = new HashMap<>();

	/**
	 * "Take" on a ground item that isn't yours (a drop party, someone else's drop, a world spawn): when it lands in
	 * the inventory it is set aside as found and counts for nothing.
	 */
	@Subscribe
	public void onMenuOptionClicked(MenuOptionClicked e)
	{
		if (active() != null && e.getItemId() > 0 && Attempt.EMPTY_OPTIONS.contains(e.getMenuOption()))
		{
			emptying = itemManager.canonicalize(e.getItemId());
			emptyOption = e.getMenuOption();
			emptyUntil = tick + 50; // there can be a "are you sure" first
		}
		MenuAction act = e.getMenuAction();
		if (active() == null || act == null || !act.name().startsWith("GROUND_ITEM_") || !"Take".equals(e.getMenuOption()))
		{
			return;
		}
		WorldView wv = client.getTopLevelWorldView();
		if (wv == null)
		{
			return;
		}
		Tile[][][] tiles = wv.getScene().getTiles();
		int x = e.getParam0(), y = e.getParam1(), z = wv.getPlane();
		if (z < 0 || z >= tiles.length || x < 0 || x >= tiles[z].length || y < 0 || y >= tiles[z][x].length || tiles[z][x][y] == null)
		{
			return;
		}
		List<TileItem> items = tiles[z][x][y].getGroundItems();
		if (items == null)
		{
			return;
		}
		for (TileItem ti : items)
		{
			if (ti.getId() == e.getId())
			{
				if (ti.getOwnership() != TileItem.OWNERSHIP_SELF)
				{
					pendingFound.put(itemManager.canonicalize(ti.getId()), new long[]{ti.getQuantity(), tick + 50});
				}
				return;
			}
		}
	}

	/** The charged item being emptied, how, and until which tick to expect what comes out of it. */
	private int emptying = -1, emptyUntil;
	private String emptyOption;

	/** What comes out of a charged item from the starting bank (a trident's runes) is the starting bank's too. */
	private void emptyCheck(Attempt a, Map<Integer, Long> before, Map<Integer, Long> after)
	{
		if (emptying < 0)
		{
			return;
		}
		if (tick > emptyUntil)
		{
			emptying = -1;
			return;
		}
		long lost = Math.max(0, before.getOrDefault(emptying, 0L) - after.getOrDefault(emptying, 0L));
		Map<Integer, Long> gained = new HashMap<>();
		after.forEach((id, n) ->
		{
			long d = n - before.getOrDefault(id, 0L);
			if (d > 0 && id != ItemID.COINS)
			{
				gained.put(id, d);
			}
		});
		if (gained.isEmpty() || lost == 0 && (bankUp || !"Unload".equals(emptyOption)))
		{
			return;
		}
		Map<Integer, Long> out = a.emptied(emptying, emptyOption, lost, gained, id -> itemManager.getItemComposition(id).isStackable(), id -> price(a, id));
		if (!out.isEmpty())
		{
			log(a, "EMPTIED", emptyOption + " " + name(emptying) + ": " + names(out) + " came from the starting bank too. Put back, it's refunded");
			dirty = true;
			requestSave();
		}
		emptying = -1;
	}

	/** Items from a pending "Take" that turned up in the inventory are set aside as found. */
	private void foundCheck(Attempt a, Map<Integer, Long> before, Map<Integer, Long> after)
	{
		if (pendingFound.isEmpty())
		{
			return;
		}
		Map<Integer, Long> bossDrops = Money.sum(Attempt.merged(a.rungDropsBy), Attempt.merged(a.closingDropsBy));
		for (Map.Entry<Integer, long[]> p : new ArrayList<>(pendingFound.entrySet()))
		{
			long[] v = p.getValue();
			if (tick > v[1])
			{
				pendingFound.remove(p.getKey());
				continue;
			}
			long got = after.getOrDefault(p.getKey(), 0L) - before.getOrDefault(p.getKey(), 0L);
			if (got <= 0)
			{
				continue;
			}
			pendingFound.remove(p.getKey());
			if (bossDrops.containsKey(p.getKey()))
			{
				continue; // a ladder boss dropped this: it's loot already counted
			}
			long n = Math.min(got, v[0]);
			Money.add(a.found, p.getKey(), n);
			log(a, "FOUND", "Picked up " + n + " x " + name(p.getKey()) + " that wasn't your drop (a drop party, someone else's): not counted");
			dirty = true;
			requestSave();
		}
	}

	@Subscribe
	public void onGrandExchangeOfferChanged(GrandExchangeOfferChanged e)
	{
		if (active() != null)
		{
			reconcileGe();
			dirty = true;
		}
	}

	/** Logs GE fills since the last look, including ones that happened while logged out. */
	private void reconcileGe()
	{
		Attempt a = active();
		GrandExchangeOffer[] offers = client.getGrandExchangeOffers();
		if (a == null || offers == null)
		{
			return;
		}
		for (int slot = 0; slot < offers.length; slot++)
		{
			GrandExchangeOffer o = offers[slot];
			boolean empty = o == null || o.getState() == GrandExchangeOfferState.EMPTY;
			if (empty && tick < geTrustTick)
			{
				continue;
			}
			Map<Integer, Long> released = a.preOfferUpdate(slot, empty ? 0 : o.getItemId(), empty, empty ? 0 : o.getQuantitySold(), empty ? 0 : o.getSpent());
			if (released != null)
			{
				log(a, "GE", "Collected a GE offer from before the run: " + names(released) + " set aside with the starting bank (keep it in the bank).");
			}
			if (!empty && a.isPreOffer(slot, o.getItemId(), false))
			{
				continue;
			}
			if (empty)
			{
				a.ge.remove(slot);
				continue;
			}
			long[] base = a.ge.get(slot);
			if (base == null || base[0] != o.getItemId())
			{
				base = new long[]{o.getItemId(), 0, 0};
			}
			long dq = o.getQuantitySold() - base[1], dg = o.getSpent() - base[2];
			if (dq > 0)
			{
				boolean buy = isBuy(o.getState());
				if (!buy)
				{
					dg = Money.afterTax(itemManager.canonicalize(o.getItemId()), dg, dq); // what you actually collect
				}
				String text = (buy ? "Bought " : "Sold ") + dq + " x " + name(o.getItemId()) + " for " + Money.gp(dg) + " (GE)";
				int id = itemManager.canonicalize(o.getItemId());
				long unit = price(a, id), adj;
				a.trade(id, buy ? dq : -dq);
				a.trade(ItemID.COINS, buy ? -dg : dg);
				if (buy)
				{
					// what it cost counts, not the GE guide: what you hold of it is now valued at the average paid
					Long held = owned(a).get(id);
					adj = paidFor(a, id, dq, dg, Math.max(0, (held == null ? 0 : held) - dq));
				}
				else
				{
					// boss drops count at what they really sold for; anything else sold off the guide price is
					// neither loot nor supplies, so the boss totals stay level
					long[] sold = a.realizeSale(id, dq, dg, unit);
					long rest = dq - sold[1];
					adj = sold[0] + (rest > 0 ? dg * rest / dq - unit * rest : 0);
				}
				if (a.closingRung >= 0)
				{
					a.closingStartTotal += adj;
				}
				else
				{
					a.rungStartTotal += adj;
				}
				log(a, buy ? "BUY" : "SELL", text);
				boolean done = o.getState() == GrandExchangeOfferState.BOUGHT || o.getState() == GrandExchangeOfferState.SOLD;
				if (done && (config.shotPurchases() || config.postPurchases()))
				{
					shot(a, buy ? "buy" : "sell", "Attempt #" + a.number + " · GE", text, 0x5B8DEF, config.postPurchases(), config.shotPurchases() ? 1 : 0);
				}
			}
			a.ge.put(slot, new long[]{o.getItemId(), o.getQuantitySold(), o.getSpent()});
		}
		requestSave();
	}

	@Subscribe
	public void onChatMessage(ChatMessage e)
	{
		if (e.getType() != ChatMessageType.GAMEMESSAGE && e.getType() != ChatMessageType.SPAM)
		{
			return;
		}
		String plain = Text.removeTags(e.getMessage());
		String boss = Money.killCountBoss(plain);
		if (boss != null)
		{
			onKill(boss);
		}
		else if (plain.startsWith(CRAB_DONE))
		{
			// the Gemstone Crab has no kill count or drop: it burrows, and the top damage dealers mine its shell
			onKill(CRAB);
			crabUntil = tick + 300;
			crabLastGain = -1;
			crabGot.clear();
		}
	}

	/**
	 * A boss's loot as the game itself reports it (what RuneLite's loot tracker uses). NpcLootReceived only sees
	 * drops landing on the ground, so it missed the Royal Titans, whose corpse is looted into the inventory.
	 */
	@Subscribe
	public void onServerNpcLoot(ServerNpcLoot e)
	{
		String name = e.getComposition().getName();
		onLoot(name == null ? null : Text.removeTags(name), new ArrayList<>(e.getItems()));
	}

	@Subscribe
	public void onLootReceived(LootReceived e)
	{
		// NPC kills already came through ServerNpcLoot; this catches chests, raids and clue caskets.
		if (e.getType() == LootRecordType.NPC || e.getType() == LootRecordType.PLAYER)
		{
			return;
		}
		Matcher m = CLUE.matcher(e.getName() == null ? "" : e.getName());
		if (m.find())
		{
			onClue(m.group(1).toLowerCase(Locale.ROOT), e.getItems());
			return;
		}
		onLoot(e.getName(), e.getItems());
	}

	@Subscribe
	public void onInteractingChanged(InteractingChanged e)
	{
		Player me = client.getLocalPlayer();
		if (me != null && e.getSource() instanceof Player && e.getSource() != me && e.getTarget() == me)
		{
			lastPkTick = tick;
		}
		Attempt a = active();
		if (a != null && me != null && e.getSource() == me && e.getTarget() instanceof NPC)
		{
			Ladder.Rung r = ladder.rungOf(e.getTarget().getName());
			if (r != null && r.index == a.rung && a.closingRung < 0)
			{
				startCheck(a, r);
			}
		}
	}

	@Subscribe
	public void onActorDeath(ActorDeath e)
	{
		if (e.getActor() == client.getLocalPlayer())
		{
			onDeath();
		}
	}

	@Subscribe
	public void onGameTick(GameTick e)
	{
		tick++;
		Attempt a = active();
		if (a != null && a.player == null && client.getLocalPlayer() != null && client.getLocalPlayer().getName() != null)
		{
			a.player = Text.sanitize(client.getLocalPlayer().getName());
			requestSave();
		}
		crabTick(a);
		if (tick == geTrustTick)
		{
			reconcileGe(); // slots still empty by now were collected while away
			dirty = true;
		}
		geToBank(a);
		potionStorageCheck(a);
		if (a != null && a.closingRung >= 0 && closeAtTick >= 0 && tick >= closeAtTick && crabUntil < 0)
		{
			closeRung(a);
		}
		for (Shot s : new ArrayList<>(shots))
		{
			if (tick >= s.due)
			{
				shots.remove(s);
				capture(s);
			}
		}
		if (dirty || tick % 5 == 0)
		{
			refresh();
		}
		if (saveDue && tick - lastSaveTick >= 10)
		{
			saveNow();
		}
	}

	// ---------------------------------------------------------------- the ladder

	/**
	 * Bosses that are up at once (the Dagannoth Kings) take their numbers in the order they die: a king
	 * killed before the one listed first moves to the front of the group.
	 */
	private void bringUp(Attempt a, String bossName)
	{
		List<Ladder.Rung> w = ladder.window(a.rung);
		if (w.size() > 1 && a.kills.getOrDefault(w.get(0).bosses.get(0).name, 0) > 0)
		{
			return; // the first one is part-way through its kills: finish it first
		}
		for (int i = 1; i < w.size(); i++)
		{
			if (w.get(i).bosses.get(0).name.equals(bossName))
			{
				a.ladder = Ladder.promote(a.ladder, w.get(0).bosses.get(0).name, bossName);
				ladder = Ladder.forAttempt(a);
				return;
			}
		}
	}

	private void onKill(String name)
	{
		Attempt a = active();
		Ladder.Boss b = a == null ? null : ladder.bossOf(name);
		if (b == null)
		{
			return;
		}
		bringUp(a, b.name);
		Integer last = lastKillTick.get(b.name);
		if (last != null && tick - last < SAME_KILL_TICKS)
		{
			return;
		}
		lastKillTick.put(b.name, tick);
		Ladder.Rung r = ladder.rungOf(name);
		long now = System.currentTimeMillis();
		if (r.index == a.rung)
		{
			startCheck(a, r);
			if (a.closingRung >= 0)
			{
				closeRung(a);
			}
			int k = a.kills.getOrDefault(b.name, 0) + 1;
			a.kills.put(b.name, k);
			log(a, "KILL", "Killed " + b.name + " (" + k + "/" + a.killsPerBoss + ")");
			if (a.rungDone(r))
			{
				a.finishRung(r, now);
				closeAtTick = tick + GRACE_TICKS;
				boolean last2 = r.index == ladder.rungs().size() - 1;
				String next = last2 ? "That's the whole ladder!" : "Next: " + ladder.rungs().get(r.index + 1).number() + " " + ladder.rungs().get(r.index + 1).title();
				log(a, "BOSS", "Boss " + r.number() + " " + r.title() + " done in " + Money.duration(now - a.startedAt) + ". " + next);
				chat("Boss " + r.number() + " " + r.title() + " done. " + next);
			}
		}
		else if (r.index > a.rung)
		{
			Ladder.Rung cur = ladder.rungs().get(a.rung);
			ruleFlag(a, "ORDER", "Killed " + b.name + " (" + r.number() + ") out of order: the next boss is " + cur.number() + " " + cur.title(), 0);
		}
		else
		{
			ruleFlag(a, "EXTRA", "Extra kill of " + b.name + ", which is already done (one kill per boss)", 0);
		}
		dirty = true;
		requestSave();
	}

	private void onLoot(String name, Collection<ItemStack> items)
	{
		Attempt a = active();
		if (a == null || name == null)
		{
			return;
		}
		Ladder.Boss named = ladder.bossOf(name);
		if (named != null)
		{
			bringUp(a, named.name);
			Ladder.Rung nr = ladder.rungOf(name);
			if (nr != null && nr.index == a.rung && a.closingRung < 0)
			{
				startCheck(a, nr);
			}
		}
		// Raid modes share a loot name: prefer the rung being fought (or just finished) when it fits.
		Ladder.Rung r = null;
		Ladder.Boss b = null;
		for (int idx : new int[]{a.closingRung, a.rung})
		{
			if (b == null && idx >= 0 && idx < ladder.rungs().size())
			{
				b = Ladder.lootBoss(ladder.rungs().get(idx), name);
				r = b == null ? null : ladder.rungs().get(idx);
			}
		}
		if (b == null)
		{
			r = ladder.rungOf(name);
			b = ladder.bossOf(name);
		}
		if (r == null || b == null)
		{
			return;
		}
		if (r.index == a.rung && !lastKillTick.containsKey(b.name))
		{
			onKill(b.name);   // no kill-count message for this boss
		}
		else if (r.index == a.rung && !b.lootedByHand() && tick - lastKillTick.get(b.name) >= SAME_KILL_TICKS)
		{
			onKill(b.name);
		}
		long value = 0;
		List<String> lines = new ArrayList<>();
		Map<Integer, Long> got = new HashMap<>();
		for (ItemStack s : items)
		{
			int id = itemManager.canonicalize(s.getId());
			long v = price(a, id) * s.getQuantity();
			value += v;
			Money.add(got, id, s.getQuantity());
			lines.add((s.getQuantity() > 1 ? s.getQuantity() + " x " : "") + name(id) + (v > 0 ? " (" + Money.gp(v) + ")" : ""));
			Matcher m = CLUE.matcher(name(id));
			if (m.find())
			{
				a.clues.merge(m.group(1).toLowerCase(Locale.ROOT), 1, Integer::sum);
			}
		}
		long now = System.currentTimeMillis();
		String what = b.name + ": " + Money.gp(value) + (lines.isEmpty() ? "" : " - " + String.join(", ", lines));
		if (r.index == a.closingRung)
		{
			a.closingLoot += value;
			a.lootTotal += value;
			a.addDrops(r.index, b.name, got);
		}
		else if (r.index == a.rung)
		{
			a.rungLoot += value;
			a.lootTotal += value;
			a.addDrops(r.index, b.name, got);
		}
		else if (r.index < a.rung && a.lateLoot(r.index, value, now))
		{
			what += " (late chest)";
			a.addDrops(r.index, b.name, got);
		}
		else
		{
			ruleFlag(a, "LOOT", "Loot from " + b.name + ", which isn't the boss being fought: not counted. " + what, value);
			return;
		}
		log(a, "DROP", what);
		long total = a.currentTotal(owned(a), x -> price(a, x)) + value;
		if (config.shotDrops() || webhookOn())
		{
			shot(a, "drop", who(a) + "Attempt #" + a.number + " · Boss " + r.number() + " " + r.title() + " · " + Money.gp(value) + " gp",
				"Loot **" + Money.gp(value) + "** · Total " + Money.gp(total) + dropLuck(a, r, b, value) + flagNote(a) + "\n" + String.join("\n", lines), 0x3FAE5A, true, 2);
		}
		dirty = true;
		requestSave();
	}

	/** This kill's luck and the run's with it, for the drop post. The boss isn't in the finished results yet, so it's added here. */
	private String dropLuck(Attempt a, Ladder.Rung r, Ladder.Boss b, long value)
	{
		if (luck == null)
		{
			return "";
		}
		long[] run = a.luck();
		if (r.index == a.closingRung || r.index == a.rung)
		{
			long expected = 0;
			for (Ladder.Boss x : r.bosses)
			{
				long per = luck.perKill(x.name, i -> evPrice(a, i));
				if (per <= 0)
				{
					expected = 0;
					break;
				}
				expected += per * (r.index == a.closingRung ? a.killsPerBoss : a.kills.getOrDefault(x.name, 0));
			}
			if (expected > 0)
			{
				run[0] += r.index == a.closingRung ? a.closingLoot : a.rungLoot;
				run[1] += expected;
			}
		}
		return Luck.post(Luck.percent(value, luck.perKill(b.name, i -> evPrice(a, i))), Luck.percent(run[0], run[1]));
	}

	/** A clue casket opened: counts as loot if a ladder boss dropped that clue this attempt. */
	private void onClue(String tier, Collection<ItemStack> items)
	{
		Attempt a = active();
		if (a == null)
		{
			return;
		}
		long value = 0;
		for (ItemStack s : items)
		{
			value += price(a, itemManager.canonicalize(s.getId())) * s.getQuantity();
		}
		int have = a.clues.getOrDefault(tier, 0);
		if (have <= 0)
		{
			ruleFlag(a, "CLUE", "Opened a " + tier + " clue that no ladder boss dropped this attempt (" + Money.gp(value) + ")", value);
			return;
		}
		a.clues.put(tier, have - 1);
		Map<Integer, Long> clueItems = new HashMap<>();
		for (ItemStack s : items)
		{
			Money.add(clueItems, itemManager.canonicalize(s.getId()), s.getQuantity());
		}
		a.addDrops(a.closingRung >= 0 ? a.closingRung : a.rung, "Clue rewards", clueItems);
		if (a.closingRung >= 0)
		{
			a.closingLoot += value;
		}
		else
		{
			a.rungLoot += value;
		}
		a.lootTotal += value;
		log(a, "CLUE", "Clue (" + tier + ") from a boss drop: " + Money.gp(value));
		dirty = true;
		requestSave();
	}

	private void closeRung(Attempt a)
	{
		closeRung(a, true);
	}

	/** Expected-loot prices: the attempt's frozen price if the item was seen, else today's (without freezing it). */
	private long evPrice(Attempt a, int id)
	{
		if (id == ItemID.COINS)
		{
			return 1;
		}
		Long f = a.prices.get(id);
		return f != null ? f : livePrice(id);
	}

	private void closeRung(Attempt a, boolean counts)
	{
		int idx = a.closingRung;
		Map<Integer, Long> owned = owned(a);
		long total = a.currentTotal(owned, x -> price(a, x));
		Attempt.RungResult res = a.closeRung(ladder, total, owned);
		List<String> banked = new ArrayList<>();
		for (View.Item it : banked(a))
		{
			banked.add(it.id == ItemID.COINS ? Money.gp(it.qty) + " coins" : it.qty + " x " + it.name);
		}
		if (res != null && counts && !banked.isEmpty())
		{
			chat("The run's own in your bank: " + String.join(", ", banked.subList(0, Math.min(8, banked.size()))) + (banked.size() > 8 ? " and " + (banked.size() - 8) + " more" : "") + ". Take them out or sell them.");
		}
		if (res != null && counts && luck != null && idx >= 0)
		{
			res.expected = luck.rung(ladder.rungs().get(idx), a.killsPerBoss, x -> evPrice(a, x));
		}
		closeAtTick = -1;
		a.flaggedExcess = 0;
		a.overBudgetFlagged = false;
		if (res == null)
		{
			return;
		}
		log(a, "SPLIT", "Boss " + res.number + " " + res.title + ": loot " + Money.gp(res.loot) + ", supplies " + Money.gp(res.supplies)
			+ (res.expected > 0 ? ", expected " + Money.gp(res.expected) + " (luck " + Luck.percent(res.loot, res.expected) + ")" : ""));
		// no Discord post: the drop post at the kill already has the loot and running total
		if (res.index == ladder.rungs().size() - 1)
		{
			end(a, "Finished the ladder!");
		}
		dirty = true;
		requestSave();
	}

	private void onDeath()
	{
		Attempt a = active();
		Player me = client.getLocalPlayer();
		if (a == null || me == null)
		{
			return;
		}
		boolean pvpArea = client.getVarbitValue(VarbitID.INSIDE_WILDERNESS) > 0 || WorldType.isPvpWorld(client.getWorldType());
		boolean pk = pvpArea && tick - lastPkTick <= 16;
		int region = -1;
		LocalPoint lp = me.getLocalLocation();
		if (lp != null)
		{
			region = WorldPoint.fromLocalInstance(client, lp).getRegionID();
		}
		boolean safe = SAFE_DEATH_REGIONS.contains(region);
		boolean ends = pk ? config.pkDeathEnds() : safe ? config.safeDeathsEnd() : config.pvmDeathEnds();
		Ladder.Rung r = a.rung < ladder.rungs().size() ? ladder.rungs().get(a.rung) : null;
		String where = r == null ? "" : " on boss " + r.number() + " " + r.title();
		String text = (pk ? "Died to a player" : safe ? "Died (safe death)" : "Died") + where + (ends ? ": attempt over" : ": attempt goes on");
		log(a, "DEATH", text);
		// a death that ends the run is shown by the "Attempt #N over" post (same moment, same screenshot),
		// so it isn't posted twice
		if (!ends && (config.shotDeaths() || webhookOn()))
		{
			shot(a, "death", "Attempt #" + a.number + " · death", text, 0xC0392B, false, 0);
		}
		if (ends)
		{
			end(a, (pk ? "PK death" : "Died") + where);
		}
		requestSave();
	}

	private void ruleFlag(Attempt a, String kind, String text, long amount)
	{
		a.flag(kind, text, amount, System.currentTimeMillis());
		log(a, "FLAG", text);
		chat("Flagged: " + text);
		// Flags stay in the log and the panel only: no screenshot, no Discord post. The boss-done and
		// attempt-over posts carry the open flag count, which the clan site's ladder board reads.
		dirty = true;
	}

	/** " · 2 open flags" for a Discord post, or "" when there are none. */
	private static String flagNote(Attempt a)
	{
		int n = a.openFlags();
		return n == 0 ? "" : " · " + n + " open flag" + (n == 1 ? "" : "s");
	}

	private void end(Attempt a, String reason)
	{
		if (!a.active())
		{
			return;
		}
		if (a.closingRung >= 0)
		{
			Map<Integer, Long> ownedNow = owned(a);
			a.closeRung(ladder, a.currentTotal(ownedNow, x -> price(a, x)), ownedNow);
		}
		a.endedAt = System.currentTimeMillis();
		a.endReason = reason;
		long total = a.currentTotal(owned(a), x -> price(a, x));
		LadderStore.Summary s = new LadderStore.Summary();
		s.number = a.number;
		s.startedAt = a.startedAt;
		s.endedAt = a.endedAt;
		s.endReason = reason;
		s.bossCount = ladder.bossCount();
		for (Attempt.RungResult r : a.results)
		{
			s.bossesDone += r.index < ladder.rungs().size() ? ladder.rungs().get(r.index).bosses.size() : 1;
			s.splits.add(r.killedAt - a.startedAt);
			s.lastBoss = r.number + " " + r.title;
		}
		s.loot = a.lootTotal;
		s.total = total;
		long[] lk = a.luck();
		s.luckLoot = lk[0];
		s.luckExpected = lk[1];
		s.flags = a.openFlags();
		state.history.add(0, s);
		log(a, "END", "Attempt #" + a.number + " over: " + reason + ". " + s.bossesDone + "/" + s.bossCount + " bosses, loot " + Money.gp(a.lootTotal) + ", total " + Money.gp(total));
		if (webhookOn())
		{
			shot(a, "end", who(a) + "Attempt #" + a.number + " over", reason + "\n" + s.bossesDone + "/" + s.bossCount + " bosses · loot " + Money.gp(a.lootTotal) + " · total " + Money.gp(total) + (s.luckExpected > 0 ? " · luck " + Luck.percent(s.luckLoot, s.luckExpected) : "") + flagNote(a), 0x7F8C8D, true, 0);
		}
		chat("Attempt #" + a.number + " over: " + reason);
		saveNow();
		dirty = true;
	}

	// ---------------------------------------------------------------- panel actions (Swing thread)

	/** The panel's Show/Hide overlay button: flips the "Show the run boxes" setting. */
	void toggleOverlay()
	{
		configManager.setConfiguration(BossLadderConfig.GROUP, "showOverlay", !config.showOverlay());
	}

	/** Keeps the button right however the setting was changed: here, on the settings page or by a profile switch. */
	@Subscribe
	public void onConfigChanged(ConfigChanged e)
	{
		if (BossLadderConfig.GROUP.equals(e.getGroup()) && "showOverlay".equals(e.getKey()))
		{
			overlayButton();
		}
	}

	@Subscribe
	public void onProfileChanged(ProfileChanged e)
	{
		overlayButton();
	}

	private void overlayButton()
	{
		LadderPanel p = panel;
		boolean shown = config.showOverlay();
		SwingUtilities.invokeLater(() -> p.overlayShown(shown));
	}

	void startAttempt()
	{
		clientThread.invokeLater(() ->
		{
			if (state == null)
			{
				chat("Log in first.");
				return;
			}
			if (active() != null)
			{
				chat("End the current attempt first.");
				return;
			}
			// Everything from before the run has to be in the bank, which is then set aside. The bank stays
			// readable after it closes, so it only has to have been opened once this login.
			List<String> todo = notReady();
			if (!todo.isEmpty())
			{
				hint = "Not yet: " + String.join(". ", todo) + ".";
				chat(hint);
				dirty = true;
				refresh();
				return;
			}
			ItemContainer bankNow = client.getItemContainer(InventoryID.BANK);
			hint = "";
			readContainers();
			Attempt a = new Attempt();
			a.number = state.nextAttempt++;
			a.startedAt = System.currentTimeMillis();
			Map<String, java.util.function.BooleanSupplier> toggles = BossToggles.of(config);
			a.ladder = Ladder.pick(n -> toggles.containsKey(n) ? toggles.get(n).getAsBoolean() : Ladder.onByDefault(n));
			a.killsPerBoss = config.killsPerBoss();
			a.bank = canon(bankNow, new HashSet<>());
			a.stash = new HashMap<>(a.bank);
			a.bankVersion = 1;
			a.lootingBag = new HashMap<>();
			state.current = a;
			ladder = Ladder.of(a.ladder);
			lastKillTick.clear();
			closeAtTick = -1;
			// Anything carried, worn or in GE offers at the start wasn't earned on the ladder.
			GrandExchangeOffer[] startOffers = client.getGrandExchangeOffers();
			List<String> leftUp = new ArrayList<>();
			if (startOffers != null)
			{
				for (int i = 0; i < startOffers.length; i++)
				{
					GrandExchangeOffer o = startOffers[i];
					if (o != null && o.getState() != GrandExchangeOfferState.EMPTY)
					{
						a.preGe.put(i, Attempt.preOffer(o.getItemId(), itemManager.canonicalize(o.getItemId()), isBuy(o.getState()),
							o.getPrice(), o.getTotalQuantity(), o.getQuantitySold(), o.getSpent()));
						leftUp.add(o.getTotalQuantity() + " x " + name(o.getItemId()) + (isBuy(o.getState()) ? " buy" : " sell"));
					}
				}
			}
			geAck = false;
			Map<Integer, Long> carried = Money.sum(inv, worn, geItems(a));
			long carriedValue = Attempt.value(carried, x -> price(a, x));
			long invValue = Attempt.value(inv, x -> price(a, x)), wornValue = Attempt.value(worn, x -> price(a, x));
			a.outside = carriedValue;
			Map<Integer, Long> ownedAtStart = owned(a);
			a.rungStartTotal = a.currentTotal(ownedAtStart, x -> price(a, x));
			a.rungStartItems = new HashMap<>(ownedAtStart);
			a.rungStartedAt = a.startedAt;
			List<String> turnedOn = new ArrayList<>(), turnedOff = new ArrayList<>();
			for (Ladder.Boss b : Ladder.ALL)
			{
				boolean on = a.ladder.contains(b.name);
				if (on != Ladder.onByDefault(b.name))
				{
					(on ? turnedOn : turnedOff).add(b.name);
				}
			}
			String rules = a.killsPerBoss + " kill(s) per boss; " + ladder.bossCount() + " bosses"
				+ (turnedOn.isEmpty() && turnedOff.isEmpty() ? " (the default list)" : "")
				+ (turnedOn.isEmpty() ? "" : "; added " + String.join(", ", turnedOn))
				+ (turnedOff.isEmpty() ? "" : "; left out " + String.join(", ", turnedOff))
				+ "; PvM death ends " + onOff(config.pvmDeathEnds()) + ", PK death ends " + onOff(config.pkDeathEnds()) + ", safe deaths end " + onOff(config.safeDeathsEnd());
			log(a, "START", "Attempt #" + a.number + " started. Rules: " + rules + ". Starting bank: " + a.stash.size() + " items, not counted.");
			if (!leftUp.isEmpty())
			{
				log(a, "GE", "Left " + leftUp.size() + " GE offer" + (leftUp.size() == 1 ? "" : "s") + " from before the run up (acknowledged): " + String.join(", ", leftUp)
					+ ". Not part of the run; what they make joins the starting bank when collected.");
			}
			if (carriedValue > 0 || !carried.isEmpty())
			{
				ruleFlag(a, "START", "Started with items outside the bank (inventory " + Money.gp(invValue) + ", worn " + Money.gp(wornValue)
					+ "): " + Money.gp(carriedValue) + " counted against boss GP", carriedValue);
			}
			Ladder.Rung first = ladder.rungs().get(0);
			shot(a, "start", "Attempt #" + a.number + " started", "First boss: " + first.number() + " " + first.title() + "\n" + rules, 0xE0B84A, false, 0);
			chat("Attempt #" + a.number + " started. First boss: " + first.number() + " " + first.title() + ".");
			saveNow();
			dirty = true;
			refresh();
		});
	}

	void endAttempt()
	{
		clientThread.invokeLater(() ->
		{
			Attempt a = active();
			if (a != null)
			{
				end(a, "Ended by player");
				refresh();
			}
		});
	}

	void skipBoss()
	{
		clientThread.invokeLater(() ->
		{
			Attempt a = active();
			if (a == null || a.rung >= ladder.rungs().size())
			{
				return;
			}
			Ladder.Rung r = ladder.rungs().get(a.rung);
			if (a.closingRung >= 0)
			{
				closeRung(a);
			}
			ruleFlag(a, "SKIP", "Skipped boss " + r.number() + " " + r.title(), 0);
			a.finishRung(r, System.currentTimeMillis());
			closeRung(a, false);
			refresh();
		});
	}

	/** Back to zero: every attempt is moved aside (kept on disk) and the next one is #1. */
	void resetAll()
	{
		clientThread.invokeLater(() ->
		{
			LadderStore s = store;
			if (s == null || state == null)
			{
				chat("Log in first.");
				return;
			}
			int had = state.history.size() + (state.current != null && state.current.active() ? 1 : 0);
			state = new LadderStore.State();
			ladder = null;
			lastKillTick.clear();
			shots.clear();
			closeAtTick = -1;
			hint = "";
			saveDue = false;
			String json = gson.toJson(state);
			io.submit(() ->
			{
				Filepath to = s.archive(System.currentTimeMillis());
				s.save(json);
				String where = to == null ? "" : " Old attempts were kept in " + to.getFileName() + ".";
				clientThread.invokeLater(() -> chat("Reset: " + had + " attempt" + (had == 1 ? "" : "s") + " cleared, the next one is #1." + where));
			});
			dirty = true;
			refresh();
		});
	}

	/**
	 * Settles what's owed to the starting bank out of the run's coins in the bank, if they cover it. Done as a
	 * boss starts: until then the amount is only set aside, so putting the items back still clears it.
	 */
	private void settle(Attempt a)
	{
		long paid = a.payBack();
		if (paid <= 0)
		{
			return;
		}
		log(a, "PAYBACK", "Paid the starting bank back " + Money.gp(paid) + " out of the run's own coins in the bank (" + Money.gp(a.runCoinsInBank()) + " of them left)");
		for (Attempt.Flag f : a.flags)
		{
			if ("outside".equals(f.kind) && !f.approved)
			{
				f.approved = true;
				f.text += ". Paid back in coins";
			}
		}
		chat("Paid your bank back " + Money.exact(paid) + " from the run's coins in the bank.");
		dirty = true;
		requestSave();
	}

	/** "Sell back" on an item in the run's bank: it goes back to the starting bank for the coins paid for it. */
	void sellBack(int id, long n)
	{
		clientThread.invokeLater(() ->
		{
			Attempt a = active();
			if (a == null)
			{
				return;
			}
			long[] r = a.sellBack(id, n, x -> price(a, x));
			if (r[0] <= 0)
			{
				return;
			}
			log(a, "SELLBACK", "Sold back to the starting bank: " + r[0] + " x " + name(id) + " for " + Money.gp(r[1]));
			chat("Sold " + r[0] + " x " + name(id) + " back to your bank for " + Money.exact(r[1]) + " gp.");
			dirty = true;
			requestSave();
			refresh();
		});
	}

	void setGeAck(boolean ack)
	{
		clientThread.invokeLater(() ->
		{
			geAck = ack;
			dirty = true;
			refresh();
		});
	}

	void approveFlag(int index)
	{
		clientThread.invokeLater(() ->
		{
			Attempt a = state == null ? null : state.current;
			if (a == null || index < 0 || index >= a.flags.size() || a.flags.get(index).approved)
			{
				return;
			}
			a.flags.get(index).approved = true;
			log(a, "APPROVE", "Approved: " + a.flags.get(index).text);
			saveNow();
			dirty = true;
			refresh();
		});
	}

	void verifyLog()
	{
		Attempt a = state == null ? null : state.current;
		LadderStore s = store;
		if (a == null || s == null)
		{
			return;
		}
		int n = a.number, seq = a.logSeq;
		String lastHash = a.logHash;
		io.submit(() ->
		{
			List<RunLog.Entry> entries = s.readLog(n);
			int bad = RunLog.verify(entries);
			List<String> shots = s.shotProblems(n, entries);
			RunLog.Entry last = entries.isEmpty() ? null : entries.get(entries.size() - 1);
			String msg;
			if (bad >= 0)
			{
				msg = "Attempt #" + n + " log was changed at entry " + bad + ".";
			}
			else if (last == null ? seq > 0 : last.seq != seq || !last.hash.equals(lastHash))
			{
				msg = "Attempt #" + n + " log is missing entries: it ends at " + (last == null ? 0 : last.seq) + " of " + seq + ".";
			}
			else if (!shots.isEmpty())
			{
				msg = "Attempt #" + n + " log checks out, but " + shots.size() + " screenshot" + (shots.size() == 1 ? "" : "s") + " don't: " + String.join(", ", shots.subList(0, Math.min(3, shots.size()))) + ".";
			}
			else
			{
				msg = "Attempt #" + n + " log checks out: " + entries.size() + " entries and every screenshot match.";
			}
			clientThread.invokeLater(() -> chat(msg));
		});
	}

	/** Screenshots: pick one from this attempt's folder and it opens in a window. */
	void openFolder()
	{
		Attempt a = state == null ? null : state.current;
		LadderStore s = store;
		if (s == null)
		{
			return;
		}
		Filepath d = a != null ? s.attemptDir(a.number) : s.dir();
		io.submit(() ->
		{
			try
			{
				d.createDirectories();
			}
			catch (IOException e)
			{
				log.warn("Boss Ladder: couldn't make {}", d, e);
				return;
			}
			SwingUtilities.invokeLater(() ->
			{
				List<Filepath> picked = new Filepath.Chooser()
					.setIsOpen()
					.setAcceptsFiles()
					.setDialogTitle("Boss Ladder screenshots")
					.setCurrentDirectory(d)
					.addExtensionFilter("Screenshots (png)", "png")
					.showDialog(panel);
				if (picked == null || picked.isEmpty())
				{
					return;
				}
				Filepath f = picked.get(0);
				io.submit(() ->
				{
					try (InputStream in = f.openInputStream())
					{
						BufferedImage img = ImageIO.read(in);
						if (img != null)
						{
							SwingUtilities.invokeLater(() -> showShot(f.getFileName(), img));
						}
					}
					catch (IOException e)
					{
						log.warn("Boss Ladder: couldn't open {}", f, e);
					}
				});
			});
		});
	}

	private void showShot(String title, BufferedImage img)
	{
		JDialog w = new JDialog(SwingUtilities.getWindowAncestor(panel), title);
		w.add(new JScrollPane(new JLabel(new ImageIcon(img))));
		w.pack();
		java.awt.Dimension max = new java.awt.Dimension(1200, 800);
		w.setSize(Math.min(w.getWidth(), max.width), Math.min(w.getHeight(), max.height));
		w.setLocationRelativeTo(panel);
		w.setVisible(true);
	}

	// ---------------------------------------------------------------- log, screenshots, Discord

	private void log(Attempt a, String type, String text)
	{
		RunLog.Entry e = RunLog.next(a, System.currentTimeMillis(), type, text, null, null);
		String line = gson.toJson(e);
		int n = a.number;
		LadderStore s = store;
		io.submit(() -> s.appendLog(n, line));
		if (!"SHOT".equals(type))
		{
			a.recent.add(0, text);
		}
		while (a.recent.size() > 500)
		{
			a.recent.remove(a.recent.size() - 1);
		}
		dirty = true;
	}

	private boolean webhookOn()
	{
		return config.webhook() && DiscordPoster.validUrl(config.webhookUrl());
	}

	private void shot(Attempt a, String kind, String title, String text, int color, boolean post, int delayTicks)
	{
		Shot s = new Shot();
		s.due = tick + delayTicks;
		s.attempt = a.number;
		s.kind = kind;
		s.title = title;
		s.text = text;
		s.color = color;
		s.post = post && webhookOn();
		shots.add(s);
	}

	private void capture(Shot s)
	{
		LadderStore st = store;
		if (st == null)
		{
			return;
		}
		drawManager.requestNextFrameListener(img ->
		{
			BufferedImage game = ImageUtil.bufferedImageFromImage(img);
			if (config.shotPanel() && panelOpen)
			{
				// the panel is Swing: draw it on the Swing thread, then save as usual
				SwingUtilities.invokeLater(() ->
				{
					BufferedImage both = withPanel(game);
					io.submit(() -> saveShot(s, st, both));
				});
			}
			else
			{
				io.submit(() -> saveShot(s, st, game));
			}
		});
	}

	/** The game with the Boss Ladder panel, as it looks in the sidebar, drawn on its right. */
	private BufferedImage withPanel(BufferedImage game)
	{
		java.awt.Component side = panel == null ? null : panel.getWrappedPanel();
		if (side == null || !side.isShowing() || side.getWidth() <= 0 || side.getHeight() <= 0)
		{
			return game;
		}
		int h = Math.max(game.getHeight(), side.getHeight());
		BufferedImage out = new BufferedImage(game.getWidth() + side.getWidth(), h, BufferedImage.TYPE_INT_RGB);
		Graphics2D g = out.createGraphics();
		try
		{
			g.setColor(new Color(30, 30, 30));
			g.fillRect(0, 0, out.getWidth(), h);
			g.drawImage(game, 0, 0, null);
			g.translate(game.getWidth(), 0);
			side.printAll(g);
		}
		finally
		{
			g.dispose();
		}
		return out;
	}

	private void saveShot(Shot s, LadderStore st, BufferedImage bi)
	{
		byte[] png;
		try (ByteArrayOutputStream out = new ByteArrayOutputStream())
		{
			ImageIO.write(bi, "png", out);
			png = out.toByteArray();
		}
		catch (IOException e)
		{
			log.debug("Boss Ladder: screenshot failed", e);
			return;
		}
		String sha = RunLog.sha256(png);
		String file = String.format(Locale.ROOT, "%d-%s.png", System.currentTimeMillis(), s.kind);
		st.saveShot(s.attempt, file, png);
		if (s.post)
		{
			poster.post(config.webhookUrl(), s.title, s.text, s.color, png);
		}
		clientThread.invokeLater(() ->
		{
			Attempt a = state == null ? null : state.current;
			if (a != null && a.number == s.attempt && store == st)
			{
				RunLog.Entry e = RunLog.next(a, System.currentTimeMillis(), "SHOT", s.title, file, sha);
				String line = gson.toJson(e);
				io.submit(() -> st.appendLog(s.attempt, line));
				requestSave();
			}
		});
	}

	/** Whether the Boss Ladder panel is the one open in the sidebar: chat messages and panel updates only then. */
	private volatile boolean panelOpen;

	void panelShown(boolean open)
	{
		panelOpen = open;
		if (open)
		{
			clientThread.invokeLater(() ->
			{
				lastPanelKey = null;
				dirty = true;
				refresh();
			});
		}
	}

	private void chat(String text)
	{
		if (!panelOpen)
		{
			return; // still in the log; chat only while the panel is open
		}
		chatMessageManager.queue(QueuedMessage.builder().type(ChatMessageType.GAMEMESSAGE)
			.runeLiteFormattedMessage("<col=e0b84a>Boss Ladder:</col> " + text).build());
	}

	private View.Item item(Attempt a, int id, long qty, double chance)
	{
		View.Item it = new View.Item();
		it.id = id;
		it.name = name(id);
		it.qty = qty;
		it.value = price(a, id) * qty;
		it.rate = Luck.rate(chance);
		it.spoon = Luck.spoon(chance);
		return it;
	}

	private static String onOff(boolean b)
	{
		return b ? "on" : "off";
	}

	// ---------------------------------------------------------------- the view

	private void refresh()
	{
		View v = new View();
		v.loggedIn = state != null;
		Attempt a = state == null ? null : state.current;
		if (a != null && ladder != null)
		{
			v.hasAttempt = true;
			v.active = a.active();
			v.attempt = a.number;
			v.endReason = a.endReason;
			v.bossCount = ladder.bossCount();
			List<Ladder.Rung> rungs = ladder.rungs();
			for (Attempt.RungResult r : a.results)
			{
				v.bossesDone += r.index < rungs.size() ? rungs.get(r.index).bosses.size() : 1;
			}
			StringBuilder go = new StringBuilder();
			for (int i = Math.max(0, a.closingRung >= 0 ? a.closingRung + 1 : a.rung); i < rungs.size(); i++)
			{
				go.append(go.length() == 0 ? "" : "\n").append(rungs.get(i).number()).append(" ").append(rungs.get(i).title());
			}
			v.toGo = go.toString();
			long ran = (a.active() ? System.currentTimeMillis() : a.endedAt) - a.startedAt;
			v.elapsed = Money.duration(ran);
			v.elapsedMin = Money.minutes(ran);
			if (a.rung < rungs.size())
			{
				Ladder.Rung r = rungs.get(a.rung);
				// grouped bosses (the Dagannoth Kings) are up at once, each on his own rung
				List<Ladder.Rung> w = ladder.window(a.rung);
				List<Ladder.Boss> up = new ArrayList<>();
				for (Ladder.Rung x : w)
				{
					up.addAll(x.bosses);
				}
				boolean group = up.size() > 1;
				v.number = w.size() > 1 ? r.number() + "-" + (w.get(w.size() - 1).firstNumber) : r.number();
				v.title = r.shownTitle();
				v.combat = r.combat();
				List<String> k = new ArrayList<>();
				List<String> left = new ArrayList<>();
				for (Ladder.Boss b : up)
				{
					int got = a.kills.getOrDefault(b.name, 0);
					k.add((group ? b.name.replace("Dagannoth ", "") + " " : "") + got + "/" + a.killsPerBoss);
					if (group)
					{
						View.BossLine line = new View.BossLine();
						line.name = b.shown();
						line.kills = got + "/" + a.killsPerBoss;
						line.done = got >= a.killsPerBoss;
						v.bossLines.add(line);
						if (!line.done)
						{
							left.add(b.shown().replace("Dagannoth ", ""));
						}
					}
				}
				v.kills = String.join(" · ", k);
				if (group && !left.isEmpty())
				{
					// the overlay box is small: just the ones still to kill ("Prime · Rex · Supreme")
					v.title = String.join(" · ", left);
				}
				int after = a.rung + w.size();
				v.next = after < rungs.size() ? rungs.get(after).number() + " " + rungs.get(after).shownTitle() : "";
			}
			else
			{
				v.number = "Done";
				v.title = "Ladder complete";
			}
			if (a.active())
			{
				Map<Integer, Long> owned = owned(a);
				v.total = a.currentTotal(owned, x -> price(a, x));
				v.owed = a.owed;
				v.canPay = Math.min(a.owed, a.runCoinsInBank());
				v.gp = a.gp(owned);
				v.supplies = a.supplies(v.total);
				checkMoney(a, v);
			}
			else if (!state.history.isEmpty() && state.history.get(0).number == a.number)
			{
				v.total = state.history.get(0).total;
			}
			v.closing = a.closingRung >= 0;
			if (v.closing)
			{
				v.loot = a.closingLoot;
			}
			else if (a.rungLoot > 0 || a.results.isEmpty())
			{
				v.loot = a.rungLoot;
			}
			else
			{
				v.loot = a.results.get(a.results.size() - 1).loot;
				v.lootIsLast = true;
			}
			v.outside = a.outside;
			v.banked = banked(a);
			v.bankedValue = a.potionValue + v.banked.stream().mapToLong(it -> it.value).sum();
			v.openFlags = a.openFlags();
			for (int i = 0; i < a.flags.size(); i++)
			{
				View.FlagRow f = new View.FlagRow();
				f.index = i;
				f.text = a.flags.get(i).text;
				f.approved = a.flags.get(i).approved;
				v.flags.add(f);
			}
			LadderStore.Summary pb = personalBest(a.number);
			if (pb != null)
			{
				v.pb = "PB: attempt #" + pb.number + ", " + pb.bossesDone + "/" + pb.bossCount + " bosses";
			}
			for (int i = 0; i < a.results.size(); i++)
			{
				Attempt.RungResult r = a.results.get(i);
				View.Split sp = new View.Split();
				sp.number = r.number;
				sp.title = r.title;
				long t = r.killedAt - a.startedAt;
				sp.time = Money.duration(t);
				if (pb != null && i < pb.splits.size())
				{
					long d = t - pb.splits.get(i);
					sp.ahead = d <= 0;
					sp.delta = (d <= 0 ? "-" : "+") + Money.duration(Math.abs(d));
				}
				sp.loot = r.loot;
				sp.supplies = r.supplies;
				sp.luck = Luck.percent(r.loot, r.expected);
				sp.net = r.loot - r.supplies;
				String bossName = r.index < ladder.rungs().size() ? ladder.rungs().get(r.index).bosses.get(0).name : r.title;
				long usedValue = 0;
				Map<String, Map<Integer, Long>> by = r.dropsBy.isEmpty() ? java.util.Collections.singletonMap(bossName, r.drops) : r.dropsBy;
				for (Map.Entry<String, Map<Integer, Long>> g : by.entrySet())
				{
					List<View.Item> group = new ArrayList<>();
					for (Map.Entry<Integer, Long> e : g.getValue().entrySet())
					{
						View.Item it = item(a, e.getKey(), e.getValue(), luck == null ? 0 : luck.chance(g.getKey(), e.getKey()));
						it.from = by.size() > 1 ? g.getKey() : "";
						group.add(it);
					}
					group.sort((x, y) -> Long.compare(y.value, x.value));
					sp.drops.addAll(group);
				}
				for (Map.Entry<Integer, Long> e : r.used.entrySet())
				{
					View.Item it = item(a, e.getKey(), e.getValue(), 0);
					usedValue += it.value;
					sp.used.add(it);
				}
				sp.used.sort((x, y) -> Long.compare(y.value, x.value));
				sp.other = r.used.isEmpty() ? 0 : r.supplies - usedValue;
				if (r.index < ladder.rungs().size())
				{
					sp.icon = icons.getOrDefault(bossName, 0);
				}
				v.splits.add(sp);
			}
			long[] lk = a.luck();
			v.luckLoot = lk[0];
			v.luckExpected = lk[1];
			v.luck = Luck.percent(lk[0], lk[1]);
			// the panel shows the newest LOG_SHOWN lines; passing all 500 only made the change check slower
			v.recent.addAll(a.recent.subList(0, Math.min(LadderPanel.LOG_SHOWN, a.recent.size())));
			v.recentTotal = a.recent.size();
		}
		if (state != null)
		{
			for (LadderStore.Summary s : state.history)
			{
				View.Past p = new View.Past();
				p.number = s.number;
				p.line = "#" + s.number + ": " + s.bossesDone + "/" + s.bossCount + " bosses" + (s.lastBoss != null ? " (to " + s.lastBoss + ")" : "")
					+ ", " + Money.duration(s.endedAt - s.startedAt) + ", loot " + Money.gp(s.loot) + (s.luckExpected > 0 ? " (luck " + Luck.percent(s.luckLoot, s.luckExpected) + ")" : "") + ". " + s.endReason + (s.flags > 0 ? " · " + s.flags + " flags" : "");
				v.history.add(p);
			}
		}
		v.hint = hint;
		if (state != null && active() == null)
		{
			v.ready = notReady();
			List<String> ge = geOffersText();
			v.geOffers = ge.isEmpty() ? "" : String.join(", ", ge.subList(0, Math.min(3, ge.size()))) + (ge.size() > 3 ? ", +" + (ge.size() - 3) + " more" : "");
			v.geAck = geAck;
			if (v.ready.isEmpty())
			{
				v.hint = "";
			}
		}
		v.nextAttempt = state == null ? 1 : state.nextAttempt;
		view = v;
		dirty = false;
		// Only rebuild the panel when it's open and something on it changed: rebuilding it repaints the whole client.
		LadderPanel p = panel;
		if (p == null || !panelOpen)
		{
			return;
		}
		String key = gson.toJson(v);
		if (!key.equals(lastPanelKey))
		{
			lastPanelKey = key;
			SwingUtilities.invokeLater(() -> p.update(v));
		}
	}

	/** Money that came from nowhere, or more spent than earned, gets flagged (once per boss). */
	private void checkMoney(Attempt a, View v)
	{
		if (a.closingRung >= 0 || geBusy() || tick < geTrustTick)
		{
			return;
		}
		long tol = Math.max(25_000, a.rungLoot / 20);
		long excess = -v.supplies;
		if (excess > tol && excess > a.flaggedExcess + tol)
		{
			a.flaggedExcess = excess;
			ruleFlag(a, "GAIN", "Wealth up " + Money.gp(excess) + " with no boss loot to explain it (picked-up items, trades, skilling?)", excess);
		}
		if (v.gp < -tol && !a.overBudgetFlagged)
		{
			a.overBudgetFlagged = true;
			ruleFlag(a, "BUDGET", "Spent " + Money.gp(-v.gp) + " more GP than the bosses gave", -v.gp);
		}
	}

	private LadderStore.Summary personalBest(int exclude)
	{
		LadderStore.Summary best = null;
		for (LadderStore.Summary s : state.history)
		{
			if (s.number == exclude || s.splits.isEmpty())
			{
				continue;
			}
			if (best == null || s.bossesDone > best.bossesDone
				|| (s.bossesDone == best.bossesDone && s.splits.get(s.splits.size() - 1) < best.splits.get(best.splits.size() - 1)))
			{
				best = s;
			}
		}
		return best;
	}

	private static BufferedImage icon()
	{
		BufferedImage img = new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);
		Graphics2D g = img.createGraphics();
		g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
		g.setColor(GOLD);
		g.fillRect(3, 1, 2, 14);
		g.fillRect(11, 1, 2, 14);
		for (int y = 3; y <= 13; y += 4)
		{
			g.fillRect(5, y, 6, 2);
		}
		g.dispose();
		return img;
	}
}
