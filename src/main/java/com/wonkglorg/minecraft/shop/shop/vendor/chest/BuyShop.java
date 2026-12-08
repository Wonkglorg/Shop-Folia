package com.wonkglorg.minecraft.shop.shop.vendor.chest;

import static com.wonkglorg.minecraft.shop.ShopPlugin.langManager;
import static com.wonkglorg.minecraft.shop.shop.TradeState.EMPTY;
import static com.wonkglorg.minecraft.shop.shop.TradeState.OK;
import static com.wonkglorg.minecraft.shop.shop.TradeState.OVERFILLED;
import com.wonkglorg.minecraft.shop.shop.trade.TradeOffer;
import com.wonkglorg.minecraft.shop.shop.transaction.ExpirienceTransaction;
import com.wonkglorg.minecraft.shop.shop.transaction.ItemCurrencyTransaction;
import com.wonkglorg.minecraft.shop.shop.transaction.Transaction;
import com.wonkglorg.minecraft.shop.shop.transaction.TransactionResult;
import com.wonkglorg.minecraft.shop.shop.transaction.VaultTransaction;
import com.wonkglorg.minecraft.shop.shop.transaction.party.ShopTransactionParty;
import com.wonkglorg.minecraft.shop.shop.transaction.party.TransactionParty;
import com.wonkglorg.minecraft.shop.shop.vendor.chest.display.DisplayType;
import static com.wonkglorg.minecraft.shop.shop.vendor.chest.settings.Settings.CONDENSE_CURRENCY;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import static java.lang.Boolean.TRUE;
import java.util.Iterator;
import java.util.UUID;

public class BuyShop extends AbstractSignShop{
	
	public BuyShop(UUID shopId, Location signLoc, UUID player, Boolean admin, long creationDate, DisplayType type) {
		super(shopId, signLoc, player, admin, creationDate, type);
	}
	
	@Override
	protected void calculateStock() {
		if(this.isAdmin){
			// There is always stock in the admin shop!
			trade.setStock(Integer.MAX_VALUE);
			setShopState(OK, true);
			return;
		}
		if(trade.getItem() == null){
			//leave cached value
			return;
		}
		
		int amount = getAmount();
		assert amount > 0;
		
		Transaction transaction = startTransaction(null, 1);
		if(CONDENSE_CURRENCY.isEnabled() && TRUE == getSetting(CONDENSE_CURRENCY) && !isAdmin){
			condenseCurrency(transaction.getBuyer().getInventory());
		}
		//if its free we can do infinite trades as long as space is available
		boolean canBuyerAcceptItems = transaction.canBuyerAcceptItems();
		var price = getPrice();
		if(price == 0){
			trade.setStock(Integer.MAX_VALUE);
			if(canBuyerAcceptItems){
				setShopState(OK, true);
			} else {
				setShopState(OVERFILLED, true);
			}
			return;
		} else {
			double availableFunds = transaction.getBuyerAvailableFunds();
			trade.setStock((int) (availableFunds / this.getPrice()));
		}
		
		if(trade.getStock() == 0){
			setShopState(EMPTY, true);
			return;
		}
		
		if(canBuyerAcceptItems){
			setShopState(OK, true);
			return;
		}
		
		setShopState(OVERFILLED, true);
	}
	
	@Override
	protected @NotNull Transaction startTransaction(TransactionParty party, ShopTransactionParty cachedParty, int multiplier) {
		int calculatedAmount = getAmount() * multiplier;
		double calculatedPrice = getPrice() * multiplier;
		return switch(getCurrencyType()) {
			case VAULT -> new VaultTransaction(cachedParty, party, calculatedAmount, calculatedPrice, trade.getItem());
			case ITEM -> new ItemCurrencyTransaction(cachedParty,
					party,
					calculatedAmount,
					calculatedPrice,
					trade.getItem(),
					getCurrencyItem(),
					getCondensedCurrencies());
			case EXPERIENCE -> new ExpirienceTransaction(cachedParty, party, calculatedAmount, calculatedPrice, trade.getItem());
		};
	}
	
	@Override
	protected void sendTransactionMessage(TransactionResult result, int multiplier, Player player) {
		var lang = langManager();
		switch(result) {
			case OK -> notifyTransaction(player, multiplier);
			case SHOP_IS_PERFORMING_TRANSACTION -> lang.request("transaction.issue.buy.shop-performing-transaction").sendToAudience(player);
			case PARTY_NO_USE_PERMISSION -> lang.request("transaction.issue.buy.player-no-permission").sendToAudience(player);
			case CANCELLED -> lang.request("transaction.issue.buy.cancelled-external").sendToAudience(player);
			case INSUFFICIENT_FUNDS_SELLER -> lang.request("transaction.issue.buy.player-no-stock").sendToAudience(player);
			case INSUFFICIENT_FUNDS_BUYER -> notifyNoStock(player, multiplier);
			case INVENTORY_FULL_SELLER -> lang.request("transaction.issue.buy.player-no-space").sendToAudience(player);
			case INVENTORY_FULL_BUYER -> notifyNoSpace(player, multiplier);
			case OWNER_CANT_TRANSACT_OWN_SHOP -> lang.request("transaction.issue.buy.use-own-shop").sendToAudience(player);
			case PURCHASE_COOLDOWN -> notifyCooldownReached(player, multiplier);
			case PURCHASE_LIMIT_REACHED -> lang.request("transaction.issue.buy.player-transaction-limit-reached").sendToAudience(player);
			case BANNED -> lang.request("transaction.issue.buy.player-banned").sendToAudience(player);
		}
		
	}
}
