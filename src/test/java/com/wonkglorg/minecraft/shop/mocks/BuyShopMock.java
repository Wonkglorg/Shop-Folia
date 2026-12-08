package com.wonkglorg.minecraft.shop.mocks;

import com.wonkglorg.minecraft.shop.db.ShopDatabase.ImmutableTradeOffer;
import com.wonkglorg.minecraft.shop.shop.TradeState;
import com.wonkglorg.minecraft.shop.shop.TradeType;
import com.wonkglorg.minecraft.shop.shop.vendor.chest.BuyShop;
import org.bukkit.Location;
import org.bukkit.block.BlockFace;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

import java.util.UUID;

public class BuyShopMock extends BuyShop{
	private final Inventory inventory;
	
	public BuyShopMock(UUID player, Location location, double pri, int amt, boolean admin, Inventory inventory, ItemStack main) {
		super(UUID.randomUUID(), location, player, admin, System.currentTimeMillis(), null);
		setInitialTrade(new ImmutableTradeOffer(UUID.randomUUID(),
				TradeType.BUY,
				System.currentTimeMillis(),
				amt,
				0,
				pri,
				0,
				TradeState.OK,
				main,
				null));
		this.inventory = inventory;
	}
	
	@Override
	public Inventory getInventory() {
		return inventory;
	}
}
