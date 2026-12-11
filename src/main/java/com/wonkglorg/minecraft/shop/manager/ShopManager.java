package com.wonkglorg.minecraft.shop.manager;

import com.wonkglorg.minecraft.shop.ShopPlugin;
import static com.wonkglorg.minecraft.shop.ShopPlugin.langManager;
import static com.wonkglorg.minecraft.shop.ShopPlugin.logger;
import com.wonkglorg.minecraft.shop.config.SettingsConfig;
import com.wonkglorg.minecraft.shop.db.ShopDatabase;
import com.wonkglorg.minecraft.shop.db.ShopDatabase.DatabaseResult;
import com.wonkglorg.minecraft.shop.db.ShopDatabase.TransferBehaviour;
import com.wonkglorg.minecraft.shop.manager.client.DisplayUpdateHandler;
import com.wonkglorg.minecraft.shop.manager.client.ShopClientManager;
import com.wonkglorg.minecraft.shop.manager.client.SignUpdateHandler;
import com.wonkglorg.minecraft.shop.migrate.PlayerShopsConfig;
import com.wonkglorg.minecraft.shop.shop.AbstractShop;
import com.wonkglorg.minecraft.shop.shop.ShopLoadResult;
import com.wonkglorg.minecraft.shop.shop.trade.creation.TradeCreationProcess;
import com.wonkglorg.minecraft.shop.shop.trade.creation.vendor.sign.SignShopTradeCreationProcess;
import com.wonkglorg.minecraft.shop.shop.vendor.sign.AbstractSignShop;
import com.wonkglorg.minecraft.shop.util.ShopLogger;
import lombok.Getter;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.Location;
import org.bukkit.block.Block;
import org.bukkit.block.Sign;
import org.bukkit.block.data.type.WallSign;
import org.bukkit.block.sign.Side;
import org.bukkit.block.sign.SignSide;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.ApiStatus.Internal;
import org.jetbrains.annotations.NotNull;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;

/**
 * Keeps track of all shops and related functionality
 */
public class ShopManager{
	private final ShopPlugin plugin;
	private final ShopLogger logger;
	@Getter
	private final ShopDatabase database;
	private final SettingsConfig settingsConfig;
	@Getter
	private final ShopClientManager shopClientManager;
	/**
	 * All registered shops
	 */
	@Getter
	private final Map<UUID, AbstractShop> allShops = new ConcurrentHashMap<>();
	/**
	 * All shops by their sign location
	 */
	private final Map<BlockKey, AbstractSignShop> shopsBySign = new ConcurrentHashMap<>();
	
	/**
	 * All loaded shops by their container location (Only shops that have had their chunk loaded will be contained in this list as it is not possible to confirm a block is still a shop container without the loaded chunk data)
	 */
	private final Map<BlockKey, AbstractSignShop> shopsByContainer = new ConcurrentHashMap<>();
	/**
	 * All shops by their secondary container location (in case of double chests) a primary shop location can also take up the same spot so make sure to check for primary first in {@link #shopsByContainer}  (Only shops that have had their chunk loaded will be contained in this list as it is not possible to confirm a block is still a shop container without the loaded chunk data)
	 */
	private final Map<BlockKey, AbstractSignShop> shopsBySecondaryContainer = new ConcurrentHashMap<>();
	
	/**
	 * Shops by their chunk
	 */
	private final Map<ChunkKey, List<AbstractShop>> shopsByChunk = new ConcurrentHashMap<>();
	/**
	 * Shops linked to a player
	 */
	private final Map<UUID, List<AbstractShop>> playerShops = new ConcurrentHashMap<>();
	
	/**
	 * Players who are currently in trade creation
	 */
	private final Map<UUID, TradeCreationProcess> playersInTradeCreation = new ConcurrentHashMap<>();
	
	/**
	 * Shops that get processed once the chunk they are assigned to loads
	 */
	private final Map<ChunkKey, List<AbstractShop>> unloadedShopsByChunk = new ConcurrentHashMap<>();
	
	@Getter
	private boolean loadingShops = false;
	
	public ShopManager(ShopPlugin plugin) throws SQLException, IOException {
		this.plugin = plugin;
		this.settingsConfig = plugin.getSettingsConfig();
		this.logger = logger();
		this.shopClientManager = new ShopClientManager(plugin, this);
		
		database = new ShopDatabase(plugin);
		
		shopClientManager.addListener(new SignUpdateHandler());
		shopClientManager.addListener(new DisplayUpdateHandler());
	}
	
	/**
	 * Changes the owner of a shop
	 */
	public void changeShopOwner(@NotNull AbstractSignShop shop, @NotNull UUID newOwner) {
		if(shop.isAdmin()){
			return;
		}
		
		UUID oldOwner = shop.getOwnerUUID();
		if(oldOwner.equals(newOwner)){
			return;
		}
		
		database.changeShopOwner(shop.getId(), newOwner);
		
		playerShops.computeIfPresent(oldOwner, (id, shops) -> {
			shops.remove(shop);
			return shops.isEmpty() ? null : shops;
		});
		
		playerShops.computeIfAbsent(newOwner, _ -> new ArrayList<>()).add(shop);
		
		shop.setOwner(newOwner);
	}
	
	/**
	 * Deletes all shops this player owns a {@link ShopManager#reload()} is called after this operation finished
	 *
	 * @param player the player to delete the shops from
	 */
	public CompletableFuture<Integer> deleteAllShops(UUID player) {
		var future = database.deleteAllShopsForOwner(player);
		future.whenComplete((changes, _) -> {
			if(changes > 0){
				reload();
			}
		});
		return future;
	}
	
	/**
	 * Transfers all shops from one player to another a {@link ShopManager#reload()} is called after the operation finishes
	 *
	 * @param from the player to take the shops from
	 * @param to the player to transfer the shops to
	 */
	public CompletableFuture<Integer> transferAllShops(UUID from, UUID to, TransferBehaviour behaviour) {
		var future = database.transferAllShops(from, to, behaviour);
		future.whenComplete((changes, _) -> {
			if(changes > 0){
				reload();
			}
		});
		return future;
	}
	
	//todo rework to more intuitive
	private void migrateData() {
		if(!settingsConfig.isMigrateOldData()){
			return;
		}
		Path playerNameCache = ShopPlugin.getPlugin().getDataPath().getParent().resolve(Path.of("Shop-old", "Data", "playerNameCache.yml"));
		if(Files.exists(playerNameCache)){
			logger.info("Loading legacy name cache from yml file...");
			YamlConfiguration nameCache = YamlConfiguration.loadConfiguration(playerNameCache.toFile());
			Map<UUID, String> names = new HashMap<>();
			
			for(var entry : nameCache.getKeys(false)){
				names.put(UUID.fromString(entry), nameCache.getString(entry));
			}
			database.addLegacyPlayers(names);
			logger.info("Loaded legacy name cache from yml file...");
		}
		
		logger.info("Loading legacy shops from yml files...");
		List<AbstractSignShop> shopPluginLegacyShops = PlayerShopsConfig.loadLegacyShops();
		logger.info("Loaded %s shops from yml files!".formatted(shopPluginLegacyShops.size()));
		
		//the shops to insert and their "destruction time" as the value
		Map<UUID, AbstractSignShop> shopsToInsert = new HashMap<>();
		Map<UUID, Long> shopDeletionTimes = new HashMap<>();
		for(var shop : shopPluginLegacyShops){
			shopsToInsert.put(shop.getId(), shop);
			shopDeletionTimes.put(shop.getId(), 0L);
		}
		database.addLegacyShops(shopsToInsert, shopDeletionTimes);
		settingsConfig.setMigrateOldData(false);
		settingsConfig.silentSave();
	}
	
	/**
	 * Gets all shops near the current location within the defined chunk radius
	 */
	public Set<AbstractShop> getShopsNearLocation(Location location, int chunkRadius) {
		if(chunkRadius < 0){
			throw new IllegalArgumentException("Chunk radius cannot be negative");
		}
		
		int chunkX = location.getBlockX() >> 4;
		int chunkZ = location.getBlockZ() >> 4;
		UUID worldId = location.getWorld().getUID();
		
		Set<AbstractShop> shops = new HashSet<>();
		
		for(int x = chunkX - chunkRadius; x <= chunkX + chunkRadius; x++){
			for(int z = chunkZ - chunkRadius; z <= chunkZ + chunkRadius; z++){
				shops.addAll(getShops(new ChunkKey(worldId, x, z)));
			}
		}
		
		return shops;
	}
	
	public AbstractSignShop getShopBySign(Location loc) {
		return shopsBySign.get(BlockKey.of(loc));
	}
	
	/**
	 * Gets the shop this container is registered to, this both considers primary and secondary locations for shop containers
	 */
	public AbstractSignShop getShopByContainer(Location loc) {
		BlockKey key = BlockKey.of(loc);
		AbstractSignShop shop = shopsByContainer.get(key);
		if(shop == null){
			return shopsBySecondaryContainer.get(key);
		}
		return shop;
	}
	
	public AbstractSignShop getShopIfPrimaryContainer(Location loc) {
		return shopsByContainer.get(BlockKey.of(loc));
	}
	
	public AbstractSignShop getShopIfSecondaryContainer(Location loc) {
		return shopsBySecondaryContainer.get(BlockKey.of(loc));
	}
	
	public List<AbstractShop> getShops(ChunkKey chunkKey) {
		return shopsByChunk.getOrDefault(chunkKey, Collections.emptyList());
	}
	
	public int getNumberOfShops() {
		return allShops.size();
	}
	
	public int getNumberOfShops(UUID playerId) {
		List<AbstractShop> abstractShops = playerShops.get(playerId);
		if(abstractShops == null){
			return 0;
		}
		return abstractShops.size();
	}
	
	public void cacheShopTradeStates() {
		database.cacheTradeState(allShops.values());
	}
	
	public void reload() {
		loadingShops = true;
		shopClientManager.setLoadingShops(true);
		
		if(!allShops.isEmpty()){
			// Save existing shops before reloading.
			cacheShopTradeStates();
			shopClientManager.reload();
		}
		
		allShops.clear();
		shopsBySign.clear();
		shopsByContainer.clear();
		shopsBySecondaryContainer.clear();
		shopsByChunk.clear();
		playerShops.clear();
		playersInTradeCreation.clear();
		unloadedShopsByChunk.clear();
		
		migrateData();
		PlayerNameCache.initialize();
		
		getDatabase().getShops(false).thenCompose(shops -> {
			List<CompletableFuture<Void>> loadFutures = new ArrayList<>();
			
			for(var shop : shops){
				if(isShopInCache(shop)){
					database.removeShop(shop);
					continue;
				}
				addShopToCache(shop);
				if(shop.isChunkLoaded()){
					CompletableFuture<Void> loadFuture = shop.load().handle((result, exception) -> {
						if(exception != null){
							logger.log(Level.SEVERE, "Failed to load shop: " + shop, exception);
						} else if(result.isIndicatedRemoval()){
							logger.warning("Shop %s is no longer valid after plugin reload. Reason: '%s'. Requesting removal.".formatted(shop,
									result));
							unregisterShop(shop);
						}
						
						return null;
					});
					
					loadFutures.add(loadFuture);
				} else {
					addUnloadedShopToChunkList(shop);
				}
			}
			
			//wait for shop loading to finish
			return CompletableFuture.allOf(loadFutures.toArray(CompletableFuture[]::new)).thenRun(() -> {
				logger.info("Loaded " + shops.size() + " shops!");
				
				// give a cloned copy to the plugins
				var loadedShops = List.copyOf(allShops.values());
				
				for(var hook : plugin.getShopServiceProvider().getShopLoadHooks()){
					try{
						hook.accept(loadedShops);
					} catch(Exception exception){
						logger.severe("Shop load hook failed", exception);
					}
				}
			});
		}).whenComplete((_, exception) -> {
			if(exception != null){
				logger.severe("Failed to reload shops", exception);
			}
			
			shopClientManager.setLoadingShops(false);
			loadingShops = false;
		});
	}
	
	/**
	 * @return true if the shop is already present in the runtime cache
	 */
	private boolean isShopInCache(AbstractShop shop) {
		if(allShops.containsKey(shop.getId())){
			logger.severe("Shop with the given id already registered! " + shop);
			return true;
		}
		
		if(shop instanceof AbstractSignShop signShop){
			if(shopsBySign.containsKey(signShop.getSignKey())){
				logger.severe("A sign shop is already registered at the given location! " + shop);
				return true;
			}
			
		}
		return false;
	}
	
	/**
	 * Adds a shop to the runtime cache, first check if it is already present using {@link #isShopInCache(AbstractShop)}
	 */
	private void addShopToCache(AbstractShop shop) {
		if(isShopInCache(shop)){
			logger.severe("Shop with the given id already registered! CHECK FIRST BEFORE ADDING! " + shop);
			return;
		}
		
		allShops.put(shop.getId(), shop);
		playerShops.computeIfAbsent(shop.getOwnerUUID(), _ -> new ArrayList<>()).add(shop);
		
		if(shop instanceof AbstractSignShop signShop){
			shopsBySign.put(signShop.getSignKey(), signShop);
			shopsByContainer.put(signShop.getContainerKey(), signShop);
			shopsByChunk.computeIfAbsent(ChunkKey.of(signShop.getSignLocation()), _ -> new ArrayList<>()).add(shop);
		}
	}
	
	public void addPlayerTradeCreation(Player player, TradeCreationProcess process) {
		playersInTradeCreation.put(player.getUniqueId(), process);
		logger().debug("Trade Creation process started for: " + player.getName());
		//give player a limited amount of time to finish creating the shop until it is deleted
		plugin.getFoliaLib().getScheduler().runLater(() -> {
			logger().debug("Trade Creation timeout handle for: " + player.getName());
			//the trade has still not been finished
			if(!process.isCompleted()){
				logger().debug("Trade Creation timed out for player: " + player.getName());
				cancelTradeCreationProcess(process.getPlayer());
			}
		}, 30L * 20); // 30 seconds * 20 ticks
	}
	
	public boolean isCreatingTrade(Player player) {
		return playersInTradeCreation.containsKey(player.getUniqueId());
	}
	
	public void removeTradeCreationProcess(Player player) {
		playersInTradeCreation.remove(player.getUniqueId());
	}
	
	public TradeCreationProcess getTradeCreationProcess(Player player) {
		return playersInTradeCreation.get(player.getUniqueId());
	}
	
	/**
	 * If a shop container at this location is currently in creation process
	 */
	public boolean isContainerInTradeCreationProcess(Location location) {
		for(var process : playersInTradeCreation.values()){
			if(process instanceof SignShopTradeCreationProcess signCreationProcess){
				if(signCreationProcess.getShop().getContainerLocation().equals(location)){
					return true;
				}
			}
		}
		return false;
	}
	
	/**
	 * If a shop container at this location is currently in creation process
	 */
	public SignShopTradeCreationProcess getTradeCreationProcessForSign(Location location) {
		for(var process : playersInTradeCreation.values()){
			if(process instanceof SignShopTradeCreationProcess signCreationProcess){
				if(signCreationProcess.getShop().getContainerLocation().equals(location)){
					return signCreationProcess;
				}
			}
		}
		return null;
	}
	
	/**
	 * Cancels the shop creation process for the player
	 */
	public void cancelTradeCreationProcess(Player player) {
		TradeCreationProcess process = playersInTradeCreation.remove(player.getUniqueId());
		logger().debug("Removing player " + player.getName() + "from shop creation list");
		if(process != null){
			langManager().request("interaction.issues.create.cancel").sendToAudience(player);
			if(process instanceof SignShopTradeCreationProcess signCreationProcess){
				Sign sign = signCreationProcess.getShop().getSign();
				plugin.getFoliaLib().getScheduler().runAtLocationLater(sign.getLocation(), _ -> {
					if(!(sign.getLocation().getBlock().getBlockData() instanceof WallSign _)){
						//its not a wall sign do not update the sign location
						return;
					}
					List<Component> lines = SignUpdateHandler.getSignLinesTimeout();
					SignSide side = sign.getSide(Side.FRONT);
					side.line(0, lines.get(0));
					side.line(1, lines.get(1));
					side.line(2, lines.get(2));
					side.line(3, lines.get(3));
					sign.update(true);
				}, 1);
			}
			
		}
	}
	
	@Internal
	public void addPrimaryContainerLocation(@NotNull Location location, AbstractSignShop shop) {
		shopsByContainer.putIfAbsent(BlockKey.of(location), shop);
	}
	
	@Internal
	public void addSecondaryShopLocation(Location location, AbstractSignShop shop) {
		shopsBySecondaryContainer.putIfAbsent(BlockKey.of(location), shop);
	}
	
	@Internal
	public void removeSecondaryChestLocation(Location location, AbstractSignShop shop) {
		shopsBySecondaryContainer.remove(BlockKey.of(location), shop);
	}
	
	/**
	 * Removes a shop from the runtime cache
	 */
	private void removeShopFromCache(AbstractShop shop) {
		allShops.remove(shop.getId(), shop);
		if(playerShops.containsKey(shop.getOwnerUUID())){
			playerShops.get(shop.getOwnerUUID()).remove(shop);
		}
		
		if(shop instanceof AbstractSignShop signShop){
			
			shopsBySign.remove(signShop.getSignKey(), shop);
			shopsByContainer.remove(signShop.getContainerKey(), shop);
			shopsByChunk.get(ChunkKey.of(signShop.getSignLocation())).remove(shop);
			
			if(signShop.getSecondaryContainerLocation() != null){
				shopsBySecondaryContainer.remove(BlockKey.of(signShop.getSecondaryContainerLocation()), shop);
			}
		}
	}
	
	/**
	 * Registers a new shop and stores it in the database
	 */
	public CompletableFuture<ShopLoadResult> registerShop(AbstractShop shop) {
		//loads the shop if not yet loaded needed to accurately store data in database
		CompletableFuture<ShopLoadResult> future = new CompletableFuture<>();
		try{
			shop.load().thenAccept(s -> {
				if(s.isIndicatedRemoval()){
					//just return the shop is not registered anywhere yet. if it is that is a coding issue!
					logger.severe("A shop could not be loaded and will be removed " + s);
					future.complete(s);
					return;
				}
				
				if(isShopInCache(shop)){
					logger.severe("Shop with the given id already registered in cache! " + shop);
					future.complete(ShopLoadResult.SHOP_ALREADY_PRESENT);
					return;
				}
				DatabaseResult databaseResult = database.registerShop(shop);
				if(databaseResult == DatabaseResult.FAIL){
					logger.severe("Shop could not be saved to the database and will not be saved! " + s);
					future.complete(ShopLoadResult.DATABASE_ERROR);
					return;
				}
				addShopToCache(shop);
				
				database.logShopCreate(shop.getOwner(), shop);
				for(var trade : shop){
					database.logTradeCreate(shop.getOwner(), trade);
				}
				//schedules shop client updates one tick after creation, otherwise the initial "load" method of shops sometimes takes priority in showing the default shop state instead
				plugin.getFoliaLib().getScheduler().runAtLocationLater(shop.getLocation(), _ -> shopClientManager.updateShop(shop), 1);
				future.complete(s);
			});
		} catch(Exception e){
			logger.severe("Unable to register new shop", e);
			return CompletableFuture.completedFuture(ShopLoadResult.UNKNOWN_ERROR);
		}
		return future;
	}
	
	/**
	 * Unregisters a shop and invalidates its database reference
	 */
	public void unregisterShop(AbstractShop shop) {
		logger.warning("Unregistering shop %s".formatted(shop));
		removeShopFromCache(shop);
		database.removeShop(shop);
		shopClientManager.cleanupShop(shop);
	}
	
	/**
	 * @return if the block is a valid material for a shop container
	 */
	public boolean isAllowedContainerForSignShop(Block b) {
		return plugin.getSignShopConfig().getEnabledContainers().contains(b.getType());
	}
	
	/**
	 * Adds shops to be processed in the future when the chunk loads here.
	 */
	private void addUnloadedShopToChunkList(AbstractShop shop) {
		ChunkKey chunkKey = ChunkKey.of(shop.getLocation());
		unloadedShopsByChunk.computeIfAbsent(chunkKey, _ -> new ArrayList<>()).add(shop);
	}
	
	public AbstractSignShop getShopIfPrimaryContainer(Block container) {
		if(!isAllowedContainerForSignShop(container)){
			return null;
		}
		return shopsByContainer.get(BlockKey.of(container));
	}
	
	public AbstractSignShop getShopIfSecondaryContainer(Block container) {
		if(!isAllowedContainerForSignShop(container)){
			return null;
		}
		return shopsBySecondaryContainer.get(BlockKey.of(container));
	}
	
	public AbstractSignShop getShopByContainer(Block container) {
		if(!isAllowedContainerForSignShop(container)){
			return null;
		}
		
		BlockKey key = BlockKey.of(container);
		//first check if a primary shop is at that location
		AbstractSignShop shop = shopsByContainer.get(key);
		if(shop == null){
			return shopsBySecondaryContainer.get(key);
		}
		return shop;
	}
	
	public List<AbstractShop> getShops(UUID playerId) {
		return playerShops.getOrDefault(playerId, Collections.emptyList());
	}
	
	public List<AbstractShop> getShops(Chunk chunk) {
		return shopsByChunk.get(ChunkKey.of(chunk));
	}
	
	/**
	 * Loads all unprocessed shops in this chunk.
	 */
	public void processUnloadedShopsInChunk(Chunk chunk) {
		ChunkKey chunkKey = ChunkKey.of(chunk);
		
		List<AbstractShop> shops = unloadedShopsByChunk.remove(chunkKey);
		
		if(shops == null || shops.isEmpty()){
			return;
		}
		
		//all shops are in the same chunk so load them all from the same scheduler thread
		plugin.getFoliaLib().getScheduler().runAtLocation(shops.getFirst().getLocation(), _ -> {
			for(AbstractShop shop : shops){
				ShopLoadResult result = shop.loadFromRegionThread();
				if(result.isIndicatedRemoval()){
					logger.warning("Shop %s is no longer valid during chunk loading Reason '%s' requesting removal".formatted(shop, result));
					unregisterShop(shop);
				}
			}
		});
	}
	
	public boolean passesItemListCheck(ItemStack itemStack) {
		return plugin.getSettingsConfig().isValidItem(itemStack);
	}
	
	/**
	 * Count of all transactions that happened since this point
	 */
	public CompletableFuture<Map<UUID, Long>> getOfflineTransactions(UUID ownerId) {
		return database.getTransactionStatsSinceLastJoin(ownerId);
	}
	
	public record BlockKey(UUID worldId, int x, int y, int z){
		
		public static BlockKey of(Block block) {
			return new BlockKey(block.getWorld().getUID(), block.getX(), block.getY(), block.getZ());
		}
		
		public static BlockKey of(Location location) {
			return new BlockKey(location.getWorld().getUID(), location.getBlockX(), location.getBlockY(), location.getBlockZ());
		}
		
		public Location toLocation() {
			return new Location(Bukkit.getWorld(worldId), x, y, z);
		}
	}
	
	public record ChunkKey(UUID worldId, int x, int z){
		
		public static ChunkKey of(Chunk chunk) {
			return new ChunkKey(chunk.getWorld().getUID(), chunk.getX(), chunk.getZ());
		}
		
		public static ChunkKey of(Location location) {
			return new ChunkKey(location.getWorld().getUID(), location.getBlockX() >> 4, location.getBlockZ() >> 4);
		}
	}
	
}
