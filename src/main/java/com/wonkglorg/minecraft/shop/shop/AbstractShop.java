package com.wonkglorg.minecraft.shop.shop;

import com.wonkglorg.minecraft.config.lang.LangRequest;
import com.wonkglorg.minecraft.shop.AdminOfflinePlayer;
import com.wonkglorg.minecraft.shop.ShopPlugin;
import static com.wonkglorg.minecraft.shop.ShopPlugin.getPlugin;
import static com.wonkglorg.minecraft.shop.ShopPlugin.isBedrockPlayer;
import static com.wonkglorg.minecraft.shop.ShopPlugin.langManager;
import static com.wonkglorg.minecraft.shop.ShopPlugin.logger;
import static com.wonkglorg.minecraft.shop.ShopPlugin.shopClientManager;
import static com.wonkglorg.minecraft.shop.ShopPlugin.shopDatabase;
import static com.wonkglorg.minecraft.shop.ShopPlugin.shopManager;
import com.wonkglorg.minecraft.shop.config.ItemConfig.CurrencyDenomination;
import com.wonkglorg.minecraft.shop.db.ShopDatabase.ImmutableTradeOffer;
import com.wonkglorg.minecraft.shop.dialogs.ShopSettingsDialogBuilder;
import com.wonkglorg.minecraft.shop.item.ItemNameFormat.FormatUse;
import static com.wonkglorg.minecraft.shop.item.ItemNameFormat.getItemHover;
import static com.wonkglorg.minecraft.shop.item.ItemNameFormat.itemName;
import com.wonkglorg.minecraft.shop.manager.PlayerManager;
import com.wonkglorg.minecraft.shop.manager.PlayerNameCache;
import com.wonkglorg.minecraft.shop.manager.ShopManager;
import com.wonkglorg.minecraft.shop.manager.player.OnlinePlayerProfile;
import com.wonkglorg.minecraft.shop.manager.player.PlayerProfile;
import com.wonkglorg.minecraft.shop.shop.AbstractShop.TradeOffer;
import static com.wonkglorg.minecraft.shop.shop.TradeState.OK;
import com.wonkglorg.minecraft.shop.shop.settings.Setting;
import static com.wonkglorg.minecraft.shop.shop.settings.Settings.PURCHASE_COOLDOWN;
import static com.wonkglorg.minecraft.shop.shop.settings.Settings.PURCHASE_LIMIT;
import com.wonkglorg.minecraft.shop.shop.vendor.sign.AbstractSignShop;
import com.wonkglorg.minecraft.shop.shop.vendor.sign.BarterShop;
import com.wonkglorg.minecraft.shop.shop.vendor.sign.BuyShop;
import com.wonkglorg.minecraft.shop.shop.vendor.sign.GambleShop;
import com.wonkglorg.minecraft.shop.shop.vendor.sign.SellShop;
import com.wonkglorg.minecraft.shop.shop.vendor.sign.display.DisplayType;
import com.wonkglorg.minecraft.shop.util.UtilMethods;
import lombok.Getter;
import lombok.Setter;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.ApiStatus.Internal;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.jspecify.annotations.NonNull;

import java.text.DecimalFormat;
import java.util.Collection;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import static java.util.concurrent.CompletableFuture.completedFuture;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The base class of every trader. Implements a variety of methods and fields that every valid trade has to contain.
 */
public abstract sealed class AbstractShop implements Iterable<TradeOffer>, Comparable<AbstractShop> permits MultiTradeShop, SingleTradeShop{
	
	/**
	 * Static reference used for all admin shop owners
	 */
	public static final AdminOfflinePlayer adminOfflinePlayer = new AdminOfflinePlayer();
	
	/**
	 * The shops unique identifier
	 */
	@Getter
	protected final UUID id;
	/**
	 * The type of shop
	 */
	@Getter
	protected final ShopType shopType;
	
	/**
	 * The millisecond time of the shops creation
	 */
	@Getter
	protected long creationDate;
	
	/**
	 * If the shop needs to be saved to the db due to changed values
	 */
	@Setter
	protected boolean needsSave = false;
	/**
	 * Has the shop been fully loaded via {@link #load()}
	 */
	@Getter
	protected boolean isLoaded = false;
	
	/**
	 * Shop owners uuid
	 */
	protected UUID owner;
	
	/**
	 * If the shop is considered an admin shop
	 */
	@Getter
	protected boolean isAdmin;
	
	/**
	 * The UUID of every user that is banned from using this trader
	 */
	@Getter
	protected final Set<UUID> bannedPlayers = new HashSet<>();
	
	/**
	 * What players are trusted at this shop
	 */
	@Getter
	protected final Set<UUID> trustedPlayers = new HashSet<>();
	
	/**
	 * Custom settings this shop has defined.
	 */
	private final Map<Setting<?>, Object> settings = new ConcurrentHashMap<>();
	
	/**
	 * If the shop is currently performing a transaction
	 */
	@Getter
	protected boolean isPerformingTransaction;
	
	/**
	 * The last time the owner received an out-of-stock notification
	 */
	@Getter
	protected long lastOutOfStockNotification = 0;
	
	/**
	 * The location of the shop
	 */
	@Getter
	protected final Location location;
	
	/**
	 * A secondary location relevant to the shop, this differs on shop implementation and might be unused for certain shops
	 * <br>
	 * {@link AbstractSignShop} uses this location as the reference to where the container is located
	 */
	@Getter
	protected final @Nullable Location secondaryLocation;
	
	protected AbstractShop(UUID id,
						   long creationDate,
						   UUID owner,
						   boolean isAdmin,
						   ShopType shopType,
						   Location location,
						   @Nullable Location secondaryLocation) {
		this.id = id;
		this.creationDate = creationDate;
		this.isAdmin = isAdmin;
		if(isAdmin){
			this.owner = AdminOfflinePlayer.getAdminUUID();
		} else {
			this.owner = owner;
		}
		this.shopType = shopType;
		this.location = location;
		this.secondaryLocation = secondaryLocation;
	}
	
	public static AbstractSignShop createSignShop(UUID id,
												  UUID owner,
												  long creationDate,
												  boolean isAdmin,
												  TradeType type,
												  Location signLocation,
												  Location containerLocation,
												  DisplayType displayType) {
		
		return switch(type) {
			case SELL -> new SellShop(id, signLocation, containerLocation, owner, isAdmin, creationDate, displayType);
			case BUY -> new BuyShop(id, signLocation, containerLocation, owner, isAdmin, creationDate, displayType);
			case BARTER -> new BarterShop(id, signLocation, containerLocation, owner, isAdmin, creationDate, displayType);
			case GAMBLE -> new GambleShop(id, signLocation, containerLocation, owner, creationDate, displayType);
		};
	}
	
	/**
	 * Condenses currency when its total value can form at least one
	 * configured denomination.
	 *
	 * @return true if the inventory was condensed; false if no condensing
	 * was possible or the result would not fit.
	 */
	public static boolean condenseCurrency(Inventory inventory) {
		var itemConfig = getPlugin().getItemConfig();
		ItemStack baseCurrency = itemConfig.getCurrencyItem();
		List<CurrencyDenomination> denominations = itemConfig.getCurrencyDenominations();
		
		if(denominations.isEmpty()){
			return false;
		}
		
		long totalValue = 0;
		ItemStack[] original = inventory.getStorageContents();
		
		for(ItemStack stack : original){
			if(stack == null || stack.getType().isAir()){
				continue;
			}
			
			if(stack.isSimilar(baseCurrency)){
				totalValue += stack.getAmount();
				continue;
			}
			
			for(CurrencyDenomination denomination : denominations){
				if(stack.isSimilar(denomination.item())){
					totalValue += (long) stack.getAmount() * denomination.value();
					break;
				}
			}
		}
		
		//not enough value to condense anything
		if(totalValue < itemConfig.getSmallestCurrencyDenominationMultiplier()){
			return false;
		}
		
		ItemStack[] contents = new ItemStack[original.length];
		
		for(int i = 0; i < original.length; i++){
			ItemStack stack = original[i];
			
			if(stack == null || stack.getType().isAir()){
				continue;
			}
			
			boolean isCurrency = stack.isSimilar(baseCurrency);
			
			if(!isCurrency){
				for(CurrencyDenomination denomination : denominations){
					if(stack.isSimilar(denomination.item())){
						isCurrency = true;
						break;
					}
				}
			}
			
			if(!isCurrency){
				contents[i] = stack.clone();
			}
		}
		
		for(CurrencyDenomination denomination : denominations){
			long count = totalValue / denomination.value();
			totalValue %= denomination.value();
			
			if(count > 0 && !insertItems(contents, denomination.item(), count)){
				return false;
			}
		}
		
		if(totalValue > 0 && !insertItems(contents, baseCurrency, totalValue)){
			return false;
		}
		
		inventory.setStorageContents(contents);
		return true;
	}
	
	/**
	 * Inserts as many items as possible into the provided storage contents.
	 * Returns false if the entire amount cannot fit.
	 */
	private static boolean insertItems(ItemStack[] contents, ItemStack item, long amount) {
		int maxStackSize = item.getMaxStackSize();
		
		for(int i = 0; i < contents.length && amount > 0; i++){
			ItemStack existing = contents[i];
			
			if(existing == null || !existing.isSimilar(item)){
				continue;
			}
			
			int space = maxStackSize - existing.getAmount();
			int added = (int) Math.clamp(space, 0, amount);
			
			existing.setAmount(existing.getAmount() + added);
			amount -= added;
		}
		
		for(int i = 0; i < contents.length && amount > 0; i++){
			if(contents[i] != null && !contents[i].getType().isAir()){
				continue;
			}
			
			int added = (int) Math.min(amount, maxStackSize);
			ItemStack stack = item.clone();
			stack.setAmount(added);
			contents[i] = stack;
			amount -= added;
		}
		
		return amount == 0;
	}
	
	/**
	 * @return If the player has trust at this shop
	 */
	public boolean isTrusted(UUID player) {
		return trustedPlayers.contains(player);
	}
	
	public boolean isOwner(UUID player) {
		return owner.equals(player);
	}
	
	/**
	 * @return the player object of the shop owner or if the shop is an admin shop {@link AdminOfflinePlayer}
	 */
	public @NotNull OfflinePlayer getOwner() {
		if(isAdmin){
			return adminOfflinePlayer;
		}
		return Bukkit.getOfflinePlayer(this.owner);
	}
	
	/**
	 * @return the uuid of the owner
	 */
	public @NotNull UUID getOwnerUUID() {
		return owner;
	}
	
	/**
	 * @return the raw string name of the shop
	 */
	public @NotNull String getOwnerName() {
		if(this.isAdmin){
			return "admin";
		}
		return PlayerNameCache.getName(this.owner);
	}
	
	/**
	 * @return the formatted name of the shop owner based on the configs definition
	 */
	public @NotNull Component getOwnerNameFormatted() {
		if(this.isAdmin){
			//noinspection UnknownLangKey
			return langManager().request("placeholders.server-display-name").toSingleComponent();
		}
		//noinspection UnknownLangKey
		return MiniMessage.miniMessage().deserialize(langManager().request("placeholders.shop-owner-name-color").toSingleStringResult() +
													 PlayerNameCache.getName(this.getOwnerUUID()));
	}
	
	/**
	 * Used to initialize settings on shop loading DO NOT USE THIS FOR CHANGIFN SETTINGS use {@link #setSetting(Setting, Object)} instead
	 */
	@Internal
	public void initializeSetting(Setting<?> setting, Object value) {
		settings.put(setting, value);
	}
	
	/**
	 * !!INTERNAL USE ONLY!! To change the list use {@link #addPlayerBan(UUID)} or {@link #removePlayerBan(UUID)}
	 *
	 * @param players the player bans to set for this shop (overrides the existing list)
	 */
	@Internal
	public void initializePlayerBans(Collection<UUID> players) {
		this.bannedPlayers.clear();
		if(!players.isEmpty()){
			this.bannedPlayers.addAll(players);
		}
	}
	
	/**
	 * !!INTERNAL USE ONLY!! To change the list use {@link #addPlayerBan(UUID)} or {@link #removePlayerBan(UUID)}
	 *
	 * @param players the player bans to set for this shop (overrides the existing list)
	 */
	@Internal
	public void initializePlayerTrusts(Collection<UUID> players) {
		this.trustedPlayers.clear();
		if(!players.isEmpty()){
			this.trustedPlayers.addAll(players);
		}
	}
	
	/**
	 * Sets the settings value for this shop
	 *
	 * @param setting the setting to set
	 * @param value the value to set it to
	 */
	public <T> void setSetting(Setting<T> setting, T value) {
		T currentValue = getSetting(setting);
		if(Objects.equals(value, currentValue)){
			return;
		}
		if(value == null){
			settings.remove(setting);
		} else {
			settings.put(setting, value);
		}
		shopDatabase().addSetting(this, setting, value);
	}
	
	public abstract boolean isInitialized();
	
	/**
	 * If the given player is allowed to change the shop's settings
	 */
	public boolean isAllowedToChangeShopSettings(Player player) {
		if(isOwner(player.getUniqueId()) && PlayerProfile.isAllowedToChangeSettings(player)){
			return true;
		}
		if(isTrusted(player.getUniqueId()) &&
		   getPlugin().getSettingsConfig().isAllowTrustedPlayerChangeSettings() &&
		   PlayerProfile.isAllowedToChangeSettings(player)){
			return true;
		}
		return PlayerProfile.isAllowedToChangeSettingsOther(player);
	}
	
	/**
	 * Disallows the player from transacting with this shop
	 */
	public void addPlayerBan(UUID player) {
		if(bannedPlayers.add(player)){
			shopDatabase().addPlayerBan(this.id, player);
			Player onlinePlayer = Bukkit.getPlayer(player);
			if(onlinePlayer != null){
				//force a shop state update for the client if online
				shopClientManager().updateShop(onlinePlayer, this);
			}
		}
	}
	
	/**
	 * Removes the ban from the player from transacting with this shop
	 */
	public void removePlayerBan(UUID player) {
		if(bannedPlayers.remove(player)){
			shopDatabase().removePlayerBan(this.id, player);
			Player onlinePlayer = Bukkit.getPlayer(player);
			if(onlinePlayer != null){
				//force a shop state update for the client if online
				shopClientManager().updateShop(onlinePlayer, this);
			}
		}
	}
	
	/**
	 * Trusts the given player in this shop
	 */
	public void addPlayerTrust(UUID player) {
		if(trustedPlayers.add(player)){
			shopDatabase().addPlayerTrust(this.id, player);
		}
	}
	
	/**
	 * Removes the trust from the given player in this shop
	 */
	public void removePlayerTrust(UUID player) {
		if(trustedPlayers.remove(player)){
			shopDatabase().removePlayerTrust(this.id, player);
		}
	}
	
	/**
	 * Gets a shops defined settings value or the default value if not present
	 *
	 * @param setting the setting to get its value of
	 */
	public <T> T getSetting(Setting<T> setting) {
		Object value = settings.get(setting);
		
		if(value == null){
			return setting.getDefaultValue();
		}
		
		return setting.getType().cast(value);
	}
	
	/**
	 * FOR INTERNAL USE ONLY, to properly change a shops owner use {@link ShopManager#changeShopOwner(AbstractSignShop, UUID)}
	 */
	@Internal
	public void setOwner(UUID owner) {
		//admin shops cannot have their owner changed
		if(!isAdmin){
			this.owner = owner;
		}
	}
	
	/**
	 * @return if the shop has outstanding data to be saved
	 */
	public boolean needsSave() {
		return needsSave;
	}
	
	/**
	 * Deletes the shop, same as calling {@link ShopManager#unregisterShop(AbstractShop)}
	 */
	public void delete() {
		shopManager().unregisterShop(this);
	}
	
	/**
	 * Adds the shops placeholder values to the request
	 *
	 * @param request the request to add to
	 * @param shop the shops data
	 * @param includeHover if items should contain hover components
	 * @param player the player this will be sent to (used for floodgate integration)
	 */
	public static void shopPlaceholders(LangRequest request, AbstractShop shop, boolean includeHover, OfflinePlayer player) {
		TradeOffer shopTrade = null;
		
		request.replace("%owner%", shop::getOwnerNameFormatted)
			   .replace("%location%", UtilMethods.getCleanLocation(shop.getLocation(), false))
			   .replace("%world%", shop.getLocation().getWorld().getName());
		if(PURCHASE_LIMIT.isEnabled()){
			request.replace("%total-purchase-limit%", shop.getSetting(PURCHASE_LIMIT));
		}
		
		if(shop instanceof SingleTradeShop singleTradeShop){
			shopTrade = singleTradeShop.getTrade();
		}
		if(shop instanceof MultiTradeShop multiTradeShop){
			Iterator<TradeOffer> iterator = multiTradeShop.iterator();
			if(iterator.hasNext()){
				shopTrade = iterator.next();
			} else {
				return;
			}
		}
		assert shopTrade != null;
		ItemStack item = shopTrade.getItem();
		
		//bedrock can't have hover items
		if(isBedrockPlayer(player.getUniqueId())){
			includeHover = false;
		}
		
		//@formatter:off
		OnlinePlayerProfile profile = PlayerManager.getOnlineProfileIfCached(player.getUniqueId());
		request.replace("%stock-state%",shopTrade.getTradeState().toString())
			   .replace("%price%",shopTrade.getPriceFormatted())
			   .replace("%stock%",shopTrade.getStock())
			   .replace("%amount%",shopTrade.getAmount())
			   .replace("%price-per-item%",shopTrade.getPrice() / shopTrade.getAmount())
			   .replace("%item-amount%",shopTrade.getAmount());
		
		if(profile != null){
			if(PURCHASE_LIMIT.isEnabled()){
				request.replace("%current-purchase-limit%", profile.getPurchaseCount(shopTrade));
			}
		}
		//@formatter:on
		
		if(item != null){
			request.replace("%item-type%", item.getType().toString());
			if(includeHover){
				request.replace("%item%", () -> itemName(item, FormatUse.TEXT).hoverEvent(getItemHover(item)));
			} else {
				request.replace("%item%", () -> itemName(item, FormatUse.TEXT));
			}
		}
		
		ItemStack barterItem = shopTrade.getSecondaryItem();
		if(barterItem != null){
			request.replace("%barter-item-type%", barterItem.getType().toString()).replace("%barter-item-amount%",
					TradeOffer.formatPrice(shopTrade.getPrice()));
			
			if(includeHover){
				request.replace("%barter-item%", () -> itemName(barterItem, FormatUse.TEXT).hoverEvent(getItemHover(barterItem)));
			} else {
				request.replace("%barter-item%", () -> itemName(barterItem, FormatUse.TEXT));
			}
		}
	}
	
	/**
	 * Opens a gui to allow configuring shop settings if they have the required permissions
	 *
	 * @return if the menu was opened or not
	 */
	public boolean openShopSettingsUi(Player player) {
		if(this.isAllowedToChangeShopSettings(player)){
			logger().debug("Open settings Dialog for player " + player.getName());
			ShopSettingsDialogBuilder builder = buildSettingsDialog();
			if(builder == null){
				logger().debug("No dialog builder defined for shop of type " + shopType.getId());
				return false;
			}
			builder.show(player);
			return true;
		} else {
			if(isOwner(player.getUniqueId())){
				langManager().request("permission.error.openSettings").sendToAudience(player);
			} else {
				langManager().request("permission.error.openSettingsOther").sendToAudience(player);
			}
			return false;
		}
	}
	
	/**
	 * @return Builds a settings dialog for the current shop
	 */
	public abstract @Nullable ShopSettingsDialogBuilder buildSettingsDialog();
	
	/**
	 * Attempts to load this shops data if not already loaded. <br>
	 * The loading mechanism runs a scheduled task at the {@link #location} and loads the chunk if not loaded yet
	 * This is called internally by the {@link ShopManager} and does not need to be called externally unless not registered via the manager. <br>
	 * <br> Wait for the future to complete before using the shop reference, as values might not have yet initialized and are stale references to the last offline cache
	 *
	 * @return the future containing the result of the loading request
	 */
	public @NotNull CompletableFuture<@NotNull ShopLoadResult> load() {
		if(isLoaded){
			return completedFuture(ShopLoadResult.ALREADY_LOADED);
		}
		CompletableFuture<ShopLoadResult> future = new CompletableFuture<>();
		try{
			ShopPlugin.getPlugin().getFoliaLib().getScheduler().runAtLocation(location, _ -> future.complete(loadFromRegionThread()));
		} catch(Exception e){
			logger().severe("Error while loading shop ", e);
			future.complete(ShopLoadResult.UNKNOWN_ERROR);
		}
		
		return future;
	}
	
	/**
	 * Attempts to load this shops data if not already loaded. <br>
	 * The loading mechanism runs at the {@link #location}, should be called when the current context is already the correct region thread on folia
	 * This is called internally by the {@link ShopManager} and does not need to be called externally unless not registered via the manager. <br>
	 * <br> Wait for the future to complete before using the shop reference, as values might not have yet initialized and are stale references to the last offline cache
	 *
	 * @return the future containing the result of the loading request
	 */
	public abstract @NotNull ShopLoadResult loadFromRegionThread();
	
	/**
	 * @return If this shop is currently in a loaded chunk
	 */
	public boolean isChunkLoaded() {
		return location.isChunkLoaded();
	}
	
	@Override
	public String toString() {
		return "AbstractShop{" +
			   "id=" +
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
	
	/**
	 * Creates a new trade offer that is assigned to the given shop, if the shop is a single trade shop call {@link #removeTrade(UUID)} first before trying to create a new one. This action is not persisted, call {@link com.wonkglorg.minecraft.shop.db.ShopDatabase#registerShopTrade(TradeOffer)} to store the change in the database!
	 *
	 * @param type the type of offer
	 * @param amount the amount the offer containers
	 * @param price the price of the offer
	 * @param item the item being offered
	 * @param secondaryItem the secondary item in case of {@link TradeType#BARTER}
	 * @return the created trade offer
	 */
	public abstract TradeOffer createTrade(TradeType type, int amount, double price, ItemStack item, @Nullable ItemStack secondaryItem);
	
	/**
	 * Removes a trade from the shop based on the provided id. This action is not persisted, call {@link com.wonkglorg.minecraft.shop.db.ShopDatabase#markTradeAsRemoved(UUID)} to store the change in the database!
	 *
	 * @param tradeId the id of the trade
	 * @return the removed trade or null if non was removed
	 */
	public abstract TradeOffer removeTrade(UUID tradeId);
	
	/**
	 * Defines an offer for a trade a shop can offer
	 */
	public class TradeOffer{
		/**
		 * The trade id in relation to the assigned shop. This is an incremental unique ID unique to the parent shop
		 */
		@Getter
		private final UUID tradeId;
		/**
		 * The type of trade
		 */
		@Getter
		private final TradeType type;
		/**
		 * When this trade offer was created
		 */
		@Getter
		private final long creationDate;
		/**
		 * The amount this offer is trading
		 */
		@Getter
		private final int amount;
		/**
		 * The price this offer asks for
		 */
		@Getter
		private final double price;
		/**
		 * The traded item
		 */
		@Getter
		private final ItemStack item;
		/**
		 * Used exclusively for {@link TradeType#BARTER}
		 */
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
		
		protected TradeOffer(TradeType type, int amount, double price, ItemStack item, @Nullable ItemStack secondaryItem) {
			this.tradeId = UUID.randomUUID();
			this.type = type;
			this.creationDate = System.currentTimeMillis();
			this.amount = amount;
			this.price = price;
			this.item = item;
			this.secondaryItem = secondaryItem;
		}
		
		/**
		 * USED WHEN INITIALISING A TRADE FROM THE DATABASE NEVER NEVER NEVER UNDER ANY OTHER CIRCUMSTANCE!!
		 */
		@Internal
		protected TradeOffer(ImmutableTradeOffer offer) {
			this.tradeId = offer.id();
			this.type = offer.type();
			this.creationDate = offer.creationDate();
			this.amount = offer.amount();
			this.price = offer.price();
			this.item = offer.item();
			this.secondaryItem = offer.secondaryItem();
			this.tradeState = offer.lastKnownStockState();
			this.pendingPayoutCount = offer.pendingPayoutCount();
			this.stock = offer.stock();
		}
		
		/**
		 * Evaluates the shop state this player should see this shop as (this differs from {@link TradeOffer#getTradeState()} when either a purchase limit or a purchase cooldown is defined
		 *
		 * @param profile the profile of te player
		 */
		public TradeStateClient getClientTradeState(OnlinePlayerProfile profile) {
			if(bannedPlayers.contains(profile.getUuid()) && !profile.canBypassShopBan()){
				return TradeStateClient.BANNED;
			}
			if(remainingTradesBeforeLimitReached(profile) <= 0){
				return TradeStateClient.LIMIT_REACHED;
			}
			
			if(remainingCooldownBeforeTransactionPossible(profile) > 0){
				return TradeStateClient.ON_COOLDOWN;
			}
			
			return getTradeState().getClientState();
		}
		
		protected int remainingTradesBeforeLimitReached(PlayerProfile profile) {
			if(!PURCHASE_LIMIT.isEnabled()){
				return 9999;
			}
			
			int purchaseLimit = getSetting(PURCHASE_LIMIT);
			if(purchaseLimit == 0){
				return 9999;
			}
			return Math.max(0, purchaseLimit - profile.getPurchaseCount(this));
		}
		
		/**
		 * How often the given player has used this shop
		 */
		public int usageTimes(PlayerProfile player) {
			return player.getPurchaseCount(this);
		}
		
		/**
		 * When the player has last used the shop, provided in millisecond timestamp
		 */
		public long lastUsedTime(PlayerProfile player) {
			return player.getLastPurchaseTime(this);
		}
		
		protected long remainingCooldownBeforeTransactionPossible(PlayerProfile profile) {
			if(!PURCHASE_COOLDOWN.isEnabled()){
				return 0;
			}
			
			long purchaseCooldown = getSetting(PURCHASE_COOLDOWN);
			if(purchaseCooldown == 0){
				return 0;
			}
			long purchaseTime = profile.getLastPurchaseTime(this);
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
		
		public AbstractShop getShop() {
			return AbstractShop.this;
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
	
	@Override
	public int compareTo(@NonNull AbstractShop o) {
		return Long.compare(this.creationDate, o.creationDate);
	}
	
	@Override
	public boolean equals(Object obj) {
		if(this == obj){
			return true;
		}
		if(!(obj instanceof AbstractShop other)){
			return false;
		}
		//uuid's should ALWAYS be unique a dupe would mean a problem in the code
		return id.equals(other.id);
	}
	
	@Override
	public int hashCode() {
		//uuid's should ALWAYS be unique a dupe would mean a problem in the code
		return id.hashCode();
	}
}
