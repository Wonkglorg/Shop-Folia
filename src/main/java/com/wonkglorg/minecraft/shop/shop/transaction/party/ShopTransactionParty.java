package com.wonkglorg.minecraft.shop.shop.transaction.party;

import com.wonkglorg.minecraft.shop.ShopPlugin;
import com.wonkglorg.minecraft.shop.config.ItemConfig.CurrencyDenomination;
import com.wonkglorg.minecraft.shop.shop.settings.Settings;
import com.wonkglorg.minecraft.shop.shop.vendor.sign.AbstractSignShop;
import lombok.Getter;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

import java.util.List;
import java.util.function.BiPredicate;

/**
 * A transaction party represented by a shop
 */
public class ShopTransactionParty extends TransactionParty{
	@Getter
	private final AbstractSignShop shop;
	
	public ShopTransactionParty(AbstractSignShop shop) {
		super(ShopPlugin.logger(), shop.getOwner(), shop.getInventory(), shop.getSetting(Settings.USE_SHULKER_CONTENTS));
		this.shop = shop;
	}
	
	/**
	 * Used for shops where a different inventory should be used instead of the shops internal one
	 *
	 * @param shop the shop representing this party
	 * @param inventory the inventory this party has access to
	 */
	public ShopTransactionParty(AbstractSignShop shop, Inventory inventory) {
		super(ShopPlugin.logger(),shop.getOwner(), inventory, shop.getSetting(Settings.USE_SHULKER_CONTENTS));
		this.shop = shop;
	}
	
	@Override
	public double getAvailableExperienceFunds() {
		if(shop.isAdmin()){
			return Double.MAX_VALUE;
		}
		return super.getAvailableExperienceFunds();
	}
	
	@Override
	public double getAvailableVaultFunds() {
		if(shop.isAdmin()){
			return Double.MAX_VALUE;
		}
		return super.getAvailableVaultFunds();
	}
	
	@Override
	public int getAvailableItemFunds(ItemStack itemStack, BiPredicate<ItemStack, ItemStack> matcher) {
		if(shop.isAdmin()){
			return Integer.MAX_VALUE;
		}
		return super.getAvailableItemFunds(itemStack, matcher);
	}
	
	@Override
	public long getAvailableItemFunds(ItemStack baseCurrency, List<CurrencyDenomination> condensedCurrencies) {
		if(shop.isAdmin()){
			return Integer.MAX_VALUE;
		}
		return super.getAvailableItemFunds(baseCurrency, condensedCurrencies);
	}
	
	@Override
	public boolean canAcceptExperiencePayment(double amount) {
		if(shop.isAdmin()){
			return true;
		}
		return super.canAcceptExperiencePayment(amount);
	}
	
	@Override
	public boolean canAcceptVaultPayment(double amount) {
		if(shop.isAdmin()){
			return true;
		}
		return super.canAcceptVaultPayment(amount);
	}
	
	@Override
	public boolean canAcceptItem(ItemStack itemStack, int amount) {
		if(shop.isAdmin()){
			return true;
		}
		return super.canAcceptItem(itemStack, amount);
	}
	
	@Override
	public void addExperience(int amount) {
		if(shop.isAdmin()){
			return;
		}
		super.addExperience(amount);
	}
	
	@Override
	public void removeExperience(int amount) {
		if(shop.isAdmin()){
			return;
		}
		super.removeExperience(amount);
	}
	
	@Override
	public void addCurrency(double amount) {
		if(shop.isAdmin()){
			return;
		}
		super.addCurrency(amount);
	}
	
	@Override
	public void removeCurrency(double amount) {
		if(shop.isAdmin()){
			return;
		}
		super.removeCurrency(amount);
	}
	
	@Override
	public void addItem(ItemStack itemStack, int amount) {
		if(shop.isAdmin()){
			return;
		}
		super.addItem(itemStack, amount);
	}
	
	@Override
	public ItemRemovalResult removeItem(ItemStack itemStack, int amount, BiPredicate<ItemStack, ItemStack> matches) {
		if(shop.isAdmin()){
			return new ItemRemovalResult(0, List.of(new RemovedItem(itemStack, amount)));
		}
		return super.removeItem(itemStack, amount, matches);
	}
	
	@Override
	public String toString() {
		return "ShopTransactionParty{shop-id:" + shop.getId() + ", uuid=" + player.getUniqueId() + ", name=" + player.getName() + '}';
	}
}
