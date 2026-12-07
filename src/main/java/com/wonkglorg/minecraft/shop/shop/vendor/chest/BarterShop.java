package com.wonkglorg.minecraft.shop.shop.vendor.chest;

import static com.wonkglorg.minecraft.shop.ShopPlugin.langManager;
import static com.wonkglorg.minecraft.shop.shop.TradeState.EMPTY;
import static com.wonkglorg.minecraft.shop.shop.TradeState.OK;
import static com.wonkglorg.minecraft.shop.shop.TradeState.OVERFILLED;
import com.wonkglorg.minecraft.shop.shop.trade.TradeOffer;
import com.wonkglorg.minecraft.shop.shop.transaction.ItemTransaction;
import com.wonkglorg.minecraft.shop.shop.transaction.Transaction;
import com.wonkglorg.minecraft.shop.shop.transaction.TransactionResult;
import com.wonkglorg.minecraft.shop.shop.transaction.party.ShopTransactionParty;
import com.wonkglorg.minecraft.shop.shop.transaction.party.TransactionParty;
import com.wonkglorg.minecraft.shop.shop.vendor.chest.display.DisplayType;
import org.bukkit.Location;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.UUID;

public class BarterShop extends AbstractChestShop{
	
	public BarterShop(UUID shopId, Location signLoc, UUID player, Boolean admin, BlockFace facing, long creationDate, DisplayType type) {
		super(shopId, signLoc, player, admin, facing, creationDate, type);
	}
	
	@Override
	protected @NotNull Transaction startTransaction(TransactionParty party, ShopTransactionParty cachedParty, int multiplier) {
		int calculatedAmount = getAmount() * multiplier;
		double calculatedPrice = getPrice() * multiplier;
		return new ItemTransaction(party, cachedParty, calculatedAmount, calculatedPrice, getItemStack(), getSecondaryItemStack());
	}
	
	@Override
	protected void calculateStock() {
		TradeOffer tradeOffer = getTrade();
		if(this.isAdmin){
			// There is always stock in the admin shop!
			tradeOffer.setStock(Integer.MAX_VALUE);
			setShopState(OK, true);
			return;
		}
		if(tradeOffer.getItem() == null || tradeOffer.getSecondaryItem() == null){
			//leave cached value
			return;
		}
		Transaction transaction = startTransaction(null, 1);
		
		double availableFunds = transaction.getSellerAvailableItems();
		int stock = (int) (availableFunds / this.getAmount());
		tradeOffer.setStock(stock);
		if(stock < 1 && getAmount() > 0){
			setShopState(EMPTY, true);
			return;
		}
		
		if(getPrice() == 0){
			setShopState(OK, true);
			return;
		}
		
		if(transaction.canSellerAcceptPayment()){
			setShopState(OK, true);
			return;
		}
		setShopState(OVERFILLED, true);
	}
	
	@Override
	protected void sendTransactionMessage(TransactionResult result, int multiplier, Player player) {
		var lang = langManager();
		switch(result) {
			case OK -> notifyTransaction(player, multiplier);
			case SHOP_IS_PERFORMING_TRANSACTION -> lang.request("transaction.issue.barter.shop-performing-transaction").sendToAudience(player);
			case PARTY_NO_USE_PERMISSION -> lang.request("transaction.issue.barter.player-no-permission").sendToAudience(player);
			case CANCELLED -> lang.request("transaction.issue.barter.cancelled-external").sendToAudience(player);
			case INSUFFICIENT_FUNDS_BUYER -> lang.request("transaction.issue.barter.player-no-stock").sendToAudience(player);
			case INSUFFICIENT_FUNDS_SELLER -> notifyNoStock(player, multiplier);
			case INVENTORY_FULL_BUYER -> lang.request("transaction.issue.barter.player-no-space").sendToAudience(player);
			case INVENTORY_FULL_SELLER -> notifyNoSpace(player, multiplier);
			case OWNER_CANT_TRANSACT_OWN_SHOP -> lang.request("transaction.issue.barter.use-own-shop").sendToAudience(player);
			case PURCHASE_COOLDOWN -> notifyCooldownReached(player, multiplier);
			case PURCHASE_LIMIT_REACHED -> lang.request("transaction.issue.barter.player-transaction-limit-reached").sendToAudience(player);
			case BANNED -> lang.request("transaction.issue.barter.player-banned").sendToAudience(player);
		}
		
	}
	
}
