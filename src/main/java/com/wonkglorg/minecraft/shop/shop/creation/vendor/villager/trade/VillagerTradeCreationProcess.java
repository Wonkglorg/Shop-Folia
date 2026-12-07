package com.wonkglorg.minecraft.shop.shop.creation.vendor.villager.trade;

import com.wonkglorg.minecraft.shop.shop.SingleTradeShop;
import com.wonkglorg.minecraft.shop.shop.creation.CreationValidationResult;
import com.wonkglorg.minecraft.shop.shop.creation.ShopCreationProcess;
import com.wonkglorg.minecraft.shop.shop.creation.vendor.villager.ImmutableVillagerCreationProcess;
import com.wonkglorg.minecraft.shop.shop.vendor.villager.VillagerShop;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.entity.Villager;
import org.jetbrains.annotations.NotNull;

public class VillagerTradeCreationProcess extends ShopCreationProcess{
	private Villager villager;
	
	protected VillagerTradeCreationProcess(@NotNull Player player, @NotNull Location location) {
		super(player, location);
	}
	
	@Override
	public ImmutableVillagerCreationProcess toImmutableProgress() {
		return new ImmutableVillagerCreationProcess(player, playerIsOperator, playerUUID, shopId, location, villager, adminShop, isCancelled);
	}
	
	@Override
	public SingleTradeShop createShop() {
		return new VillagerShop(shopId, System.currentTimeMillis(), location);
	}
	
	@Override
	protected CreationValidationResult validate() {
		return null;
	}
}
