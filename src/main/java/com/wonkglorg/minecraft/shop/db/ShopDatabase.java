package com.wonkglorg.minecraft.shop.db;

import com.tcoded.folialib.impl.PlatformScheduler;
import com.wonkglorg.database.DatabaseType;
import com.wonkglorg.database.databases.SqliteDatabase;
import com.wonkglorg.database.datasources.FileDataSource;
import com.wonkglorg.minecraft.command.paged.PageResult;
import com.wonkglorg.minecraft.shop.AdminOfflinePlayer;
import com.wonkglorg.minecraft.shop.ShopPlugin;
import com.wonkglorg.minecraft.shop.command.subcommand.ShopLookupSubCommand.ShopHistoryAction;
import static com.wonkglorg.minecraft.shop.db.ShopDatabase.DatabaseResult.FAIL;
import static com.wonkglorg.minecraft.shop.db.ShopDatabase.DatabaseResult.SUCCESS;
import com.wonkglorg.minecraft.shop.shop.AbstractShop;
import com.wonkglorg.minecraft.shop.shop.AbstractShop.TradeOffer;
import com.wonkglorg.minecraft.shop.shop.ShopActionType;
import com.wonkglorg.minecraft.shop.shop.ShopType;
import com.wonkglorg.minecraft.shop.shop.SingleTradeShop;
import com.wonkglorg.minecraft.shop.shop.TradeState;
import com.wonkglorg.minecraft.shop.shop.TradeType;
import com.wonkglorg.minecraft.shop.shop.vendor.sign.AbstractSignShop;
import com.wonkglorg.minecraft.shop.shop.vendor.sign.display.DisplayType;
import com.wonkglorg.minecraft.shop.shop.vendor.sign.settings.Setting;
import static com.wonkglorg.minecraft.shop.shop.vendor.sign.settings.Settings.ALL_SETTINGS;
import com.wonkglorg.minecraft.shop.util.CurrencyType;
import com.wonkglorg.minecraft.shop.util.ShopLogger;
import com.wonkglorg.minecraft.util.date.DateType;
import com.wonkglorg.minecraft.util.date.DurationBuilder;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.OfflinePlayer;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.ApiStatus.Internal;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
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

/**
 * Access to the backing sqlite database storage for all shop related data. <br>
 * If a method returns a future the method is ran async internally,<br>if it returns a value directly the method runs on the same thread as the caller.
 */
public class ShopDatabase extends SqliteDatabase<FileDataSource>{
	private static final long VACUUM_MINIMUM_GAIN = 50L * 1024 * 1024;
	private static final double VACUUM_MINIMUM_PERCENTAGE = 10.0;
	
	private final ShopPlugin plugin;
	private final ShopLogger logger;
	private final PlatformScheduler scheduler;
	
	public ShopDatabase(ShopPlugin plugin) throws SQLException, IOException {
		super(new FileDataSource(DatabaseType.SQLITE, plugin.getDataPath().resolve("data", "shop.db")));
		this.plugin = plugin;
		this.scheduler = plugin.getFoliaLib().getScheduler();
		this.logger = ShopPlugin.logger();
		initDB();
		migrateLegacyDatabase();
		addPlayer(AdminOfflinePlayer.getAdminUUID(), "admin");
		if(plugin.getSettingsConfig().vacuumDatabase()){
			vacuumDatabase();
		} else {
			checkVacuumRecommendation();
		}
	}
	
	public void initDB() throws SQLException, IOException {
		loadSqlStatements(plugin.getResource("db-setup.sql"), "");
	}
	
	/**
	 * The result of a database action
	 */
	public enum DatabaseResult{
		/**
		 * If FAIL returned the runtime application should either roll back or attempt another try, as the data is not persist over restarts.
		 */
		FAIL,
		/**
		 * The database was able to write the data.
		 */
		SUCCESS
	}
	
	/**
	 * Adds a new shop to the database, if a shop with this uuid already exists do nothing, this includes inserting all trade offers attached to the shop, all trades on the given shop also need to be unique and newly registered, any detection of an already existing uuid results in failure to insert any data!
	 * <br>
	 * <br>
	 * RUNS ON THE SAME THREAD
	 *
	 * @param shop the shop to insert
	 * @return A future containing the state of the request
	 */
	public DatabaseResult registerShop(AbstractShop shop) {
		Connection connection = getConnection();
		
		try{
			connection.setAutoCommit(false);
			
			try{
				try(var ps = connection.prepareStatement("""
						INSERT INTO shop_metas
						(shop_uuid, owner_uuid, shop_type, creation_time, display_type,
						 shop_world, shop_x, shop_y, shop_z,secondary_shop_x,secondary_shop_y,secondary_shop_z)
						VALUES (?,?,?,?,?,?,?,?,?,?,?,?)
						""")){
					
					ps.setString(1, shop.getId().toString());
					ps.setString(2, shop.getOwnerUUID().toString());
					ps.setString(3, shop.getShopType().toString().toUpperCase());
					ps.setLong(4, shop.getCreationDate());
					
					if(shop instanceof AbstractSignShop signShop){
						ps.setString(5, signShop.getDisplay().getType().toString().toUpperCase());
					} else {
						ps.setString(5, null);
					}
					
					Location location = shop.getLocation();
					ps.setString(6, location.getWorld().getName());
					ps.setDouble(7, location.getX());
					ps.setDouble(8, location.getY());
					ps.setDouble(9, location.getZ());
					
					Location secondaryLocation = shop.getSecondaryLocation();
					if(secondaryLocation != null){
						ps.setDouble(10, secondaryLocation.getX());
						ps.setDouble(11, secondaryLocation.getY());
						ps.setDouble(12, secondaryLocation.getZ());
					} else {
						ps.setNull(10, java.sql.Types.REAL);
						ps.setNull(11, java.sql.Types.REAL);
						ps.setNull(12, java.sql.Types.REAL);
					}
					
					if(ps.executeUpdate() != 1){
						throw new SQLException("Failed to insert shop metadata: " + shop);
					}
				}
				
				for(TradeOffer trade : shop){
					try(var ps = connection.prepareStatement("""
							INSERT INTO shop_trade_offers
							(shop_uuid, trade_uuid, item, secondary_item, price, amount,
							 stock, last_known_stock_status, pending_payout_count,
							 trade_type, creation_time)
							VALUES (?,?,?,?,?,?,?,?,?,?,?)
							""")){
						
						ps.setString(1, trade.getShop().getId().toString());
						ps.setString(2, trade.getTradeId().toString());
						ps.setString(3, ItemStackJsonCodec.serialize(trade.getItem(), true));
						ps.setString(4, ItemStackJsonCodec.serialize(trade.getSecondaryItem(), true));
						ps.setDouble(5, trade.getPrice());
						ps.setInt(6, trade.getAmount());
						ps.setInt(7, trade.getStock());
						ps.setString(8, trade.getTradeState().toString().toUpperCase());
						ps.setInt(9, trade.getPendingPayoutCount());
						ps.setString(10, trade.getType().toString().toUpperCase());
						ps.setLong(11, trade.getCreationDate());
						
						if(ps.executeUpdate() != 1){
							throw new SQLException("Failed to insert shop trade: " + trade);
						}
					}
				}
				connection.commit();
				return SUCCESS;
			} catch(SQLException e){
				connection.rollback();
				throw e;
			} finally{
				connection.setAutoCommit(true);
			}
			
		} catch(SQLException e){
			logger.severe("Error while registering shop and trades: " + shop, e);
			return FAIL;
		}
	}
	
	/**
	 * Registers is a shop trade offer
	 * <br>
	 * <br>
	 * RUNS ON THE SAME THREAD
	 *
	 * @return A future containing the state of the request
	 */
	public ShopDatabase.DatabaseResult registerShopTrade(@NotNull TradeOffer offer) {
		try(var ps = getConnection().prepareStatement("""
				INSERT INTO shop_trade_offers
				(shop_uuid,trade_uuid,item,secondary_item,price,amount,stock,last_known_stock_status,pending_payout_count,trade_type,creation_time)
				VALUES (?,?,?,?,?,?,?,?,?,?,?)
				""")){
			ps.setString(1, offer.getShop().getId().toString());
			ps.setString(2, offer.getTradeId().toString());
			ps.setString(3, ItemStackJsonCodec.serialize(offer.getItem(), true));
			ps.setString(4, ItemStackJsonCodec.serialize(offer.getSecondaryItem(), true));
			ps.setDouble(5, offer.getPrice());
			ps.setInt(6, offer.getAmount());
			ps.setInt(7, offer.getStock());
			ps.setString(8, offer.getTradeState().toString().toUpperCase());
			ps.setInt(9, offer.getPendingPayoutCount());
			ps.setString(10, offer.getType().toString().toUpperCase());
			ps.setLong(11, offer.getCreationDate());
			int executed = ps.executeUpdate();
			if(executed == 1){
				logger.severe("No rows were affected when inserting shop trade! " + offer);
			}
			return executed == 1 ? SUCCESS : FAIL;
		} catch(SQLException e){
			logger.severe("Error while inserting shop trade offer", e);
			return FAIL;
		}
	}
	
	/**
	 * Marks a trade as removed making it no longer a valid trade to use on a shop
	 *
	 * @param tradeId the trade id
	 * @return A future containing the state of the request
	 */
	public DatabaseResult markTradeAsRemoved(@NotNull UUID tradeId) {
		try(var ps = getConnection().prepareStatement("""
					UPDATE shop_trade_offers
					   SET destroy_time = ?
					 WHERE trade_uuid = ?
				""")){
			ps.setLong(1, System.currentTimeMillis());
			ps.setString(2, tradeId.toString());
			int executed = ps.executeUpdate();
			if(executed == 1){
				logger.severe("Unable to mark trade as expired! " + tradeId);
			}
			return executed == 1 ? SUCCESS : FAIL;
		} catch(SQLException e){
			logger.severe("Error while in ting shop trade offer", e);
			return FAIL;
		}
	}
	
	/**
	 * Imports legacy shops from the very old configuration format.
	 *
	 * Each shop is converted into a SIGN shop with one trade offer.
	 * The old shop type becomes the new trade type.
	 *
	 * @param shops the shops to add
	 * @param deletionTimes shops and their deletion time
	 */
	@Internal
	public void addLegacyShops(Map<UUID, AbstractSignShop> shops, Map<UUID, Long> deletionTimes) {
		if(shops == null || shops.isEmpty()){
			return;
		}
		
		String insertShopSql = """
				INSERT INTO shop_metas (
				    shop_uuid,
				    owner_uuid,
				    shop_type,
				    creation_time,
				    destroy_time,
				    display_type,
				    shop_world,
				    shop_x,
				    shop_y,
				    shop_z
				)
				VALUES (?, ?, 'SIGN', ?, ?, ?, ?, ?, ?, ?)
				ON CONFLICT(shop_uuid) DO NOTHING
				""";
		
		String insertTradeSql = """
				INSERT INTO shop_trade_offers (
				    shop_uuid,
				    trade_uuid,
				    item,
				    secondary_item,
				    price,
				    amount,
				    stock,
				    last_known_stock_status,
				    pending_payout_count,
				    trade_type,
				    creation_time,
				    destroy_time
				)
				VALUES (?, ?, ?, ?, ?, ?, ?, ?, 0, ?, ?, ?)
				ON CONFLICT DO NOTHING
				""";
		
		Map<UUID, Long> safeDeletionTimes = deletionTimes != null ? deletionTimes : Map.of();
		
		try(Connection connection = getConnection();
			PreparedStatement shopStatement = connection.prepareStatement(insertShopSql);
			PreparedStatement tradeStatement = connection.prepareStatement(insertTradeSql)){
			
			boolean previousAutoCommit = connection.getAutoCommit();
			connection.setAutoCommit(false);
			
			try{
				for(AbstractSignShop shop : shops.values()){
					if(shop == null){
						continue;
					}
					
					TradeOffer trade = shop.getTrade();
					
					if(trade == null){
						logger.severe("Unable to load legacy shop " + shop + ": no item trade available.");
						continue;
					}
					
					ItemStack mainStack = trade.getItem();
					
					if(mainStack == null){
						logger.severe("Unable to load legacy shop " + shop + ": no main trade item available.");
						continue;
					}
					
					// Clone the stacks so importing does not mutate the
					// original shop configuration objects.
					mainStack = mainStack.clone();
					mainStack.setAmount(1);
					
					ItemStack barterStack = trade.getSecondaryItem();
					
					if(barterStack != null){
						barterStack = barterStack.clone();
						barterStack.setAmount(1);
					}
					
					UUID shopId = shop.getId();
					String shopUuid = shopId.toString();
					
					long creationTime = shop.getCreationDate();
					long destroyTime = safeDeletionTimes.getOrDefault(shopId, 0L);
					
					Location signLocation = shop.getSignLocation();
					
					if(signLocation == null || signLocation.getWorld() == null){
						logger.severe("Unable to import legacy shop " + shop + ": invalid sign location.");
						continue;
					}
					
					/*
					 * Insert shop metadata.
					 */
					shopStatement.setString(1, shopUuid);
					shopStatement.setString(2, shop.getOwnerUUID().toString());
					shopStatement.setLong(3, creationTime);
					shopStatement.setLong(4, destroyTime);
					
					DisplayType displayType = shop.getDisplay().getType();
					
					shopStatement.setString(5, displayType != null ? displayType.toString().toUpperCase() : DisplayType.NONE.toString());
					
					shopStatement.setString(6, signLocation.getWorld().getName());
					shopStatement.setDouble(7, signLocation.getX());
					shopStatement.setDouble(8, signLocation.getY());
					shopStatement.setDouble(9, signLocation.getZ());
					
					shopStatement.addBatch();
					
					/*
					 * Insert the shop's single legacy trade offer.
					 *
					 * The old shop UUID is reused as the trade UUID.
					 */
					tradeStatement.setString(1, shopUuid);
					tradeStatement.setString(2, shopUuid);
					
					tradeStatement.setString(3, ItemStackJsonCodec.serialize(mainStack, true));
					
					tradeStatement.setString(4, barterStack != null ? ItemStackJsonCodec.serialize(barterStack, true) : null);
					
					tradeStatement.setDouble(5, trade.getPrice());
					tradeStatement.setInt(6, trade.getAmount());
					tradeStatement.setInt(7, trade.getStock());
					
					tradeStatement.setString(8, trade.getTradeState().toString().toUpperCase());
					
					// pending_payout_count is initialized to zero.
					tradeStatement.setString(9, shop.getShopType().toString().toUpperCase());
					
					tradeStatement.setLong(10, creationTime);
					tradeStatement.setLong(11, destroyTime);
					
					tradeStatement.addBatch();
				}
				
				shopStatement.executeBatch();
				tradeStatement.executeBatch();
				
				connection.commit();
				
				logger.info("Imported legacy shops from the old configuration format.");
				
			} catch(Exception e){
				connection.rollback();
				
				logger.severe("Error while importing legacy shops. Changes rolled back.", e);
				
				if(e instanceof SQLException sqlException){
					throw sqlException;
				}
				
				throw new SQLException("Failed to import legacy shops", e);
				
			} finally{
				connection.setAutoCommit(previousAutoCommit);
			}
			
		} catch(SQLException e){
			logger.severe("Error while creating legacy shops", e);
		}
	}
	
	@SuppressWarnings("unused")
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
	
	@SuppressWarnings("unused")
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
	 * Checks whether a table exists in the current SQLite database.
	 */
	private boolean tableExists(Connection connection, String tableName) throws SQLException {
		
		try(PreparedStatement statement = connection.prepareStatement("""
				SELECT 1
				FROM sqlite_master
				WHERE type = 'table'
				  AND name = ?
				""")){
			
			statement.setString(1, tableName);
			
			try(ResultSet result = statement.executeQuery()){
				return result.next();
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
		
		scheduler.runAsync(_ -> {
			long totalStart = System.nanoTime();
			
			try{
				logger.info("Starting shop loading (includeDeleted=%s)...".formatted(includeDeleted));
				
				List<ShopRow> rows = new ArrayList<>();
				long metadataStart = System.nanoTime();
				
				logger.info("Loading shop metadata...");
				
				try(var ps = getConnection().prepareStatement("""
						SELECT shop_uuid, owner_uuid, shop_type, creation_time,
						       display_type, shop_world, shop_x, shop_y, shop_z, secondary_shop_x, secondary_shop_y, secondary_shop_z
						FROM shop_metas
						WHERE destroy_time = 0 OR ? = 1
						ORDER BY creation_time DESC
						""")){
					
					ps.setInt(1, includeDeleted ? 1 : 0);
					
					try(var rs = ps.executeQuery()){
						while(rs.next()){
							rows.add(new ShopRow(UUID.fromString(rs.getString("shop_uuid")),
									UUID.fromString(rs.getString("owner_uuid")),
									ShopType.from(rs.getString("shop_type")),
									rs.getLong("creation_time"),
									rs.getString("shop_world"),
									rs.getDouble("shop_x"),
									rs.getDouble("shop_y"),
									rs.getDouble("shop_z"),
									getNullableDouble(rs, "secondary_shop_x"),
									getNullableDouble(rs, "secondary_shop_y"),
									getNullableDouble(rs, "secondary_shop_z"),
									DisplayType.fromValue(rs.getString("display_type"))));
						}
					}
				}
				
				long metadataTime = (System.nanoTime() - metadataStart) / 1_000_000;
				
				logger.info("Loaded %d shop metadata rows in %dms".formatted(rows.size(), metadataTime));
				
				long dataStart = System.nanoTime();
				
				logger.info("Loading related shop data...");
				
				ShopLoadData data = loadShopData(includeDeleted);
				
				long dataTime = (System.nanoTime() - dataStart) / 1_000_000;
				
				logger.info("Loaded related shop data in %dms".formatted(dataTime));
				long buildStart = System.nanoTime();
				
				logger.info("Building %d shop instances...".formatted(rows.size()));
				
				List<AbstractShop> shops = new ArrayList<>(rows.size());
				
				int skipped = 0;
				int built = 0;
				
				for(ShopRow row : rows){
					try{
						AbstractShop shop = buildShop(row, data);
						
						if(shop != null){
							shops.add(shop);
							built++;
						} else {
							skipped++;
						}
					} catch(Exception e){
						logger.severe("Failed to build shop " + row.id(), e);
						throw e;
					}
				}
				
				long buildTime = (System.nanoTime() - buildStart) / 1_000_000;
				long totalTime = (System.nanoTime() - totalStart) / 1_000_000;
				
				logger.info("Shop building completed: built=%d, skipped=%d, time=%dms".formatted(built, skipped, buildTime));
				
				logger.debug("""
						Shop loading completed:
						Metadata: %dms (%d rows)
						Related data: %dms
						Shop building: %dms
						Total: %dms
						Final shops: %d
						""".formatted(metadataTime, rows.size(), dataTime, buildTime, totalTime, shops.size()));
				
				future.complete(shops);
				
			} catch(Exception e){
				long totalTime = (System.nanoTime() - totalStart) / 1_000_000;
				
				logger.severe("Failed to load shops after %dms".formatted(totalTime), e);
				
				future.completeExceptionally(e);
			}
		});
		
		return future;
	}
	
	private static final int BATCH_SIZE = 100;
	
	private record TradeSave(TradeOffer trade){}
	
	/**
	 * Caches the shops trade states if changed. This method runs on the main thread!
	 */
	public void cacheTradeState(Collection<AbstractShop> shops) {
		if(shops == null || shops.isEmpty()){
			return;
		}
		
		String sql = """
				UPDATE shop_trade_offers
				   SET stock = ?,
				       last_known_stock_status = ?,
				       pending_payout_count = ?
				 WHERE trade_uuid = ?
				""";
		
		try(Connection connection = getConnection()){
			connection.setAutoCommit(false);
			
			try(PreparedStatement ps = connection.prepareStatement(sql)){
				List<TradeSave> batch = new ArrayList<>(BATCH_SIZE);
				
				for(AbstractShop shop : shops){
					if(shop == null || !shop.isInitialized()){
						continue;
					}
					
					for(var trade : shop){
						if(!trade.needsSaving()){
							continue;
						}
						
						batch.add(new TradeSave(trade));
						
						if(batch.size() >= BATCH_SIZE){
							executeBatch(connection, ps, batch);
							batch.clear();
						}
					}
				}
				
				// Execute remaining trades.
				if(!batch.isEmpty()){
					executeBatch(connection, ps, batch);
				}
				
			} finally{
				connection.setAutoCommit(true);
			}
			
		} catch(SQLException e){
			logger.severe("Error while caching shop stock values", e);
		}
	}
	
	private void executeBatch(Connection connection, PreparedStatement ps, List<TradeSave> batch) {
		try{
			for(TradeSave save : batch){
				var trade = save.trade();
				
				ps.setInt(1, trade.getStock());
				ps.setString(2, trade.getTradeState().toString());
				ps.setInt(3, trade.getPendingPayoutCount());
				ps.setString(4, trade.getTradeId().toString());
				
				ps.addBatch();
			}
			
			ps.executeBatch();
			connection.commit();
			for(TradeSave save : batch){
				save.trade().setNeedsSaving(false);
			}
			
		} catch(SQLException e){
			try{
				connection.rollback();
			} catch(SQLException rollbackException){
				e.addSuppressed(rollbackException);
			}
			
			logger.severe("Failed to save trade batch (%s trades). They will be retried.".formatted(batch.size()), e);
		} finally{
			try{
				ps.clearBatch();
			} catch(SQLException e){
				logger.severe("Failed to clear JDBC batch", e);
			}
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
	
	private List<ImmutableTradeOffer> getTradeOffersForShop(UUID shopId, boolean includeDeleted) {
		try(var statement = getConnection().prepareStatement("""
				SELECT trade_uuid, item, price, amount, stock, last_known_stock_status, pending_payout_count, trade_type, secondary_item, creation_time, destroy_time
				  FROM shop_trade_offers
				 WHERE shop_uuid = ?
				   AND destroy_time = 0 OR 1 = ?
				""")){
			List<ImmutableTradeOffer> tradeOffers = new ArrayList<>();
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
				var last_known_stock_status = TradeState.from(rs.getString("last_known_stock_status"));
				var pendingPayoutCount = rs.getInt("pending_payout_count");
				var tradeType = TradeType.from(rs.getString("trade_type"));
				var creationTime = rs.getLong("creation_time");
				tradeOffers.add(new ImmutableTradeOffer(uuid,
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
	
	private AbstractShop buildShop(ShopRow row, ShopLoadData data) {
		UUID id = row.id();
		
		List<ImmutableTradeOffer> offers = data.trades().getOrDefault(id, List.of());
		
		if(offers.isEmpty()){
			throw new IllegalStateException("Shop " + id + " has no trade offers");
		}
		
		boolean isAdmin = AdminOfflinePlayer.adminUUID.equals(row.ownerId());
		
		AbstractShop shop = switch(row.type()) {
			case SIGN -> {
				ImmutableTradeOffer first = offers.getFirst();
				
				Location secondaryLocation = null;
				
				if(row.secondary_x() != null && row.secondary_y() != null && row.secondary_z() != null){
					
					secondaryLocation = new Location(Bukkit.getWorld(row.world()), row.secondary_x(), row.secondary_y(), row.secondary_z());
				}
				
				AbstractSignShop signShop = AbstractShop.createSignShop(id,
						row.ownerId(),
						row.creationTime(),
						isAdmin,
						first.type(),
						new Location(Bukkit.getWorld(row.world()), row.x(), row.y(), row.z()),
						secondaryLocation,
						row.displayType());
				
				signShop.setInitialTrade(first);
				yield signShop;
			}
			
			case VILLAGER -> null;
		};
		
		if(shop == null){
			return null;
		}
		data.settings().getOrDefault(id, Map.of()).forEach((key, value) -> {
			Setting<?> setting = ALL_SETTINGS.get(key);
			
			if(setting == null){
				logger.warning("Unknown shop setting: " + key);
				return;
			}
			
			shop.initializeSetting(setting, setting.parse(value));
		});
		
		shop.initializePlayerBans(data.bans().getOrDefault(id, Set.of()));
		
		shop.initializePlayerTrusts(data.trusts().getOrDefault(id, Set.of()));
		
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
				logger.severe("Error while adding user to db", e);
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
				logger.severe("Error while rolling back legacy players", rollbackException);
			}
			
			logger.severe("Error while adding legacy players to db", e);
			
		} finally{
			try{
				connection.setAutoCommit(true);
			} catch(SQLException e){
				logger.severe("Error while restoring database auto-commit", e);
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
						logger.severe("No name is present in database for %s skipping...".formatted(uuid));
						continue;
					}
					names.put(uuid, name);
				} catch(IllegalArgumentException e){
					logger.severe("Error while reading uuid for user from database ", e);
				} catch(Exception e){
					logger.severe("Error while reading user from database ", e);
				}
			}
			
		} catch(SQLException e){
			logger.severe("Error while reading players from db", e);
		}
		return names;
	}
	
	/**
	 * Marks a shop as being destroyed in the database and invalidates all its containing trade offers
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
				logger.severe("Error while deactivating shop", e);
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
				logger.severe("Error while deactivating shop", e);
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
				logger.severe("Error while adding transaction to shop", e);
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
				logger.severe("Error while adding transaction to shop", e);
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
				logger.severe("Error while checking currency state for " + currencyType, e);
			}
		});
	}
	
	/**
	 * Logs a shop action
	 *
	 * @param player the player doing the action
	 * @param referenceUuid the shop id
	 * @param actionType the action
	 */
	private void logAction(OfflinePlayer player, UUID referenceUuid, ShopActionType actionType) {
		scheduler.runAsync(_ -> {
			// Connect to datasource & create statement in "try" to handle automatically closing the connection!
			try(Connection conn = getConnection(); PreparedStatement stmt = conn.prepareStatement(
					"INSERT INTO shop_actions(timestamp, player_uuid, uuid, player_action) VALUES(?,  ?, ?, ?);")){
				stmt.setLong(1, System.currentTimeMillis());
				stmt.setString(2, player.getUniqueId().toString());
				stmt.setString(3, referenceUuid.toString());
				stmt.setString(4, actionType.toString());
				stmt.execute();
			} catch(SQLException e){
				logger.severe("SQL error occurred while trying to log player action.", e);
			}
		});
	}
	
	/**
	 * Logs a trade being created action
	 *
	 * @param player the player doing the action
	 * @param tradeOffer the offering being created
	 */
	public void logTradeCreate(OfflinePlayer player, TradeOffer tradeOffer) {
		logger.debug(player.getName() +
					 " created a " +
					 tradeOffer.getType().name().toUpperCase() +
					 " trade at the shop location(" +
					 "x: " +
					 tradeOffer.getShop().getLocation().getX() +
					 " y: " +
					 tradeOffer.getShop().getLocation().getY() +
					 " z: " +
					 tradeOffer.getShop().getLocation().getZ() +
					 ")");
		logAction(player, tradeOffer.getTradeId(), ShopActionType.TRADE_CREATE);
	}
	
	/**
	 * Logs a trade being removed action
	 *
	 * @param player the player doing the action
	 * @param tradeOffer the offering being removed
	 */
	public void logTradeDestroy(OfflinePlayer player, TradeOffer tradeOffer) {
		logger.debug(player.getName() +
					 " removed a " +
					 tradeOffer.getType().name().toUpperCase() +
					 " trade at the shop location(" +
					 "x: " +
					 tradeOffer.getShop().getLocation().getX() +
					 " y: " +
					 tradeOffer.getShop().getLocation().getY() +
					 " z: " +
					 tradeOffer.getShop().getLocation().getZ() +
					 ")");
		logAction(player, tradeOffer.getTradeId(), ShopActionType.TRADE_DESTROY);
	}
	
	/**
	 * Logs a shop being created action
	 *
	 * @param player the player doing the action
	 * @param shop the shop being created
	 */
	public void logShopCreate(OfflinePlayer player, AbstractShop shop) {
		logger.debug(player.getName() +
					 " created a " +
					 shop.getShopType().name().toUpperCase() +
					 " shop at (" +
					 "x: " +
					 shop.getLocation().getX() +
					 " y: " +
					 shop.getLocation().getY() +
					 " z: " +
					 shop.getLocation().getZ() +
					 ")");
		logAction(player, shop.getId(), ShopActionType.SHOP_CREATE);
	}
	
	/**
	 * Logs a shop being destroyed action
	 *
	 * @param player the player doing the action
	 * @param shop the shop being destroyed
	 */
	public void logShopDestroy(OfflinePlayer player, AbstractShop shop) {
		logger.debug(player.getName() +
					 " destroyed a " +
					 shop.getShopType().name().toUpperCase() +
					 " shop at (" +
					 "x: " +
					 shop.getLocation().getBlockX() +
					 " y: " +
					 shop.getLocation().getBlockY() +
					 " z: " +
					 shop.getLocation().getBlockZ() +
					 ")");
		logAction(player, shop.getId(), ShopActionType.SHOP_DESTROY);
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
				logger.severe("Error while transferring shops", e);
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
				logger.severe("Error while updating shopOwner", e);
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
			logger.severe("Error while updating shopOwner", e);
		}
	}
	
	/**
	 * Loads player specific shop data
	 */
	public CompletableFuture<Void> loadShopPurchaseStats(UUID playerUuid,
														 Map<UUID, Integer> totalPurchasesPerTrade,
														 Map<UUID, Long> lastPurchaseTimePerTrade) {
		return CompletableFuture.runAsync(() -> {
			try(var ps = getConnection().prepareStatement("""
					SELECT
					    trade_uuid,
					    SUM(transaction_count) AS total_purchases,
					    MAX(timestamp) AS last_purchase
					FROM transactions
					WHERE purchaser_uuid = ?
					GROUP BY trade_uuid
					""")){
				ps.setString(1, playerUuid.toString());
				
				try(var resultSet = ps.executeQuery()){
					while(resultSet.next()){
						UUID shopUuid = UUID.fromString(resultSet.getString("trade_uuid"));
						
						totalPurchasesPerTrade.put(shopUuid, resultSet.getInt("total_purchases"));
						
						lastPurchaseTimePerTrade.put(shopUuid, resultSet.getLong("last_purchase"));
					}
				}
			} catch(SQLException e){
				logger.severe("Error while loading player shop purchase statistics", e);
			}
		});
	}
	
	public <T> void addSetting(AbstractShop abstractShop, Setting<T> setting, T value) {
		scheduler.runAsync(_ -> {
			try(var ps = getConnection().prepareStatement("""
					INSERT INTO shop_settings(shop_uuid,setting_key,value) VALUES(?,?,?) ON CONFLICT DO UPDATE SET value = EXCLUDED.value
					""")){
				ps.setString(1, abstractShop.getId().toString());
				ps.setString(2, setting.getKey());
				ps.setString(3, value == null ? null : value.toString());
				ps.execute();
			} catch(SQLException e){
				logger.severe("Error while saving shop settings", e);
				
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
			try(var ps = getConnection().prepareStatement("""
					SELECT
					    COUNT(CASE WHEN t.timestamp >= ? THEN 1 END) AS day1,
					    COUNT(CASE WHEN t.timestamp >= ? THEN 1 END) AS day7,
					    COUNT(CASE WHEN t.timestamp >= ? THEN 1 END) AS day30,
					    COUNT(timestamp) AS all_time
					    FROM transactions t
					    LEFT JOIN players
					    ON t.purchaser_uuid = players.uuid
					    WHERE trade_uuid = ?
					""")){
				long now = System.currentTimeMillis();
				
				ps.setLong(1, now - TimeUnit.DAYS.toMillis(1));
				ps.setLong(2, now - TimeUnit.DAYS.toMillis(7));
				ps.setLong(3, now - TimeUnit.DAYS.toMillis(30));
				ps.setString(4, shop.getTrade().getTradeId().toString());
				
				try(var rs = ps.executeQuery()){
					if(rs.next()){
						stats.complete(new TransactionStats(rs.getLong("day1"), rs.getLong("day7"), rs.getLong("day30"), rs.getLong("all_time")));
					}
					stats.complete(new TransactionStats(0, 0, 0, 0));
				}
			} catch(SQLException e){
				logger.severe("Error while fetching transactions for shop", e);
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
			
			try(var ps = getConnection().prepareStatement("""
					SELECT
					    t.trade_uuid,
					    COUNT(*) AS transaction_count,
					    COALESCE(SUM(t.transaction_count), 0) AS total_transactions
					FROM transactions t
					INNER JOIN shop_trade_offers offers
					   ON offers.trade_uuid = t.trade_uuid
					INNER JOIN shop_metas s
					    ON s.shop_uuid = offers.shop_uuid
					WHERE s.owner_uuid = ?
					  AND t.timestamp > ?
					GROUP BY s.shop_uuid
					""")){
				
				ps.setString(1, ownerId.toString());
				ps.setLong(2, lastSeen);
				
				try(var rs = ps.executeQuery()){
					while(rs.next()){
						UUID shopId = UUID.fromString(rs.getString("trade_uuid"));
						
						stats.put(shopId, rs.getLong("total_transactions"));
					}
				}
				
				future.complete(stats);
				
			} catch(SQLException e){
				logger.severe("Error while fetching transaction statistics", e);
				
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
				logger.severe("Error while fetching shop history", e);
				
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
				logger.severe("Error while fetching transaction statistics", e);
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
				logger.severe("Error while saving player ban %s for shop %s".formatted(player, shop), e);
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
				logger.severe("Error while saving player remove ban %s for shop %s".formatted(player, shop), e);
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
				logger.severe("Error while saving player add trust %s for shop %s".formatted(player, shop), e);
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
				logger.severe("Error while saving player remove trust %s for shop %s".formatted(player, shop), e);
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
	
	public record ImmutableTradeOffer(UUID id, TradeType type, long creationDate, int amount, int stock, double price, int pendingPayoutCount,
									  TradeState lastKnownStockState, ItemStack item, @Nullable ItemStack secondaryItem){
		
	}
	
	/**
	 * Migrates the old single-trade shop database structure to the new
	 * shop metadata and trade offer structure.
	 *
	 * Legacy shops are converted into SIGN shops with one trade offer.
	 * The old shop UUID is preserved as the new trade UUID so existing
	 * transactions continue to reference the correct trade.
	 *
	 * This method is safe to call on every startup. If the legacy shops
	 * table does not exist, no migration is performed.
	 */
	private void migrateLegacyDatabase() throws SQLException {
		try(Connection connection = getConnection()){
			
			if(!tableExists(connection, "shops")){
				return;
			}
			
			logger.info("Migrating Old Database...");
			
			boolean previousAutoCommit = connection.getAutoCommit();
			
			try(var statement = connection.createStatement()){
				statement.execute("PRAGMA foreign_keys = OFF");
			}
			
			try{
				connection.setAutoCommit(false);
				
				try(var statement = connection.createStatement()){
					
					statement.execute("DROP VIEW IF EXISTS shop_history");
					statement.execute("""
							INSERT INTO shop_metas (
							    shop_uuid,
							    owner_uuid,
							    shop_type,
							    creation_time,
							    destroy_time,
							    display_type,
							    shop_world,
							    shop_x,
							    shop_y,
							    shop_z,
							    secondary_shop_x,
							    secondary_shop_y,
							    secondary_shop_z
							)
							SELECT
							    shop_uuid,
							    owner_uuid,
							    'SIGN',
							    creation_time,
							    destroy_time,
							    display_type,
							    shop_world,
							    shop_x,
							    shop_y,
							    shop_z,
							
							    shop_x + CASE UPPER(sign_facing)
							        WHEN 'EAST' THEN -1
							        WHEN 'WEST' THEN 1
							        ELSE 0
							    END,
							
							    shop_y,
							
							    shop_z + CASE UPPER(sign_facing)
							        WHEN 'SOUTH' THEN -1
							        WHEN 'NORTH' THEN 1
							        ELSE 0
							    END
							
							FROM shops
							""");
					
					statement.execute("""
							INSERT INTO shop_trade_offers (
							    shop_uuid,
							    trade_uuid,
							    item,
							    price,
							    amount,
							    stock,
							    last_known_stock_status,
							    pending_payout_count,
							    trade_type,
							    secondary_item,
							    creation_time,
							    destroy_time
							)
							SELECT
							    shop_uuid,
							    shop_uuid,
							    item,
							    price,
							    amount,
							    last_known_stock_count,
							    last_known_stock_status,
							    0,
							    UPPER(shop_type),
							    secondary_item,
							    creation_time,
							    destroy_time
							FROM shops
							""");
					
					statement.execute("""
							CREATE TABLE transactions_new (
							    id                INTEGER PRIMARY KEY AUTOINCREMENT,
							    trade_uuid        TEXT    NOT NULL,
							    timestamp         INTEGER NOT NULL DEFAULT CURRENT_TIMESTAMP,
							    purchaser_uuid    TEXT    NOT NULL,
							    gamble_reward     TEXT,
							    transaction_count INTEGER NOT NULL DEFAULT 1
							)
							""");
					
					statement.execute("""
							INSERT INTO transactions_new (
							    id,
							    trade_uuid,
							    timestamp,
							    purchaser_uuid,
							    gamble_reward,
							    transaction_count
							)
							SELECT
							    id,
							    shop_uuid,
							    timestamp,
							    purchaser_uuid,
							    gamble_reward,
							    transaction_count
							FROM transactions
							""");
					
					statement.execute("DROP TABLE transactions");
					statement.execute("ALTER TABLE transactions_new RENAME TO transactions");
					
					statement.execute("""
							CREATE TABLE shop_settings_new (
							    shop_uuid   TEXT NOT NULL,
							    setting_key TEXT NOT NULL,
							    value       TEXT,
							    PRIMARY KEY (shop_uuid, setting_key)
							)
							""");
					
					statement.execute("""
							INSERT INTO shop_settings_new (
							    shop_uuid,
							    setting_key,
							    value
							)
							SELECT
							    shop_uuid,
							    setting_key,
							    value
							FROM shop_settings
							""");
					
					statement.execute("DROP TABLE shop_settings");
					statement.execute("ALTER TABLE shop_settings_new RENAME TO shop_settings");
					
					statement.execute("""
							CREATE TABLE shop_bans_new (
							    shop_uuid   TEXT NOT NULL,
							    player_uuid TEXT NOT NULL,
							    PRIMARY KEY (shop_uuid, player_uuid)
							)
							""");
					
					statement.execute("""
							INSERT INTO shop_bans_new (
							    shop_uuid,
							    player_uuid
							)
							SELECT
							    shop_uuid,
							    player_uuid
							FROM shop_bans
							""");
					
					statement.execute("DROP TABLE shop_bans");
					statement.execute("ALTER TABLE shop_bans_new RENAME TO shop_bans");
					
					statement.execute("""
							CREATE TABLE shop_trusts_new (
							    shop_uuid   TEXT NOT NULL,
							    player_uuid TEXT NOT NULL,
							    PRIMARY KEY (shop_uuid, player_uuid)
							)
							""");
					
					statement.execute("""
							INSERT INTO shop_trusts_new (
							    shop_uuid,
							    player_uuid
							)
							SELECT
							    shop_uuid,
							    player_uuid
							FROM shop_trusts
							""");
					
					statement.execute("DROP TABLE shop_trusts");
					statement.execute("ALTER TABLE shop_trusts_new RENAME TO shop_trusts");
					
					statement.execute("""
							CREATE TABLE shop_actions_new (
							    timestamp     INTEGER NOT NULL DEFAULT CURRENT_TIMESTAMP,
							    player_uuid   TEXT    NOT NULL,
							    uuid     TEXT    NOT NULL,
							    player_action TEXT    NOT NULL
							)
							""");
					
					statement.execute("""
							INSERT INTO shop_actions_new (
							    timestamp,
							    player_uuid,
							    uuid,
							    player_action
							)
							SELECT
							    timestamp,
							    player_uuid,
							    shop_uuid,
							    player_action
							FROM shop_actions
							WHERE player_action <> 'INIT'
							""");
					
					statement.execute("DROP TABLE shop_actions");
					statement.execute("ALTER TABLE shop_actions_new RENAME TO shop_actions");
					
					statement.execute("DROP TABLE shops");
					
					statement.execute("""
							CREATE INDEX IF NOT EXISTS idx_transactions_purchaser_shop
							ON transactions (purchaser_uuid, trade_uuid)
							""");
					
					statement.execute("""
							CREATE INDEX IF NOT EXISTS idx_transactions_purchaser_shop_timestamp
							ON transactions (purchaser_uuid, trade_uuid, timestamp)
							""");
					
					statement.execute("""
							CREATE INDEX IF NOT EXISTS idx_transactions_purchaser_timestamp
							ON transactions (purchaser_uuid, timestamp DESC)
							""");
					
					statement.execute("""
							CREATE INDEX IF NOT EXISTS idx_transactions_timestamp
							ON transactions (timestamp DESC)
							""");
					
					try(var result = statement.executeQuery("PRAGMA foreign_key_check")){
						if(result.next()){
							throw new SQLException("Foreign key violation after migration. Table: " +
												   result.getString("table") +
												   ", rowid: " +
												   result.getString("rowid"));
						}
					}
				}
				
				connection.commit();
				
				logger.info("Successfully migrated legacy shop database.");
				
			} catch(SQLException e){
				connection.rollback();
				
				logger.severe("Failed to migrate legacy shop database.", e);
				throw e;
				
			} finally{
				connection.setAutoCommit(previousAutoCommit);
				
				try(var statement = connection.createStatement()){
					statement.execute("PRAGMA foreign_keys = ON");
				}
			}
		}
		
		vacuumDatabase();
	}
	
	private long getDatabaseSize(Statement statement) throws SQLException {
		long pageCount;
		long pageSize;
		
		try(var rs = statement.executeQuery("PRAGMA page_count")){
			rs.next();
			pageCount = rs.getLong(1);
		}
		
		try(var rs = statement.executeQuery("PRAGMA page_size")){
			rs.next();
			pageSize = rs.getLong(1);
		}
		
		return pageCount * pageSize;
	}
	
	private String formatSize(long bytes) {
		return "%.2f MB (%.2f MiB)".formatted(bytes / 1_000_000.0, bytes / 1_048_576.0);
	}
	
	private void checkVacuumRecommendation() {
		try(var statement = getConnection().createStatement()){
			
			long pageCount;
			long freePages;
			long pageSize;
			
			try(var rs = statement.executeQuery("PRAGMA page_count")){
				rs.next();
				pageCount = rs.getLong(1);
			}
			
			try(var rs = statement.executeQuery("PRAGMA freelist_count")){
				rs.next();
				freePages = rs.getLong(1);
			}
			
			try(var rs = statement.executeQuery("PRAGMA page_size")){
				rs.next();
				pageSize = rs.getLong(1);
			}
			
			long databaseSize = pageCount * pageSize;
			long reclaimableSize = freePages * pageSize;
			
			double reclaimablePercentage = databaseSize == 0 ? 0 : reclaimableSize * 100.0 / databaseSize;
			
			if(reclaimableSize >= VACUUM_MINIMUM_GAIN && reclaimablePercentage >= VACUUM_MINIMUM_PERCENTAGE){
				
				logger.warning("--------------------------------------------------");
				logger.warning("Database maintenance recommendation:");
				logger.warning("Your SQLite database contains significant unused space.");
				logger.warning("Current database size: " + formatSize(databaseSize));
				logger.warning("Potentially reclaimable: " + formatSize(reclaimableSize));
				logger.warning("Potential reduction: %.2f%%".formatted(reclaimablePercentage));
				logger.warning("Consider enabling 'vacuum-database' in your configuration.");
				logger.warning("Disable this option again after next restart!");
				logger.warning("--------------------------------------------------");
				
			} else {
				logger.warning("Database space check: %s potentially reclaimable (%.2f%%).".formatted(formatSize(reclaimableSize),
						reclaimablePercentage));
			}
			
		} catch(SQLException e){
			logger.severe("Unable to check database fragmentation", e);
		}
	}
	
	private void vacuumDatabase() {
		logger.info("Cleaning Database Pages...");
		
		try(var statement = getConnection().createStatement()){
			long before = getDatabaseSize(statement);
			
			logger.info("Database size before VACUUM: %s".formatted(formatSize(before)));
			
			long start = System.currentTimeMillis();
			
			statement.execute("VACUUM");
			
			long duration = System.currentTimeMillis() - start;
			long after = getDatabaseSize(statement);
			
			logger.info("Database size after VACUUM: %s".formatted(formatSize(after)));
			
			logger.info("Space reclaimed: %s (%.2f%%)".formatted(formatSize(before - after), before == 0 ? 0 : (before - after) * 100.0 / before));
			
			logger.info("Database VACUUM completed in %dms".formatted(duration));
			
		} catch(Exception e){
			logger.severe("Unable to vacuum database", e);
		}
	}
	
	private ShopLoadData loadShopData(boolean includeDeleted) throws SQLException {
		
		Map<UUID, List<ImmutableTradeOffer>> trades = new HashMap<>();
		Map<UUID, Map<String, String>> settings = new HashMap<>();
		Map<UUID, Set<UUID>> bans = new HashMap<>();
		Map<UUID, Set<UUID>> trusts = new HashMap<>();
		
		long totalStart = System.nanoTime();
		
		logger.info("Starting bulk shop data loading...");
		
		// Load every trade offer.
		long start = System.nanoTime();
		int tradeCount = 0;
		long tradeQueryTime = 0;
		
		logger.info("Loading all trade offers...");
		
		try(var ps = getConnection().prepareStatement("""
				SELECT shop_uuid, trade_uuid, item, price, amount, stock,
				       last_known_stock_status, pending_payout_count,
				       trade_type, secondary_item, creation_time
				FROM shop_trade_offers
				WHERE destroy_time = 0 OR ? = 1
				""")){
			
			ps.setInt(1, includeDeleted ? 1 : 0);
			
			long queryStart = System.nanoTime();
			
			try(var rs = ps.executeQuery()){
				tradeQueryTime = (System.nanoTime() - queryStart) / 1_000_000;
				
				while(rs.next()){
					UUID shopId = UUID.fromString(rs.getString("shop_uuid"));
					
					var offer = new ImmutableTradeOffer(UUID.fromString(rs.getString("trade_uuid")),
							TradeType.from(rs.getString("trade_type")),
							rs.getLong("creation_time"),
							rs.getInt("amount"),
							rs.getInt("stock"),
							rs.getDouble("price"),
							rs.getInt("pending_payout_count"),
							TradeState.from(rs.getString("last_known_stock_status")),
							ItemStackJsonCodec.deserialize(rs.getString("item")),
							ItemStackJsonCodec.deserialize(rs.getString("secondary_item")));
					
					trades.computeIfAbsent(shopId, ignored -> new ArrayList<>()).add(offer);
					tradeCount++;
				}
			}
		}
		
		logger.info("Trade offers: %s rows, query=%sms, total=%sms".formatted(tradeCount, tradeQueryTime, (System.nanoTime() - start) / 1_000_000));
		
		// Load every setting.
		start = System.nanoTime();
		int settingCount = 0;
		
		logger.info("Loading all settings...");
		
		try(var ps = getConnection().prepareStatement("""
				SELECT shop_uuid, setting_key, value
				FROM shop_settings
				"""); var rs = ps.executeQuery()){
			
			while(rs.next()){
				UUID shopId = UUID.fromString(rs.getString("shop_uuid"));
				
				settings.computeIfAbsent(shopId, ignored -> new HashMap<>()).put(rs.getString("setting_key"), rs.getString("value"));
				
				settingCount++;
			}
		}
		
		logger.info("Settings: %s rows, total=%sms".formatted(settingCount, (System.nanoTime() - start) / 1_000_000));
		
		// Load every ban.
		start = System.nanoTime();
		int banCount = 0;
		
		logger.info("Loading all bans...");
		
		try(var ps = getConnection().prepareStatement("""
				SELECT shop_uuid, player_uuid
				FROM shop_bans
				"""); var rs = ps.executeQuery()){
			
			while(rs.next()){
				UUID shopId = UUID.fromString(rs.getString("shop_uuid"));
				
				bans.computeIfAbsent(shopId, ignored -> new HashSet<>()).add(UUID.fromString(rs.getString("player_uuid")));
				
				banCount++;
			}
		}
		
		logger.info("Bans: %s rows, total=%sms".formatted(banCount, (System.nanoTime() - start) / 1_000_000));
		
		// Load every trusted player.
		start = System.nanoTime();
		int trustCount = 0;
		
		logger.info("Loading all trusted players...");
		
		try(var ps = getConnection().prepareStatement("""
				SELECT shop_uuid, player_uuid
				FROM shop_trusts
				"""); var rs = ps.executeQuery()){
			
			while(rs.next()){
				UUID shopId = UUID.fromString(rs.getString("shop_uuid"));
				
				trusts.computeIfAbsent(shopId, ignored -> new HashSet<>()).add(UUID.fromString(rs.getString("player_uuid")));
				
				trustCount++;
			}
		}
		
		logger.info("Trusted players: %s rows, total=%sms".formatted(trustCount, (System.nanoTime() - start) / 1_000_000));
		
		logger.info("Bulk shop data loading completed in %sms. Shops with data: trades=%s, settings=%s, bans=%s, trusts=%s".formatted((System.nanoTime() -
																																	   totalStart) /
																																	  1_000_000,
				trades.size(),
				settings.size(),
				bans.size(),
				trusts.size()));
		
		return new ShopLoadData(trades, settings, bans, trusts);
	}
	
	private record ShopRow(UUID id, UUID ownerId, ShopType type, long creationTime, String world, double x, double y, double z,
						   @Nullable Double secondary_x, @Nullable Double secondary_y, @Nullable Double secondary_z, DisplayType displayType){}
	
	private record ShopLoadData(Map<UUID, List<ImmutableTradeOffer>> trades, Map<UUID, Map<String, String>> settings, Map<UUID, Set<UUID>> bans,
								Map<UUID, Set<UUID>> trusts){}
	
	private static @Nullable Double getNullableDouble(ResultSet rs, String column) throws SQLException {
		double value = rs.getDouble(column);
		return rs.wasNull() ? null : value;
	}
	
}
