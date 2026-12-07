package com.wonkglorg.minecraft.shop.event.vendor.villager;

import com.wonkglorg.minecraft.shop.shop.creation.vendor.villager.ImmutableVillagerCreationProcess;
import lombok.Getter;
import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;
import org.bukkit.inventory.ItemStack;
import org.jspecify.annotations.NonNull;

public class PlayerPreInitializeVillagerShopTradeEvent extends Event implements Cancellable{
	
	private static final HandlerList handlers = new HandlerList();
	@Getter
	private Player player;
	@Getter
	private ImmutableVillagerCreationProcess process;
	@Getter
	private ItemStack initialisingItem;
	private boolean cancelled;
	
	public PlayerPreInitializeVillagerShopTradeEvent(Player player, ImmutableVillagerCreationProcess process, ItemStack itemStack) {
		this.player = player;
		this.process = process;
		this.initialisingItem = itemStack;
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
