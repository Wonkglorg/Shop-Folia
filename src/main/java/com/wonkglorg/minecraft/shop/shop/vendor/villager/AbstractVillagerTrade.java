package com.wonkglorg.minecraft.shop.shop.vendor.villager;

import static com.wonkglorg.minecraft.shop.ShopPlugin.logger;
import com.wonkglorg.minecraft.shop.shop.ShopType;
import com.wonkglorg.minecraft.shop.shop.vendor.Transactionable;
import com.wonkglorg.minecraft.shop.shop.vendor.chest.BarterShop;
import com.wonkglorg.minecraft.shop.shop.vendor.chest.GambleShop;
import lombok.Getter;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

public class AbstractVillagerTrade implements Transactionable{
	/**
	 * The villager shop this trade belongs to
	 */
	@Getter
	private VillagerShop villagerShop;
	/**
	 * The unique ID of the trade used to reference in transactions.
	 */
	@Getter
	private final UUID tradeUUID;
	/**
	 * The type of the shop
	 */
	@Getter
	protected ShopType type;
	@Getter
	private final long creationTime;
	
	@Getter
	private final double price;
	
	@Getter
	private final int amount;
	/**
	 * The stock this trade has
	 */
	@Getter
	private int stock;
	/**
	 * The resulting items from a trade that can be taken by the player
	 */
	@Getter
	private int storedGoods;
	/**
	 * The main item being traded, in case of {@link GambleShop} this represents the item that was rolled during the last transaction, also rolls an item when {@link #getItemStack()} is being called when this variable is null
	 */
	protected @Nullable ItemStack item;
	/**
	 * The secondary item being traded used for {@link BarterShop}
	 */
	protected @Nullable ItemStack secondaryItem;
	
	public AbstractVillagerTrade(VillagerShop villagerShop,
								 UUID tradeUUID,
								 ShopType type,
								 long creationTime,
								 double price,
								 int amount,
								 int stock,
								 int storedGoods,
								 ItemStack item,
								 ItemStack secondaryItem) {
		this.villagerShop = villagerShop;
		this.tradeUUID = tradeUUID;
		this.type = type;
		this.price = price;
		this.amount = amount;
		this.stock = stock;
		this.storedGoods = storedGoods;
		this.item = item;
		this.secondaryItem = secondaryItem;
		this.creationTime = creationTime;
	}
	
	public static @Nullable AbstractVillagerTrade create(@NotNull VillagerShop villagerShop,
														 @NotNull UUID tradeId,
														 int stock,
														 int storedGoods,
														 double pri,
														 int amt,
														 ShopType shopType,
														 long creationDate,
														 @NotNull ItemStack item,
														 @Nullable ItemStack secondaryItem) {
		
		return switch(shopType) {
			case SELL -> new SellVillagerTrade(villagerShop, tradeId, creationDate, pri, amt, stock, storedGoods, item);
			case BUY -> new BuyVillagerTrade(villagerShop, tradeId, creationDate, pri, amt, stock, storedGoods, item);
			case BARTER -> new BarterVillagerTrade(villagerShop, tradeId, creationDate, pri, amt, stock, storedGoods, item, secondaryItem);
			default -> {
				logger().severe("Unable to load load villager trade no trade of type " + shopType + " possible");
				yield null;
			}
		};
	}
	
	@Override
	public void updateStock() {
	
	}
	
	/**
	 * @return copy of the main item of this shop (always with a count of 1)
	 */
	public @Nullable ItemStack getItemStack() {
		if(item != null){
			ItemStack is = item.clone();
			is.setAmount(1);
			return is;
		}
		return null;
	}
	
	/**
	 * @return copy of the secondary item of this shop (always with a count of 1)
	 */
	public @Nullable ItemStack getSecondaryItemStack() {
		if(secondaryItem != null){
			ItemStack is = secondaryItem.clone();
			is.setAmount(1);
			return is;
		}
		return null;
	}
	
	public void addStock(int stock) {
		this.stock += stock;
	}
	
	public void removeStock(int stock) {
		this.stock -= stock;
	}
}
