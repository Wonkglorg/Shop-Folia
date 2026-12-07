package com.wonkglorg.minecraft.shop.shop.vendor.chest.display;

import com.wonkglorg.minecraft.shop.shop.vendor.chest.AbstractSignShop;
import org.bukkit.entity.Player;

import java.util.Collections;
import java.util.List;

public class NonDisplay extends AbstractDisplay{
	protected NonDisplay(AbstractSignShop shop) {
		super(shop, DisplayType.NONE);
	}
	
	@Override
	public List<Integer> spawn(Player player) {
		//nothing
		return Collections.emptyList();
	}
}
