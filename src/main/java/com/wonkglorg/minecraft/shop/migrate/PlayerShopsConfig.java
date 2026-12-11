package com.wonkglorg.minecraft.shop.migrate;

import com.wonkglorg.minecraft.config.types.Config;
import com.wonkglorg.minecraft.shop.AdminOfflinePlayer;
import com.wonkglorg.minecraft.shop.ShopPlugin;
import static com.wonkglorg.minecraft.shop.ShopPlugin.logger;
import com.wonkglorg.minecraft.shop.db.ShopDatabase.ImmutableTradeOffer;
import static com.wonkglorg.minecraft.shop.shop.AbstractShop.createSignShop;
import com.wonkglorg.minecraft.shop.shop.TradeState;
import com.wonkglorg.minecraft.shop.shop.TradeType;
import static com.wonkglorg.minecraft.shop.shop.TradeType.typeFromString;
import com.wonkglorg.minecraft.shop.shop.vendor.sign.AbstractSignShop;
import com.wonkglorg.minecraft.shop.shop.vendor.sign.display.DisplayType;
import org.bukkit.Location;
import org.bukkit.block.BlockFace;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.logging.Level;
import java.util.stream.Stream;

/**
 * Represents a players shops in form of a yml config.
 */
public class PlayerShopsConfig extends Config{
	/**
	 * The folder player shops get saved to
	 */
	private static final Path SHOPS_DATA_FOLDER = ShopPlugin.getPlugin().getDataPath().getParent().resolve(Path.of("Shop-old", "Data"));
	
	/**
	 * The shop file name
	 */
	public PlayerShopsConfig(@NotNull Path path) {
		super(path);
	}
	
	public static List<AbstractSignShop> loadLegacyShops() {
		List<AbstractSignShop> shops = new ArrayList<>();
		if(!Files.exists(SHOPS_DATA_FOLDER)){
			logger().warning("No legacy shop data found under shop-old");
			return new ArrayList<>();
		}
		
		AtomicInteger numShopsLoaded = new AtomicInteger(0);
		
		try(Stream<Path> walk = Files.walk(SHOPS_DATA_FOLDER)){
			walk.forEach(path -> {
				if(!Files.isRegularFile(path)){
					return;
				}
				if(!path.toString().endsWith(".yml")){
					return;
				}
				String fileName = path.getFileName().toString().replace(".yml", "");
				try{
					PlayerShopsConfig config = new PlayerShopsConfig(SHOPS_DATA_FOLDER.resolve(fileName + ".yml"));
					for(var shop : config.loadShops()){
						numShopsLoaded.incrementAndGet();
						shops.add(shop);
					}
				} catch(IllegalArgumentException iae){
					logger().severe("Unable to load file: '" + path + "' '" + path.getFileName() + "' is not a valid uuid!", iae);
				}
			});
		} catch(IOException e){
			throw new RuntimeException(e);
		}
		logger().log(Level.INFO, "Loaded " + numShopsLoaded.get() + " legacy Shops!");
		return shops;
	}
	
	private List<AbstractSignShop> loadShops() {
		if(!contains("shops")){
			return new ArrayList<>();
		}
		
		List<AbstractSignShop> shops = new ArrayList<>();
		Set<String> allShopOwners = getKeys("shops", false);
		
		for(String shopOwner : allShopOwners){
			UUID owner = null;
			
			Set<String> allShopNumbers = getKeys("shops." + shopOwner, false);
			int playerLoadedShops = 0;
			for(String shopNumber : allShopNumbers){
				ConfigurationSection section = getConfigurationSection("shops." + shopOwner + "." + shopNumber);
				if(section == null){
					//should not be possible
					continue;
				}
				Location signLoc = locationFromString(section.getString("location"));
				Location containerLoc = null;
				String idString = section.getString("id");
				UUID id;
				if(idString != null && !idString.isEmpty()){
					id = UUID.fromString(idString);
				} else {
					id = UUID.randomUUID();
				}
				boolean isAdmin;
				if(shopOwner.equals("admin")){
					owner = AdminOfflinePlayer.adminUUID;
					isAdmin = true;
				} else {
					owner = UUID.fromString(shopOwner);
					isAdmin = false;
				}
				
				String facingStr = section.getString("facing");
				BlockFace facing;
				if(facingStr == null){
					logger().warning(
							"Shop without a facing location during migration usually indicates a no longer valid shop, marking as invalid (id:%s,owner:%s)".formatted(
									id,
									owner));
					
					facing = BlockFace.EAST;
				} else {
					facing = BlockFace.valueOf(facingStr);
				}
				
				// Container is located one block behind the sign.
				BlockFace containerFacing = facing.getOppositeFace();
				
				containerLoc = signLoc.clone().add(containerFacing.getModX(), containerFacing.getModY(), containerFacing.getModZ());
				
				String type = section.getString("type");
				double price = section.getDouble("price");
				int amount = section.getInt("amount");
				int stock = section.getInt("stock");
				
				TradeType tradeType = typeFromString(type);
				
				ItemStack itemStack = section.getItemStack("item");
				ItemStack barterStack = null;
				if(tradeType == TradeType.GAMBLE){
					itemStack = ShopPlugin.getPlugin().getItemConfig().getGambleDisplayItem();
				}
				
				if(itemStack == null){
					logger().log(Level.WARNING, "Unable to load Shop #" + shopNumber + " for owner '" + shopOwner + "'! no valid item Skipping!");
					continue;
				}
				
				if(tradeType == TradeType.BARTER){
					barterStack = section.getItemStack("itemBarter");
					if(barterStack == null){
						logger().log(Level.WARNING,
								"Unable to load Shop #" + shopNumber + " for owner '" + shopOwner + "'! no valid barter item Skipping!");
						continue;
					}
				}
				
				DisplayType displayType = DisplayType.valueOf(section.getString("displayType",
						ShopPlugin.getPlugin().getSignShopConfig().getDisplayTypeDefault().name()));
				
				AbstractSignShop shop = createSignShop(id, owner, System.currentTimeMillis(), isAdmin, tradeType, signLoc, containerLoc, displayType);
				shop.setInitialTrade(new ImmutableTradeOffer(id,
						tradeType,
						System.currentTimeMillis(),
						amount,
						stock,
						price,
						0,
						TradeState.OK,
						itemStack,
						barterStack));
				shops.add(shop);
				playerLoadedShops++;
			}
			String ownerName = shopOwner.equals("admin")
							   ? "admin"
							   : ShopPlugin.getPlugin().getServer().getOfflinePlayer(UUID.fromString(shopOwner)).getName();
			logger().debug("Loaded (" + playerLoadedShops + ") shops for Player " + ownerName + " from: " + shopOwner + ".yml");
		}
		return shops;
	}
	
	private Location locationFromString(String locString) {
		String[] parts = locString.split(",");
		return new Location(ShopPlugin.getPlugin().getServer().getWorld(parts[0]),
				Double.parseDouble(parts[1]),
				Double.parseDouble(parts[2]),
				Double.parseDouble(parts[3]));
	}
	
}
