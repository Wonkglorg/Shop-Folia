package com.wonkglorg.minecraft.shop.event.vendor.chest;

import com.wonkglorg.minecraft.shop.shop.vendor.chest.AbstractChestShop;
import lombok.Getter;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;
import org.jspecify.annotations.NonNull;

public class PlayerResizeChestShopEvent extends Event implements Cancellable{
	
	private static final HandlerList handlers = new HandlerList();
	@Getter
	private Player player;
	@Getter
	private AbstractChestShop shop;
	@Getter
	private Location location;
	@Getter
	private boolean isExpansion;
	private boolean cancelled;
	
	public PlayerResizeChestShopEvent(Player p, AbstractChestShop s, Location location, boolean isExpansion) {
		player = p;
		shop = s;
		this.location = location;
		this.isExpansion = isExpansion;
	}
	
	public static HandlerList getHandlerList() {
		return handlers;
	}
	
	public @NonNull HandlerList getHandlers() {
		return handlers;
	}
	
	@Override
	public boolean isCancelled() {
		return cancelled;
	}
	
	@Override
	public void setCancelled(boolean set) {
		cancelled = set;
	}
}
