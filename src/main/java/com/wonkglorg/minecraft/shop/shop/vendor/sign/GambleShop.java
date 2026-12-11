package com.wonkglorg.minecraft.shop.shop.vendor.sign;

import com.wonkglorg.minecraft.config.lang.LangRequest;
import com.wonkglorg.minecraft.shop.ShopPlugin;
import static com.wonkglorg.minecraft.shop.ShopPlugin.langManager;
import static com.wonkglorg.minecraft.shop.ShopPlugin.shopDatabase;
import com.wonkglorg.minecraft.shop.db.ShopDatabase.ImmutableTradeOffer;
import static com.wonkglorg.minecraft.shop.shop.AbstractShop.TradeOffer.formatPrice;
import com.wonkglorg.minecraft.shop.shop.TradeState;
import static com.wonkglorg.minecraft.shop.shop.TradeState.OK;
import com.wonkglorg.minecraft.shop.shop.transaction.ExpirienceTransaction;
import com.wonkglorg.minecraft.shop.shop.transaction.ItemCurrencyTransaction;
import com.wonkglorg.minecraft.shop.shop.transaction.Transaction;
import com.wonkglorg.minecraft.shop.shop.transaction.TransactionResult;
import com.wonkglorg.minecraft.shop.shop.transaction.VaultTransaction;
import com.wonkglorg.minecraft.shop.shop.transaction.party.ShopTransactionParty;
import com.wonkglorg.minecraft.shop.shop.transaction.party.TransactionParty;
import static com.wonkglorg.minecraft.shop.shop.transaction.party.TransactionParty.createVirtualInventory;
import com.wonkglorg.minecraft.shop.shop.vendor.sign.display.DisplayType;
import it.unimi.dsi.fastutil.Pair;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

public class GambleShop extends AbstractSignShop{
	
	private static final ThreadLocalRandom RANDOM = ThreadLocalRandom.current();
	/**
	 * Items contained inside this shop that can be gambled for
	 */
	private final List<ItemStack> gambleItems = new ArrayList<>();
	/**
	 * Last rolled item
	 */
	private ItemStack lastRolledItem = null;
	public int amount = 0;
	
	public GambleShop(UUID shopId, Location signLoc, Location containerLocation, UUID player, long creationDate, DisplayType type) {
		super(shopId, signLoc, containerLocation, player, true, creationDate, type);
	}
	
	@Override
	public void setInitialTrade(ImmutableTradeOffer offer) {
		super.setInitialTrade(offer);
		this.trade.setTradeState(OK);
		this.trade.setStock(Integer.MAX_VALUE);
	}
	
	@Override
	protected void logTransaction(TransactionParty party, int multiplier) {
		shopDatabase().logTransaction(id, System.currentTimeMillis(), party.getPlayer().getUniqueId(), getItemStack(), 1);
	}
	
	@Override
	protected void sendTransactionMessage(TransactionResult result, int multiplier, Player player) {
		var lang = langManager();
		switch(result) {
			case OK -> {
				LangRequest userRequest = lang.request("transaction.success.gamble.user");
				shopPlaceholders(userRequest, this, false, player);
				userRequest.replace("%price%", formatPrice(getPrice() * multiplier));
				userRequest.replace("%item-amount%", getAmount() * multiplier);
				userRequest.sendToAudience(player);
			}
			case SHOP_IS_PERFORMING_TRANSACTION -> lang.request("transaction.issue.gamble.shop-performing-transaction").sendToAudience(player);
			case PARTY_NO_USE_PERMISSION -> lang.request("transaction.issue.gamble.player-no-permission").sendToAudience(player);
			case CANCELLED -> lang.request("transaction.issue.gamble.cancelled-external").sendToAudience(player);
			case INSUFFICIENT_FUNDS_BUYER -> lang.request("transaction.issue.gamble.player-no-stock").sendToAudience(player);
			case INSUFFICIENT_FUNDS_SELLER -> lang.request("transaction.issue.gamble.shop-no-stock").sendToAudience(player);
			case INVENTORY_FULL_BUYER -> lang.request("transaction.issue.gamble.player-no-space").sendToAudience(player);
			case INVENTORY_FULL_SELLER -> {
			} //can't happen for gamble shops
			case OWNER_CANT_TRANSACT_OWN_SHOP -> lang.request("transaction.issue.gamble.use-own-shop").sendToAudience(player);
			case PURCHASE_COOLDOWN -> notifyCooldownReached(player, multiplier);
			case PURCHASE_LIMIT_REACHED -> lang.request("transaction.issue.gamble.player-transaction-limit-reached").sendToAudience(player);
			case BANNED -> lang.request("transaction.issue.gamble.player-banned").sendToAudience(player);
		}
		
	}
	
	/**
	 * Rolls the next random item from the gambling pool
	 */
	public @Nullable ItemStack rollNextItem() {
		int index = randomIndex();
		if(gambleItems.isEmpty()){
			lastRolledItem = null;
			return null;
		}
		ItemStack stack = gambleItems.get(index);
		lastRolledItem = stack.clone();
		return stack;
	}
	
	/**
	 * @return a copy of the last item rolled by {@link #rollNextItem()}
	 */
	@Override
	public ItemStack getItemStack() {
		//if no item has been rolled yet roll a random one so a proper value can be returned
		if(lastRolledItem == null && !gambleItems.isEmpty()){
			lastRolledItem = rollNextItem();
		}
		if(lastRolledItem != null){
			return lastRolledItem.clone();
		}
		return null;
	}
	
	@Override
	public ItemStack getDisplayItem() {
		//todo:mjd allow for rotating display items when viewing the gamble shop.
		return ShopPlugin.getPlugin().getItemConfig().getGambleDisplayItem();
	}
	
	@Override
	protected void calculateStock() {
		Inventory inventory = getInventory();
		gambleItems.clear();
		for(var item : inventory){
			if(item == null){
				continue;
			}
			gambleItems.add(item.clone());
		}
		if(gambleItems.isEmpty()){
			setShopState(TradeState.EMPTY, true);
		} else {
			setShopState(OK, true);
		}
	}
	
	/**
	 * Gets a random index from the gamble items list
	 */
	private int randomIndex() {
		if(gambleItems.isEmpty()){
			return 0;
		}
		return RANDOM.nextInt(0, gambleItems.size());
	}
	
	//override the default party and give it a fake virtual inventory to do trades with, as the real one should never be changed by a transaction
	@Override
	protected @NotNull ShopTransactionParty getParty() {
		return new ShopTransactionParty(this, createVirtualInventory(getInventory()));
	}
	
	//gamble shop can not have anything besides 1x transaction
	@Override
	protected @NotNull Transaction findAffordableTransaction(TransactionParty party, boolean requestFullstack, int maxAmount) {
		Transaction transaction = startTransaction(party, 1);
		//populates the transaction result object with the result state
		transaction.canFulfill();
		return transaction;
	}
	
	@Override
	protected @NotNull Pair<TransactionResult, Integer> executeTransaction(TransactionParty party, boolean requestFullstack) {
		if(getItemStack() == null){
			return Pair.of(TransactionResult.INSUFFICIENT_FUNDS_SELLER, 0);
		}
		return super.executeTransaction(party, requestFullstack);
	}
	
	@Override
	protected @NotNull Transaction startTransaction(TransactionParty party, ShopTransactionParty cachedParty, int multiplier) {
		ItemStack itemStack = rollNextItem();
		//cannot be null anymore as execute transaction check already filters out empty gamble shops
		assert itemStack != null;
		amount = itemStack.getAmount();
		return switch(ShopPlugin.getPlugin().getSettingsConfig().getCurrencyType()) {
			case VAULT -> new VaultTransaction(party, cachedParty, amount, getPrice(), itemStack);
			case ITEM -> new ItemCurrencyTransaction(party, cachedParty, amount, getPrice(), itemStack, getCurrencyItem(), getCondensedCurrencies());
			case EXPERIENCE -> new ExpirienceTransaction(party, cachedParty, amount, getPrice(), itemStack);
		};
	}
	
	@Override
	public boolean equals(Object o) {
		if(!(o instanceof GambleShop that)){
			return false;
		}
		if(!super.equals(o)){
			return false;
		}
		return amount == that.amount && Objects.equals(gambleItems, that.gambleItems) && Objects.equals(lastRolledItem, that.lastRolledItem);
	}
	
	@Override
	public int hashCode() {
		return Objects.hash(super.hashCode(), gambleItems, lastRolledItem, amount);
	}
}
