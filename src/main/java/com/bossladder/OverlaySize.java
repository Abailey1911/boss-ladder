package com.bossladder;

import java.awt.Font;
import net.runelite.client.ui.FontManager;

/** Overlay box size. Public: RuneLite's config proxy has to be able to see config value types. */
public enum OverlaySize
{
	SMALL("Small"),
	MEDIUM("Medium"),
	LARGE("Large");

	private final String label;

	OverlaySize(String label)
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

	/** Small boxes are too narrow for a label and its number side by side: the number goes under the label. */
	boolean stacked()
	{
		return this == SMALL;
	}

	/** Space between text and the inside of the border, left/right and top/bottom. */
	int padX()
	{
		return this == SMALL ? 3 : this == MEDIUM ? 7 : 9;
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
		return this == SMALL ? 65 : this == MEDIUM ? 124 : 168;
	}

	/** Widest box: longer detail text is shortened with "…". */
	int maxWidth()
	{
		return this == SMALL ? 65 : this == MEDIUM ? 165 : 220;
	}
}
