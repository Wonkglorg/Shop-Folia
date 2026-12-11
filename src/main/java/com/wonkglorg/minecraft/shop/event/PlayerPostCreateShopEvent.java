package com.wonkglorg.minecraft.shop.event;

import com.wonkglorg.minecraft.shop.shop.AbstractShop;
import lombok.Getter;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;
import org.bukkit.event.player.PlayerEvent;
import org.jspecify.annotations.NonNull;

/**
 * Fired when a shop has been created
 */
public class PlayerPostCreateShopEvent extends PlayerEvent{
	
	private static final HandlerList handlers = new HandlerList();
	@Getter
	private final AbstractShop shop;
	
	public PlayerPostCreateShopEvent(Player p, AbstractShop s) {
		super(p);
		shop = s;
	}
	
	public static HandlerList getHandlerList() {
		return handlers;
	}
	
	public @NonNull HandlerList getHandlers() {
		return handlers;
	}
}
