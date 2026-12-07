package com.wonkglorg.minecraft.shop.shop.vendor.chest;

import com.wonkglorg.minecraft.config.lang.LangRequest;
import com.wonkglorg.minecraft.shop.ShopPlugin;
import static com.wonkglorg.minecraft.shop.ShopPlugin.getPlugin;
import static com.wonkglorg.minecraft.shop.ShopPlugin.isBedrockPlayer;
import static com.wonkglorg.minecraft.shop.ShopPlugin.langManager;
import static com.wonkglorg.minecraft.shop.ShopPlugin.logger;
import static com.wonkglorg.minecraft.shop.ShopPlugin.shopClientManager;
import static com.wonkglorg.minecraft.shop.ShopPlugin.shopDatabase;
import static com.wonkglorg.minecraft.shop.ShopPlugin.shopManager;
import com.wonkglorg.minecraft.shop.config.ItemConfig;
import com.wonkglorg.minecraft.shop.config.SettingsConfig;
import static com.wonkglorg.minecraft.shop.dialogs.ShopSettingsDialog.openDialog;
import com.wonkglorg.minecraft.shop.event.ShopTransactionEvent;
import com.wonkglorg.minecraft.shop.item.ItemNameFormat.FormatUse;
import static com.wonkglorg.minecraft.shop.item.ItemNameFormat.getItemHover;
import static com.wonkglorg.minecraft.shop.item.ItemNameFormat.itemName;
import com.wonkglorg.minecraft.shop.manager.PlayerManager;
import com.wonkglorg.minecraft.shop.manager.ShopManager;
import com.wonkglorg.minecraft.shop.manager.ShopManager.BlockKey;
import com.wonkglorg.minecraft.shop.manager.client.SignUpdateHandler;
import static com.wonkglorg.minecraft.shop.manager.client.SignUpdateHandler.getComponents;
import com.wonkglorg.minecraft.shop.manager.player.OnlinePlayerProfile;
import com.wonkglorg.minecraft.shop.manager.player.PlayerProfile;
import static com.wonkglorg.minecraft.shop.manager.player.PlayerProfile.isAllowedToCycleDisplay;
import static com.wonkglorg.minecraft.shop.manager.player.PlayerProfile.isAllowedToCycleDisplayOther;
import com.wonkglorg.minecraft.shop.shop.ShopAction;
import com.wonkglorg.minecraft.shop.shop.ShopLoadResult;
import com.wonkglorg.minecraft.shop.shop.ShopType;
import com.wonkglorg.minecraft.shop.shop.SingleTradeShop;
import com.wonkglorg.minecraft.shop.shop.TradeState;
import com.wonkglorg.minecraft.shop.shop.TradeStateClient;
import com.wonkglorg.minecraft.shop.shop.TradeType;
import com.wonkglorg.minecraft.shop.shop.trade.TradeOffer;
import static com.wonkglorg.minecraft.shop.shop.trade.TradeOffer.formatPrice;
import com.wonkglorg.minecraft.shop.shop.transaction.Transaction;
import com.wonkglorg.minecraft.shop.shop.transaction.TransactionResult;
import com.wonkglorg.minecraft.shop.shop.transaction.party.PlayerTransactionParty;
import com.wonkglorg.minecraft.shop.shop.transaction.party.ShopTransactionParty;
import com.wonkglorg.minecraft.shop.shop.transaction.party.TransactionParty;
import com.wonkglorg.minecraft.shop.shop.vendor.chest.display.AbstractDisplay;
import com.wonkglorg.minecraft.shop.shop.vendor.chest.display.DisplayType;
import com.wonkglorg.minecraft.shop.shop.vendor.chest.settings.Settings;
import static com.wonkglorg.minecraft.shop.shop.vendor.chest.settings.Settings.PURCHASE_COOLDOWN;
import static com.wonkglorg.minecraft.shop.shop.vendor.chest.settings.Settings.PURCHASE_LIMIT;
import static com.wonkglorg.minecraft.shop.util.ChestUtil.getOtherChestDirection;
import com.wonkglorg.minecraft.shop.util.CurrencyType;
import com.wonkglorg.minecraft.shop.util.ShopLogger;
import com.wonkglorg.minecraft.shop.util.UtilMethods;
import com.wonkglorg.minecraft.util.date.DateType;
import com.wonkglorg.minecraft.util.date.DurationBuilder;
import it.unimi.dsi.fastutil.Pair;
import static it.unimi.dsi.fastutil.Pair.of;
import lombok.Getter;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Effect;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.Sign;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.type.Chest;
import org.bukkit.block.data.type.Chest.Type;
import org.bukkit.block.data.type.WallSign;
import org.bukkit.block.sign.Side;
import org.bukkit.block.sign.SignSide;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.ApiStatus.Internal;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import static java.lang.Boolean.TRUE;
import java.time.Duration;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import static java.util.Objects.requireNonNull;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import static java.util.concurrent.CompletableFuture.completedFuture;

public abstract class AbstractChestShop extends SingleTradeShop{
	/**
	 * Block Data used for positive interaction results
	 */
	private static final @NotNull BlockData EMERALD_BLOCK_DATA = Material.EMERALD_BLOCK.createBlockData();
	/**
	 * Block Data used for negative interaction results
	 */
	private static final @NotNull BlockData REDSTONE_BLOCK_DATA = Material.REDSTONE_BLOCK.createBlockData();
	
	/**
	 * The location of the sign
	 */
	@Getter
	protected final Location signLocation;
	/**
	 * Represents a block key used for indexing and accessing references
	 */
	@Getter
	protected final BlockKey signKey;
	/**
	 * The location of the container attached to the sign
	 */
	@Getter
	protected Location containerLocation;
	
	/**
	 * Filled when the shop container is a double chest
	 */
	@Getter
	protected Location secondaryContainerLocation;
	
	/**
	 * Represents a block key used for indexing and accessing references
	 */
	@Getter
	protected BlockKey containerKey;
	/**
	 * The facing direction of the shop sign
	 */
	@Getter
	protected BlockFace facing;
	/**
	 * The display shown above the shop
	 */
	@Getter
	protected @NotNull AbstractDisplay display;
	
	/**
	 *
	 * @param id the unique id of the shop
	 * @param signLoc its sign location
	 * @param player the owner of the shop
	 * @param admin if the shop an admin shop
	 * @param facing the facing direction of the sign
	 * @param creationDate when the shop was created initially
	 * @param displayType the display type to show
	 */
	protected AbstractChestShop(@NotNull UUID id,
								@NotNull Location signLoc,
								@NotNull UUID player,
								boolean admin,
								@NotNull BlockFace facing,
								long creationDate,
								@NotNull DisplayType displayType) {
		super(id, creationDate, player, admin, ShopType.CHEST);
		this.signLocation = signLoc;
		this.signKey = BlockKey.of(signLoc);
		this.facing = facing;
		this.creationDate = creationDate;
		//only for mockbukkit otherwise it fails at trying to initialise nms from the displays
		if(displayType == null){
			this.display = null;
		} else {
			this.display = AbstractDisplay.createDisplay(displayType, this);
		}
		
		//infer the container location where it should be
		this.containerLocation = new Location(signLoc.getWorld(),
				signLoc.getBlockX() - (double) facing.getModX(),
				signLoc.getBlockY() - (double) facing.getModY(),
				signLoc.getBlockZ() - (double) facing.getModZ());
		this.containerKey = BlockKey.of(containerLocation);
	}
	
	/**
	 *
	 * @param id the unique id of the shop
	 * @param signLoc its sign location
	 * @param player the owner of the shop
	 * @param tradeType the type of trade this shop contains
	 * @param facing the facing direction of the sign
	 * @param creationDate when the shop was created initially
	 * @param displayType the display type to show
	 * @return a new abstract shop constructed with these values
	 */
	public static AbstractChestShop create(@NotNull UUID id,
										   @NotNull Location signLoc,
										   @NotNull UUID player,
										   TradeType tradeType,
										   boolean admin,
										   @NotNull BlockFace facing,
										   long creationDate,
										   @NotNull DisplayType displayType) {
		
		return switch(tradeType) {
			case SELL -> new SellShop(id, signLoc, player, admin, facing, creationDate, displayType);
			case BUY -> new BuyShop(id, signLoc, player, admin, facing, creationDate, displayType);
			case BARTER -> new BarterShop(id, signLoc, player, admin, facing, creationDate, displayType);
			case GAMBLE -> new GambleShop(id, signLoc, player, facing, creationDate, displayType);
		};
	}
	
	/**
	 * @return if the chunk this shop is in is loaded
	 */
	public boolean isChunkLoaded() {
		return signLocation.isChunkLoaded();
	}
	
	/**
	 * Same as {@link #load()} but without the scheduler overhead, this method HAS to be called from a proper region thread when on folia. <br> <br>
	 * Attempts to load this shops data if not already loaded. <br>
	 * The loading mechanism runs a scheduled task at the signs location and loads the chunk if not loaded yet
	 * This is called internally by the {@link ShopManager} and does not need to be called externally unless not registered via the manager. <br>
	 * <br> Wait for the future to complete before using the shop reference, as values might not have yet initialized and are stale references to the last offline cache
	 *
	 * @return the result of the loading request
	 */
	@Override
	public @NotNull ShopLoadResult loadFromRegionThread() {
		if(isLoaded){
			return ShopLoadResult.ALREADY_LOADED;
		}
		try{
			Block signBlock = signLocation.getBlock();
			if(signBlock.getType() == Material.AIR){
				logger().warning("Error attempting to load shop! No sign found for Shop (detected: AIR), deleting shop: " + this);
				return ShopLoadResult.NO_SIGN;
			}
			
			if(!(signBlock.getBlockData() instanceof WallSign wallSign)){
				logger().warning("Error attempting to load shop! Sign Block for Shop is not a WallSign (detected: " +
								 signBlock.getType() +
								 "), deleting shop: " +
								 this);
				return ShopLoadResult.NO_SIGN;
			}
			
			// Refresh the sign direction from the actual world state.
			facing = wallSign.getFacing();
			
			// The primary container is directly behind the sign.
			Block containerBlock = signBlock.getRelative(facing.getOppositeFace());
			
			if(!shopManager().isAllowedContainer(containerBlock)){
				logger().warning("Error attempting to load shop! Invalid block type detected when trying to load Shop Container (detected: " +
								 containerBlock.getType() +
								 "), deleting shop: " +
								 this);
				return ShopLoadResult.INVALID_CONTAINER;
			}
			
			// Refresh the primary container references.
			containerLocation = containerBlock.getLocation();
			containerKey = BlockKey.of(containerBlock);
			
			// Cache the second half when the attached container is a double chest.
			if(containerBlock.getBlockData() instanceof Chest chestData && chestData.getType() != Type.SINGLE){
				BlockFace otherChestDirection = getOtherChestDirection(chestData.getType(), chestData.getFacing());
				
				if(otherChestDirection != null){
					addSecondaryContainerLocation(new Location(containerLocation.getWorld(),
							containerKey.x() + (double) otherChestDirection.getModX(),
							containerKey.y() + (double) otherChestDirection.getModY(),
							containerKey.z() + (double) otherChestDirection.getModZ()));
				}
			} else {
				// handles cases where previously-double chest has since become a single chest or another container.
				removeSecondaryContainerLocation();
			}
			
			//set the default sign data on join before stock gets calculated and per client sign packets get sent
			setDefaultSignData(signBlock);
			
			//the world/container data is valid, refresh stock and state.
			updateStock();
			
			isLoaded = true;
			return ShopLoadResult.OK;
		} catch(Exception e){
			logger().severe("Error while loading shop ", e);
			return ShopLoadResult.UNKNOWN_ERROR;
		}
	}
	
	/**
	 * Attempts to load this shops data if not already loaded. <br>
	 * The loading mechanism runs a scheduled task at the signs location and loads the chunk if not loaded yet
	 * This is called internally by the {@link ShopManager} and does not need to be called externally unless not registered via the manager. <br>
	 * <br> Wait for the future to complete before using the shop reference, as values might not have yet initialized and are stale references to the last offline cache
	 *
	 * @return the future containing the result of the loading request
	 */
	@Override
	public @NotNull CompletableFuture<@NotNull ShopLoadResult> load() {
		if(isLoaded){
			return completedFuture(ShopLoadResult.ALREADY_LOADED);
		}
		CompletableFuture<ShopLoadResult> future = new CompletableFuture<>();
		try{
			ShopPlugin.getPlugin().getFoliaLib().getScheduler().runAtLocation(signLocation, _ -> future.complete(loadFromRegionThread()));
		} catch(Exception e){
			logger().severe("Error while loading shop ", e);
			future.complete(ShopLoadResult.UNKNOWN_ERROR);
		}
		
		return future;
	}
	
	/**
	 * Sets the default data of a sign (this will not be seen by the client usually unless their client packet is slow at being sent or otherwise fails)
	 */
	private void setDefaultSignData(Block signBlock) {
		List<Component> lines = SignUpdateHandler.getDefaultSignLines(this);
		Sign sign = (Sign) signBlock.getState();
		SignSide front = sign.getSide(Side.FRONT);
		
		for(int i = 0; i < 4; i++){
			front.line(i, lines.get(i));
		}
		
		front.setGlowingText(getPlugin().getSettingsConfig().isSignGlowingSignText());
		sign.setWaxed(getPlugin().getSettingsConfig().isSignWaxed());
		sign.update(true);
	}
	
	/**
	 * Calculates the stock amount of the shop
	 */
	protected abstract void calculateStock();
	
	/**
	 * Recalculates and updates the shops stock
	 */
	public void updateStock() {
		int oldStock = trade.getStock();
		
		// Update the stock
		this.calculateStock();
		// Update sign if needed
		if(trade.getStock() != oldStock){
			needsSave = true;
		}
	}
	
	/**
	 * @return the sign represented by this shop
	 */
	public WallSign getSign() {
		if(!this.isChunkLoaded()){
			return null;
		}
		BlockData signBlockData = signLocation.getBlock().getBlockData();
		if(signBlockData instanceof WallSign wallSign){
			return wallSign;
		}
		return null;
	}
	
	/**
	 * @return loads the current inventory from its block state
	 */
	public Inventory getInventory() {
		if(containerLocation == null || signLocation == null || !this.isChunkLoaded()){
			return null;
		}
		Block chestBlock = containerLocation.getBlock();
		if(chestBlock.getState() instanceof InventoryHolder){
			return ((InventoryHolder) (chestBlock.getState())).getInventory();
		}
		return null;
	}
	
	/**
	 * @return copy of the main item of this shop (always with a count of 1),
	 * <br> unless it is a {@link GambleShop} then a copy of the last rolled item reward is returned
	 */
	public @Nullable ItemStack getItemStack() {
		ItemStack item = trade.getItem();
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
		ItemStack secondaryItem = trade.getSecondaryItem();
		if(secondaryItem != null){
			ItemStack is = secondaryItem.clone();
			is.setAmount(1);
			return is;
		}
		return null;
	}
	
	/**
	 * The item used to visually display on {@link AbstractDisplay}
	 */
	public ItemStack getDisplayItem() {
		return getItemStack();
	}
	
	/**
	 * The Display item for the secondary shop item if present
	 */
	public ItemStack getSecondaryDisplayItem() {
		return getSecondaryItemStack();
	}
	
	/**
	 * If the given player is allowed to open the shop chest
	 */
	public boolean isAllowedToOpenShopChest(Player player) {
		if(isOwner(player.getUniqueId())){
			return true;
		}
		if(isTrusted(player.getUniqueId()) && getPlugin().getSettingsConfig().isAllowTrustedPlayerOpenShop()){
			return true;
		}
		return PlayerProfile.isAllowedToOpenShopOther(player);
	}
	
	/**
	 * If the given player is allowed to view this shops transaction history
	 */
	public boolean isAllowedToViewShopTransactions(Player player) {
		if(isOwner(player.getUniqueId()) && PlayerProfile.isAllowedToViewShopTransactions(player)){
			return true;
		}
		if(isTrusted(player.getUniqueId()) &&
		   getPlugin().getSettingsConfig().isAllowTrustedPlayerViewHistory() &&
		   PlayerProfile.isAllowedToViewShopTransactions(player)){
			return true;
		}
		return PlayerProfile.isAllowedToViewShopTransactionsOther(player);
	}
	
	/**
	 * Logs the transaction between the shop and the party
	 */
	protected void logTransaction(TransactionParty party, int multiplier) {
		shopDatabase().logTransaction(getTrade().getTradeUuid(), System.currentTimeMillis(), party.getPlayer().getUniqueId(), null, multiplier);
		
		var profileIfLoaded = PlayerManager.getOnlineProfileIfCached(party.getPlayer().getUniqueId());
		if(profileIfLoaded != null){
			//update cached values for the online player
			profileIfLoaded.recordPurchase(getTrade().getTradeUuid(), System.currentTimeMillis(), multiplier);
		}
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
	
	/**
	 * Evaluates the shop state this player should see this shop as (this differs from {@link TradeOffer#getTradeState()} when either a purchase limit or a purchase cooldown is defined
	 *
	 * @param player the player
	 */
	public TradeStateClient getClientShopState(Player player) {
		return getClientShopState(PlayerManager.getOnlineProfile(player));
	}
	
	/**
	 * Sets a new shop state and refreshes sign if shop state changed
	 */
	public void setShopState(TradeState state, boolean updateSign) {
		var oldState = trade.getTradeState();
		trade.setTradeState(state);
		if(!updateSign){
			return;
		}
		
		//shop needs to be fully loaded first before sending sign updates to players this otherwise causes issues when a player logs into the server and in the processs of joining loads a shopp which gets sent to them too early
		if(trade.getTradeState() != oldState && isLoaded){
			updateSign();
		}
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
	 * Prints Shop info about the shop to the player in chat
	 */
	public void printSalesInfo(Player player) {
		LangRequest request = langManager().request("description." + this.getType() + ".info");
		shopPlaceholders(request, this, true, player);
		request.sendToAudience(player);
		if(getPlugin().getSettingsConfig().isPrintHistoryWithShopInfo()){
			if(!isOwner(player.getUniqueId()) && !PlayerProfile.isAllowedToViewShopTransactionsOther(player)){
				return;
			}
			
			if(isOwner(player.getUniqueId()) && !PlayerProfile.isAllowedToViewShopTransactions(player)){
				return;
			}
			
			shopDatabase().getTransactionStats(this).thenAccept(s -> {
				LangRequest statRequest = langManager().request("description." + this.getType() + ".stats");
				shopPlaceholders(statRequest, this, true, player);
				statRequest.replace("%1-day%", s.day1());
				statRequest.replace("%7-day%", s.day7());
				statRequest.replace("%30-day%", s.day30());
				statRequest.replace("%total%", s.allTime());
				statRequest.sendToAudience(player);
			});
		}
	}
	
	/**
	 * Adds the shops placeholder values to the request
	 *
	 * @param request the request to add to
	 * @param shop the shops data
	 * @param includeHover if items should contain hover components
	 * @param player the player this will be sent to (used for floodgate integration)
	 */
	public static void shopPlaceholders(LangRequest request, AbstractChestShop shop, boolean includeHover, OfflinePlayer player) {
		TradeOffer shopTrade = shop.getTrade();
		ItemStack item = shopTrade.getItem();
		
		//bedrock can't have hover items
		if(isBedrockPlayer(player.getUniqueId())){
			includeHover = false;
		}
		
		//@formatter:off
		OnlinePlayerProfile profile = PlayerManager.getOnlineProfileIfCached(player.getUniqueId());
		request.replace("%owner%", shop::getOwnerNameFormatted)
			   .replace("%stock-state%",shopTrade.getTradeState().toString())
			   .replace("%price%",shop.getPriceFormatted())
			   .replace("%stock%",shopTrade.getStock())
			   .replace("%amount%",shopTrade.getAmount())
			   .replace("%location%",UtilMethods.getCleanLocation(shop.getSignLocation(),false))
			   .replace("%price-per-item%",shopTrade.getPrice() / shopTrade.getAmount())
			   .replace("%world%",shop.getSignLocation().getWorld().getName())
               .replace("%item-amount%",shopTrade.getAmount());
		
		if(profile != null){
			if(PURCHASE_LIMIT.isEnabled()){
				request.replace("%current-purchase-limit%", profile.getPurchaseCount(shop))
						.replace("%total-purchase-limit%",shop.getSetting(PURCHASE_LIMIT));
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
			request.replace("%barter-item-type%", barterItem.getType().toString()).replace("%barter-item-amount%", formatPrice(shopTrade.getPrice()));
			
			if(includeHover){
				request.replace("%barter-item%", () -> itemName(barterItem, FormatUse.TEXT).hoverEvent(getItemHover(barterItem)));
			} else {
				request.replace("%barter-item%", () -> itemName(barterItem, FormatUse.TEXT));
			}
		}
		
	}
	
	/**
	 * Notifies both parties about the transaction
	 *
	 * @param purchaser the player transacting with the shop
	 * @param multiplier how many instances were transacted
	 */
	protected void notifyTransaction(Player purchaser, int multiplier) {
		LangRequest userRequest = langManager().request("transaction.success." + type + ".user");
		shopPlaceholders(userRequest, this, false, purchaser);
		double price = getTrade().getPrice();
		userRequest.replace("%price%", formatPrice(price * multiplier));
		int amount = getTrade().getAmount();
		userRequest.replace("%item-amount%", amount * multiplier);
		userRequest.sendToAudience(purchaser);
		OfflinePlayer shopOwner = getOwner();
		if(!shopOwner.isOnline()){
			return;
		}
		Player ownerPlayer = shopOwner.getPlayer();
		assert ownerPlayer != null;
		OnlinePlayerProfile ownerProfile = PlayerManager.getOnlineProfile(ownerPlayer);
		if(getSetting(Settings.TRANSACTION_NOTIFICATION) == TRUE || ownerProfile.isNotifyTransaction()){
			LangRequest ownerRequest = langManager().request("transaction.success." + type + ".owner").replace("%user%", purchaser.getName());
			shopPlaceholders(ownerRequest, this, false, shopOwner);
			ownerRequest.replace("%price%", formatPrice(price * multiplier));
			ownerRequest.replace("%item-amount%", amount * multiplier);
			ownerRequest.sendToAudience(requireNonNull(shopOwner.getPlayer()));
		}
	}
	
	/**
	 * Notifies both parties about the transaction
	 *
	 * @param purchaser the player transacting with the shop
	 * @param multiplier how many instances were transacted
	 */
	protected void notifyNoSpace(Player purchaser, int multiplier) {
		langManager().request("transaction.issue." + type + ".shop-no-space").sendToAudience(purchaser);
		OfflinePlayer shopOwner = getOwner();
		if(!shopOwner.isOnline()){
			return;
		}
		Player ownerPlayer = shopOwner.getPlayer();
		assert ownerPlayer != null;
		OnlinePlayerProfile ownerProfile = PlayerManager.getOnlineProfile(ownerPlayer);
		if(getSetting(Settings.OUT_OF_STOCK_NOTIFICATION) == TRUE || ownerProfile.isNotifyStock()){
			var ownerRequest = langManager().request("transaction.issue." + type + ".owner-no-space").replace("%user%", purchaser.getName());
			ownerRequest.replace("%location%", UtilMethods.getCleanLocation(getSignLocation(), false));
			ownerRequest.replace("%price%", formatPrice(getTrade().getPrice() * multiplier));
			ownerRequest.replace("%item-amount%", getTrade().getAmount() * multiplier);
			ownerRequest.sendToAudience(requireNonNull(ownerPlayer));
		}
	}
	
	/**
	 * Notifies the transactor about the transaction
	 *
	 * @param purchaser the player transacting with the shop
	 * @param multiplier how many instances were transacted
	 */
	protected void notifyCooldownReached(Player purchaser, int multiplier) {
		LangRequest request = langManager().request("transaction.issue." + type + ".player-cooldown");
		long remainingCooldown = this.remainingCooldownBeforeTransactionPossible(PlayerManager.getOnlineProfile(purchaser));
		
		//show at least 1 second cooldown
		if(remainingCooldown < 1000){
			remainingCooldown = 1000;
		}
		
		DurationBuilder durationBuilder = DurationBuilder.create(Duration.ofMillis(remainingCooldown)).typesToShow(DateType.DAY,
				DateType.HOUR,
				DateType.MINUTE,
				DateType.SECOND).noDecimals();
		request.replace("%duration%", durationBuilder.toTimeString());
		request.sendToAudience(purchaser);
	}
	
	/**
	 * Notifies both parties about the transaction
	 *
	 * @param purchaser the player transacting with the shop
	 * @param multiplier how many instances were transacted
	 */
	protected void notifyNoStock(Player purchaser, int multiplier) {
		langManager().request("transaction.issue." + type + ".shop-no-stock").sendToAudience(purchaser);
		OfflinePlayer shopOwner = getOwner();
		if(!shopOwner.isOnline()){
			return;
		}
		
		long now = System.currentTimeMillis();
		long cooldown = getPlugin().getSettingsConfig().getOwnerOutOfStockCooldownTime();
		
		if(lastOutOfStockNotification == 0 || now - lastOutOfStockNotification >= cooldown){
			
			Player ownerPlayer = shopOwner.getPlayer();
			if(ownerPlayer == null){
				return;
			}
			
			OnlinePlayerProfile ownerProfile = PlayerManager.getOnlineProfile(ownerPlayer);
			
			if(getSetting(Settings.OUT_OF_STOCK_NOTIFICATION) == TRUE || ownerProfile.isNotifyStock()){
				
				var ownerRequest = langManager().request("transaction.issue." + type + ".owner-no-stock").replace("%user%", purchaser.getName());
				
				ownerRequest.replace("%location%", UtilMethods.getCleanLocation(getSignLocation(), false));
				ownerRequest.replace("%price%", formatPrice(getTrade().getPrice() * multiplier));
				ownerRequest.replace("%item-amount%", getTrade().getPrice() * multiplier);
				ownerRequest.sendToAudience(ownerPlayer);
				
				lastOutOfStockNotification = now;
			}
		}
	}
	
	/**
	 * Starts a transaction with the specified party
	 *
	 * @param party the party this shop transactions with
	 * @param multiplier how many times the shop should transact with the player. (1 = the normal shops amount for the listed price, 2 = 2 times both values)
	 */
	public @NotNull Transaction startTransaction(TransactionParty party, int multiplier) {
		return startTransaction(party, getParty(), multiplier);
	}
	
	/**
	 * Starts a transaction with the specified party, used for internal access when calculating the shops inventory multiple times does not make much sense
	 *
	 * @param party the party this shop transactions with
	 * @param multiplier how many times the shop should transact with the player. (1 = the normal shops amount for the listed price, 2 = 2 times both values)
	 */
	@Internal
	protected abstract @NotNull Transaction startTransaction(TransactionParty party, ShopTransactionParty cachedParty, int multiplier);
	
	/**
	 * Executes a transaction between this shop and the other party <br>
	 * This methods changes {@link #isPerformingTransaction} to true and does not set it back to false, it is up to the caller to set it back to false when they feel the transaction to be completed
	 *
	 * @param party the party trading with this shop
	 * @param requestFullstack if the request to buy a full stack
	 * @return the result of the transaction and how often the trade happened if successful
	 */
	@Internal
	protected @NotNull Pair<TransactionResult, Integer> executeTransaction(TransactionParty party, boolean requestFullstack) {
		if(isPerformingTransaction){
			return of(TransactionResult.SHOP_IS_PERFORMING_TRANSACTION, 0);
		}
		ShopLogger logger = logger();
		isPerformingTransaction = true;
		logger.debug("====STARTING SHOP TRANSACTION====");
		
		OfflinePlayer player = party.getPlayer();
		OnlinePlayerProfile profile = PlayerManager.getOnlineProfileIfCached(player.getUniqueId());
		int maxTradesPossible = 9999;
		if(profile != null){
			if(!profile.isAllowedToUseTrade(getTrade().getType())){
				logger.debug("Party does not have permission to use shops of type " + getTrade().getType());
				logger.debug("===CANCEL SHOP TRANSACTION====");
				return of(TransactionResult.PARTY_NO_USE_PERMISSION, 0);
			}
			
			if(bannedPlayers.contains(player.getUniqueId()) && !profile.canBypassShopBan()){
				return of(TransactionResult.BANNED, 0);
			}
			
			maxTradesPossible = remainingTradesBeforeLimitReached(profile);
			if(maxTradesPossible <= 0){
				logger.debug("Party reached trading limit with shop");
				logger.debug("===CANCEL SHOP TRANSACTION====");
				return of(TransactionResult.PURCHASE_LIMIT_REACHED, 0);
			}
			
			if(remainingCooldownBeforeTransactionPossible(profile) > 0){
				logger.debug("Party is on transaction cooldown with shop");
				logger.debug("===CANCEL SHOP TRANSACTION====");
				return of(TransactionResult.PURCHASE_COOLDOWN, 0);
			}
		}
		
		//if there is a purchase limit only allow 1 max possible trade
		if(getSetting(PURCHASE_COOLDOWN) > 0){
			logger.debug("Shop has purchase cooldown max trades will be set to 1");
			maxTradesPossible = 1;
		}
		
		logger.debug("Transaction " + this + " and party " + party);
		Transaction transaction = findAffordableTransaction(party, requestFullstack, maxTradesPossible);
		logger.debug("Opened transaction " + transaction);
		int multiplier = transaction.getAmount() / getAmount();
		if(requestFullstack){
			logger.debug("Set biggest possible transaction multiplier to: " + multiplier);
		}
		var result = transaction.getResult();
		if(result != TransactionResult.OK){
			logger.debug("Transaction could not be fulfilled " + result);
			logger.debug("===CANCEL SHOP TRANSACTION====");
			return of(result, 0);
		}
		
		var event = new ShopTransactionEvent(this, party.getPlayer());
		Bukkit.getPluginManager().callEvent(event);
		
		if(event.isCancelled()){
			logger.debug("Transaction was cancelled by external plugin");
			logger.debug("===CANCEL SHOP TRANSACTION====");
			return of(TransactionResult.CANCELLED, 0);
		}
		
		transaction.execute();
		logTransaction(party, multiplier);
		logger.debug("===FINISHED SHOP TRANSACTION====");
		calculateStock();
		
		//also recalculate the secondary locations stock as both could be affected by this transaction
		if(secondaryContainerLocation != null){
			AbstractChestShop shop = shopManager().getShopIfPrimaryContainer(secondaryContainerLocation);
			if(shop != null){
				shop.calculateStock();
			}
		}
		return of(result, multiplier);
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
	
	/**
	 * Find the largest possible transaction that can be done
	 *
	 * @param party the party transactions with the shop
	 * @param requestFullstack if the request should try to do multiple transactions in one
	 * @return check its {@link Transaction#getResult()} before continuing with the transaction to check if it could succeed
	 */
	protected @NotNull Transaction findAffordableTransaction(TransactionParty party, boolean requestFullstack, int maxPossibleTrades) {
		if(!requestFullstack){
			logger().debug("Requesting single transaction");
			Transaction transaction = startTransaction(party, 1);
			transaction.canFulfill();
			return transaction;
		}
		logger().debug("Requesting full stack transaction");
		int maxMultiplier = Math.min(maxPossibleTrades, trade.getMaximumFullStackMultiplier());
		logger().debug("Maximum possible " + maxMultiplier);
		Transaction transaction = null;
		
		var shopParty = getParty();
		
		for(int multiplier = maxMultiplier; multiplier >= 1; multiplier--){
			logger().debug("Testing " + multiplier + " multiplier");
			transaction = startTransaction(party, shopParty, multiplier);
			if(transaction.canFulfill() == TransactionResult.OK){
				return transaction;
			}
		}
		
		assert transaction != null;
		
		return transaction;
	}
	
	/**
	 * Executes a click on this shop
	 *
	 * @return true if something was done false if nothing happened
	 */
	public boolean executeClickAction(Player player, ShopChestClickType clickType) {
		ShopAction action = getPlugin().getSettingsConfig().getShopAction(clickType);
		if(action == null){
			logger().debug("No action is mapped to " + clickType);
			return false; //there is no action mapped to this click type
		}
		
		switch(action) {
			case TRANSACT, TRANSACT_FULL_STACK:
				//early return if transactor is owner
				if(isOwner(player.getUniqueId()) && !getPlugin().getSettingsConfig().isAllowUseOwnShop()){
					sendTransactionMessage(TransactionResult.OWNER_CANT_TRANSACT_OWN_SHOP, 0, player);
					sendEffects(false, player);
					return true;
				}
				var resultPair = executeTransaction(new PlayerTransactionParty(player), action == ShopAction.TRANSACT_FULL_STACK);
				isPerformingTransaction = false;
				TransactionResult result = resultPair.first();
				int multiplier = resultPair.right();
				sendTransactionMessage(result, multiplier, player);
				sendEffects(result == TransactionResult.OK, player);
				shopClientManager().updateShopIfNeeded(SignUpdateHandler.class, player, this);
				//update the secondary shops sign if 2 shops are present on a double chest
				if(secondaryContainerLocation != null){
					var shop = shopManager().getShopIfSecondaryContainer(secondaryContainerLocation);
					if(shop != null){
						shopClientManager().updateShopIfNeeded(SignUpdateHandler.class, player, shop);
					}
				}
				return true;
			case VIEW_DETAILS:
				this.printSalesInfo(player);
				break;
			case CYCLE_DISPLAY:
				//player clicked another player's shop sign
				if(!isOwner(player.getUniqueId())){
					//player has permission to change another player's shop display
					if((isAllowedToCycleDisplayOther(player))){
						this.cycleDisplay();
						return true;
					}
					return false;
				}
				
				if(!isAllowedToCycleDisplay(player)){
					return false;
				}
				this.cycleDisplay();
				break;
			case OPEN_SETTINGS:
				if(this.isAllowedToChangeShopSettings(player)){
					logger().debug("Open settings Dialog for player " + player.getName());
					openDialog(player, this);
				}
				return true;
			default:
				return true;
		}
		return true;
	}
	
	/**
	 * The transaction messages to send
	 *
	 * @param result the result of the transaction
	 * @param multiplier how many times this item was traded in this transaction
	 * @param player the player transacting with the shop
	 */
	protected abstract void sendTransactionMessage(TransactionResult result, int multiplier, Player player);
	
	/**
	 * @return the currency type being used by the server
	 */
	public static @NotNull CurrencyType getCurrencyType() {
		return getPlugin().getSettingsConfig().getCurrencyType();
	}
	
	/**
	 * @return the item being used for currency or null if not defined, this value is present as long as it's defined in the config, use {@link #getCurrencyType()} first to confirm what currency type is currently active on the server
	 */
	public static ItemStack getCurrencyItem() {
		return getPlugin().getItemConfig().getCurrencyItem();
	}
	
	/**
	 * @return optional items being used as "condensed currency" being worth a multiple of the base {@link #getCurrencyItem()}
	 */
	public static List<ItemConfig.CurrencyDenomination> getCondensedCurrencies() {
		return getPlugin().getItemConfig().getCurrencyDenominations();
	}
	
	/**
	 * @return the Shop Transaction Party represented by this shop
	 */
	protected @NotNull ShopTransactionParty getParty() {
		return new ShopTransactionParty(this);
	}
	
	/**
	 * Cycles the display above the shop to the next possible one
	 */
	public void cycleDisplay() {
		if(facing == null){
			return;
		}
		ShopLogger logger = logger();
		logger.debug("===STARTING DISPLAY CYCLE===");
		DisplayType[] cycle = getPlugin().getSettingsConfig().getDisplayCycle();
		
		if(cycle.length == 0){
			logger.debug("Cycle list is empty cannot cycle");
			logger.debug("===CANCEL DISPLAY CYCLE===");
			return;
		}
		logger.debug("Cycling display");
		
		DisplayType currentType = getDisplay().getType();
		
		logger.debug("Current display " + currentType);
		logger.debug("Cycle: " + Arrays.toString(cycle));
		
		int currentIndex = -1;
		
		for(int i = 0; i < cycle.length; i++){
			if(cycle[i] == currentType){
				currentIndex = i;
				break;
			}
		}
		
		int startIndex = currentIndex == -1 ? 0 : (currentIndex + 1) % cycle.length;
		logger.debug("Current index " + currentIndex);
		DisplayType nextType = DisplayType.NONE;
		
		for(int offset = 0; offset < cycle.length; offset++){
			int index = (startIndex + offset) % cycle.length;
			
			DisplayType candidate = cycle[index];
			logger.debug("Check spawn requirements " + candidate);
			if(candidate.canSpawn(this)){
				logger.debug("Meets spawn requirements " + candidate);
				nextType = candidate;
				break;
			}
		}
		
		if(currentType == nextType){
			logger.debug("no changes, next type is same as current type");
			logger.debug("===FINISHED DISPLAY CYCLE===");
			return;
		}
		
		logger.debug("Next Display " + nextType);
		logger.debug("Removing old displays");
		shopClientManager().cleanupShop(this);
		this.display = AbstractDisplay.createDisplay(nextType, this);
		logger.debug("Sending shop display update to nearby players");
		shopClientManager().addShop(this);
		setNeedsSave(true);
		logger.debug("===FINISHED DISPLAY CYCLE===");
	}
	
	/**
	 * Refreshes the sign for every player who can currently see it
	 */
	public void updateSign() {
		shopClientManager().updateShop(SignUpdateHandler.class, this);
	}
	
	/**
	 * Gets this shops calculated sign lines for the given player
	 *
	 * @param player the player viewing the shop
	 * @return constructed component list with a lnegth of 4 entries
	 */
	public List<Component> getSignLines(OnlinePlayerProfile player) {
		String langKey = "sign.text." + trade.getType().toString().toLowerCase() + ".";
		langKey += switch(getClientShopState(player)) {
			case TradeStateClient.OK -> "in-stock";
			case TradeStateClient.OVERFILLED -> "overfilled";
			case TradeStateClient.ON_COOLDOWN -> "transaction-cooldown";
			case TradeStateClient.LIMIT_REACHED -> "transaction-limit";
			case TradeStateClient.EMPTY -> "out-of-stock";
			case BANNED -> "banned";
		};
		
		DisplayType displayType = display.getType();
		
		if(displayType == DisplayType.NONE){
			langKey += "-no-display";
		}
		
		return getComponents(this, langKey);
	}
	
	/**
	 * Sends effects to the player based on the config defined options
	 *
	 * @param success if its a success or fail effect
	 * @param player the player to send it to
	 */
	public void sendEffects(boolean success, Player player) {
		SettingsConfig settingsConfig = getPlugin().getSettingsConfig();
		if(success){
			if(settingsConfig.isPlaySounds()){
				player.playSound(signLocation, Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 1.0F, 1.0F);
			}
			if(settingsConfig.isPlayEffects()){
				player.getWorld().playEffect(containerLocation, Effect.DESTROY_BLOCK, EMERALD_BLOCK_DATA);
			}
		} else {
			if(settingsConfig.isPlaySounds()){
				player.playSound(signLocation, Sound.ITEM_SHIELD_BLOCK, 1.0F, 1.0F);
			}
			if(settingsConfig.isPlayEffects()){
				player.getWorld().playEffect(containerLocation, Effect.DESTROY_BLOCK, REDSTONE_BLOCK_DATA);
			}
		}
	}
	
	/**
	 * Adds a secondary container location to this shop
	 *
	 * @param location the location of the secondary container
	 */
	@Internal
	public void addSecondaryContainerLocation(@NotNull Location location) {
		if(secondaryContainerLocation != null){
			removeSecondaryContainerLocation();
		}
		secondaryContainerLocation = location;
		shopManager().addSecondaryShopLocation(location, this);
	}
	
	/**
	 * Removes the secondary container location from this shop
	 */
	@Internal
	public void removeSecondaryContainerLocation() {
		if(secondaryContainerLocation != null){
			shopManager().removeSecondaryChestLocation(secondaryContainerLocation, this);
		}
		secondaryContainerLocation = null;
	}
	
	/**
	 * @return the location above the sign
	 */
	public @NotNull Location getAboveSign() {
		return signLocation.clone().add(0, 1, 0);
	}
	
	/**
	 * @return the location above the main shop container
	 */
	public @NotNull Location getAboveContainer() {
		return containerLocation.clone().add(0, 1, 0);
	}
	
	/**
	 * @return the location above the secondary container if exists
	 */
	public @Nullable Location getAboveSecondaryContainer() {
		if(secondaryContainerLocation != null){
			return secondaryContainerLocation.clone().add(0, 1, 0);
		}
		return null;
	}
	
	@Override
	public boolean equals(Object obj) {
		if(obj == null){
			return false;
		}
		
		if(!(obj instanceof AbstractChestShop shop)){
			return false;
		}
		
		return this.getId().equals(shop.getId());
	}
	
	@Override
	public int hashCode() {
		return id.hashCode();
	}
	
	@Override
	public String toString() {
		return "AbstractChestShop{" +
			   "signLocation=" +
			   signLocation +
			   ", signKey=" +
			   signKey +
			   ", containerLocation=" +
			   containerLocation +
			   ", secondaryContainerLocation=" +
			   secondaryContainerLocation +
			   ", containerKey=" +
			   containerKey +
			   ", facing=" +
			   facing +
			   ", display=" +
			   display +
			   ", trade=" +
			   trade +
			   ", id=" +
			   id +
			   ", type=" +
			   type +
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
			   ", lastOutOfStockNotification=" +
			   lastOutOfStockNotification +
			   '}';
	}
}
