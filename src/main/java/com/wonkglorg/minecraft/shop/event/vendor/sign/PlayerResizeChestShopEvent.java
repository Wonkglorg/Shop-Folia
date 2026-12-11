package com.wonkglorg.minecraft.shop.event.vendor.sign;

import com.wonkglorg.minecraft.shop.shop.vendor.sign.AbstractSignShop;
import lombok.Getter;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.HandlerList;
import org.bukkit.event.player.PlayerEvent;
import org.jspecify.annotations.NonNull;

public class PlayerResizeChestShopEvent extends PlayerEvent implements Cancellable{
	
	private static final HandlerList handlers = new HandlerList();
	@Getter
	private AbstractSignShop shop;
	/**
	 * The location of where the new block was added for expansion or removed depending on {@link #isExpansion}
	 */
	@Getter
	private Location location;
	@Getter
	private boolean isExpansion;
	private boolean cancelled;
	
	public PlayerResizeChestShopEvent(Player p, AbstractSignShop s, Location location, boolean isExpansion) {
		super(p);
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
