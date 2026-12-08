package com.wonkglorg.minecraft.shop.shop;

import static com.wonkglorg.minecraft.shop.ShopPlugin.shopManager;
import com.wonkglorg.minecraft.shop.db.ShopDatabase;
import lombok.Getter;
import org.bukkit.Location;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.ApiStatus.Internal;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Defines a shop that has multiple trades to offer.
 */
public abstract non-sealed class MultiTradeShop extends AbstractShop{
	/**
	 * The trades this merchant offers
	 */
	@Getter
	protected final Map<UUID, TradeOffer> trades = new ConcurrentHashMap<>();
	
	protected MultiTradeShop(UUID id, long creationDate, UUID owner, boolean isAdmin, ShopType shopType, Location location) {
		super(id, creationDate, owner, isAdmin, shopType, location);
	}
	
	/**
	 * Called when the shop is loaded from the database
	 */
	@Internal
	public void setInitialTradeOffers(Set<ShopDatabase.ImmutableTradeOffer> offers) {
		if(!trades.isEmpty()){
			throw new IllegalArgumentException("Stuff");
		}
		for(var offer : offers){
			if(offer == null){
				continue;
			}
			TradeOffer tradeOffer = new TradeOffer(offer);
			trades.put(tradeOffer.getTradeId(), tradeOffer);
		}
	}
	
	/**
	 * @return If the shop is fully initialized and has a valid item
	 */
	@SuppressWarnings("BooleanMethodIsAlwaysInverted")
	@Override
	public boolean isInitialized() {
		return (!trades.isEmpty());
	}
	
	@Override
	public void removeTrade(UUID tradeId) {
		TradeOffer trade = trades.get(tradeId);
		if(trade != null){
			shopManager().getDatabase().markTradeAsExpired(trade);
		}
	}
	
	@Override
	public TradeOffer createTrade(TradeType type, int amount, double price, ItemStack item, @Nullable ItemStack secondaryItem) {
		var newTrade = new TradeOffer(type, amount, price, item, secondaryItem);
		shopManager().getDatabase().registerShopTrade(newTrade);
		trades.put(newTrade.getTradeId(), newTrade);
		return newTrade;
	}
	
	public void addTradeOffer(TradeOffer offer) {
		if(trades.containsKey(offer.getTradeId())){
			throw new IllegalArgumentException("A trade offer was assigned to a shop with an id that is already present on the shop %s".formatted(this));
		}
		trades.put(offer.getTradeId(), offer);
	}
	
	public void remove(UUID tradeId) {
		trades.remove(tradeId);
	}
	
	@Override
	public String toString() {
		return "MultiTradeShop{" +
			   "trades=" +
			   trades +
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
		return trades.values().iterator();
	}
}
