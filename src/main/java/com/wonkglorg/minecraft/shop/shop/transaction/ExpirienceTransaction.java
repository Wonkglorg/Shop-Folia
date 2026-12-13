package com.wonkglorg.minecraft.shop.shop.transaction;

import com.wonkglorg.minecraft.shop.ShopPlugin;
import com.wonkglorg.minecraft.shop.shop.transaction.party.TransactionParty;
import org.bukkit.inventory.ItemStack;

/**
 * Transaction using experience as the currency
 */
public class ExpirienceTransaction extends Transaction{
	public ExpirienceTransaction(TransactionParty buyer, TransactionParty seller, int amount, double price, ItemStack tradedStack) {
		super(ShopPlugin.logger(),buyer, seller, amount, price, tradedStack);
	}
	
	@Override
	public double getBuyerAvailableFunds() {
		return buyer.getAvailableExperienceFunds();
	}
	
	@Override
	public double getSellerAvailableItems() {
		return seller.getAvailableItemFunds(tradedStack, itemMatcher);
	}
	
	@Override
	public boolean canSellerAcceptPayment() {
		if(price == 0){
			return true;
		}
		return seller.canAcceptExperiencePayment(price);
	}
	
	@Override
	public void execute() {
		buyer.removeExperience((int) price);
		var result = seller.removeItem(tradedStack, amount, itemMatcher);
		
		buyer.addItems(result);
		seller.addExperience((int) price);
	}
	
	@Override
	public String toString() {
		return "ExpirienceTransaction{" +
			   "buyer=" +
			   buyer +
			   ", seller=" +
			   seller +
			   ", price=" +
			   price +
			   ", amount=" +
			   amount +
			   ", tradedStack=" +
			   tradedStack +
			   '}';
	}
}
