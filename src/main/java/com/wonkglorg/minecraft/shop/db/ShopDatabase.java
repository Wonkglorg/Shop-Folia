package com.wonkglorg.minecraft.shop.db;

import com.tcoded.folialib.impl.PlatformScheduler;
import com.wonkglorg.database.DatabaseType;
import com.wonkglorg.database.databases.SqliteDatabase;
import com.wonkglorg.database.datasources.FileDataSource;
import com.wonkglorg.minecraft.command.paged.PageResult;
import com.wonkglorg.minecraft.shop.AdminOfflinePlayer;
import com.wonkglorg.minecraft.shop.ShopPlugin;
import com.wonkglorg.minecraft.shop.command.subcommand.ShopLookupSubCommand.ShopHistoryAction;
import com.wonkglorg.minecraft.shop.shop.AbstractShop;
import com.wonkglorg.minecraft.shop.shop.MultiTradeShop;
import com.wonkglorg.minecraft.shop.shop.ShopActionType;
import com.wonkglorg.minecraft.shop.shop.ShopType;
import com.wonkglorg.minecraft.shop.shop.SingleTradeShop;
import com.wonkglorg.minecraft.shop.shop.TradeType;
import com.wonkglorg.minecraft.shop.shop.trade.TradeOffer;
import com.wonkglorg.minecraft.shop.shop.vendor.chest.AbstractSignShop;
import com.wonkglorg.minecraft.shop.shop.vendor.chest.display.DisplayType;
import com.wonkglorg.minecraft.shop.shop.vendor.chest.settings.Setting;
import static com.wonkglorg.minecraft.shop.shop.vendor.chest.settings.Settings.ALL_SETTINGS;
import com.wonkglorg.minecraft.shop.util.CurrencyType;
import com.wonkglorg.minecraft.util.date.DateType;
import com.wonkglorg.minecraft.util.date.DurationBuilder;
import static net.kyori.adventure.text.logger.slf4j.ComponentLogger.logger;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.OfflinePlayer;
import org.bukkit.block.BlockFace;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.ApiStatus.Internal;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;

public class ShopDatabase extends SqliteDatabase<FileDataSource>{
	
	private static final String SHOP_CACHE_STOCK_SQL = """
			
			""";
	
	private static final String SHOP_UPDATE_SQL = """
			UPDATE shops SET owner_uuid = ?, item = ?, price = ?, amount = ?, last_known_stock_count = ?, shop_type = ?, sign_facing = ?, display_type = ?, fake_sign = ?, secondary_item = ?, item_type = ?, secondary_item_type = ?, shop_world = ?, shop_x = ?, shop_y = ?, shop_z = ? WHERE shop_uuid = ?
			""";
	
	private static final String LEGACY_SHOP_INSERT_SQL = """
			INSERT INTO shops
			(shop_uuid, owner_uuid, item, price, amount,last_known_stock_count, last_known_stock_status, shop_type,sign_facing, display_type,fake_sign, secondary_item, creation_time,destroy_time, item_type, secondary_item_type, shop_world, shop_x, shop_y, shop_z)
			VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)
			ON CONFLICT(shop_uuid) DO NOTHING;
			""";
	
	private static final String PURCHASE_STATS_SQL = """
			SELECT
			    shop_uuid,
			    SUM(transaction_count) AS total_purchases,
			    MAX(timestamp) AS last_purchase
			FROM transactions
			WHERE purchaser_uuid = ?
			GROUP BY shop_uuid
			""";
	
	private static final String INSERT_SHOP_SETTING_SQL = """
			INSERT INTO shop_settings(shop_uuid,setting_key,value) VALUES(?,?,?) ON CONFLICT DO UPDATE SET value = EXCLUDED.value
			""";
	
	public static final String TRANSACTION_STATS_SQL = """
			SELECT
			    COUNT(CASE WHEN t.timestamp >= ? THEN 1 END) AS day1,
			    COUNT(CASE WHEN t.timestamp >= ? THEN 1 END) AS day7,
			    COUNT(CASE WHEN t.timestamp >= ? THEN 1 END) AS day30,
			    COUNT(timestamp) AS all_time
			    FROM transactions t
			    LEFT JOIN players
			    ON t.purchaser_uuid = players.uuid
			    WHERE shop_uuid = ?
			""";
	
	public static final String TRANSACTION_STATS_SINCE_SQL = """
			SELECT
			    t.shop_uuid,
			    COUNT(*) AS transaction_count,
			    COALESCE(SUM(t.transaction_count), 0) AS total_transactions
			FROM transactions t
			INNER JOIN shops s
			    ON s.shop_uuid = t.shop_uuid
			WHERE s.owner_uuid = ?
			  AND t.timestamp > ?
			GROUP BY t.shop_uuid
			""";
	
	private final ShopPlugin plugin;
	private final PlatformScheduler scheduler;
	
	public ShopDatabase(ShopPlugin plugin) throws SQLException, IOException {
		super(new FileDataSource(DatabaseType.SQLITE, plugin.getDataPath().resolve("data", "shop.db")));
		this.plugin = plugin;
		this.scheduler = plugin.getFoliaLib().getScheduler();
		initDB();
		addPlayer(AdminOfflinePlayer.getAdminUUID(), "admin");
		dropColumnIfExists(this.getConnection(), "transactions", "cache_offline");
		addColumnIfMissing(this.getConnection(), "players", "last_online", "INTEGER");
	}
	
	public void initDB() throws SQLException, IOException {
		loadSqlStatements(plugin.getResource("db-setup.sql"), "");
	}
	
	/**
	 * Adds a new shop to the database, if a shop with this uuid already exists do nothing, this does NOT insert the trade offers ascociated with the shop these need to be added using {@link #registerShopTrade}
	 *
	 * @param shop the shop to insert
	 */
	public void registerShop(AbstractShop shop) {
		scheduler.runAsync(_ -> {
			try(var ps = getConnection().prepareStatement("""
					INSERT INTO shop_metas
					(shop_uuid, owner_uuid,  shop_type, creation_time, display_type, shop_world, shop_x, shop_y, shop_z)
					VALUES (?,?,?,?,?,?,?,?,?)
					ON CONFLICT(shop_uuid) DO NOTHING;
					""")){
				ps.setString(1, shop.getId().toString());
				ps.setString(2, shop.getOwnerUUID().toString());
				ps.setString(3, shop.getType().toString().toUpperCase());
				ps.setLong(4, shop.getCreationDate());
				if(shop instanceof AbstractSignShop chestShop){
					ps.setString(5, chestShop.getDisplay().getType().toString().toUpperCase());
				} else {
					ps.setString(5, null);
				}
				Location location = shop.getLocation();
				ps.setString(6, location.getWorld().getName());
				ps.setDouble(7, location.getX());
				ps.setDouble(8, location.getY());
				ps.setDouble(9, location.getZ());
				ps.executeUpdate();
			} catch(SQLException e){
				logger().error("Error while inserting shop meta", e);
			}
		});
	}
	
	/**
	 * Registers is a shop trade offer
	 */
	public void registerShopTrade(TradeOffer offer) {
		scheduler.runAsync(_ -> {
			try(var ps = getConnection().prepareStatement("""
					INSERT INTO shop_trade_offers
					(shop_uuid,trade_uuid,item,secondary_item,price,amount,stock,last_known_stock_status,pending_payout_count,trade_type,creation_time)
					VALUES (?,?,?,?,?,?,?,?,?,?,?)
					ON CONFLICT(trade_uuid) DO NOTHING;
					""")){
				ps.setString(1, offer.getParent().getId().toString());
				ps.setString(2, offer.getId().toString());
				ps.setString(3, ItemStackJsonCodec.serialize(offer.getItem(), true));
				ps.setString(4, ItemStackJsonCodec.serialize(offer.getSecondaryItem(), true));
				ps.setDouble(5, offer.getPrice());
				ps.setInt(6, offer.getAmount());
				ps.setInt(7, offer.getStock());
				ps.setString(8, offer.getTradeState().toString().toUpperCase());
				ps.setInt(9, offer.getPendingPayoutCount());
				ps.setString(10, offer.getType().toString().toUpperCase());
				ps.setLong(11, offer.getCreationDate());
				ps.executeUpdate();
			} catch(SQLException e){
				logger().error("Error while inserting shop trade offer", e);
			}
		});
	}
	
	/**
	 * Method to import legacy shops, should not be used by any other caller outside of migration purposes
	 *
	 * @param shops the shops to add
	 * @param deletionTimes shops and their deletion time
	 */
	@Internal
	public void addLegacyShops(Map<UUID, AbstractSignShop> shops, Map<UUID, Long> deletionTimes) {
		if(shops == null || shops.isEmpty()){
			return;
		}
		try(var connection = getConnection(); var ps = connection.prepareStatement(LEGACY_SHOP_INSERT_SQL)){
			connection.setAutoCommit(false);
			
			try{
				for(AbstractSignShop shop : shops.values()){
					TradeOffer trade = shop.getTrade();
					if(trade == null){
						logger().error("Unable to load legacy shop " + shop + " no item trade available.");
						continue;
					}
					ItemStack mainStack = trade.getItem();
					if(mainStack == null){
						continue;
					}
					mainStack.setAmount(1);
					ItemStack barterStack = trade.getSecondaryItem();
					if(barterStack != null){
						barterStack = barterStack.clone();
						barterStack.setAmount(1);
					}
					Location signLocation = shop.getSignLocation();
					ps.setString(1, shop.getId().toString());
					ps.setString(2, shop.getOwnerUUID().toString());
					ps.setString(3, ItemStackJsonCodec.serialize(mainStack, true));
					ps.setDouble(4, trade.getPrice());
					ps.setInt(5, trade.getAmount());
					ps.setInt(6, trade.getStock());
					ps.setString(7, trade.getTradeState().toString().toUpperCase());
					ps.setString(8, shop.getType().toString().toUpperCase());
					BlockFace facing = shop.getFacing();
					if(facing == null){
						facing = BlockFace.EAST;
					}
					ps.setString(9, facing.toString().toUpperCase());
					ps.setString(10, shop.getDisplay().getType() != null ? shop.getDisplay().getType().toString() : DisplayType.NONE.toString());
					ps.setString(11, barterStack != null ? ItemStackJsonCodec.serialize(barterStack, true) : null);
					ps.setLong(12, shop.getCreationDate());
					ps.setLong(13, deletionTimes.getOrDefault(shop.getId(), 0L));
					ps.setString(14, mainStack.getType().toString());
					ps.setString(15, barterStack != null ? barterStack.getType().toString() : null);
					ps.setString(16, signLocation.getWorld().getName());
					ps.setInt(17, signLocation.getBlockX());
					ps.setInt(18, signLocation.getBlockY());
					ps.setInt(19, signLocation.getBlockZ());
					ps.addBatch();
				}
				
				ps.executeBatch();
				connection.commit();
				
			} catch(SQLException e){
				connection.rollback();
				throw e;
				
			} finally{
				connection.setAutoCommit(true);
			}
			
		} catch(SQLException e){
			logger().error("Error while creating shops", e);
		}
	}
	
	private void dropColumnIfExists(Connection connection, String table, String column) throws SQLException {
		boolean exists = false;
		
		try(var statement = connection.createStatement(); var result = statement.executeQuery("PRAGMA table_info(" + table + ")")){
			
			while(result.next()){
				if(column.equals(result.getString("name"))){
					exists = true;
					break;
				}
			}
		}
		
		if(exists){
			try(var statement = connection.createStatement()){
				statement.executeUpdate("ALTER TABLE " + table + " DROP COLUMN " + column);
			}
		}
	}
	
	private void addColumnIfMissing(Connection connection, String table, String column, String definition) throws SQLException {
		
		boolean exists = false;
		
		try(var statement = connection.createStatement(); var result = statement.executeQuery("PRAGMA table_info(" + table + ")")){
			
			while(result.next()){
				if(column.equals(result.getString("name"))){
					exists = true;
					break;
				}
			}
		}
		
		if(!exists){
			try(var statement = connection.createStatement()){
				statement.executeUpdate("ALTER TABLE " + table + " ADD COLUMN " + column + " " + definition);
			}
		}
	}
	
	/**
	 * All shops known to the shops plugin
	 *
	 * @param includeDeleted if already deleted shops should be included
	 */
	public CompletableFuture<List<AbstractShop>> getShops(boolean includeDeleted) {
		CompletableFuture<List<AbstractShop>> future = new CompletableFuture<>();
		scheduler.runAsync(t -> {
			List<AbstractShop> shops = new ArrayList<>();
			try(var ps = getConnection().prepareStatement("""
					SELECT shop_uuid, owner_uuid, shop_type, creation_time, destroy_time, display_type, shop_world, shop_x, shop_y, shop_z
					  FROM shop_metas
					 WHERE destroy_time = 0 OR 1 = ?
					 ORDER BY creation_time DESC
					""")){
				ps.setInt(1, includeDeleted ? 1 : 0);
				var resultSet = ps.executeQuery();
				while(resultSet.next()){
					shops.add(buildShop(resultSet, includeDeleted));
				}
			} catch(SQLException e){
				logger().error("Error while creating shop chest", e);
			}
			future.complete(shops);
		});
		
		return future;
	}
	
	/**
	 * Caches the shops current stock state and stock amount, used when shutting down the plugin to have a somwhat up to date initial value for shop stock before the chunk is loaded
	 */
	public void cacheStockValues(Collection<AbstractShop> shops) {
		if(shops == null || shops.isEmpty()){
			return;
		}
		try(Connection connection = getConnection(); PreparedStatement ps = connection.prepareStatement("""
				UPDATE shop_trade_offers
				   SET  stock= ?, last_known_stock_status = ?, pending_payout_count = ?
				 WHERE trade_uuid = ?
				""")){
			connection.setAutoCommit(false);
			try{
				for(AbstractShop shop : shops){
					if(shop == null || !shop.isInitialized()){
						continue;
					}
					
					if(shop instanceof SingleTradeShop singleTradeShop){
						TradeOffer trade = singleTradeShop.getTrade();
						ps.setInt(1, trade.getStock());
						ps.setString(2, trade.getTradeState().toString());
						ps.setString(3, trade.getId().toString());
						ps.addBatch();
						continue;
					}
					
					if(shop instanceof MultiTradeShop multiTradeShop){
						for(var trade : multiTradeShop.getTrades().values()){
							ps.setInt(1, trade.getStock());
							ps.setString(2, trade.getTradeState().toString());
							ps.setString(3, trade.getId().toString());
							ps.addBatch();
						}
					}
				}
				ps.executeBatch();
				connection.commit();
			} catch(SQLException e){
				connection.rollback();
				throw e;
			} finally{
				connection.setAutoCommit(true);
			}
		} catch(SQLException e){
			logger().error("Error while caching shop stock values", e);
		}
	}
	
	private Set<UUID> getBannedPlayersForShop(UUID shopId) {
		try(var statement = getConnection().prepareStatement("SELECT player_uuid FROM shop_bans WHERE shop_uuid = ?")){
			Set<UUID> bannedPlayers = new HashSet<>();
			statement.setString(1, String.valueOf(shopId));
			ResultSet resultSet = statement.executeQuery();
			while(resultSet.next()){
				bannedPlayers.add(UUID.fromString(resultSet.getString(1)));
			}
			return bannedPlayers;
		} catch(Exception e){
			logger.severe("Unable to load player shop bans " + e.getMessage());
			return Set.of();
		}
	}
	
	private Set<UUID> getTrustedPlayersForShop(UUID shopId) {
		try(var statement = getConnection().prepareStatement("SELECT player_uuid FROM shop_trusts WHERE shop_uuid = ?")){
			Set<UUID> trustedPlayers = new HashSet<>();
			statement.setString(1, String.valueOf(shopId));
			ResultSet resultSet = statement.executeQuery();
			while(resultSet.next()){
				trustedPlayers.add(UUID.fromString(resultSet.getString(1)));
			}
			return trustedPlayers;
		} catch(Exception e){
			logger.severe("Unable to load player shop bans " + e.getMessage());
			return Set.of();
		}
	}
	
	private List<TradeData> getTradeOffersForShop(UUID shopId, boolean includeDeleted) {
		try(var statement = getConnection().prepareStatement("""
				SELECT trade_uuid, item, price, amount, stock, last_known_stock_status, pending_payout_count, trade_type, secondary_item, creation_time, destroy_time
				  FROM shop_trade_offers
				 WHERE shop_uuid = ?
				   AND destroy_time = 0 OR 1 = ?
				""")){
			List<TradeData> tradeOffers = new ArrayList<>();
			statement.setString(1, String.valueOf(shopId));
			statement.setInt(2, includeDeleted ? 1 : 0);
			ResultSet rs = statement.executeQuery();
			while(rs.next()){
				var uuid = UUID.fromString(rs.getString("trade_uuid"));
				var item = ItemStackJsonCodec.deserialize(rs.getString("item"));
				var itemSecondary = ItemStackJsonCodec.deserialize(rs.getString("secondary_item"));
				var price = rs.getDouble("price");
				var amount = rs.getInt("amount");
				var stock = rs.getInt("stock");
				var last_known_stock_status = rs.getInt("last_known_stock_status");
				var pendingPayoutCount = rs.getInt("pending_payout_count");
				var tradeType = TradeType.from(rs.getString("trade_type"));
				var creationTime = rs.getLong("creation_time");
				tradeOffers.add(new TradeData(uuid,
						tradeType,
						creationTime,
						amount,
						stock,
						price,
						pendingPayoutCount,
						last_known_stock_status,
						item,
						itemSecondary));
			}
			return tradeOffers;
		} catch(Exception e){
			logger.severe("Unable to load player shop bans " + e.getMessage());
			return new ArrayList<>();
		}
	}
	
	private AbstractShop buildShop(ResultSet set, boolean includeDeleted) throws SQLException {
		UUID id = UUID.fromString(set.getString("shop_uuid"));
		UUID ownerId = UUID.fromString(set.getString("owner_uuid"));
		ShopType shopType = ShopType.from(set.getString("shop_type"));
		if(shopType == null){
			throw new IllegalArgumentException("Shop Type is invalid provided: " + set.getString("shop_type"));
		}
		
		List<TradeData> tradeOffersForShop = getTradeOffersForShop(id, includeDeleted);
		
		Location shopLocation = new Location(Bukkit.getWorld(set.getString("shop_world")),
				set.getDouble("shop_x"),
				set.getDouble("shop_y"),
				set.getDouble("shop_z"));
		long creationTime = set.getLong("creation_time");
		boolean isAdmin = AdminOfflinePlayer.adminUUID.equals(ownerId);
		var displayType = DisplayType.fromValue(set.getString("display_type"));
		// This inits a new shop but won't have a chestLocation until load().
		AbstractShop shop = switch(shopType) {
			case SIGN -> {
				TradeData first = tradeOffersForShop.getFirst();
				AbstractSignShop signShop = AbstractShop.createSignShop(id, ownerId, creationTime, isAdmin, first.type, shopLocation, displayType);
				signShop.setInitialTrade(first.id, first.type, first.creationDate, first.amount, first.price, first.item, first.secondaryItem);
				yield signShop;
			}
			case VILLAGER -> null;
		};
		
		try(var ps = getConnection().prepareStatement("""
				SELECT shop_uuid, setting_key, value FROm shop_settings
				WHERE shop_uuid = ?
				""")){
			ps.setString(1, id.toString());
			ResultSet resultSet = ps.executeQuery();
			while(resultSet.next()){
				String settingKey = resultSet.getString("setting_key");
				Setting<?> setting = ALL_SETTINGS.get(settingKey);
				if(settingKey == null){
					logger.warning("Shop setting with key: " + settingKey + " not valid!");
					continue;
				}
				shop.initializeSetting(setting, setting.parse(resultSet.getString("value")));
			}
		}
		shop.initializePlayerBans(getBannedPlayersForShop(id));
		shop.initializePlayerTrusts(getTrustedPlayersForShop(id));
		return shop;
	}
	
	/**
	 * Adds a player to the player name cache
	 *
	 * @param uuid the uuid of the player
	 * @param name the name of the player
	 */
	public void addPlayer(UUID uuid, String name) {
		scheduler.runAsync(_ -> {
			try(var ps = getConnection().prepareStatement("""
					INSERT INTO players (uuid, name)
					VALUES (?, ?)
					ON CONFLICT(uuid) DO UPDATE SET name = excluded.name;
					""")){
				
				ps.setString(1, uuid.toString());
				ps.setString(2, name);
				ps.execute();
				
			} catch(SQLException e){
				logger().error("Error while adding user to db", e);
			}
		});
	}
	
	/**
	 * Data migration helper method to add players to the known names
	 *
	 * @param players
	 */
	public void addLegacyPlayers(Map<UUID, String> players) {
		if(players == null || players.isEmpty()){
			return;
		}
		
		Connection connection = getConnection();
		
		try{
			connection.setAutoCommit(false);
			
			try(var ps = connection.prepareStatement("""
					INSERT INTO players (uuid, name)
					VALUES (?, ?)
					ON CONFLICT(uuid) DO NOTHING
					""")){
				
				for(var player : players.entrySet()){
					ps.setString(1, player.getKey().toString());
					ps.setString(2, player.getValue());
					
					ps.addBatch();
				}
				
				ps.executeBatch();
			}
			
			connection.commit();
			
		} catch(SQLException e){
			try{
				connection.rollback();
			} catch(SQLException rollbackException){
				logger().error("Error while rolling back legacy players", rollbackException);
			}
			
			logger().error("Error while adding legacy players to db", e);
			
		} finally{
			try{
				connection.setAutoCommit(true);
			} catch(SQLException e){
				logger().error("Error while restoring database auto-commit", e);
			}
		}
	}
	
	/**
	 * @return all cached player names
	 */
	public Map<UUID, String> loadPlayerNames() {
		Map<UUID, String> names = new HashMap<>();
		try(var ps = getConnection().prepareStatement("SELECT uuid,name FROM  players")){
			var result = ps.executeQuery();
			while(result.next()){
				try{
					UUID uuid = UUID.fromString(result.getString(1));
					String name = result.getString(2);
					if(name == null || name.isEmpty()){
						//noinspection LogStatementNotGuardedByLogCondition
						logger().error("No name is present in database for %s skipping...".formatted(uuid));
						continue;
					}
					names.put(uuid, name);
				} catch(IllegalArgumentException e){
					logger().error("Error while reading uuid for user from database ", e);
				} catch(Exception e){
					logger().error("Error while reading user from database ", e);
				}
			}
			
		} catch(SQLException e){
			logger().error("Error while reading players from db", e);
		}
		return names;
	}
	
	/**
	 * Marks a shop as being destroyed in the database
	 */
	public void removeShop(AbstractShop shop) {
		scheduler.runAsync(_ -> {
			try(var ps = getConnection().prepareStatement("""
					UPDATE shop_metas
					SET destroy_time = ?
					WHERE shop_uuid = ?
					""")){
				
				ps.setLong(1, System.currentTimeMillis());
				ps.setString(2, shop.getId().toString());
				ps.execute();
				
			} catch(SQLException e){
				logger().error("Error while deactivating shop", e);
			}
			
			try(var ps = getConnection().prepareStatement("""
					 UPDATE shop_trade_offers
					    SET destroy_time = ?
					  WHERE shop_uuid = ?
					""")){
				ps.setLong(1, System.currentTimeMillis());
				ps.setString(2, shop.getId().toString());
				ps.execute();
			} catch(SQLException e){
				logger().error("Error while deactivating shop", e);
			}
		});
	}
	
	/**
	 * Logs a transaction to the database and records the purchase to the player profile if they are online
	 *
	 * @param tradeId the id of the shop
	 * @param timestamp when the transaction happened
	 * @param purchaserId the id of the purchaser
	 * @param gambleReward the reward given out from gambling
	 * @param multiplier how often the transaction happened
	 */
	public void logTransaction(UUID tradeId, long timestamp, UUID purchaserId, @Nullable ItemStack gambleReward, int multiplier) {
		scheduler.runAsync(_ -> {
			try(var preparedStatement = getConnection().prepareStatement("""
					INSERT INTO transactions(trade_uuid, timestamp, purchaser_uuid,gamble_reward, transaction_count) VALUES (?,?,?,?,?)
					""")){//SQLITE auto increments primary keys, message here is false!
				preparedStatement.setString(1, tradeId.toString());
				preparedStatement.setLong(2, timestamp);
				preparedStatement.setString(3, purchaserId.toString());
				preparedStatement.setString(4, ItemStackJsonCodec.serialize(gambleReward, false));
				preparedStatement.setInt(5, multiplier);
				preparedStatement.execute();
			} catch(SQLException e){
				logger().error("Error while adding transaction to shop", e);
			}
		});
	}
	
	/**
	 * Logs a change in currency
	 *
	 * @param type the type of the currency
	 * @param currency if its an itemstack the stack
	 */
	public void logCurrencyChange(CurrencyType type, @Nullable ItemStack currency) {
		scheduler.runAsync(_ -> {
			try(var preparedStatement = getConnection().prepareStatement("""
					INSERT INTO currency_history(timestamp, currency_type, item) VALUES (?,?,?)
					""")){//SQLITE auto increments primary keys, message here is false!
				preparedStatement.setLong(1, System.currentTimeMillis());
				preparedStatement.setString(2, type.toString());
				preparedStatement.setString(3, currency != null ? ItemStackJsonCodec.serialize(currency, true) : null);
				preparedStatement.execute();
			} catch(SQLException e){
				logger().error("Error while adding transaction to shop", e);
			}
		});
	}
	
	/**
	 * Compares the given parameters with the last known currency state and updates the database if it differs
	 */
	public void updateCurrencyIfChanged(CurrencyType currencyType, @Nullable ItemStack currencyItem) {
		scheduler.runAsync(_ -> {
			try(var preparedStatement = getConnection().prepareStatement("""
					SELECT item, currency_type
					FROM currency_history
					ORDER BY timestamp DESC
					LIMIT 1
					""")){
				try(var resultSet = preparedStatement.executeQuery()){
					if(!resultSet.next()){
						// No previous state exists, so record the current state.
						if(currencyType == CurrencyType.ITEM){
							logCurrencyChange(currencyType, currencyItem);
						} else {
							logCurrencyChange(currencyType, null);
						}
						return;
					}
					
					String previousItem = resultSet.getString("item");
					String currentItem = currencyItem != null ? ItemStackJsonCodec.serialize(currencyItem, true) : null;
					CurrencyType type = CurrencyType.fromValue(resultSet.getString("currency_type"));
					
					if(currencyType == type){
						if(Objects.equals(previousItem, currentItem)){
							return;
						}
					}
					
					if(currencyType == CurrencyType.ITEM){
						logCurrencyChange(currencyType, currencyItem);
					} else {
						logCurrencyChange(currencyType, null);
					}
				}
				
			} catch(SQLException e){
				logger().error("Error while checking currency state for {}", currencyType, e);
			}
		});
	}
	
	/**
	 * Logs a shop action
	 *
	 * @param player the player doing the action
	 * @param shopUuid the shop id
	 * @param actionType the action
	 */
	public void logAction(OfflinePlayer player, UUID shopUuid, ShopActionType actionType) {
		scheduler.runAsync(_ -> {
			// Connect to datasource & create statement in "try" to handle automatically closing the connection!
			try(Connection conn = dataSource.getConnection(); PreparedStatement stmt = conn.prepareStatement(
					"INSERT INTO shop_actions(timestamp, player_uuid, shop_uuid, player_action) VALUES(?,  ?, ?, ?);")){
				stmt.setLong(1, System.currentTimeMillis());
				stmt.setString(2, player.getUniqueId().toString());
				stmt.setString(3, shopUuid.toString());
				stmt.setString(4, actionType.toString());
				stmt.execute();
			} catch(SQLException e){
				plugin.logger().log(Level.WARNING, "SQL error occurred while trying to log player action.");
				e.printStackTrace();
			}
		});
	}
	
	public void logAction(OfflinePlayer player, AbstractShop shop, ShopActionType actionType) {
		if(actionType == ShopActionType.INIT){
			logger().debug(player.getName() +
						   " created a " +
						   shop.getType().name().toUpperCase() +
						   " shop at (" +
						   "x: " +
						   shop.getLocation().getBlockX() +
						   " y: " +
						   shop.getLocation().getBlockY() +
						   " z: " +
						   shop.getLocation().getBlockZ() +
						   ")");
		}
		if(actionType == ShopActionType.DESTROY){
			logger().debug(player.getName() +
						   " destroyed a " +
						   shop.getType().name().toUpperCase() +
						   " shop at (" +
						   "x: " +
						   shop.getLocation().getBlockX() +
						   " y: " +
						   shop.getLocation().getBlockY() +
						   " z: " +
						   shop.getLocation().getBlockZ() +
						   ")");
		}
		logAction(player, shop.getId(), actionType);
	}
	
	public CompletableFuture<Integer> transferAllShops(UUID fromPlayer, UUID toPlayer, TransferBehaviour behaviour) {
		CompletableFuture<Integer> future = new CompletableFuture<>();
		scheduler.runAsync(_ -> {
			try(var connection = getConnection()){
				connection.setAutoCommit(false);
				if(behaviour == TransferBehaviour.REPLACE){
					try(var statement = connection.prepareStatement("UPDATE shop_metas SET destroy_time = ? WHERE owner_uuid = ?")){
						statement.setLong(1, System.currentTimeMillis());
						statement.setString(2, toPlayer.toString());
						statement.executeUpdate();
					}
				}
				
				int transferred;
				try(var statement = connection.prepareStatement("UPDATE shop_metas SET owner_uuid = ? WHERE owner_uuid = ?")){
					statement.setString(1, toPlayer.toString());
					statement.setString(2, fromPlayer.toString());
					transferred = statement.executeUpdate();
				}
				
				connection.commit();
				future.complete(transferred);
			} catch(Exception e){
				logger().error("Error while transferring shops", e);
				future.complete(-1);
			}
		});
		return future;
	}
	
	public CompletableFuture<Integer> deleteAllShopsForOwner(UUID ownerUuid) {
		CompletableFuture<Integer> future = new CompletableFuture<>();
		scheduler.runAsync(_ -> {
			try(var statement = getConnection().prepareStatement("UPDATE shop_metas SET shop_metas.destroy_time = ? WHERE owner_uuid = ?")){
				statement.setLong(1, System.currentTimeMillis());
				statement.setString(2, ownerUuid.toString());
				future.complete(statement.executeUpdate());
			} catch(Exception e){
				logger().error("Error while updating shopOwner", e);
				future.complete(-1);
			}
			
		});
		return future;
	}
	
	public void changeShopOwner(UUID shopUuid, UUID playerUuid) {
		try(var statement = getConnection().prepareStatement("UPDATE shop_metas SET owner_uuid = ? WHERE shop_uuid = ?")){
			statement.setString(1, playerUuid.toString());
			statement.setString(2, shopUuid.toString());
			statement.executeUpdate();
		} catch(Exception e){
			logger().error("Error while updating shopOwner", e);
		}
	}
	
	/**
	 * update all shops
	 */
	public void updateShops(Collection<? extends AbstractSignShop> shops) {
		if(shops == null || shops.isEmpty() || plugin.isImmediateShutdown()){
			return;
		}
		
		try(Connection connection = getConnection(); PreparedStatement ps = connection.prepareStatement(SHOP_UPDATE_SQL)){
			
			connection.setAutoCommit(false);
			
			try{
				List<AbstractSignShop> updatedShops = new ArrayList<>();
				
				for(AbstractSignShop shop : shops){
					if(plugin.isImmediateShutdown()){
						connection.rollback();
						return;
					}
					
					if(shop == null || !shop.isInitialized()){
						continue;
					}
					
					updateShopValues(shop, ps);
					ps.addBatch();
					updatedShops.add(shop);
				}
				
				if(updatedShops.isEmpty()){
					connection.rollback();
					return;
				}
				
				ps.executeBatch();
				connection.commit();
				
				for(AbstractSignShop shop : updatedShops){
					shop.setNeedsSave(false);
				}
				
			} catch(SQLException e){
				connection.rollback();
				throw e;
			} finally{
				connection.setAutoCommit(true);
			}
			
		} catch(SQLException e){
			logger().error("Error while batch updating shops", e);
		}
	}
	
	private void updateShopValues(AbstractShop shop, PreparedStatement ps) throws SQLException {
		ItemStack mainStack = shop.getItemStack();
		if(mainStack != null){
			mainStack.setAmount(1);
		}
		
		ItemStack barterStack = shop.getSecondaryItemStack();
		if(barterStack != null){
			barterStack = barterStack.clone();
			barterStack.setAmount(1);
		}
		
		Location signLocation = shop.getSignLocation();
		
		ps.setString(1, shop.getOwnerUUID().toString());
		ps.setString(2, ItemStackJsonCodec.serialize(mainStack, true));
		ps.setDouble(3, shop.getPrice());
		ps.setInt(4, shop.getAmount());
		ps.setInt(5, shop.getStock());
		ps.setString(6, shop.getType().toString().toUpperCase());
		ps.setString(7, shop.getFacing().toString().toUpperCase());
		ps.setString(8, shop.getDisplay().getType() != null ? shop.getDisplay().getType().toString().toUpperCase() : DisplayType.NONE.toString());
		ps.setInt(9, shop.isFakeSign() ? 1 : 0);
		ps.setString(10, barterStack != null ? ItemStackJsonCodec.serialize(barterStack, true) : null);
		ps.setString(11, mainStack != null ? mainStack.getType().toString().toUpperCase() : null);
		ps.setString(12, barterStack != null ? barterStack.getType().toString().toUpperCase() : null);
		ps.setString(13, signLocation.getWorld().getName());
		ps.setInt(14, signLocation.getBlockX());
		ps.setInt(15, signLocation.getBlockY());
		ps.setInt(16, signLocation.getBlockZ());
		ps.setString(17, shop.getId().toString());
	}
	
	/**
	 * Loads player specific shop data
	 */
	public CompletableFuture<Void> loadShopPurchaseStats(UUID playerUuid,
														 Map<UUID, Integer> totalPurchasesPerTrade,
														 Map<UUID, Long> lastPurchaseTimePerTrade) {
		return CompletableFuture.runAsync(() -> {
			try(var ps = getConnection().prepareStatement(PURCHASE_STATS_SQL)){
				ps.setString(1, playerUuid.toString());
				
				try(var resultSet = ps.executeQuery()){
					while(resultSet.next()){
						UUID shopUuid = UUID.fromString(resultSet.getString("shop_uuid"));
						
						totalPurchasesPerTrade.put(shopUuid, resultSet.getInt("total_purchases"));
						
						lastPurchaseTimePerTrade.put(shopUuid, resultSet.getLong("last_purchase"));
					}
				}
			} catch(SQLException e){
				logger().error("Error while loading player shop purchase statistics", e);
			}
		});
	}
	
	public <T> void addSetting(AbstractShop abstractShop, Setting<T> setting, T value) {
		scheduler.runAsync(_ -> {
			try(var ps = getConnection().prepareStatement(INSERT_SHOP_SETTING_SQL)){
				ps.setString(1, abstractShop.getId().toString());
				ps.setString(2, setting.getKey());
				ps.setString(3, value == null ? null : value.toString());
				ps.execute();
			} catch(SQLException e){
				logger().error("Error while saving shop settings", e);
				
			}
		});
	}
	
	/**
	 * Performance Statistics about a shops transactions.
	 *
	 * @param shop the shop to query
	 */
	public CompletableFuture<TransactionStats> getTransactionStats(SingleTradeShop shop) {
		CompletableFuture<TransactionStats> stats = new CompletableFuture<>();
		scheduler.runAsync(_ -> {
			try(var ps = getConnection().prepareStatement(TRANSACTION_STATS_SQL)){
				long now = System.currentTimeMillis();
				
				ps.setLong(1, now - TimeUnit.DAYS.toMillis(1));
				ps.setLong(2, now - TimeUnit.DAYS.toMillis(7));
				ps.setLong(3, now - TimeUnit.DAYS.toMillis(30));
				ps.setString(4, shop.getTrade().getId().toString());
				
				try(var rs = ps.executeQuery()){
					if(rs.next()){
						stats.complete(new TransactionStats(rs.getLong("day1"), rs.getLong("day7"), rs.getLong("day30"), rs.getLong("all_time")));
					}
					stats.complete(new TransactionStats(0, 0, 0, 0));
				}
			} catch(SQLException e){
				logger().error("Error while fetching transactions for shop", e);
				stats.complete(new TransactionStats(0, 0, 0, 0));
			}
		});
		return stats;
	}
	
	/**
	 * Returns aggregated transaction statistics per unique shop ID
	 * for all transactions newer than the given timestamp.
	 *
	 * @return statistics grouped by shop UUID
	 */
	public CompletableFuture<Map<UUID, Long>> getTransactionStatsSinceLastJoin(UUID ownerId) {
		
		CompletableFuture<Map<UUID, Long>> future = new CompletableFuture<>();
		
		scheduler.runAsync(_ -> {
			Map<UUID, Long> stats = new HashMap<>();
			long lastSeen = 0;
			
			try(var ps = getConnection().prepareStatement("""
					SELECT last_online
					FROM players t
					WHERE t.uuid = ?
					""")){
				ps.setString(1, ownerId.toString());
				ResultSet rs = ps.executeQuery();
				lastSeen = rs.getLong("last_online");
			} catch(Exception e){
				lastSeen = 0;
			}
			
			if(lastSeen == 0){
				return;
			}
			
			try(var ps = getConnection().prepareStatement(TRANSACTION_STATS_SINCE_SQL)){
				
				ps.setString(1, ownerId.toString());
				ps.setLong(2, lastSeen);
				
				try(var rs = ps.executeQuery()){
					while(rs.next()){
						UUID shopId = UUID.fromString(rs.getString("shop_uuid"));
						
						stats.put(shopId, rs.getLong("total_transactions"));
					}
				}
				
				future.complete(stats);
				
			} catch(SQLException e){
				logger().error("Error while fetching transaction statistics", e);
				
				future.completeExceptionally(e);
			}
		});
		
		return future;
	}
	
	/**
	 * Requests a history lookup with the given parameters
	 */
	public CompletableFuture<PageResult<ShopHistoryData>> getHistory(UUID userId,
																	 UUID transactorId,
																	 UUID ownerId,
																	 Location location,
																	 Integer radius,
																	 ShopHistoryAction action,
																	 Long after,
																	 Long before,
																	 long requestTime,
																	 int pageSize,
																	 int page) {
		var future = new CompletableFuture<PageResult<ShopHistoryData>>();
		//todo find out why create destroy and init aren't showing up properly, make clicking on the entry teleport you there directly
		scheduler.runAsync(task -> {
			List<ShopHistoryData> results = new ArrayList<>();
			
			if(page < 0){
				future.completeExceptionally(new IllegalArgumentException("Page cannot be negative"));
				return;
			}
			
			int offset;
			
			try{
				offset = Math.multiplyExact(page, pageSize);
			} catch(ArithmeticException e){
				future.completeExceptionally(e);
				return;
			}
			
			boolean useRadius = radius != null && location != null && location.getWorld() != null;
			
			String world = useRadius ? location.getWorld().getName() : null;
			
			double x = useRadius ? location.getX() : 0;
			double z = useRadius ? location.getZ() : 0;
			
			String userUuid = userId != null ? userId.toString() : null;
			
			String ownerUuid = ownerId != null ? ownerId.toString() : null;
			
			String transactorUuid = transactorId != null ? transactorId.toString() : null;
			
			String actionName = action != null ? action.name() : null;
			
			StringBuilder where = new StringBuilder();
			List<Object> parameters = new ArrayList<>();
			where.append("timestamp <= ?");
			parameters.add(requestTime);
			
			if(after != null){
				where.append(" AND timestamp >= ?");
				parameters.add(after);
			}
			
			if(before != null){
				where.append(" AND timestamp <= ?");
				parameters.add(before);
			}
			
			/*
			 * Matches:
			 * - transaction purchaser
			 * - action performer
			 * - shop owner
			 */
			if(userUuid != null){
				where.append("""
						AND (
						    player_uuid = ?
						    OR owner_uuid = ?
						)
						""");
				
				parameters.add(userUuid);
				parameters.add(userUuid);
			}
			
			if(ownerUuid != null){
				where.append(" AND owner_uuid = ?");
				parameters.add(ownerUuid);
			}
			
			if(transactorUuid != null){
				where.append(" AND transactor_uuid = ?");
				parameters.add(transactorUuid);
			}
			
			if(useRadius){
				where.append("""
						AND world_name = ?
						AND (
						    (x - ?) * (x - ?)
						    + (z - ?) * (z - ?)
						) <= (? * ?)
						""");
				
				parameters.add(world);
				parameters.add(x);
				parameters.add(x);
				parameters.add(z);
				parameters.add(z);
				parameters.add(radius);
				parameters.add(radius);
			}
			
			if(actionName != null){
				where.append(" AND action = ?");
				parameters.add(actionName);
			}
			
			String sql = """
								 SELECT
								     source_type,
								     timestamp,
								     action,
								     player_uuid,
								     player_name,
								     shop_uuid,
								     owner_uuid,
								     owner_name,
								     item,
								     secondary_item,
								     price,
								     amount,
								     transaction_count,
								     gamble_reward,
								     world_name,
								     x,
								     y,
								     z
								 FROM shop_history
								 WHERE
								 """ + where + """
								 ORDER BY timestamp DESC, source_type ASC
								 LIMIT ? OFFSET ?
								 """;
			
			try(Connection connection = getConnection(); PreparedStatement ps = connection.prepareStatement(sql)){
				int i = 1;
				
				for(Object parameter : parameters){
					ps.setObject(i++, parameter);
				}
				
				ps.setInt(i++, pageSize + 1);
				ps.setInt(i, offset);
				try(ResultSet rs = ps.executeQuery()){
					while(rs.next()){
						
						String playerUuidString = rs.getString("player_uuid");
						
						String shopUuidString = rs.getString("shop_uuid");
						
						String ownerUuidString = rs.getString("owner_uuid");
						
						UUID playerUuid = UUID.fromString(playerUuidString);
						
						UUID shopUuid = UUID.fromString(shopUuidString);
						
						UUID resultOwnerUuid = ownerUuidString != null ? UUID.fromString(ownerUuidString) : null;
						
						ShopHistoryAction historyAction = parseAction(rs.getString("action"));
						
						results.add(new ShopHistoryData(historyAction, rs.getLong("timestamp"),
								
								playerUuid, rs.getString("player_name"),
								
								shopUuid,
								
								resultOwnerUuid, rs.getString("owner_name"),
								
								ItemStackJsonCodec.deserialize(rs.getString("item")),
								
								rs.getString("secondary_item") != null ? ItemStackJsonCodec.deserialize(rs.getString("secondary_item")) : null,
								
								rs.getDouble("price"), rs.getInt("amount"), rs.getInt("transaction_count"),
								
								rs.getString("gamble_reward") != null ? ItemStackJsonCodec.deserialize(rs.getString("gamble_reward")) : null,
								
								rs.getString("world_name"), rs.getInt("x"), rs.getInt("y"), rs.getInt("z")));
					}
				}
				
			} catch(SQLException e){
				logger().error("Error while fetching shop history", e);
				
				future.completeExceptionally(e);
				return;
			}
			
			boolean hasNext = results.size() > pageSize;
			
			if(hasNext){
				results.removeLast();
			}
			
			future.complete(new PageResult<>(results, hasNext));
		});
		
		return future;
	}
	
	private ShopHistoryAction parseAction(String value) {
		if(value == null){
			return null;
		}
		
		try{
			return ShopHistoryAction.valueOf(value.toUpperCase());
		} catch(IllegalArgumentException _){
			return null;
		}
	}
	
	public void setPlayerLastSeen(@NotNull UUID playerId, long lastSeen) {
		scheduler.runAsync(_ -> {
			try(var ps = getConnection().prepareStatement("""
					INSERT INTO players (uuid, last_online)
					VALUES (?, ?)
					ON CONFLICT(uuid) DO UPDATE SET last_online = excluded.last_online;
					""")){
				
				ps.setString(1, playerId.toString());
				ps.setLong(2, lastSeen);
				ps.execute();
			} catch(SQLException e){
				logger().error("Error while fetching transaction statistics", e);
			}
		});
	}
	
	public void addPlayerBan(UUID shop, UUID player) {
		scheduler.runAsync(t -> {
			try(var statement = getConnection().prepareStatement("INSERT OR IGNORE INTO shop_bans (shop_uuid, player_uuid) VALUES (?, ?)")){
				statement.setString(1, shop.toString());
				statement.setString(2, player.toString());
				statement.execute();
			} catch(Exception e){
				logger().error("Error while saving player ban %s for shop %s".formatted(player, shop), e);
			}
		});
	}
	
	public void removePlayerBan(UUID shop, UUID player) {
		scheduler.runAsync(t -> {
			try(var statement = getConnection().prepareStatement("DELETE FROM shop_bans WHERE shop_uuid = ? AND player_uuid = ?")){
				statement.setString(1, shop.toString());
				statement.setString(2, player.toString());
				statement.execute();
			} catch(Exception e){
				logger().error("Error while saving player remove ban %s for shop %s".formatted(player, shop), e);
			}
		});
	}
	
	public void addPlayerTrust(UUID shop, UUID player) {
		scheduler.runAsync(t -> {
			try(var statement = getConnection().prepareStatement("INSERT OR IGNORE INTO shop_trusts (shop_uuid, player_uuid) VALUES (?, ?)")){
				statement.setString(1, shop.toString());
				statement.setString(2, player.toString());
				statement.execute();
			} catch(Exception e){
				logger().error("Error while saving player add trust %s for shop %s".formatted(player, shop), e);
			}
		});
	}
	
	public void removePlayerTrust(UUID shop, UUID player) {
		scheduler.runAsync(t -> {
			
			try(var statement = getConnection().prepareStatement("DELETE FROM shop_trusts WHERE shop_uuid = ? AND player_uuid = ?")){
				statement.setString(1, shop.toString());
				statement.setString(2, player.toString());
				statement.execute();
			} catch(Exception e){
				logger().error("Error while saving player remove trust %s for shop %s".formatted(player, shop), e);
			}
		});
	}
	
	public record TransactionStats(long day1, long day7, long day30, long allTime){}
	
	public record ShopHistoryData(ShopHistoryAction action,
								  
								  long timestamp,
								  
								  UUID playerUuid, String playerName,
								  
								  UUID shopUuid,
								  
								  UUID ownerUuid, String ownerName,
								  
								  ItemStack item, ItemStack barterItem,
								  
								  double price, int amount, int transactionCount,
								  
								  ItemStack gambleReward,
								  
								  String worldName, int x, int y, int z){
		
		public String formattedTime(long requestTime) {
			long difference = requestTime - timestamp;
			
			return DurationBuilder.create(Duration.ofMillis(difference)).noDecimals().typesToShow(DateType.YEAR,
					DateType.MONTH,
					DateType.WEEK,
					DateType.DAY,
					DateType.HOUR,
					DateType.MINUTE,
					DateType.SECOND).toTimeString();
		}
	}
	
	public enum TransferBehaviour{
		/**
		 * Removes all existing shops and replaces them with the new ones
		 */
		REPLACE,
		/**
		 * Adds the newly transferred ones to the existing ones
		 */
		ADD,
	}
	
	public record TradeData(UUID id, TradeType type, long creationDate, int amount, int stock, double price, int pendingPayoutCount,
							int lastKnownStockState, ItemStack item, @Nullable ItemStack secondaryItem){
		
	}
}
