package com.bossladder;

import net.runelite.client.config.Config;
import net.runelite.client.config.ConfigGroup;
import net.runelite.client.config.ConfigItem;
import net.runelite.client.config.ConfigSection;
import net.runelite.client.config.Range;

@ConfigGroup(BossLadderConfig.GROUP)
public interface BossLadderConfig extends Config
{
	String GROUP = "bossladder";

	@ConfigSection(name = "Ladder rules", description = "Kills per boss and what ends an attempt. Changes apply from the next attempt.", position = 0)
	String rules = "rules";

	@ConfigSection(name = "Run boxes", description = "The boss and money boxes on screen", position = 1)
	String display = "display";

	@ConfigSection(name = "Bosses", description = "Which bosses are on the ladder. Changes apply from the next attempt.", position = 2, closedByDefault = true)
	String bosses = "bosses";

	@ConfigSection(name = "Bosses: Wilderness", description = "Wilderness bosses on the ladder", position = 3, closedByDefault = true)
	String bossesWilderness = "bossesWilderness";

	@ConfigSection(name = "Bosses: raids", description = "Raids on the ladder, soloed", position = 4, closedByDefault = true)
	String bossesRaids = "bossesRaids";

	@ConfigSection(name = "Bosses: Slayer task", description = "Bosses only fought on a Slayer task (off by default)", position = 5, closedByDefault = true)
	String bossesSlayer = "bossesSlayer";

	@ConfigSection(name = "Bosses: need an item", description = "Bosses that need an item or setup first (off by default)", position = 6, closedByDefault = true)
	String bossesExtra = "bossesExtra";

	@ConfigSection(name = "Proof", description = "Screenshots kept with each attempt", position = 7)
	String proof = "proof";

	@ConfigSection(name = "Discord", description = "Post the run to a Discord channel as it happens", position = 8, closedByDefault = true)
	String discord = "discord";

	@ConfigItem(keyName = "killsPerBoss", name = "Kills per boss", description = "Kills of each boss before the ladder moves on. The usual rule is one: any extra kill is flagged", section = rules, position = 0)
	@Range(min = 1, max = 50)
	default int killsPerBoss()
	{
		return 1;
	}

	@ConfigItem(keyName = "pvmDeathEnds", name = "PvM death ends the attempt", description = "Dying to a boss or any monster ends the attempt", section = rules, position = 6)
	default boolean pvmDeathEnds()
	{
		return true;
	}

	@ConfigItem(keyName = "pkDeathEnds", name = "PK death ends the attempt", description = "Dying to another player (Wilderness or a PvP world) ends the attempt", section = rules, position = 7)
	default boolean pkDeathEnds()
	{
		return false;
	}

	@ConfigItem(keyName = "safeDeathsEnd", name = "Safe deaths end the attempt", description = "Fight Caves, Inferno, Gauntlet and Colosseum deaths, where nothing is lost", section = rules, position = 8)
	default boolean safeDeathsEnd()
	{
		return true;
	}

	@ConfigItem(keyName = "valueShards", name = "Value crystal shards", description = "Count crystal shards and dust at what they make as divine super combat potions,"
		+ " so Gauntlet and Zalcano shards count as loot and turning them into divines isn't flagged", section = rules, position = 9)
	default boolean valueShards()
	{
		return true;
	}

	@ConfigItem(keyName = "freeTeleports", name = "Teleports are free", description = "Teleport tabs, scrolls, teleport jewellery (glory, dueling, games necklace...) and diary teleport items are worth nothing to the ladder:"
		+ " taking them from your starting bank isn't charged or flagged, and using them isn't counted as supplies", section = rules, position = 10)
	default boolean freeTeleports()
	{
		return true;
	}

	@ConfigItem(keyName = "showOverlay", name = "Show the run boxes", description = "Boss number, current total, loot and supplies on screen", section = display, position = 0)
	default boolean showOverlay()
	{
		return true;
	}

	@ConfigItem(keyName = "overlaySize", name = "Box size", description = "Small, Medium or Large. Small shows just the numbers: hover over the boxes for the rest", section = display, position = 1)
	default OverlaySize overlaySize()
	{
		return OverlaySize.SMALL;
	}

	@ConfigItem(keyName = "shotDrops", name = "Boss drops", description = "Screenshot every ladder boss drop", section = proof, position = 0)
	default boolean shotDrops()
	{
		return true;
	}

	@ConfigItem(keyName = "shotDeaths", name = "Deaths", description = "Screenshot deaths", section = proof, position = 1)
	default boolean shotDeaths()
	{
		return true;
	}

	@ConfigItem(keyName = "shotPanel", name = "Include the panel", description = "Add the Boss Ladder panel beside the game in screenshots (when the panel is open)", section = proof, position = 3)
	default boolean shotPanel()
	{
		return true;
	}

	@ConfigItem(keyName = "shotPurchases", name = "Purchases", description = "Screenshot finished GE buys and shop buys", section = proof, position = 2)
	default boolean shotPurchases()
	{
		return false;
	}

	@ConfigItem(keyName = "webhook", name = "Post to Discord", description = "Post each boss's drop, the end of an attempt, and starting a boss with starting-bank items, under your name, to a Discord channel webhook. Everything else stays in the log",
		warning = "This feature submits your IP address to a 3rd-party server not controlled or verified by RuneLite developers",
		section = discord, position = 0)
	default boolean webhook()
	{
		return false;
	}

	@ConfigItem(keyName = "webhookUrl", name = "Webhook URL", description = "The channel's webhook (Discord: Edit Channel, Integrations, Webhooks)", secret = true, section = discord, position = 1)
	default String webhookUrl()
	{
		return "";
	}

	@ConfigItem(keyName = "postPurchases", name = "Post purchases", description = "Also post every buy (can be a lot)", section = discord, position = 2)
	default boolean postPurchases()
	{
		return false;
	}

	// BOSSES (generated by tools/boss-settings.mjs)

	@ConfigItem(keyName = "boss_brutus", name = "Brutus", description = "On the ladder", section = bosses, position = 1)
	default boolean bossBrutus()
	{
		return Ladder.onByDefault("Brutus");
	}

	@ConfigItem(keyName = "boss_obor", name = "Obor", description = "On the ladder", section = bosses, position = 2)
	default boolean bossObor()
	{
		return Ladder.onByDefault("Obor");
	}

	@ConfigItem(keyName = "boss_barrows", name = "Barrows", description = "On the ladder", section = bosses, position = 3)
	default boolean bossBarrows()
	{
		return Ladder.onByDefault("Barrows");
	}

	@ConfigItem(keyName = "boss_bryophyta", name = "Bryophyta", description = "On the ladder", section = bosses, position = 4)
	default boolean bossBryophyta()
	{
		return Ladder.onByDefault("Bryophyta");
	}

	@ConfigItem(keyName = "boss_gemstone_crab", name = "Gemstone Crab", description = "On the ladder", section = bosses, position = 5)
	default boolean bossGemstoneCrab()
	{
		return Ladder.onByDefault("Gemstone Crab");
	}

	@ConfigItem(keyName = "boss_mimic", name = "Mimic", description = "Needs a clue casket", section = bossesExtra, position = 1)
	default boolean bossMimic()
	{
		return Ladder.onByDefault("Mimic");
	}

	@ConfigItem(keyName = "boss_chaos_fanatic", name = "Chaos Fanatic", description = "Wilderness boss", section = bossesWilderness, position = 1)
	default boolean bossChaosFanatic()
	{
		return Ladder.onByDefault("Chaos Fanatic");
	}

	@ConfigItem(keyName = "boss_crazy_archaeologist", name = "Crazy Archaeologist", description = "Wilderness boss", section = bossesWilderness, position = 2)
	default boolean bossCrazyArchaeologist()
	{
		return Ladder.onByDefault("Crazy Archaeologist");
	}

	@ConfigItem(keyName = "boss_scorpia", name = "Scorpia", description = "Wilderness boss", section = bossesWilderness, position = 3)
	default boolean bossScorpia()
	{
		return Ladder.onByDefault("Scorpia");
	}

	@ConfigItem(keyName = "boss_giant_mole", name = "Giant Mole", description = "On the ladder", section = bosses, position = 6)
	default boolean bossGiantMole()
	{
		return Ladder.onByDefault("Giant Mole");
	}

	@ConfigItem(keyName = "boss_shellbane_gryphon", name = "Shellbane Gryphon", description = "Only fought on a Slayer task", section = bossesSlayer, position = 1)
	default boolean bossShellbaneGryphon()
	{
		return Ladder.onByDefault("Shellbane Gryphon");
	}

	@ConfigItem(keyName = "boss_scurrius", name = "Scurrius", description = "On the ladder", section = bosses, position = 7)
	default boolean bossScurrius()
	{
		return Ladder.onByDefault("Scurrius");
	}

	@ConfigItem(keyName = "boss_amoxliatl", name = "Amoxliatl", description = "On the ladder", section = bosses, position = 8)
	default boolean bossAmoxliatl()
	{
		return Ladder.onByDefault("Amoxliatl");
	}

	@ConfigItem(keyName = "boss_calvar_ion", name = "Calvar'ion", description = "Wilderness boss", section = bossesWilderness, position = 4)
	default boolean bossCalvarion()
	{
		return Ladder.onByDefault("Calvar'ion");
	}

	@ConfigItem(keyName = "boss_deranged_archaeologist", name = "Deranged Archaeologist", description = "On the ladder", section = bosses, position = 9)
	default boolean bossDerangedArchaeologist()
	{
		return Ladder.onByDefault("Deranged Archaeologist");
	}

	@ConfigItem(keyName = "boss_king_black_dragon", name = "King Black Dragon", description = "On the ladder", section = bosses, position = 10)
	default boolean bossKingBlackDragon()
	{
		return Ladder.onByDefault("King Black Dragon");
	}

	@ConfigItem(keyName = "boss_hespori", name = "Hespori", description = "Needs a grown Hespori seed (65 Farming)", section = bossesExtra, position = 2)
	default boolean bossHespori()
	{
		return Ladder.onByDefault("Hespori");
	}

	@ConfigItem(keyName = "boss_kraken", name = "Kraken", description = "Only fought on a Slayer task", section = bossesSlayer, position = 2)
	default boolean bossKraken()
	{
		return Ladder.onByDefault("Kraken");
	}

	@ConfigItem(keyName = "boss_thermonuclear_smoke_devil", name = "Thermonuclear Smoke Devil", description = "Only fought on a Slayer task", section = bossesSlayer, position = 3)
	default boolean bossThermonuclearSmokeDevil()
	{
		return Ladder.onByDefault("Thermonuclear Smoke Devil");
	}

	@ConfigItem(keyName = "boss_spindel", name = "Spindel", description = "Wilderness boss", section = bossesWilderness, position = 5)
	default boolean bossSpindel()
	{
		return Ladder.onByDefault("Spindel");
	}

	@ConfigItem(keyName = "boss_dagannoth_prime", name = "Dagannoth Prime", description = "On the ladder", section = bosses, position = 11)
	default boolean bossDagannothPrime()
	{
		return Ladder.onByDefault("Dagannoth Prime");
	}

	@ConfigItem(keyName = "boss_dagannoth_rex", name = "Dagannoth Rex", description = "On the ladder", section = bosses, position = 12)
	default boolean bossDagannothRex()
	{
		return Ladder.onByDefault("Dagannoth Rex");
	}

	@ConfigItem(keyName = "boss_dagannoth_supreme", name = "Dagannoth Supreme", description = "On the ladder", section = bosses, position = 13)
	default boolean bossDagannothSupreme()
	{
		return Ladder.onByDefault("Dagannoth Supreme");
	}

	@ConfigItem(keyName = "boss_chaos_elemental", name = "Chaos Elemental", description = "Wilderness boss", section = bossesWilderness, position = 6)
	default boolean bossChaosElemental()
	{
		return Ladder.onByDefault("Chaos Elemental");
	}

	@ConfigItem(keyName = "boss_cerberus", name = "Cerberus", description = "Only fought on a Slayer task", section = bossesSlayer, position = 4)
	default boolean bossCerberus()
	{
		return Ladder.onByDefault("Cerberus");
	}

	@ConfigItem(keyName = "boss_sarachnis", name = "Sarachnis", description = "On the ladder", section = bosses, position = 14)
	default boolean bossSarachnis()
	{
		return Ladder.onByDefault("Sarachnis");
	}

	@ConfigItem(keyName = "boss_artio", name = "Artio", description = "Wilderness boss", section = bossesWilderness, position = 7)
	default boolean bossArtio()
	{
		return Ladder.onByDefault("Artio");
	}

	@ConfigItem(keyName = "boss_skotizo", name = "Skotizo", description = "Needs a dark totem", section = bossesExtra, position = 3)
	default boolean bossSkotizo()
	{
		return Ladder.onByDefault("Skotizo");
	}

	@ConfigItem(keyName = "boss_grotesque_guardians", name = "Grotesque Guardians", description = "Only fought on a Slayer task", section = bossesSlayer, position = 5)
	default boolean bossGrotesqueGuardians()
	{
		return Ladder.onByDefault("Grotesque Guardians");
	}

	@ConfigItem(keyName = "boss_moons_of_peril", name = "Moons of Peril", description = "On the ladder", section = bosses, position = 15)
	default boolean bossMoonsOfPeril()
	{
		return Ladder.onByDefault("Moons of Peril");
	}

	@ConfigItem(keyName = "boss_kalphite_queen", name = "Kalphite Queen", description = "On the ladder", section = bosses, position = 16)
	default boolean bossKalphiteQueen()
	{
		return Ladder.onByDefault("Kalphite Queen");
	}

	@ConfigItem(keyName = "boss_zalcano", name = "Zalcano", description = "Skilling boss", section = bosses, position = 17)
	default boolean bossZalcano()
	{
		return Ladder.onByDefault("Zalcano");
	}

	@ConfigItem(keyName = "boss_abyssal_sire", name = "Abyssal Sire", description = "Only fought on a Slayer task", section = bossesSlayer, position = 6)
	default boolean bossAbyssalSire()
	{
		return Ladder.onByDefault("Abyssal Sire");
	}

	@ConfigItem(keyName = "boss_royal_titans", name = "Royal Titans", description = "On the ladder", section = bosses, position = 18)
	default boolean bossRoyalTitans()
	{
		return Ladder.onByDefault("Royal Titans");
	}

	@ConfigItem(keyName = "boss_theatre_of_blood_entry_mode", name = "Theatre of Blood (entry)", description = "Entry mode, placed by its monsters' levels (Verzik 425)", section = bossesRaids, position = 1)
	default boolean bossTheatreOfBloodEntryMode()
	{
		return Ladder.onByDefault("Theatre of Blood: Entry Mode");
	}

	@ConfigItem(keyName = "boss_alchemical_hydra", name = "Alchemical Hydra", description = "Only fought on a Slayer task", section = bossesSlayer, position = 7)
	default boolean bossAlchemicalHydra()
	{
		return Ladder.onByDefault("Alchemical Hydra");
	}

	@ConfigItem(keyName = "boss_vet_ion", name = "Vet'ion", description = "Wilderness boss", section = bossesWilderness, position = 8)
	default boolean bossVetion()
	{
		return Ladder.onByDefault("Vet'ion");
	}

	@ConfigItem(keyName = "boss_venenatis", name = "Venenatis", description = "Wilderness boss", section = bossesWilderness, position = 9)
	default boolean bossVenenatis()
	{
		return Ladder.onByDefault("Venenatis");
	}

	@ConfigItem(keyName = "boss_callisto", name = "Callisto", description = "Wilderness boss", section = bossesWilderness, position = 10)
	default boolean bossCallisto()
	{
		return Ladder.onByDefault("Callisto");
	}

	@ConfigItem(keyName = "boss_tombs_of_amascut", name = "Tombs of Amascut (150 invocation)", description = "Raid level 150 to 299 (the normal kill count). Entry mode doesn't count", section = bossesRaids, position = 2)
	default boolean bossTombsOfAmascut()
	{
		return Ladder.onByDefault("Tombs of Amascut");
	}

	@ConfigItem(keyName = "boss_kree_arra", name = "Kree'arra", description = "On the ladder", section = bosses, position = 19)
	default boolean bossKreearra()
	{
		return Ladder.onByDefault("Kree'arra");
	}

	@ConfigItem(keyName = "boss_commander_zilyana", name = "Commander Zilyana", description = "On the ladder", section = bosses, position = 20)
	default boolean bossCommanderZilyana()
	{
		return Ladder.onByDefault("Commander Zilyana");
	}

	@ConfigItem(keyName = "boss_general_graardor", name = "General Graardor", description = "On the ladder", section = bosses, position = 21)
	default boolean bossGeneralGraardor()
	{
		return Ladder.onByDefault("General Graardor");
	}

	@ConfigItem(keyName = "boss_the_hueycoatl", name = "The Hueycoatl", description = "On the ladder", section = bosses, position = 22)
	default boolean bossTheHueycoatl()
	{
		return Ladder.onByDefault("The Hueycoatl");
	}

	@ConfigItem(keyName = "boss_k_ril_tsutsaroth", name = "K'ril Tsutsaroth", description = "On the ladder", section = bosses, position = 23)
	default boolean bossKrilTsutsaroth()
	{
		return Ladder.onByDefault("K'ril Tsutsaroth");
	}

	@ConfigItem(keyName = "boss_the_gauntlet", name = "The Gauntlet", description = "On the ladder", section = bosses, position = 24)
	default boolean bossTheGauntlet()
	{
		return Ladder.onByDefault("The Gauntlet");
	}

	@ConfigItem(keyName = "boss_tztok_jad", name = "TzTok-Jad", description = "On the ladder", section = bosses, position = 25)
	default boolean bossTzTokJad()
	{
		return Ladder.onByDefault("TzTok-Jad");
	}

	@ConfigItem(keyName = "boss_zulrah", name = "Zulrah", description = "On the ladder", section = bosses, position = 26)
	default boolean bossZulrah()
	{
		return Ladder.onByDefault("Zulrah");
	}

	@ConfigItem(keyName = "boss_vorkath", name = "Vorkath", description = "On the ladder", section = bosses, position = 27)
	default boolean bossVorkath()
	{
		return Ladder.onByDefault("Vorkath");
	}

	@ConfigItem(keyName = "boss_phantom_muspah", name = "Phantom Muspah", description = "On the ladder", section = bosses, position = 28)
	default boolean bossPhantomMuspah()
	{
		return Ladder.onByDefault("Phantom Muspah");
	}

	@ConfigItem(keyName = "boss_duke_sucellus", name = "Duke Sucellus", description = "On the ladder", section = bosses, position = 29)
	default boolean bossDukeSucellus()
	{
		return Ladder.onByDefault("Duke Sucellus");
	}

	@ConfigItem(keyName = "boss_vardorvis", name = "Vardorvis", description = "On the ladder", section = bosses, position = 30)
	default boolean bossVardorvis()
	{
		return Ladder.onByDefault("Vardorvis");
	}

	@ConfigItem(keyName = "boss_corporeal_beast", name = "Corporeal Beast", description = "Most ladders skip it", section = bosses, position = 31)
	default boolean bossCorporealBeast()
	{
		return Ladder.onByDefault("Corporeal Beast");
	}

	@ConfigItem(keyName = "boss_the_whisperer", name = "The Whisperer", description = "On the ladder", section = bosses, position = 32)
	default boolean bossTheWhisperer()
	{
		return Ladder.onByDefault("The Whisperer");
	}

	@ConfigItem(keyName = "boss_the_leviathan", name = "The Leviathan", description = "On the ladder", section = bosses, position = 33)
	default boolean bossTheLeviathan()
	{
		return Ladder.onByDefault("The Leviathan");
	}

	@ConfigItem(keyName = "boss_the_nightmare", name = "The Nightmare", description = "Solo Nightmare counts", section = bosses, position = 34)
	default boolean bossTheNightmare()
	{
		return Ladder.onByDefault("The Nightmare");
	}

	@ConfigItem(keyName = "boss_araxxor", name = "Araxxor", description = "Only fought on a Slayer task", section = bossesSlayer, position = 8)
	default boolean bossAraxxor()
	{
		return Ladder.onByDefault("Araxxor");
	}

	@ConfigItem(keyName = "boss_the_corrupted_gauntlet", name = "The Corrupted Gauntlet", description = "On the ladder", section = bosses, position = 35)
	default boolean bossTheCorruptedGauntlet()
	{
		return Ladder.onByDefault("The Corrupted Gauntlet");
	}

	@ConfigItem(keyName = "boss_tombs_of_amascut_expert_mode", name = "Tombs of Amascut (300 invocation)", description = "Raid level 300 or more (the expert kill count)", section = bossesRaids, position = 3)
	default boolean bossTombsOfAmascutExpertMode()
	{
		return Ladder.onByDefault("Tombs of Amascut: Expert Mode");
	}

	@ConfigItem(keyName = "boss_nex", name = "Nex", description = "Group boss", section = bosses, position = 36)
	default boolean bossNex()
	{
		return Ladder.onByDefault("Nex");
	}

	@ConfigItem(keyName = "boss_phosani_s_nightmare", name = "Phosani's Nightmare", description = "Most ladders skip it", section = bosses, position = 37)
	default boolean bossPhosanisNightmare()
	{
		return Ladder.onByDefault("Phosani's Nightmare");
	}

	@ConfigItem(keyName = "boss_theatre_of_blood", name = "Theatre of Blood", description = "Normal or hard mode", section = bossesRaids, position = 4)
	default boolean bossTheatreOfBlood()
	{
		return Ladder.onByDefault("Theatre of Blood");
	}

	@ConfigItem(keyName = "boss_chambers_of_xeric", name = "Chambers of Xeric", description = "Normal or challenge mode", section = bossesRaids, position = 5)
	default boolean bossChambersOfXeric()
	{
		return Ladder.onByDefault("Chambers of Xeric");
	}

	@ConfigItem(keyName = "boss_doom_of_mokhaiotl", name = "Doom of Mokhaiotl", description = "Placed late: the loot is deep in the delve", section = bosses, position = 38)
	default boolean bossDoomOfMokhaiotl()
	{
		return Ladder.onByDefault("Doom of Mokhaiotl");
	}

	@ConfigItem(keyName = "boss_yama", name = "Yama", description = "On the ladder", section = bosses, position = 39)
	default boolean bossYama()
	{
		return Ladder.onByDefault("Yama");
	}

	@ConfigItem(keyName = "boss_tzkal_zuk", name = "TzKal-Zuk", description = "On the ladder", section = bosses, position = 40)
	default boolean bossTzKalZuk()
	{
		return Ladder.onByDefault("TzKal-Zuk");
	}

	@ConfigItem(keyName = "boss_sol_heredit", name = "Sol Heredit", description = "On the ladder", section = bosses, position = 41)
	default boolean bossSolHeredit()
	{
		return Ladder.onByDefault("Sol Heredit");
	}
	// END BOSSES
}
