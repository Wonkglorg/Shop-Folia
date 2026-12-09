package com.wonkglorg.minecraft.shop.manager.player;

import com.wonkglorg.minecraft.shop.Constants;
import static com.wonkglorg.minecraft.shop.ShopPlugin.shopDatabase;
import static com.wonkglorg.minecraft.shop.ShopPlugin.shopManager;
import static com.wonkglorg.minecraft.shop.manager.PlayerManager.loadFromFile;
import static com.wonkglorg.minecraft.shop.manager.PlayerManager.saveToFile;
import com.wonkglorg.minecraft.shop.shop.AbstractShop;
import com.wonkglorg.minecraft.shop.shop.ShopType;
import com.wonkglorg.minecraft.shop.shop.TradeType;
import lombok.Getter;
import lombok.Setter;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.bukkit.permissions.Permissible;
import org.bukkit.permissions.PermissionAttachmentInfo;
import org.jetbrains.annotations.ApiStatus.Internal;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * A players profile holding shop specific data
 */
public abstract class PlayerProfile{
	@Getter
	private final UUID uuid;
	@Getter
	protected final OfflinePlayer offlinePlayer;
	@Getter
	@Setter
	private boolean notifyTransaction;
	@Getter
	@Setter
	private boolean notifyStock;
	
	/**
	 * The Experience available to this player, if this profile belongs to an online player, this value is backed directly by the players exp and any modification to this profile will be reflected in their current experience
	 */
	@Getter
	protected int experience;
	
	@Getter
	private final Map<TradeType, List<AbstractShop>> ownedShops = new ConcurrentHashMap<>();
	
	private final Map<UUID, Integer> totalPurchasesPerShop = new ConcurrentHashMap<>();
	private final Map<UUID, Long> lastPurchaseTimePerShop = new ConcurrentHashMap<>();
	
	protected PlayerProfile(OfflinePlayer offlinePlayer) {
		for(var type : TradeType.values()){
			ownedShops.put(type, new ArrayList<>());
		}
		
		this.uuid = offlinePlayer.getUniqueId();
		this.offlinePlayer = offlinePlayer;
		for(var shop : getShops(offlinePlayer.getUniqueId())){
			ownedShops.get(shop.getShopType()).add(shop);
		}
		loadFromFile(this);
		shopDatabase().loadShopPurchaseStats(uuid, totalPurchasesPerShop, lastPurchaseTimePerShop);
	}
	
	/**
	 * Toggles owner notifications
	 *
	 * @return the value it toggled to
	 */
	public boolean toggleNotifyTransaction() {
		notifyTransaction = !notifyTransaction;
		saveToFile(this);
		return notifyTransaction;
	}
	
	/**
	 * Toggles stock notifications
	 *
	 * @return the value it toggled to
	 */
	public boolean toggleNotifyStock() {
		notifyStock = !notifyStock;
		saveToFile(this);
		return notifyStock;
	}
	
	public void removeExperienceAmount(int amount) {
		experience = Math.max(0, experience - amount);
		saveToFile(this);
	}
	
	public void addExperienceAmount(int amount) {
		experience += amount;
		saveToFile(this);
	}
	
	/**
	 * Creates a profile of an online player
	 */
	public static OnlinePlayerProfile online(Player player) {
		return new OnlinePlayerProfile(player);
	}
	
	/**
	 * Creates a profile of an offline player
	 */
	public static OfflinePlayerProfile offline(OfflinePlayer offlinePlayer) {
		return new OfflinePlayerProfile(offlinePlayer);
	}
	
	/**
	 * If the user either has the operator permission or is op, giving them full access to all features of the plugin
	 */
	public static boolean isOperator(Permissible player) {
		return player.isOp() || player.hasPermission(Constants.SHOP_PERMISSION_OPERATOR);
	}
	
	/**
	 * If the player is allowed to create admin shops
	 */
	public static boolean isAllowedToCreateAdminShop(Permissible player) {
		return isOperator(player);
	}
	
	/**
	 * If the user is allowed to create a shop of this type, this does NOT enforce shop build limit
	 */
	public static boolean isAllowedToCreateShop(Permissible player, ShopType shopType) {
		//@formatter:off
		return isOperator(player)
			   || player.hasPermission("shop.create")
			   || player.hasPermission("shop." + shopType.toString().toLowerCase() + ".create");
		//@formatter:on
	}
	
	/**
	 * If the user is allowed to use a shop of this type
	 */
	public static boolean isAllowedToDestroyShop(Permissible player, ShopType shopType) {
		//@formatter:off
		return isOperator(player)
			   || player.hasPermission("shop.destroy")
			   || player.hasPermission("shop." + shopType.getId() + ".destroy");
		//@formatter:on
	}
	
	/**
	 * If the user is allowed to create a shop trade offer for the given trade type and shop type
	 */
	public static boolean isAllowedToAddTrade(Permissible player, ShopType shopType, TradeType type) {
		//@formatter:off
		return isOperator(player)
			   || player.hasPermission("shop.add.trade."+type.getId())
			   || player.hasPermission("shop." + shopType.getId() + ".add.trade." + type.getId());
		//@formatter:on
	}
	
	/**
	 * If the user is allowed to remove a trade of type x from their shop
	 */
	public static boolean isAllowedToRemoveTrade(Permissible player, ShopType shopType, TradeType type) {
		//@formatter:off
		return isOperator(player)
			   || player.hasPermission("shop.remove.trade." + type.getId())
			   || player.hasPermission("shop." + shopType.getId() + ".remove.trade." + type.getId());
		//@formatter:on
	}
	
	/**
	 * If the user is allowed to use a shop of this type
	 */
	public static boolean isAllowedToUseShop(Permissible player, ShopType shopType, TradeType tradeType) {
		//@formatter:off
		return isOperator(player)
			   || player.hasPermission("shop.use." + tradeType.getId())
			   || player.hasPermission("shop."+ shopType.getId() + ".use." + shopType.getId());
		//@formatter:on
	}
	
	/**
	 * If the user is allowed to destroy someone else's shop
	 */
	public static boolean isAllowedToDestroyShopOther(Permissible player, ShopType shopType) {
		//@formatter:off
		return isOperator(player)
			   || player.hasPermission("shop.destroy.other")
			   || player.hasPermission("shop."+ shopType.getId() + ".destroy.other");
		//@formatter:on
	}
	
	/**
	 * If the user is allowed to open someone else's shop
	 */
	public static boolean isAllowedToOpenShopOther(Permissible player, ShopType shopType) {
		//@formatter:off
		return isOperator(player)
			   || player.hasPermission("shop.open.other")
			   || player.hasPermission("shop."+ shopType.getId() + ".open.other");
		//@formatter:on
	}
	
	/**
	 * If the user is allowed to cycle shop displays of their own shops
	 */
	public static boolean isAllowedToCycleDisplay(Permissible player) {
		return isOperator(player) || player.hasPermission("shop.setdisplay");
	}
	
	/**
	 * If the user is allowed to cycle shop displays of other players shops
	 */
	public static boolean isAllowedToCycleDisplayOther(Permissible player) {
		return isOperator(player) || player.hasPermission("shop.setdisplay.other");
	}
	
	/**
	 * If the user is allowed to view their own shop transaction history
	 */
	public static boolean isAllowedToViewShopTransactions(Permissible player) {
		return isOperator(player) || player.hasPermission("shop.transactions");
	}
	
	/**
	 * If the user is allowed to view another players shop transaction history
	 */
	public static boolean isAllowedToViewShopTransactionsOther(Permissible player) {
		return isOperator(player) || player.hasPermission("shop.transactions.other");
	}
	
	/**
	 * If the user is allowed to change the settings of their own shop
	 */
	public static boolean isAllowedToChangeSettings(Permissible player) {return isOperator(player) || player.hasPermission("shop.settings");}
	
	/**
	 * If the user is allowed to change the settings of another players shop
	 */
	public static boolean isAllowedToChangeSettingsOther(Permissible player) {
		return isOperator(player) || player.hasPermission("shop.settings.other");
	}
	
	/**
	 * If the user is allowed to change the list of banned players for their own shop
	 */
	public static boolean isAllowedToChangeShopBans(Permissible player) {
		return isOperator(player) || player.hasPermission("shop.ban");
		
	}
	
	/**
	 * If the user is allowed to change the list of banned players for another player's shop
	 */
	public static boolean isAllowedToChangeShopBansOther(Permissible player) {
		return isOperator(player) || player.hasPermission("shop.ban.other");
	}
	
	/**
	 * If the user is allowed to change the list of trusted players for their own shop
	 */
	public static boolean isAllowedToChangeTrustShops(Permissible player) {
		return isOperator(player) || player.hasPermission("shop.trust");
	}
	
	/**
	 * If the user is allowed to change the list of trusted players for their another player's shop
	 */
	public static boolean isAllowedToChangeTrustShopsOther(Permissible player) {
		return isOperator(player) || player.hasPermission("shop.trust.other");
	}
	
	/**
	 * If the user is can bypass being banned from a shop
	 */
	public static boolean canBypassBan(Permissible player) {
		return isOperator(player) || player.hasPermission("shop.ban.bypass");
	}
	
	/**
	 *
	 * @param player the player to check.
	 * @return all shop types the player is allowed to build
	 */
	public static List<TradeType> getBuildableShopTypes(Permissible player) {
		List<TradeType> typeList = new ArrayList<>(Arrays.asList(TradeType.values()));
		if(isOperator(player)){
			return typeList;
		} else {
			typeList.remove(TradeType.GAMBLE);
		}
		
		if(player.hasPermission("shop.create")){
			return typeList;
		}
		
		typeList.removeIf(type -> !player.hasPermission("shop.create." + type.toString()));
		return typeList;
	}
	
	/**
	 * @param player the player to check for
	 * @return how many shops the player can build total (does not take already built shops into account)
	 */
	public static int getShopBuildLimit(Permissible player) {
		if(player.isOp()){
			return 99999;
		}
		int baseBuildLimit = 0;
		int extraBuildLimit = 0;
		Set<PermissionAttachmentInfo> permissions = player.getEffectivePermissions();
		
		// calculate base buildlimit permission first (highest number)
		for(PermissionAttachmentInfo permInfo : permissions){
			String perm = permInfo.getPermission();
			// Skip if not a shop permission
			if(!perm.startsWith("shop.")){
				continue;
			}
			
			// If it's a base build limit permission, parse the number
			int value;
			try{
				value = Integer.parseInt(perm.substring(perm.lastIndexOf(".") + 1));
			} catch(NumberFormatException _){
				continue;
			}
			if(perm.startsWith("shop.buildlimit.")){
				if(value > baseBuildLimit){
					baseBuildLimit = value;
				}
			}
			
			// If it's an extra build limit permission, parse the number
			else if(perm.startsWith("shop.buildlimitextra.")){
				extraBuildLimit += value;
				
			}
		}
		return baseBuildLimit + extraBuildLimit;
	}
	
	/**
	 * Get all shops this player owns
	 */
	public static List<AbstractShop> getShops(UUID uuid) {
		return shopManager().getShops(uuid);
	}
	
	@Internal
	public void setExperience(int experience) {
		this.experience = experience;
	}
	
	public void recordPurchase(UUID tradeId, long timestamp, int multiplier) {
		totalPurchasesPerShop.merge(tradeId, multiplier, Integer::sum);
		lastPurchaseTimePerShop.put(tradeId, timestamp);
	}
	
	public int getPurchaseCount(AbstractShop.TradeOffer trade) {
		return totalPurchasesPerShop.getOrDefault(trade.getTradeId(), 0);
	}
	
	public long getLastPurchaseTime(AbstractShop.TradeOffer trade) {
		return lastPurchaseTimePerShop.getOrDefault(trade.getTradeId(), 0L);
	}
}
