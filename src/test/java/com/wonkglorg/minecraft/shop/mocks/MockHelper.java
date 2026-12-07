package com.wonkglorg.minecraft.shop.mocks;

import com.wonkglorg.minecraft.shop.shop.TradeType;
import com.wonkglorg.minecraft.shop.shop.vendor.chest.AbstractChestShop;
import org.bukkit.Location;
import org.bukkit.inventory.Inventory;

import java.util.UUID;

public class MockHelper{
	
	public static AbstractChestShop createShop(TradeType type,
											   Location location,
											   UUID owner,
											   double price,
											   int amount,
											   boolean admin,
											   Inventory inventory) {
		return switch(type) {
			case SELL -> new SellShopMock(owner, location, price, amount, admin, inventory);
			case BUY -> new BuyShopMock(owner, location, price, amount, admin, inventory);
			case BARTER -> new BarterShopMock(owner, location, price, amount, admin, inventory);
			case GAMBLE -> new GambleShopMock(owner, location, price, amount, inventory);
		};
	}
	
}
