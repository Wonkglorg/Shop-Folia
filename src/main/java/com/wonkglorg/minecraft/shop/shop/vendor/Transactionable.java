package com.wonkglorg.minecraft.shop.shop.vendor;

import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.Nullable;

/**
 * Denotes a class as being a transactor that can transact with another Party
 */
public interface Transactionable{
	void updateStock();
	
	@Nullable ItemStack getItemStack();
	
	@Nullable ItemStack getSecondaryItemStack();
	
	/**
	 * @return the price this transaction offers its item for
	 */
	double getPrice();
	
	/**
	 * @return how much of the item is being sold
	 */
	int getAmount();
	
}
