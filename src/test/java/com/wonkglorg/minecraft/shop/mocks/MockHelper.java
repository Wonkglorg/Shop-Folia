package com.wonkglorg.minecraft.shop.mocks;

import com.wonkglorg.minecraft.shop.shop.TradeType;
import com.wonkglorg.minecraft.shop.shop.vendor.chest.AbstractSignShop;
import org.bukkit.Location;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

import java.util.UUID;

public class MockHelper{
	
	public static AbstractSignShop createShop(TradeType type,
											  Location location,
											  UUID owner,
											  double price,
											  int amount,
											  boolean admin,
											  Inventory inventory,
	                                          ItemStack main,
	                                          ItemStack barter) {
		return switch(type) {
			case SELL -> new SellShopMock(owner, location, price, amount, admin, inventory, main);
			case BUY -> new BuyShopMock(owner, location, price, amount, admin, inventory, main);
			case BARTER -> new BarterShopMock(owner, location, price, amount, admin, inventory, main, barter);
			case GAMBLE -> new GambleShopMock(owner, location, price, amount, inventory, main);
		};
	}
	
}
