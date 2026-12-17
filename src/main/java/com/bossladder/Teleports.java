package com.bossladder;

import java.util.Locale;

/**
 * Teleport items (tablets, scrolls, teleport jewellery, diary teleport items and the like). Getting around is allowed, so with
 * "Teleports are free" on they are worth nothing to the ladder: taking them from the starting bank or
 * starting with them isn't charged, and using them isn't counted as supplies.
 */
final class Teleports
{
	private static final String[] NAMES = {
		"teleport", "ring of dueling", "games necklace", "amulet of glory", "skills necklace", "combat bracelet",
		"ring of wealth", "digsite pendant", "necklace of passage", "burning amulet", "slayer ring",
		"ring of the elements", "ring of returning", "xeric's talisman", "drakan's medallion", "pendant of ates",
		"ectophial", "royal seed pod", "enchanted lyre", "camulet", "quetzal whistle", "chronicle",
		"cowbell amulet", "ring of shadows", "pharaoh's sceptre", "kharedst's memoirs", "book of the dead",
		"ardougne cloak", "desert amulet", "morytania legs", "fremennik sea boots", "karamja gloves",
		"kandarin headgear", "explorer's ring", "western banner", "wilderness sword", "rada's blessing",
		"ghommal's hilt", "max cape",
	};

	private Teleports()
	{
	}

	static boolean is(String itemName)
	{
		if (itemName == null)
		{
			return false;
		}
		String n = itemName.toLowerCase(Locale.ROOT);
		for (String t : NAMES)
		{
			if (n.contains(t))
			{
				return true;
			}
		}
		return false;
	}
}
