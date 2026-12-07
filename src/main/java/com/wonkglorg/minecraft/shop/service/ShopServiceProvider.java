package com.wonkglorg.minecraft.shop.service;

import static com.wonkglorg.minecraft.shop.ShopPlugin.shopDatabase;
import static com.wonkglorg.minecraft.shop.ShopPlugin.shopManager;
import com.wonkglorg.minecraft.shop.db.ShopDatabase;
import com.wonkglorg.minecraft.shop.manager.PlayerManager;
import com.wonkglorg.minecraft.shop.manager.ShopManager;
import com.wonkglorg.minecraft.shop.manager.player.OfflinePlayerProfile;
import com.wonkglorg.minecraft.shop.manager.player.OnlinePlayerProfile;
import com.wonkglorg.minecraft.shop.shop.vendor.chest.AbstractChestShop;
import com.wonkglorg.minecraft.shop.shop.ShopLoadResult;
import lombok.Getter;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;

public class ShopServiceProvider implements ShopService{
	
	@Getter
	private final List<Consumer<Collection<AbstractChestShop>>> shopLoadHooks = new ArrayList<>();
	
	@Override
	public ShopDatabase getDatabase() {
		return shopDatabase();
	}
	
	@Override
	public void onShopsLoaded(Consumer<Collection<AbstractChestShop>> consumer) {
		shopLoadHooks.add(consumer);
	}
	
	@Override
	public ShopManager getShopManager() {
		return shopManager();
	}
	
	@Override
	public OfflinePlayerProfile getProfile(OfflinePlayer player) {
		return PlayerManager.getOfflineProfile(player);
	}
	
	@Override
	public OnlinePlayerProfile getProfile(Player player) {
		return PlayerManager.getOnlineProfile(player);
	}
	
	public CompletableFuture<ShopLoadResult> addShop(AbstractChestShop shop) {
		return shopManager().registerShop(shop);
	}
	
	public void removeShop(AbstractChestShop shop) {
		shopManager().unregisterShop(shop);
	}
}
