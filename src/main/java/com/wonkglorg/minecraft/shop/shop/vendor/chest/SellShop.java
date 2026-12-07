package com.wonkglorg.minecraft.shop.shop.vendor.chest;

import static com.wonkglorg.minecraft.shop.ShopPlugin.langManager;
import static com.wonkglorg.minecraft.shop.shop.TradeState.EMPTY;
import static com.wonkglorg.minecraft.shop.shop.TradeState.OK;
import static com.wonkglorg.minecraft.shop.shop.TradeState.OVERFILLED;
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
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import static java.lang.Boolean.TRUE;
import java.util.UUID;

public class SellShop extends AbstractChestShop{
	
	public SellShop(UUID shopId, Location signLoc, UUID player, Boolean admin, BlockFace facing, long creationDate, DisplayType type) {
		super(shopId, signLoc, player, admin, facing, creationDate, type);
	}
	
	@SuppressWarnings("DuplicatedCode")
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
		//amount is always positive
		var amount = getAmount();
		assert amount > 0;
		
		//starts a mock transaction to get accurate data on what the actual trade logic would do
		Transaction transaction = startTransaction(null, 1);
		if(CONDENSE_CURRENCY.isEnabled() && TRUE == getSetting(CONDENSE_CURRENCY) && !isAdmin){
			condenseCurrency(transaction.getSeller().getInventory());
		}
		double availableFunds = transaction.getSellerAvailableItems();
		trade.setStock((int) (availableFunds / amount));
		
		//if we have no stock there is no need to check further
		if(trade.getStock() < 1){
			setShopState(EMPTY, true);
			return;
		}
		
		//if the shop gives out items for free no need to check space cause the shop receives nothing
		if(getPrice() == 0){
			setShopState(OK, true);
			return;
		} else {
			//check if the shop has space to accept payment
			if(transaction.canSellerAcceptPayment()){
				setShopState(OK, true);
				return;
			}
		}
		//its non of the above so it must be overfilled no need to do another check for that.
		setShopState(OVERFILLED, true);
	}
	
	@Override
	protected @NotNull Transaction startTransaction(TransactionParty party, ShopTransactionParty cachedParty, int multiplier) {
		int calculatedAmount = getAmount() * multiplier;
		double calculatedPrice = getPrice() * multiplier;
		return switch(getCurrencyType()) {
			case VAULT -> new VaultTransaction(party, cachedParty, calculatedAmount, calculatedPrice, trade.getItem());
			case ITEM -> new ItemCurrencyTransaction(party,
					cachedParty,
					calculatedAmount,
					calculatedPrice,
					trade.getItem(),
					getCurrencyItem(),
					getCondensedCurrencies());
			case EXPERIENCE -> new ExpirienceTransaction(party, cachedParty, calculatedAmount, calculatedPrice, trade.getItem());
		};
	}
	
	@Override
	protected void sendTransactionMessage(TransactionResult result, int multiplier, Player player) {
		var lang = langManager();
		switch(result) {
			case OK -> notifyTransaction(player, multiplier);
			case SHOP_IS_PERFORMING_TRANSACTION -> lang.request("transaction.issue.sell.shop-performing-transaction").sendToAudience(player);
			case PARTY_NO_USE_PERMISSION -> lang.request("transaction.issue.sell.player-no-permission").sendToAudience(player);
			case CANCELLED -> lang.request("transaction.issue.sell.cancelled-external").sendToAudience(player);
			case INSUFFICIENT_FUNDS_BUYER -> lang.request("transaction.issue.sell.player-no-stock").sendToAudience(player);
			case INSUFFICIENT_FUNDS_SELLER -> notifyNoStock(player, multiplier);
			case INVENTORY_FULL_BUYER -> lang.request("transaction.issue.sell.player-no-space").sendToAudience(player);
			case INVENTORY_FULL_SELLER -> notifyNoSpace(player, multiplier);
			case OWNER_CANT_TRANSACT_OWN_SHOP -> lang.request("transaction.issue.sell.use-own-shop").sendToAudience(player);
			case PURCHASE_COOLDOWN -> notifyCooldownReached(player, multiplier);
			case PURCHASE_LIMIT_REACHED -> lang.request("transaction.issue.sell.player-transaction-limit-reached").sendToAudience(player);
			case BANNED -> lang.request("transaction.issue.sell.player-banned").sendToAudience(player);
		}
		
	}
}
