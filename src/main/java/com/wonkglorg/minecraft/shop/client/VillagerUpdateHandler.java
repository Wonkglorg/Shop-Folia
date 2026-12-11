package com.wonkglorg.minecraft.shop.client;

import com.wonkglorg.minecraft.shop.shop.AbstractShop;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class VillagerUpdateHandler implements ShopClientListener{
	/**
	 * a map of the player uuid and all shop villager uuids / their known loaded entity id's
	 */
	protected Map<UUID, Map<UUID, List<Integer>>> shopDisplayEntities = new ConcurrentHashMap<>();
	
	@Override
	public void onShopEnter(Player player, AbstractShop shop) {
	
	}
	
	@Override
	public void onShopLeave(Player player, AbstractShop shop) {
	
	}
	
	@Override
	public void clearData(UUID playerId) {
	
	}
	
	@Override
	public void onShopCleanup(Player player, AbstractShop shop) {
	
	}
	
	@Override
	public void onShopCleanup(Player player) {
	
	}
	
	@Override
	public boolean needsUpdate(Player player, AbstractShop shop) {
		return false;
	}
}
