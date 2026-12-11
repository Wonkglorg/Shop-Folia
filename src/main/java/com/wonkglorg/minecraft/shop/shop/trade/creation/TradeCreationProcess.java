package com.wonkglorg.minecraft.shop.shop.trade.creation;

import com.wonkglorg.minecraft.shop.ShopPlugin;
import static com.wonkglorg.minecraft.shop.ShopPlugin.langManager;
import static com.wonkglorg.minecraft.shop.ShopPlugin.logger;
import static com.wonkglorg.minecraft.shop.ShopPlugin.shopDatabase;
import static com.wonkglorg.minecraft.shop.ShopPlugin.shopManager;
import com.wonkglorg.minecraft.shop.db.ShopDatabase.DatabaseResult;
import com.wonkglorg.minecraft.shop.db.ShopDatabase.ImmutableTradeOffer;
import com.wonkglorg.minecraft.shop.event.PlayerPostCreateShopEvent;
import com.wonkglorg.minecraft.shop.event.PlayerPostInitializeTradeOfferEvent;
import com.wonkglorg.minecraft.shop.event.PlayerPreInitializeItemTradeOfferEvent;
import com.wonkglorg.minecraft.shop.manager.player.PlayerProfile;
import com.wonkglorg.minecraft.shop.shop.AbstractShop;
import com.wonkglorg.minecraft.shop.shop.AbstractShop.TradeOffer;
import com.wonkglorg.minecraft.shop.shop.SingleTradeShop;
import com.wonkglorg.minecraft.shop.shop.TradeState;
import com.wonkglorg.minecraft.shop.shop.TradeType;
import com.wonkglorg.minecraft.shop.shop.trade.TradeCreationValidationResult;
import static com.wonkglorg.minecraft.shop.shop.trade.TradeCreationValidationResult.DATABASE_ERROR;
import static com.wonkglorg.minecraft.shop.shop.trade.TradeCreationValidationResult.EVENT_CANCELLED;
import static com.wonkglorg.minecraft.shop.shop.trade.TradeCreationValidationResult.INVALID_AMOUNT;
import static com.wonkglorg.minecraft.shop.shop.trade.TradeCreationValidationResult.INVALID_ITEM;
import static com.wonkglorg.minecraft.shop.shop.trade.TradeCreationValidationResult.INVALID_PRICE;
import static com.wonkglorg.minecraft.shop.shop.trade.TradeCreationValidationResult.NOT_COMPLETED_YET;
import static com.wonkglorg.minecraft.shop.shop.trade.TradeCreationValidationResult.NO_PERMISSION;
import static com.wonkglorg.minecraft.shop.shop.trade.TradeCreationValidationResult.SUCCESS;
import com.wonkglorg.minecraft.shop.shop.vendor.sign.AbstractSignShop;
import lombok.Getter;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;

import java.util.UUID;

/**
 * The base of every process that wants to add a new trade to a shop.
 */
public class TradeCreationProcess{
	/**
	 * The player creating the trade
	 */
	@Getter
	protected final Player player;
	/**
	 * The unique id of the trade
	 */
	@Getter
	protected final UUID tradeId;
	/**
	 * Time this process was created
	 */
	@Getter
	protected final long creationTime = System.currentTimeMillis();
	
	/**
	 * The shop this trade is being created for
	 */
	@Getter
	protected final AbstractShop shop;
	/**
	 * The type of trade this creation process will represent
	 */
	@Getter
	protected final TradeType type;
	/**
	 * The amount the trade should give out
	 */
	@Getter
	private int amount = -1;
	/**
	 * The price the trades expects to be paid
	 */
	@Getter
	private double price = -1;
	/**
	 * The item being traded
	 */
	@Getter
	private ItemStack stack = null;
	/**
	 * The secondary item being traded in case of {@link com.wonkglorg.minecraft.shop.shop.TradeType#BARTER} trades
	 */
	@Getter
	private ItemStack secondaryStack = null;
	private TradeOffer createdOffer = null;
	
	protected TradeCreationProcess(Player player, AbstractShop shop, TradeType type) {
		this.player = player;
		if(shop instanceof SingleTradeShop singleTradeShop){
			tradeId = singleTradeShop.getId();
		} else {
			tradeId = UUID.randomUUID();
		}
		this.shop = shop;
		this.type = type;
	}
	
	public TradeCreationValidationResult setAmount(int amount) {
		if(amount < 0){
			logger().severe("Trade amount for trade '%s' cannot be less than 0! Was '%s'".formatted(this, amount));
			return INVALID_AMOUNT;
		}
		this.amount = amount;
		return SUCCESS;
	}
	
	public TradeCreationValidationResult setPrice(double price) {
		if(price < 0){
			logger().severe("Trade amount for trade '%s' cannot be less than 0! Was '%s'".formatted(this, price));
			return INVALID_PRICE;
		}
		this.price = price;
		return SUCCESS;
	}
	
	/**
	 * @return If all values are set to create the trade.
	 */
	public boolean isCompleted() {
		return amount != -1 && price != -1 && stack != null && (type != TradeType.BARTER || secondaryStack != null);
	}
	
	public TradeCreationValidationResult setPrimaryItem(@NotNull ItemStack itemStack, @NotNull Player player) {
		TradeCreationValidationResult result = validateItem(itemStack, player);
		if(result == SUCCESS){
			stack = itemStack;
			logger().debug("Setting primary-item for trade: " + itemStack);
		}
		return result;
	}
	
	public TradeCreationValidationResult setSecondaryItem(@NotNull ItemStack itemStack, @NotNull Player player) {
		TradeCreationValidationResult result = validateItem(itemStack, player);
		if(result == SUCCESS){
			secondaryStack = itemStack;
			logger().debug("Setting secondary-item for trade: " + itemStack);
		}
		return result;
	}
	
	/**
	 * Validates if an item can be set as part of the trade creation process
	 */
	private TradeCreationValidationResult validateItem(@NotNull ItemStack itemStack, @NotNull Player player) {
		if(!shopManager().passesItemListCheck(itemStack)){
			logger().debug("Item is not allowed to be set as a shop");
			langManager().request("interaction.issues.create.item-filter-deny").sendToAudience(player);
			return INVALID_ITEM;
		}
		
		logger().debug("Sending shop pre init event");
		var shopEvent = new PlayerPreInitializeItemTradeOfferEvent(player,
				new ImmutableTradeOffer(tradeId, type, creationTime, amount, 0, price, 0, TradeState.OK, stack, secondaryStack),
				itemStack);
		Bukkit.getPluginManager().callEvent(shopEvent);
		
		if(shopEvent.isCancelled()){
			logger().debug("Event was cancelled by third party plugin");
			langManager().request("interaction.issues.create.cancel").sendToAudience(player);
			return EVENT_CANCELLED;
		}
		return SUCCESS;
	}
	
	/**
	 * Creates a trade offer from the provided process for the specified {@link AbstractShop} this offer is already assigned to the shop and doesn't need to be added manually, calls {@link PlayerPostInitializeTradeOfferEvent}.<br>
	 * If the method was already called returns a cached copy of the created offer without calling any other events or modifications to the shop.
	 */
	public TradeOffer createOffer() {
		if(createdOffer != null){
			return createdOffer;
		}
		createdOffer = shop.createTrade(type, amount, price, stack, secondaryStack);
		Bukkit.getPluginManager().callEvent(new PlayerPostInitializeTradeOfferEvent(player, createdOffer));
		return createdOffer;
	}
	
	/**
	 * Adds an item to the process, if the trade type is barter fills the first then the second slot
	 *
	 * @param itemStack the stack to add
	 * @param player the player adding the stack
	 * @return the result of the validation
	 */
	public TradeCreationValidationResult addItem(@NotNull ItemStack itemStack, @NotNull Player player) {
		if(type != TradeType.BARTER){
			return setPrimaryItem(itemStack, player);
		}
		
		if(this.stack == null){
			return setPrimaryItem(itemStack, player);
		}
		
		return setSecondaryItem(itemStack, player);
	}
	
	/**
	 * Adds an item to the process, if the trade type is barter fills the first then the second slot, if this action finishes the creation process registers the trade in the shop, writes it to the database and finished the transaction
	 *
	 * @param itemStack the stack to add
	 * @param player the player adding the stack
	 * @return the result of the validation
	 */
	public TradeCreationValidationResult addItemAndRegisterIfFinished(@NotNull ItemStack itemStack, @NotNull Player player) {
		TradeCreationValidationResult result = addItem(itemStack, player);
		if(result.failed()){
			return result;
		}
		
		if(!isCompleted()){
			return NOT_COMPLETED_YET;
		}
		
		if(!PlayerProfile.isAllowedToAddTrade(player, shop.getShopType(), type)){
			return NO_PERMISSION;
		}
		
		//if its a sign shop the registration happens together with the offer so its fine to do a proper registration
		if(shop instanceof AbstractSignShop){
			//call event here as sign shops are only completed when the trade finishes.
			ShopPlugin.getPlugin().getServer().getPluginManager().callEvent(new PlayerPostCreateShopEvent(player, shop));
			createOffer();
			//todo how do I handle the future what if it fails?
			shopManager().registerShop(shop);
			finish();
			return SUCCESS;
		}
		
		if(shop instanceof SingleTradeShop singleTradeShop){
			if(singleTradeShop.hasTrade()){
				TradeOffer removed = singleTradeShop.removeTrade(singleTradeShop.getTrade().getTradeId());
				var dbResult = shopDatabase().markTradeAsRemoved(removed.getTradeId());
				if(dbResult == DatabaseResult.FAIL){
					return DATABASE_ERROR;
				}
			}
		}
		TradeOffer offer = createOffer();
		shopDatabase().registerShopTrade(offer);
		finish();
		return SUCCESS;
	}
	
	public void finish() {
		shopManager().removeTradeCreationProcess(player);
	}
}
