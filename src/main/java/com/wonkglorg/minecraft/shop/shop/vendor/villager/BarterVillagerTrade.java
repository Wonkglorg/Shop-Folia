package com.wonkglorg.minecraft.shop.shop.vendor.villager;

import com.wonkglorg.minecraft.shop.shop.TradeType;
import org.bukkit.inventory.ItemStack;

import java.util.UUID;

public class BarterVillagerTrade extends AbstractVillagerTrade{
	
	public BarterVillagerTrade(VillagerShop villagerShop,
							   UUID tradeUUID,
							   long creationDate,
							   double price,
							   int amount,
							   int stock,
							   int storedGoods,
							   ItemStack item,
							   ItemStack secondaryItem) {
		super(villagerShop, tradeUUID, TradeType.BUY, creationDate, price, amount, stock, storedGoods, item, secondaryItem);
	}
}
