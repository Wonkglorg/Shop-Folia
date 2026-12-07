package com.wonkglorg.minecraft.shop.shop.vendor.villager;

import com.wonkglorg.minecraft.shop.shop.ShopType;
import org.bukkit.inventory.ItemStack;

import java.util.UUID;

public class BuyVillagerTrade extends AbstractVillagerTrade{
	
	public BuyVillagerTrade(VillagerShop villagerShop, UUID tradeUUID,long creationDate, double price, int amount, int stock, int storedGoods, ItemStack item) {
		super(villagerShop, tradeUUID, ShopType.BUY,creationDate, price, amount, stock, storedGoods, item, null);
	}
}
