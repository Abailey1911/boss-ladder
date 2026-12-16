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

	@ConfigSection(name = "Ladder rules", description = "Which bosses are on the ladder and what ends an attempt. Changes apply from the next attempt.", position = 0)
	String rules = "rules";

	@ConfigSection(name = "Proof", description = "Screenshots kept with each attempt", position = 1)
	String proof = "proof";

	@ConfigSection(name = "Discord", description = "Post the run to a Discord channel as it happens", position = 2, closedByDefault = true)
	String discord = "discord";

	@ConfigItem(keyName = "killsPerBoss", name = "Kills per boss", description = "Kills of each boss before the ladder moves on. The usual rule is one: any extra kill is flagged", section = rules, position = 0)
	@Range(min = 1, max = 50)
	default int killsPerBoss()
	{
		return 1;
	}

	@ConfigItem(keyName = "wilderness", name = "Wilderness bosses", description = "Include Artio, Callisto, Vet'ion and the other Wilderness bosses", section = rules, position = 1)
	default boolean wilderness()
	{
		return true;
	}

	@ConfigItem(keyName = "raids", name = "Raids", description = "Include Chambers of Xeric, Theatre of Blood and Tombs of Amascut (soloed)", section = rules, position = 2)
	default boolean raids()
	{
		return true;
	}

	@ConfigItem(keyName = "groupBosses", name = "Group bosses", description = "Include Nex and The Nightmare", section = rules, position = 3)
	default boolean groupBosses()
	{
		return false;
	}

	@ConfigItem(keyName = "skillingBosses", name = "Zalcano", description = "Include Zalcano", section = rules, position = 4)
	default boolean skillingBosses()
	{
		return false;
	}

	@ConfigItem(keyName = "slayerBosses", name = "Slayer-task bosses", description = "Include the bosses only fought on a Slayer task (Shellbane Gryphon, Kraken, Thermy, Cerberus, Grotesque Guardians, Sire, Hydra, Araxxor)."
		+ " Off by default, since you can't fight them without the task", section = rules, position = 5)
	default boolean slayerBosses()
	{
		return false;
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

	@ConfigItem(keyName = "freeTeleports", name = "Teleports are free", description = "Teleport tabs, scrolls and teleport jewellery (glory, dueling, games necklace...) are worth nothing to the ladder:"
		+ " taking them from your starting bank isn't charged and using them isn't counted as supplies", section = rules, position = 10)
	default boolean freeTeleports()
	{
		return true;
	}

	@ConfigItem(keyName = "showOverlay", name = "Show the run boxes", description = "Boss number, current total, loot and supplies on screen", position = 3)
	default boolean showOverlay()
	{
		return true;
	}

	@ConfigItem(keyName = "overlaySize", name = "Box size", description = "Small, Medium or Large. Small suits stretched mode, which scales overlays up", position = 4)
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

	@ConfigItem(keyName = "shotPurchases", name = "Purchases", description = "Screenshot finished GE buys and shop buys", section = proof, position = 2)
	default boolean shotPurchases()
	{
		return false;
	}

	@ConfigItem(keyName = "shotFlags", name = "Rule flags", description = "Screenshot anything the plugin flags, like loot from a boss out of order", section = proof, position = 3)
	default boolean shotFlags()
	{
		return true;
	}

	@ConfigItem(keyName = "webhook", name = "Post to Discord", description = "Send drops, boss splits (with luck), deaths and rule flags to a Discord channel webhook as they happen",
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
}
