package com.wonkglorg.minecraft.shop.shop;

import com.wonkglorg.minecraft.shop.shop.trade.TradeOffer;
import static com.wonkglorg.minecraft.shop.shop.trade.TradeOffer.formatPrice;
import lombok.Getter;
import org.jetbrains.annotations.ApiStatus.Internal;
import org.jetbrains.annotations.NotNull;

import java.util.UUID;

/**
 * Defines a shop that has a single trade to offer.
 */
public non-sealed abstract class SingleTradeShop extends AbstractShop{
	/**
	 * The trade this shop offers
	 */
	@Getter
	protected TradeOffer trade;
	
	public SingleTradeShop(UUID id, long creationDate, UUID owner, boolean isAdmin, ShopType type) {
		super(id, creationDate, owner, isAdmin, type);
	}
	
	/**
	 * Sets the trade this shop offers
	 */
	@Internal
	public void setInitialTrade(TradeOffer trade) {
		if(this.trade != null){
			throw new IllegalArgumentException("trade initialisation attempt on a single trade shop with a trade already defined %s".formatted(this));
		}
		this.trade = trade;
	}
	
	public double getPrice() {
		return trade.getPrice();
	}
	
	public int getAmount() {
		return trade.getAmount();
	}
	
	/**
	 * @return If the shop is fully initialized and has a valid item
	 */
	@SuppressWarnings("BooleanMethodIsAlwaysInverted")
	public boolean isInitialized() {
		return (trade != null);
	}
	
	/**
	 * Shows the price of the shop as a proper formatted string to show to players
	 */
	public @NotNull String getPriceFormatted() {
		return formatPrice(trade.getPrice());
	}
	
	@Override
	public String toString() {
		return "SingleTradeShop{" +
			   "trade=" +
			   trade +
			   ", id=" +
			   id +
			   ", creationDate=" +
			   creationDate +
			   ", needsSave=" +
			   needsSave +
			   ", isLoaded=" +
			   isLoaded +
			   ", owner=" +
			   owner +
			   ", isAdmin=" +
			   isAdmin +
			   ", bannedPlayers=" +
			   bannedPlayers +
			   ", trustedPlayers=" +
			   trustedPlayers +
			   ", isPerformingTransaction=" +
			   isPerformingTransaction +
			   '}';
	}
}
