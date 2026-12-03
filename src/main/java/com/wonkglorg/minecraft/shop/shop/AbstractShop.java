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
import com.wonkglorg.minecraft.shop.config.ItemConfig;
import com.wonkglorg.minecraft.shop.config.ItemConfig.CurrencyDenomination;
import com.wonkglorg.minecraft.shop.config.SettingsConfig;
import static com.wonkglorg.minecraft.shop.dialogs.ShopSettingsDialog.openDialog;
import com.wonkglorg.minecraft.shop.event.ShopTransactionEvent;
import com.wonkglorg.minecraft.shop.item.ItemNameFormat.FormatUse;
import static com.wonkglorg.minecraft.shop.item.ItemNameFormat.getItemHover;
import static com.wonkglorg.minecraft.shop.item.ItemNameFormat.itemName;
import com.wonkglorg.minecraft.shop.manager.PlayerManager;
import com.wonkglorg.minecraft.shop.manager.PlayerNameCache;
import com.wonkglorg.minecraft.shop.manager.ShopManager;
import com.wonkglorg.minecraft.shop.manager.ShopManager.BlockKey;
import com.wonkglorg.minecraft.shop.manager.client.SignUpdateHandler;
import static com.wonkglorg.minecraft.shop.manager.client.SignUpdateHandler.getComponents;
import com.wonkglorg.minecraft.shop.manager.player.OnlinePlayerProfile;
import com.wonkglorg.minecraft.shop.manager.player.PlayerProfile;
import static com.wonkglorg.minecraft.shop.manager.player.PlayerProfile.isAllowedToCycleDisplay;
import static com.wonkglorg.minecraft.shop.manager.player.PlayerProfile.isAllowedToCycleDisplayOther;
import static com.wonkglorg.minecraft.shop.shop.ShopState.OK;
import com.wonkglorg.minecraft.shop.shop.display.AbstractDisplay;
import com.wonkglorg.minecraft.shop.shop.display.DisplayType;
import com.wonkglorg.minecraft.shop.shop.settings.Setting;
import com.wonkglorg.minecraft.shop.shop.settings.Settings;
import static com.wonkglorg.minecraft.shop.shop.settings.Settings.PURCHASE_COOLDOWN;
import static com.wonkglorg.minecraft.shop.shop.settings.Settings.PURCHASE_LIMIT;
import com.wonkglorg.minecraft.shop.shop.transaction.Transaction;
import com.wonkglorg.minecraft.shop.shop.transaction.TransactionResult;
import com.wonkglorg.minecraft.shop.shop.transaction.party.PlayerTransactionParty;
import com.wonkglorg.minecraft.shop.shop.transaction.party.ShopTransactionParty;
import com.wonkglorg.minecraft.shop.shop.transaction.party.TransactionParty;
import static com.wonkglorg.minecraft.shop.util.ChestUtil.getOtherChestDirection;
import com.wonkglorg.minecraft.shop.util.CurrencyType;
import com.wonkglorg.minecraft.shop.util.ShopLogger;
import com.wonkglorg.minecraft.shop.util.UtilMethods;
import com.wonkglorg.minecraft.util.date.DateType;
import com.wonkglorg.minecraft.util.date.DurationBuilder;
import it.unimi.dsi.fastutil.Pair;
import static it.unimi.dsi.fastutil.Pair.of;
import lombok.Getter;
import lombok.Setter;
import lombok.extern.slf4j.Slf4j;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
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
import java.text.DecimalFormat;
import java.time.Duration;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import static java.util.Objects.requireNonNull;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import static java.util.concurrent.CompletableFuture.completedFuture;
import java.util.concurrent.ConcurrentHashMap;

@Slf4j
@SuppressWarnings({"unused"})
public abstract class AbstractShop{
	/**
	 * Static reference used for all admin shop owners
	 */
	private static final AdminOfflinePlayer adminOfflinePlayer = new AdminOfflinePlayer();
	/**
	 * Block Data used for positive interaction results
	 */
	private static final @NotNull BlockData EMERALD_BLOCK_DATA = Material.EMERALD_BLOCK.createBlockData();
	/**
	 * Block Data used for negative interaction results
	 */
	private static final @NotNull BlockData REDSTONE_BLOCK_DATA = Material.REDSTONE_BLOCK.createBlockData();
	/**
	 * Decimal Format for prices
	 */
	public static final DecimalFormat DECIMAL_FORMAT = new DecimalFormat("0.##");
	
	/**
	 * The shops unique identifier
	 */
	@Getter
	protected final UUID id;
	/**
	 * The millisecond time of the shops creation
	 */
	@Getter
	@Setter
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
	 * Shop owners uuid
	 */
	protected UUID owner;
	/**
	 * The main item being traded, in case of {@link GambleShop} this represents the item that was rolled during the last transaction, also rolls an item when {@link #getItemStack()} is being called when this variable is null
	 */
	protected @Nullable ItemStack item;
	/**
	 * The secondary item being traded used for {@link BarterShop}
	 */
	protected @Nullable ItemStack secondaryItem;
	/**
	 * The display shown above the shop
	 */
	@Getter
	protected @NotNull AbstractDisplay display;
	/**
	 * Price of the shop
	 */
	@Getter
	protected double price;
	/**
	 * Amount this shop sells
	 */
	@Getter
	protected int amount;
	/**
	 * If the shop is considered an admin shop
	 */
	@Getter
	protected boolean isAdmin;
	/**
	 * The type of the shop
	 */
	@Getter
	protected ShopType type;
	/**
	 * If the shop is currently performing a transaction
	 */
	@Getter
	protected boolean isPerformingTransaction;
	
	/**
	 * Custom settings this shop has defined.
	 */
	private final Map<Setting<?>, Object> settings = new ConcurrentHashMap<>();
	
	/**
	 * The UUID of every user that is banned from using this shop
	 */
	@Getter
	private final Set<UUID> bannedPlayers = new HashSet<>();
	
	/**
	 * What players are trusted at this shop
	 */
	@Getter
	private final Set<UUID> trustedPlayers = new HashSet<>();
	/**
	 * If the sign used for creation was spawned by the plugin or not, used to determine if the sign drops when the shop is destroyed
	 */
	@Setter
	@Getter
	protected boolean fakeSign;
	/**
	 * Current stock amount of the shop, represents the stick since the last chest interaction this might have changed and should be updated using {@link #updateSign()} if any plugin container changes were performed
	 */
	@Getter
	protected int stock;
	/**
	 * The current state of the shop stock based on the stock amount and space in the shops inventory
	 */
	@Getter
	private ShopState shopState = OK;
	
	@Getter
	private long lastOutOfStockNotification = 0;
	
	/**
	 *
	 * @param id the unique id of the shop
	 * @param signLoc its sign location
	 * @param player the owner of the shop
	 * @param type the type of shop
	 * @param pri the price of the shop
	 * @param amt the amount being traded
	 * @param admin if the shop an admin shop
	 * @param facing the facing direction of the sign
	 * @param creationDate when the shop was created initially
	 * @param displayType the display type to show
	 */
	protected AbstractShop(@NotNull UUID id,
						   @NotNull Location signLoc,
						   @NotNull UUID player,
						   @NotNull ShopType type,
						   double pri,
						   int amt,
						   boolean admin,
						   @NotNull BlockFace facing,
						   long creationDate,
						   @NotNull DisplayType displayType) {
		this.id = id;
		this.signLocation = signLoc;
		this.signKey = BlockKey.of(signLoc);
		this.type = type;
		this.price = pri;
		this.amount = amt;
		this.isAdmin = admin;
		this.item = null;
		this.secondaryItem = null;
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
		fakeSign = false;
		
		if(isAdmin){
			owner = AdminOfflinePlayer.getAdminUUID();
			stock = Integer.MAX_VALUE;
		} else {
			this.owner = player;
		}
	}
	
	/**
	 *
	 * @param id the unique id of the shop
	 * @param signLoc its sign location
	 * @param player the owner of the shop
	 * @param shopType the type of shop
	 * @param pri the price of the shop
	 * @param amt the amount being traded
	 * @param admin if the shop an admin shop
	 * @param facing the facing direction of the sign
	 * @param creationDate when the shop was created initially
	 * @param type the display type to show
	 * @return a new abstract shop constructed with these values
	 */
	public static AbstractShop create(@NotNull UUID id,
									  @NotNull Location signLoc,
									  @NotNull UUID player,
									  double pri,
									  int amt,
									  boolean admin,
									  ShopType shopType,
									  @NotNull BlockFace facing,
									  long creationDate,
									  @NotNull DisplayType type) {
		
		return switch(shopType) {
			case SELL -> new SellShop(id, signLoc, player, pri, amt, admin, facing, creationDate, type);
			case BUY -> new BuyShop(id, signLoc, player, pri, amt, admin, facing, creationDate, type);
			case BARTER -> new BarterShop(id, signLoc, player, pri, amt, admin, facing, creationDate, type);
			case GAMBLE -> new GambleShop(id, signLoc, player, pri, amt, facing, creationDate, type);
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
	
	/**
	 * Calculates the stock amount of the shop
	 */
	protected abstract void calculateStock();
	
	/**
	 * Recalculates and updates the shops stock
	 */
	public void updateStock() {
		int oldStock = stock;
		
		// Update the stock
		this.calculateStock();
		// Update sign if needed
		boolean hasStockChange = stock != oldStock;
		if(hasStockChange){
			needsSave = true;
		}
	}
	
	/**
	 * @param stock set the stock amount (should only be used to fill in cached data until the shop can be chunk loaded to get the proper stock count via {@link #updateStock()}
	 */
	public void setStockOnLoad(int stock) {
		this.stock = stock;
	}
	
	/**
	 * @return If the shop is fully initialized and has a valid item
	 */
	@SuppressWarnings("BooleanMethodIsAlwaysInverted")
	public boolean isInitialized() {
		return (item != null);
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
	 * @return the player object of the shop owner or if the shop is an admin shop {@link AdminOfflinePlayer}
	 */
	public @NotNull OfflinePlayer getOwner() {
		if(isAdmin){
			return adminOfflinePlayer;
		}
		return Bukkit.getOfflinePlayer(this.owner);
	}
	
	/**
	 * @return copy of the main item of this shop (always with a count of 1),
	 * <br> unless it is a {@link GambleShop} then a copy of the last rolled item reward is returned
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
	 * Sets this shops item stack
	 */
	public void setItemStack(ItemStack is) {
		// If the item stack passed is null, go ahead and just skip it.
		if(is == null){
			return;
		}
		
		this.item = is.clone();
		this.item.setAmount(1);
	}
	
	/**
	 * Sets this shops secondary item stack
	 */
	public void setSecondaryItemStack(ItemStack is) {
		if(is == null){
			return;
		}
		this.secondaryItem = is.clone();
		this.secondaryItem.setAmount(1);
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
	 * Evaluates the shop state this player should see this shop as (this differs from {@link #shopState} when either a purchase limit or a purchase cooldown is defined
	 *
	 * @param profile the profile of te player
	 */
	public ShopStateClient getClientShopState(OnlinePlayerProfile profile) {
		if(bannedPlayers.contains(profile.getUuid()) && !profile.canBypassShopBan()){
			return ShopStateClient.BANNED;
		}
		if(remainingTradesBeforeLimitReached(profile) <= 0){
			return ShopStateClient.LIMIT_REACHED;
		}
		
		if(remainingCooldownBeforeTransactionPossible(profile) > 0){
			return ShopStateClient.ON_COOLDOWN;
		}
		
		return shopState.getClientState();
	}
	
	/**
	 * Evaluates the shop state this player should see this shop as (this differs from {@link #shopState} when either a purchase limit or a purchase cooldown is defined
	 *
	 * @param player the player
	 */
	public ShopStateClient getClientShopState(Player player) {
		return getClientShopState(PlayerManager.getOnlineProfile(player));
	}
	
	/**
	 * Sets a new shop state and refreshes sign if shop state changed
	 */
	public void setShopState(ShopState state, boolean updateSign) {
		var oldState = shopState;
		shopState = state;
		if(!updateSign){
			return;
		}
		
		//shop needs to be fully loaded first before sending sign updates to players this otherwise causes issues when a player logs into the server and in the processs of joining loads a shopp which gets sent to them too early
		if(shopState != oldState && isLoaded){
			updateSign();
		}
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
	public static void shopPlaceholders(LangRequest request, AbstractShop shop, boolean includeHover, OfflinePlayer player) {
		ItemStack item = shop.item;
		
		//bedrock can't have hover items
		if(isBedrockPlayer(player.getUniqueId())){
			includeHover = false;
		}
		
		//@formatter:off
		OnlinePlayerProfile profile = PlayerManager.getOnlineProfileIfCached(player.getUniqueId());
		request.replace("%owner%", shop::getOwnerNameFormatted)
			   .replace("%stock-state%",shop.getShopState().toString())
			   .replace("%price%",shop.getPriceFormatted())
			   .replace("%stock%",shop.getStock())
			   .replace("%amount%",shop.getAmount())
			   .replace("%location%",UtilMethods.getCleanLocation(shop.getSignLocation(),false))
			   .replace("%price-per-item%",shop.price / shop.amount)
			   .replace("%world%",shop.getSignLocation().getWorld().getName())
               .replace("%item-amount%",shop.getAmount());
		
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
		
		ItemStack barterItem = shop.secondaryItem;
		if(barterItem != null){
			request.replace("%barter-item-type%", barterItem.getType().toString()).replace("%barter-item-amount%", formatPrice(shop.getPrice()));
			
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
		userRequest.replace("%price%", formatPrice(price * multiplier));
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
			ownerRequest.replace("%price%", formatPrice(price * multiplier));
			ownerRequest.replace("%item-amount%", amount * multiplier);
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
				ownerRequest.replace("%price%", formatPrice(price * multiplier));
				ownerRequest.replace("%item-amount%", amount * multiplier);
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
			if(!profile.isAllowedToUseShop(this.type)){
				logger.debug("Party does not have permission to use shops of type " + type);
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
		int multiplier = transaction.getAmount() / amount;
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
			AbstractShop shop = shopManager().getShopIfPrimaryContainer(secondaryContainerLocation);
			if(shop != null){
				shop.calculateStock();
			}
		}
		postTransactionSuccess(transaction);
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
		int maxMultiplier = Math.min(maxPossibleTrades, getMaximumFullStackMultiplier());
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
	 *
	 * @return te maximum multiplier this shop allows based on the item being transacted.
	 */
	protected int getMaximumFullStackMultiplier() {
		assert item != null;
		int maxStackSize = item.getMaxStackSize();
		
		if(amount > maxStackSize){
			return 1;
		}
		
		return Math.max(1, maxStackSize / amount);
	}
	
	/**
	 * Logs the transaction between the shop and the party
	 */
	protected void logTransaction(TransactionParty party, int multiplier) {
		shopDatabase().logTransaction(id, System.currentTimeMillis(), party.getPlayer().getUniqueId(), null, multiplier);
		
		var profileIfLoaded = PlayerManager.getOnlineProfileIfCached(party.getPlayer().getUniqueId());
		if(profileIfLoaded != null){
			//update cached values for the online player
			profileIfLoaded.recordPurchase(id, System.currentTimeMillis(), multiplier);
		}
	}
	
	/**
	 * Runs after a transaction has been successfully made
	 */
	protected void postTransactionSuccess(Transaction transaction) {
		//do nothing
	}
	
	/**
	 * Executes a click on this shop
	 *
	 * @return true if something was done false if nothing happened
	 */
	public boolean executeClickAction(Player player, ShopClickType clickType) {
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
		DisplayType[] cycle = getPlugin().getShopDisplayConfig().getDisplayCycle();
		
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
		String langKey = "sign.text." + type.toString().toLowerCase() + ".";
		langKey += switch(getClientShopState(player)) {
			case ShopStateClient.OK -> "in-stock";
			case ShopStateClient.OVERFILLED -> "overfilled";
			case ShopStateClient.ON_COOLDOWN -> "transaction-cooldown";
			case ShopStateClient.LIMIT_REACHED -> "transaction-limit";
			case ShopStateClient.EMPTY -> "out-of-stock";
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
	
	/**
	 * Formats a double to the decimal price format the shop shows
	 */
	public static @NotNull String formatPrice(double price) {
		return DECIMAL_FORMAT.format(price);
	}
	
	/**
	 * Shows the price of the shop as a proper formatted string to show to players
	 */
	public @NotNull String getPriceFormatted() {
		return formatPrice(price);
	}
	
	/**
	 * Used to initialize settings on shop loading DO NOT USE THIS FOR CHANGIFN SETTINGS use {@link #setSetting(Setting, Object)} instead
	 */
	@Internal
	public void initializeSetting(Setting<?> setting, Object value) {
		settings.put(setting, value);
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
	 * FOR INTERNAL USE ONLY, to properly change a shops owner use {@link ShopManager#changeShopOwner(AbstractShop, UUID)}
	 */
	@Internal
	public void setOwner(UUID owner) {
		//admin shops cannot have their owner changed
		if(!isAdmin){
			this.owner = owner;
		}
	}
	
	@Override
	public boolean equals(Object obj) {
		if(obj == null){
			return false;
		}
		
		if(!(obj instanceof AbstractShop shop)){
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
		return "AbstractShop{" +
			   "id=" +
			   id +
			   ", type=" +
			   type.toString().toUpperCase() +
			   ", item=" +
			   item +
			   ", price=" +
			   price +
			   ", amount=" +
			   amount +
			   (secondaryItem != null ? ", secondaryItem=" + secondaryItem : "") +
			   (isAdmin ? ", isAdmin=true" : "") +
			   ", stock=" +
			   stock +
			   ", owner=" +
			   owner +
			   ", signLocation=" +
			   (signLocation != null ? signLocation.getWorld().getName() +
									   ":" +
									   signLocation.getBlockX() +
									   "/" +
									   signLocation.getBlockY() +
									   "/" +
									   signLocation.getBlockZ() : "null") +
			   ", chestLocation=" +
			   (containerLocation != null ? containerLocation.getWorld().getName() +
											":" +
											containerLocation.getBlockX() +
											"/" +
											containerLocation.getBlockY() +
											"/" +
											containerLocation.getBlockZ() : "null") +
			   '}';
	}
}
