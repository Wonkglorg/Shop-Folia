package com.wonkglorg.minecraft.shop.mocks;

import com.wonkglorg.minecraft.shop.db.ShopDatabase.ImmutableTradeOffer;
import com.wonkglorg.minecraft.shop.shop.TradeState;
import com.wonkglorg.minecraft.shop.shop.TradeType;
import com.wonkglorg.minecraft.shop.shop.vendor.sign.BarterShop;
import org.bukkit.Location;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

import java.util.UUID;

public class BarterShopMock extends BarterShop{
	private final Inventory inventory;
	
	public BarterShopMock(UUID player, Location location, double pri, int amt, boolean admin, Inventory inventory, ItemStack main, ItemStack barter) {
		super(UUID.randomUUID(), location,  location, player, admin, System.currentTimeMillis(), null);
		setInitialTrade(new ImmutableTradeOffer(UUID.randomUUID(),
				TradeType.GAMBLE,
				System.currentTimeMillis(),
				amt,
				0,
				pri,
				0,
				TradeState.OK,
				main,
				barter));
		this.inventory = inventory;
	}
	
	@Override
	public Inventory getInventory() {
		return inventory;
	}
}
