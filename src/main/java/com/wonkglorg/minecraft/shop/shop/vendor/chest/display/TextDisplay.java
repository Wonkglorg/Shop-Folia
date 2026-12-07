package com.wonkglorg.minecraft.shop.shop.vendor.chest.display;

import com.wonkglorg.minecraft.shop.shop.vendor.chest.AbstractChestShop;
import org.bukkit.entity.Player;

import java.util.Collections;
import java.util.List;

public class TextDisplay extends AbstractDisplay{
	protected TextDisplay(AbstractChestShop shop) {
		super(shop, DisplayType.TEXT);
	}
	
	@Override
	public List<Integer> spawn(Player player) {
		//todo add text display functionality
		return Collections.emptyList();
	}
}
