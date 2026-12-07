package com.wonkglorg.minecraft.shop.shop.transaction.party;

import com.wonkglorg.minecraft.shop.config.ItemConfig.CurrencyDenomination;
import com.wonkglorg.minecraft.shop.shop.vendor.villager.AbstractVillagerTrade;
import org.bukkit.inventory.ItemStack;

import java.util.List;
import java.util.function.BiPredicate;

public class VillagerTradeTransactionParty extends TransactionParty{
	protected AbstractVillagerTrade trade;
	
	public VillagerTradeTransactionParty(AbstractVillagerTrade trade) {
		super(trade.getVillagerShop().getOwner(), null);
	}
	
	@Override
	public int getAvailableItemFunds(ItemStack itemStack, BiPredicate<ItemStack, ItemStack> matcher) {
		return trade.getStock();
	}
	
	@Override
	public long getAvailableItemFunds(ItemStack baseCurrency, List<CurrencyDenomination> condensedCurrencies) {
		return trade.getStock();
	}
	
	@Override
	public boolean canAcceptItem(ItemStack itemStack, int amount) {
		return true; //add a config option how many items a shop can hold otherwise its just inf.
	}
	
	@Override
	public ItemRemovalResult removeItem(ItemStack itemStack, int amount, BiPredicate<ItemStack, ItemStack> predicate) {
		trade.removeStock(amount);
		return new ItemRemovalResult(0, List.of(new RemovedItem(itemStack, amount)));
	}
	
	@Override
	public void addItem(ItemStack itemStack, int amount) {
		trade.addStock(amount);
	}
}
