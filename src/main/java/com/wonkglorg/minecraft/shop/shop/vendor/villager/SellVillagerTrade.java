package com.wonkglorg.minecraft.shop.shop.vendor.villager;

import com.wonkglorg.minecraft.shop.shop.TradeType;
import org.bukkit.inventory.ItemStack;

import java.util.UUID;

public class SellVillagerTrade extends AbstractVillagerTrade{
	public SellVillagerTrade(VillagerShop villagerShop,
	                         UUID tradeUUID,
	                         long creationTime,
	                         double price,
	                         int amount,
	                         int stock,
	                         int storedGoods,
	                         ItemStack item) {
		super(villagerShop, tradeUUID, TradeType.SELL, creationTime, price, amount, stock, storedGoods, item, null);
	}
}
