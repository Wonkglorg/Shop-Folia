package com.wonkglorg.minecraft.shop.shop.vendor.sign.display;

import com.wonkglorg.minecraft.shop.shop.vendor.sign.AbstractSignShop;
import org.bukkit.Material;

import java.util.function.Predicate;

public enum DisplayType{
	NONE(s -> true),
	TEXT(s -> true),
	ITEM(s -> s.getAboveContainer().getBlock().getType() == Material.AIR),
	LARGE_ITEM(s -> s.getAboveContainer().getBlock().getType() == Material.AIR),
	GLASS_CASE(s -> s.getAboveContainer().getBlock().getType() == Material.AIR),
	ITEM_FRAME(s -> s.getAboveContainer().getBlock().getType() == Material.AIR ||
					s.getAboveContainer().getBlock().getRelative(s.getFacing()).getType() == Material.AIR),
	INVISIBLE_ITEM_FRAME(s -> s.getAboveContainer().getBlock().getType() == Material.AIR ||
							  s.getAboveContainer().getBlock().getRelative(s.getFacing()).getType() == Material.AIR),
	;
	
	/**
	 * If the display can be spawned this calls region code needs to be run on a region thread
	 */
	private final Predicate<AbstractSignShop> canSpawn;
	
	DisplayType(Predicate<AbstractSignShop> canSpawn) {
		this.canSpawn = canSpawn;
	}
	
	public boolean canSpawn(AbstractSignShop shop) {
		return canSpawn.test(shop);
	}
	
	public static DisplayType fromValue(String value) {
		for(var type : DisplayType.values()){
			if(type.toString().equalsIgnoreCase(value)){
				return type;
			}
		}
		return NONE;
	}
}