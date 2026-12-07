package com.wonkglorg.minecraft.shop.event.vendor.villager;

import com.wonkglorg.minecraft.shop.shop.vendor.villager.AbstractVillagerTrade;
import lombok.Getter;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;
import org.jspecify.annotations.NonNull;

public class PlayerPostInitializeVillagerShopTradeEvent extends Event{
	
	private static final HandlerList handlers = new HandlerList();
	@Getter
	private Player player;
	@Getter
	private AbstractVillagerTrade shop;
	
	public PlayerPostInitializeVillagerShopTradeEvent(Player p, AbstractVillagerTrade t) {
		player = p;
		shop = t;
	}
	
	public static HandlerList getHandlerList() {
		return handlers;
	}
	
	public @NonNull HandlerList getHandlers() {
		return handlers;
	}
}
