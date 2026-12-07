package com.wonkglorg.minecraft.shop.shop.vendor.villager;

import com.wonkglorg.minecraft.shop.ShopPlugin;
import static com.wonkglorg.minecraft.shop.ShopPlugin.logger;
import com.wonkglorg.minecraft.shop.shop.SingleTradeShop;
import com.wonkglorg.minecraft.shop.shop.ShopLoadResult;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Villager;
import org.bukkit.persistence.PersistentDataType;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import static java.util.concurrent.CompletableFuture.completedFuture;

public final class VillagerShop extends SingleTradeShop{
	private Villager villager;
	private Location lastKnownVillagerLocation;
	private static final NamespacedKey identifierKey = new NamespacedKey(ShopPlugin.getPlugin(), "shop-id");
	private static final PersistentDataType<String, String> dataType = PersistentDataType.STRING;
	private final List<AbstractVillagerTrade> availableTrades = new ArrayList<>();
	
	public VillagerShop(UUID id, long creationDate, Location lastKnownVillagerLocation) {
		super(id, creationDate);
		this.lastKnownVillagerLocation = lastKnownVillagerLocation;
	}
	
	@Override
	public boolean isChunkLoaded() {
		return lastKnownVillagerLocation.isChunkLoaded();
	}
	
	@Override
	public @NotNull CompletableFuture<@NotNull ShopLoadResult> load() {
		if(isLoaded){
			return completedFuture(ShopLoadResult.ALREADY_LOADED);
		}
		CompletableFuture<ShopLoadResult> future = new CompletableFuture<>();
		try{
			ShopPlugin.getPlugin().getFoliaLib().getScheduler().runAtLocation(lastKnownVillagerLocation,
					_ -> future.complete(loadFromRegionThread()));
		} catch(Exception e){
			logger().severe("Error while loading shop ", e);
			future.complete(ShopLoadResult.UNKNOWN_ERROR);
		}
		
		return future;
	}
	
	@Override
	public @NotNull ShopLoadResult loadFromRegionThread() {
		try{
			if(isLoaded){
				return ShopLoadResult.ALREADY_LOADED;
			}
			Collection<Villager> entitiesByType = lastKnownVillagerLocation.getNearbyEntitiesByType(Villager.class, 5);
			for(var entity : entitiesByType){
				String value = entity.getPersistentDataContainer().get(identifierKey, dataType);
				if(!id.toString().equals(value)){
					continue;
				}
				villager = entity;
				return ShopLoadResult.OK;
			}
			return ShopLoadResult.NO_ENTITY_PRESENT;
		} catch(Exception e){
			logger().severe("Unable to load villager shop", e);
			return ShopLoadResult.UNKNOWN_ERROR;
		}
	}
}
