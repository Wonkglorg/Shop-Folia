package com.wonkglorg.minecraft.shop.service;

import com.wonkglorg.minecraft.shop.db.ShopDatabase;
import com.wonkglorg.minecraft.shop.manager.ShopManager;
import com.wonkglorg.minecraft.shop.manager.player.OfflinePlayerProfile;
import com.wonkglorg.minecraft.shop.manager.player.OnlinePlayerProfile;
import com.wonkglorg.minecraft.shop.shop.vendor.chest.AbstractChestShop;
import com.wonkglorg.minecraft.shop.shop.ShopLoadResult;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;

import java.util.Collection;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;

public interface ShopService{
	/**
	 * Gets the shop database
	 */
	ShopDatabase getDatabase();
	
	/**
	 * Hook to execute once all shops have been loaded (also gets called on plugin reload)
	 *
	 * @param consumer the action to run on a copy of available shops
	 */
	void onShopsLoaded(Consumer<Collection<AbstractChestShop>> consumer);
	
	ShopManager getShopManager();
	
	OfflinePlayerProfile getProfile(OfflinePlayer player);
	
	OnlinePlayerProfile getProfile(Player player);
	
	/**
	 * Adds a new shop and writes it to the database
	 */
	CompletableFuture<ShopLoadResult> addShop(AbstractChestShop shop);
	
	/**
	 * Removes a shop and marks it as delete in the database
	 */
	void removeShop(AbstractChestShop shop);
}