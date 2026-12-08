package com.wonkglorg.minecraft.shop.shop.trade;

import com.wonkglorg.minecraft.shop.shop.AbstractShop;
import com.wonkglorg.minecraft.shop.shop.TradeState;
import static com.wonkglorg.minecraft.shop.shop.TradeState.OK;
import com.wonkglorg.minecraft.shop.shop.TradeType;
import lombok.Getter;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.ApiStatus.Internal;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.text.DecimalFormat;
import java.util.UUID;

/**
 * Defines an offer for a trade
 */
public class TradeOffer{
	@Getter
	private final AbstractShop parent;
	@Getter
	private final UUID id;
	@Getter
	private final TradeType type;
	@Getter
	private final long creationDate;
	@Getter
	private final int amount;
	@Getter
	private final double price;
	@Getter
	private final ItemStack item;
	@Getter
	private final @Nullable ItemStack secondaryItem;
	
	/**
	 * Current stock amount of the trade, represents the stock since the last interaction, this might have changed and should be updated when trying to start a {@link com.wonkglorg.minecraft.shop.shop.transaction.Transaction}
	 */
	@Getter
	protected int stock;
	/**
	 * The current state of the shop stock based on the stock amount and space in the shops inventory
	 */
	@Getter
	private TradeState tradeState = OK;
	
	@Getter
	private int pendingPayoutCount;
	
	private boolean needsSaving = false;
	
	/**
	 * Used as a placeholder when an empty offer is needed.
	 */
	public static final TradeOffer EMPTY = new TradeOffer(null, UUID.randomUUID(), TradeType.SELL, 0, 0, 0, null, null);
	
	public TradeOffer(AbstractShop parent,
					  UUID id,
					  TradeType type,
					  long creationDate,
					  int amount,
					  double price,
					  ItemStack item,
					  @Nullable ItemStack secondaryItem) {
		this.parent = parent;
		this.id = id;
		this.type = type;
		this.creationDate = creationDate;
		this.amount = amount;
		this.price = price;
		this.item = item;
		this.secondaryItem = secondaryItem;
	}
	
	/**
	 *
	 * @return te maximum multiplier this trade allows based on the item being transacted.
	 */
	public int getMaximumFullStackMultiplier() {
		assert item != null;
		int maxStackSize = item.getMaxStackSize();
		
		if(amount > maxStackSize){
			return 1;
		}
		
		return Math.max(1, maxStackSize / amount);
	}
	
	public void setStock(int stock) {
		if(stock != this.stock){
			needsSaving = true;
		}
		this.stock = stock;
	}
	
	public void setTradeState(TradeState tradeState) {
		if(tradeState != this.tradeState){
			needsSaving = true;
		}
		this.tradeState = tradeState;
	}
	
	public void setPendingPayoutCount(int pendingPayoutCount) {
		if(pendingPayoutCount != this.pendingPayoutCount){
			needsSaving = true;
		}
		this.pendingPayoutCount = pendingPayoutCount;
	}
	
	@Internal
	public void setNeedsSaving(boolean needsSaving) {
		this.needsSaving = needsSaving;
	}
	
	public boolean needsSaving() {
		return needsSaving;
	}
	
	/**
	 * Shows the price of the shop as a proper formatted string to show to players
	 */
	public @NotNull String getPriceFormatted() {
		return formatPrice(price);
	}
	
	/**
	 * Formats a double to the decimal price format the shop shows
	 */
	public static @NotNull String formatPrice(double price) {
		return DECIMAL_FORMAT.format(price);
	}
	
	/**
	 * Decimal Format for prices
	 */
	public static final DecimalFormat DECIMAL_FORMAT = new DecimalFormat("0.##");
}