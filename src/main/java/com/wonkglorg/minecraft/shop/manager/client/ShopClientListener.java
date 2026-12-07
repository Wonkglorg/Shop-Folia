package com.wonkglorg.minecraft.shop.manager.client;

import com.wonkglorg.minecraft.shop.shop.vendor.chest.AbstractChestShop;
import org.bukkit.entity.Player;

import java.util.UUID;

public interface ShopClientListener{
	
	/**
	 * Called when a shop becomes visible to a player.
	 */
	void onShopEnter(Player player, AbstractChestShop shop);
	
	/**
	 * Called when a shop is no longer visible to a player.
	 */
	void onShopLeave(Player player, AbstractChestShop shop);
	
	/**
	 * Requests a data clear for a player, this does not undo packets sent to the client, use {@link #onShopCleanup(Player, AbstractChestShop)} to cleanup client data for a specific shop
	 */
	void clearData(UUID playerId);
	
	/**
	 * Requests a cleanup for client side data for this shop, this happens as a result of the shop reloading its shop data and in turn should cleanup any client side shop related data and packets that were sent
	 *
	 * @param player the player to clean data for
	 * @param shop the shop to cleanup
	 */
	void onShopCleanup(Player player, AbstractChestShop shop);
	
	/**
	 * Requests a cleanup for client side data all shops, this happens as a result of the shop reloading its shop data and in turn should cleanup any client side shop related data and packets that were sent
	 *
	 * @param player the player to clean data for
	 */
	void onShopCleanup(Player player);
	
	/**
	 * Checks if the player has any potential outstanding updates for this shop based on cached data
	 *
	 * @param player
	 * @param shop
	 * @return
	 */
	boolean needsUpdate(Player player, AbstractChestShop shop);
}