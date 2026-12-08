package com.wonkglorg.minecraft.shop.event;

import com.wonkglorg.minecraft.shop.db.ShopDatabase.ImmutableTradeOffer;
import lombok.Getter;
import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;
import org.bukkit.inventory.ItemStack;
import org.jspecify.annotations.NonNull;

/**
 * Called when a trade offer is being created for a shop. <br>
 * For {@link com.wonkglorg.minecraft.shop.shop.SingleTradeShop} cancelling this event cancels the shop creation.<br>
 * For {@link com.wonkglorg.minecraft.shop.shop.MultiTradeShop} cancelling this event only cancels registering the newly added trade
 *
 *
 */
public class PlayerPreInitializeItemTradeOfferEvent extends Event implements Cancellable{
	
	private static final HandlerList handlers = new HandlerList();
	@Getter
	private Player player;
	/**
	 * Current data of the trade offer before the item has been added
	 */
	@Getter
	private ImmutableTradeOffer data;
	/**
	 * The item provided to initialize the trade offer with
	 */
	@Getter
	private ItemStack providedItem;
	private boolean cancelled;
	
	public PlayerPreInitializeItemTradeOfferEvent(Player player, ImmutableTradeOffer process, ItemStack providedItem) {
		this.player = player;
		this.data = process;
		this.providedItem = providedItem;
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
