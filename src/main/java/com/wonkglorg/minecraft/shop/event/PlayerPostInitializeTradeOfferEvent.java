package com.wonkglorg.minecraft.shop.event;

import com.wonkglorg.minecraft.shop.shop.AbstractShop.TradeOffer;
import lombok.Getter;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;
import org.bukkit.event.player.PlayerEvent;
import org.jspecify.annotations.NonNull;

/**
 * Called after the shop trade offer has been created and registered
 */
public class PlayerPostInitializeTradeOfferEvent extends PlayerEvent{
	
	private static final HandlerList handlers = new HandlerList();
	@Getter
	private TradeOffer offer;
	
	public PlayerPostInitializeTradeOfferEvent(Player p, TradeOffer offer) {
		super(p);
		this.offer = offer;
	}
	
	public static HandlerList getHandlerList() {
		return handlers;
	}
	
	public @NonNull HandlerList getHandlers() {
		return handlers;
	}
}
