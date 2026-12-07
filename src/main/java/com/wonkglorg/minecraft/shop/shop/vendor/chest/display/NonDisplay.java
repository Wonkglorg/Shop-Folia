package com.wonkglorg.minecraft.shop.shop.vendor.chest.display;

import com.wonkglorg.minecraft.shop.shop.vendor.chest.AbstractChestShop;
import org.bukkit.entity.Player;

import java.util.Collections;
import java.util.List;

public class NonDisplay extends AbstractDisplay{
	protected NonDisplay(AbstractChestShop shop) {
		super(shop, DisplayType.NONE);
	}
	
	@Override
	public List<Integer> spawn(Player player) {
		//nothing
		return Collections.emptyList();
	}
}
