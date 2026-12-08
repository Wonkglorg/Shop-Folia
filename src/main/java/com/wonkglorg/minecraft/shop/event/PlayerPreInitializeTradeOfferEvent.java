package com.wonkglorg.minecraft.shop.event;

import com.wonkglorg.minecraft.shop.db.ShopDatabase.ImmutableTradeOffer;
import lombok.Getter;
import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;
import org.jspecify.annotations.NonNull;

/**
 * Called when a trade offer is being created for a shop. <br>
 * For {@link com.wonkglorg.minecraft.shop.shop.SingleTradeShop} cancelling this event cancels the shop creation.<br>
 * For {@link com.wonkglorg.minecraft.shop.shop.MultiTradeShop} cancelling this event only cancels registering the newly added trade
 *
 *
 */
public class PlayerPreInitializeTradeOfferEvent extends Event implements Cancellable{
	
	private static final HandlerList handlers = new HandlerList();
	@Getter
	private Player player;
	@Getter
	private ImmutableTradeOffer data;
	private boolean cancelled;
	
	public PlayerPreInitializeTradeOfferEvent(Player player, ImmutableTradeOffer process) {
		this.player = player;
		this.data = process;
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
