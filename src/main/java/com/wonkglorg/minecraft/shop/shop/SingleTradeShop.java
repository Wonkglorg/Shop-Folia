package com.wonkglorg.minecraft.shop.shop;

import com.wonkglorg.minecraft.shop.ShopPlugin;
import com.wonkglorg.minecraft.shop.db.ShopDatabase.ImmutableTradeOffer;
import com.wonkglorg.minecraft.shop.event.PlayerRemoveTradeEvent;
import com.wonkglorg.minecraft.shop.manager.PlayerManager;
import com.wonkglorg.minecraft.shop.manager.player.OnlinePlayerProfile;
import com.wonkglorg.minecraft.shop.manager.player.PlayerProfile;
import static com.wonkglorg.minecraft.shop.shop.AbstractShop.TradeOffer.formatPrice;
import static com.wonkglorg.minecraft.shop.shop.settings.Settings.PURCHASE_COOLDOWN;
import static com.wonkglorg.minecraft.shop.shop.settings.Settings.PURCHASE_LIMIT;
import lombok.Getter;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.ApiStatus.Internal;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Iterator;
import java.util.Set;
import java.util.UUID;

/**
 * Defines a shop that has a single trade to offer.
 */
public abstract non-sealed class SingleTradeShop extends AbstractShop{
	/**
	 * The trade this shop offers
	 */
	@Getter
	protected TradeOffer trade;
	
	protected SingleTradeShop(UUID id, long creationDate, UUID owner, boolean isAdmin, ShopType type, Location location, Location secondaryLocation) {
		super(id, creationDate, owner, isAdmin, type, location, secondaryLocation);
	}
	
	/**
	 * Sets the trade this shop offers
	 */
	@Internal
	public void setInitialTrade(ImmutableTradeOffer offer) {
		if(this.trade != null){
			throw new IllegalArgumentException("trade initialisation attempt on a single trade shop with a trade already defined %s".formatted(this));
		}
		this.trade = new TradeOffer(offer);
	}
	
	public boolean hasTrade() {
		return this.trade != null;
	}
	
	public double getPrice() {
		if(trade == null){
			return 0;
		}
		return trade.getPrice();
	}
	
	public int getAmount() {
		if(trade == null){
			return 0;
		}
		return trade.getAmount();
	}
	
	public int getStock() {
		if(trade == null){
			return 0;
		}
		return trade.getStock();
	}
	
	public TradeType getTradeType() {
		if(trade == null){
			return TradeType.SELL;
		}
		return trade.getType();
	}
	
	public TradeState getTradeState() {
		if(trade == null){
			return TradeState.OK;
		}
		return trade.getTradeState();
	}
	
	/**
	 * Evaluates the shop state this player should see this shop as (this differs from {@link TradeOffer#getTradeState()} when either a purchase limit or a purchase cooldown is defined
	 *
	 * @param profile the profile of te player
	 */
	public TradeStateClient getClientShopState(OnlinePlayerProfile profile) {
		if(bannedPlayers.contains(profile.getUuid()) && !profile.canBypassShopBan()){
			return TradeStateClient.BANNED;
		}
		if(remainingTradesBeforeLimitReached(profile) <= 0){
			return TradeStateClient.LIMIT_REACHED;
		}
		
		if(remainingCooldownBeforeTransactionPossible(profile) > 0){
			return TradeStateClient.ON_COOLDOWN;
		}
		
		return getTrade().getTradeState().getClientState();
	}
	
	protected int remainingTradesBeforeLimitReached(PlayerProfile profile) {
		if(!PURCHASE_LIMIT.isEnabled()){
			return 9999;
		}
		
		int purchaseLimit = getSetting(PURCHASE_LIMIT);
		if(purchaseLimit == 0){
			return 9999;
		}
		return Math.max(0, purchaseLimit - profile.getPurchaseCount(this.trade));
	}
	
	/**
	 * How often the given player has used this shop
	 */
	public int usageTimes(PlayerProfile player) {
		return player.getPurchaseCount(this.trade);
	}
	
	/**
	 * When the player has last used the shop, provided in millisecond timestamp
	 */
	public long lastUsedTime(PlayerProfile player) {
		return player.getLastPurchaseTime(this.trade);
	}
	
	protected long remainingCooldownBeforeTransactionPossible(PlayerProfile profile) {
		if(!PURCHASE_COOLDOWN.isEnabled()){
			return 0;
		}
		
		long purchaseCooldown = getSetting(PURCHASE_COOLDOWN);
		if(purchaseCooldown == 0){
			return 0;
		}
		long purchaseTime = profile.getLastPurchaseTime(this.trade);
		if(purchaseTime == 0){
			return 0;
		}
		
		long cooldownExpiresAt = purchaseTime + purchaseCooldown;
		long remaining = cooldownExpiresAt - System.currentTimeMillis();
		
		if(remaining <= 0){
			return 0;
		}
		
		return remaining;
	}
	
	@Override
	public TradeOffer removeTrade(UUID tradeId) {
		if(trade == null){
			return null;
		}
		TradeOffer removedTrade = trade;
		trade = null;
		return removedTrade;
	}
	
	@Override
	public TradeOffer createTrade(TradeType type, int amount, double price, ItemStack item, @Nullable ItemStack secondaryItem) {
		if(trade != null){
			throw new IllegalArgumentException("A Trade is already defined for this single trade shop %s!".formatted(this));
		}
		trade = new TradeOffer(type, amount, price, item, secondaryItem);
		return trade;
	}
	
	/**
	 * Evaluates the shop state this player should see this shop as (this differs from {@link TradeOffer#getTradeState()} when either a purchase limit or a purchase cooldown is defined
	 *
	 * @param player the player
	 */
	public TradeStateClient getClientShopState(Player player) {
		return getClientShopState(PlayerManager.getOnlineProfile(player));
	}
	
	/**
	 * @return If the shop is fully initialized and has a valid item
	 */
	@SuppressWarnings("BooleanMethodIsAlwaysInverted")
	@Override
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
	
	@Override
	public @NotNull Iterator<TradeOffer> iterator() {
		return Set.of(trade).iterator();
	}
}
