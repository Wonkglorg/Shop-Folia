package com.wonkglorg.minecraft.shop.event.vendor.chest;

import com.wonkglorg.minecraft.shop.event.PlayerCreateShopEvent;
import com.wonkglorg.minecraft.shop.shop.vendor.chest.AbstractChestShop;
import lombok.Getter;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;
import org.jspecify.annotations.NonNull;

/**
 * Called after the shop has been initialized with the correct items
 * <br><br>====ORDER====<br>
 * Sign is Placed and creation word entered-> {@link PlayerCreateShopEvent} <br>
 * Item is defined for shop -> {@link PlayerPreInitializeChestShopEvent}<br>
 * Item was defined and shop is ready -> {@link PlayerPostInitializeChestShopEvent}<br>
 */
public class PlayerPostInitializeChestShopEvent extends Event{
	
	private static final HandlerList handlers = new HandlerList();
	@Getter
	private Player player;
	@Getter
	private AbstractChestShop shop;
	
	public PlayerPostInitializeChestShopEvent(Player p, AbstractChestShop s) {
		player = p;
		shop = s;
	}
	
	public static HandlerList getHandlerList() {
		return handlers;
	}
	
	public @NonNull HandlerList getHandlers() {
		return handlers;
	}
}
