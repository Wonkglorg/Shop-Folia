package com.wonkglorg.minecraft.shop.config;

import com.wonkglorg.minecraft.config.types.Config;
import com.wonkglorg.minecraft.shop.ShopPlugin;
import static com.wonkglorg.minecraft.shop.ShopPlugin.logger;
import com.wonkglorg.minecraft.shop.item.ItemNameFormat;
import static com.wonkglorg.minecraft.shop.item.ItemNameFormat.CUSTOM_NAME;
import static com.wonkglorg.minecraft.shop.item.ItemNameFormat.DISPLAY_NAME;
import com.wonkglorg.minecraft.shop.item.ItemNameFormat.FormatUse;
import static com.wonkglorg.minecraft.shop.item.ItemNameFormat.ITEM_NAME;
import static com.wonkglorg.minecraft.shop.item.ItemNameFormat.MATERIAL_NAME;
import static com.wonkglorg.minecraft.shop.item.ItemNameFormat.valueOf;
import static com.wonkglorg.minecraft.shop.item.ItemNameFormat.values;
import com.wonkglorg.minecraft.shop.shop.ShopAction;
import com.wonkglorg.minecraft.shop.shop.creation.vendor.sign.SignCreationLayoutParser;
import com.wonkglorg.minecraft.shop.shop.vendor.sign.ShopChestClickType;
import com.wonkglorg.minecraft.shop.shop.vendor.sign.display.DisplayType;
import com.wonkglorg.minecraft.shop.util.CurrencyType;
import lombok.Getter;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

public class SettingsConfig extends Config{
	/**
	 * The log level to use for console outputs
	 */
	@Getter
	private @Nullable String logLevel;
	// =================================================================== //
	//                      CURRENCY AND ECONOMY                           //
	// =================================================================== //
	/**
	 * The type of currency to use on the server
	 */
	@Getter
	private CurrencyType currencyType;
	/**
	 * Price suffix mappings
	 */
	@Getter
	private TreeMap<Double, String> priceSuffixes = new TreeMap<>();
	// =================================================================== //
	//                           SHOP                                      //
	// =================================================================== //
	/**
	 * If the materials should be displayed in the clients language
	 */
	@Getter
	private boolean useLocalizedMaterials;
	/**
	 * Allows for shop owners to use their own shops
	 */
	@Getter
	private boolean allowUseOwnShop;
	
	/**
	 * If condensed currencies should be allowed for usage when transacting with a shop, defined in {@link ItemConfig#getCurrencyDenominations()}
	 */
	@Getter
	private boolean allowUseCondensedCurrencyForShop;
	
	/**
	 * If sneaking is required to destroy a shop
	 */
	@Getter
	private boolean destroyShopRequiresSneak;
	
	/**
	 * If the player should receive notifications about offline sales when they join
	 */
	@Getter
	private boolean sendOfflineTransactionsOnJoin;
	
	/**
	 * How long to wait before sending another notification to the shop owner if their shop is out of stock on transaction
	 */
	@Getter
	private long ownerOutOfStockCooldownTime;
	/**
	 * How long group messages by after the first purchase happened until the owner is informed about all of them at once
	 */
	@Getter
	private long ownerTransactionGroupingTime;
	
	/**
	 * If a trusted player can open the shop chest
	 */
	@Getter
	private boolean allowTrustedPlayerOpenShop;
	
	/**
	 * If a trusted player can view the shops history
	 */
	@Getter
	private boolean allowTrustedPlayerViewHistory;
	
	/**
	 * If a trusted player can change the shops settings
	 */
	@Getter
	private boolean allowTrustedPlayerChangeSettings;
	
	/**
	 * The currency cost when creating a shop
	 */
	@Getter
	private double creationCost;
	/**
	 * The currency cost when destroying a shop
	 */
	@Getter
	private double destructionCost;
	/**
	 * If the cost for creating the shop should be returned on destruction
	 */
	@Getter
	private boolean returnCreationCost;
	
	/**
	 * The default display new shops spawn with
	 */
	@Getter
	private DisplayType displayTypeDefault;
	
	/**
	 * The cycling order of displays
	 */
	@Getter
	private DisplayType[] displayCycle;
	
	/**
	 * If the itemframe should glow on shop displays
	 */
	@Getter
	private boolean displayGlowingItemFrame;
	/**
	 * If the shop sign should be made glowing
	 */
	@Getter
	private boolean signGlowingSignText;
	/**
	 * If the shop sign should be auto waxed
	 */
	@Getter
	private boolean signWaxed;
	
	// =================================================================== //
	//                         SHOP INTERACTIONS                           //
	// =================================================================== //
	/**
	 * Mappings for actions on a shop
	 */
	@Getter
	private Map<ShopChestClickType, ShopAction> clickTypeActionMap = new EnumMap<>(ShopChestClickType.class);
	
	/**
	 * If {@link ShopAction#VIEW_DETAILS} should also print out the shop history for owners
	 */
	@Getter
	private boolean printHistoryWithShopInfo;
	/**
	 * Play sounds on shop interactions
	 */
	@Getter
	private boolean playSounds;
	/**
	 * Play particle effects on shop interactions
	 */
	@Getter
	private boolean playEffects;
	
	@Getter
	private ShopSettings shopSettings = new ShopSettings();
	// =================================================================== //
	//                                FILTERS                              //
	// =================================================================== //
	/**
	 * No shops can be created in these worlds
	 */
	@Getter
	private @NotNull List<String> worldBlackList = new ArrayList<>();
	/**
	 * What containers are valid shop containers
	 */
	@Getter
	private Set<Material> enabledContainers;
	
	/**
	 * No shop can be created with this material
	 */
	@Getter
	private List<Material> blacklistMaterials = new ArrayList<>();
	/**
	 * Only shops with this material can be created
	 */
	@Getter
	private List<Material> whitelistMaterials = new ArrayList<>();
	
	/**
	 * The item name formatting options
	 */
	@Getter
	private ItemNameFormatSettings itemNameFormatSettings = new ItemNameFormatSettings();
	
	// =================================================================== //
	//                   SHOP PERFORMANCE OPTIMIZATIONS                    //
	// =================================================================== //
	
	/**
	 * How quick {@link com.wonkglorg.minecraft.shop.manager.client.ShopClientManager} shop checks should happen (in ticks)
	 */
	@Getter
	private long shopProcessInterval;
	
	/**
	 * How many players should be processed per {@link #shopProcessInterval} tick update
	 */
	@Getter
	private int shopProcessBucketSize;
	/**
	 * How far a player has to move before display recalculations can happen
	 */
	@Getter
	private double shopProcessMovementThreshold;
	/**
	 * Gets the maximum distance in chunks at which shops will send visual updates to players.
	 */
	@Getter
	private int maxShopProcessingDistanceChunks;
	/**
	 * Gets the maximum distance in blocks at which shops will send visual updates to players, inherited from {@link #maxShopProcessingDistanceChunks}.
	 */
	@Getter
	private int maxShopProcessingDistanceBlocks;
	
	/**
	 * If the database should be vacuumed on plugin load.
	 */
	@Getter
	private boolean vacuumDatabase;
	
	// =================================================================== //
	//                               MIGRATION                             //
	// =================================================================== //
	
	/**
	 * If data from the old shop plugin should be migrated on the next startup
	 */
	@Getter
	private boolean migrateOldData;
	
	public SettingsConfig() {
		super(ShopPlugin.getPlugin(), Path.of("config.yml"));
		reload();
	}
	
	public void reload() {
		silentLoad();
		logLevel = getString("log-level");
		//todo:mjd compare the current currency to the one last logged in the db and update the action if it differs.
		currencyType = CurrencyType.fromValue(getString("currency.type", "ITEM"));
		
		priceSuffixes = new TreeMap<>();
		for(String suffixKey : getConfigurationSection("price-suffixes").getKeys(false)){
			double suffixValue = getDouble("price-suffixes." + suffixKey + "");
			priceSuffixes.put(suffixValue, suffixKey);
		}
		
		useLocalizedMaterials = getBoolean("use-localized-material-names");
		allowUseOwnShop = getBoolean("allow-use-own-shop");
		allowUseCondensedCurrencyForShop = getBoolean("allow-use-condensed-currency-for-shop");
		destroyShopRequiresSneak = getBoolean("destroy-shop-requires-sneak");
		sendOfflineTransactionsOnJoin = getBoolean("show-offline-transactions-on-join", false);
		ownerOutOfStockCooldownTime = getLong("owner-out-of-stock-cooldown-time", 1000);
		ownerTransactionGroupingTime = getLong("owner-transaction-grouping-time", 0);
		
		creationCost = getDouble("cost.create");
		destructionCost = getDouble("cost.destroy");
		returnCreationCost = getBoolean("cost.return-creation-cost");
		
		allowTrustedPlayerOpenShop = getBoolean("trust.open-shop");
		allowTrustedPlayerViewHistory = getBoolean("trust.shop-history");
		allowTrustedPlayerChangeSettings = getBoolean("trust.change-shop-settings");
		
		displayTypeDefault = DisplayType.fromValue(getString("display.type"));
		
		List<String> cycle = getStringList("display.cycle");
		if(cycle.isEmpty()){
			for(DisplayType dt : DisplayType.values()){
				cycle.add(dt.name());
			}
		}
		
		displayCycle = new DisplayType[cycle.size()];
		for(int i = 0; i < cycle.size(); i++){
			displayCycle[i] = DisplayType.fromValue(cycle.get(i));
		}
		displayGlowingItemFrame = getBoolean("display.glowing-item-frame");
		signGlowingSignText = getBoolean("sign.glowing-sign-text");
		signWaxed = getBoolean("sign.waxed-sign");
		
		for(var action : getStringList("mappings.transact-with-shop")){
			clickTypeActionMap.put(ShopChestClickType.valueOf(action), ShopAction.TRANSACT);
		}
		for(var action : getStringList("mappings.transact-with-shop-full-stack")){
			clickTypeActionMap.put(ShopChestClickType.valueOf(action), ShopAction.TRANSACT_FULL_STACK);
		}
		
		for(var action : getStringList("mappings.view-shop-details")){
			clickTypeActionMap.put(ShopChestClickType.valueOf(action), ShopAction.VIEW_DETAILS);
		}
		for(var action : getStringList("mappings.cycle-shop-display")){
			clickTypeActionMap.put(ShopChestClickType.valueOf(action), ShopAction.CYCLE_DISPLAY);
		}
		for(var action : getStringList("mappings.open-shop-settings")){
			clickTypeActionMap.put(ShopChestClickType.valueOf(action), ShopAction.OPEN_SETTINGS);
		}
		
		printHistoryWithShopInfo = getBoolean("print-history-with-shop-details");
		playSounds = getBoolean("play-sounds");
		playEffects = getBoolean("play-effects");
		
		shopSettings.reload(getConfigurationSection("shop.settings"));
		
		worldBlackList.addAll(getStringList("world-blacklist"));
		
		enabledContainers = new HashSet<>();
		for(String materialString : getStringList("enabled-containers")){
			try{
				enabledContainers.add(Material.valueOf(materialString));
			} catch(IllegalArgumentException _){
				logger().warning("Invalid container material config definition " + materialString);
			}
		}
		
		blacklistMaterials.clear();
		whitelistMaterials.clear();
		if(contains("material-blacklist")){
			for(var material : getStringList("material-blacklist")){
				try{
					blacklistMaterials.add(Material.valueOf(material));
				} catch(IllegalArgumentException _){
					logger.warning("Invalid blacklist material:" + material);
				}
			}
		}
		
		if(contains("material-whitelist")){
			for(var material : getStringList("material-whitelist")){
				try{
					whitelistMaterials.add(Material.valueOf(material));
				} catch(IllegalArgumentException _){
					logger.warning("Invalid whitelist material:" + material);
				}
			}
		}
		
		itemNameFormatSettings.reload(getConfigurationSection("format"));
		
		SignCreationLayoutParser.reload(getConfigurationSection("creation-layout"));
		
		// Load shop display optimization settings
		shopProcessInterval = getLong("shop-process-interval-ticks", 10);
		shopProcessBucketSize = getInt("shop-process-bucket-size", 50);
		
		shopProcessMovementThreshold = getDouble("shop-process-movement-threshold", 3.0);
		
		maxShopProcessingDistanceChunks = getInt("max-shop-processing-distance-chunks", 1);
		maxShopProcessingDistanceBlocks = maxShopProcessingDistanceChunks * 16;
		vacuumDatabase = getBoolean("vacuum-database", false);
		
		migrateOldData = getBoolean("migrate-old-data");
	}
	
	/**
	 * If the item is allowed by the black / whitelist
	 */
	public boolean isValidItem(ItemStack itemStack) {
		if(itemStack == null || itemStack.getType().isAir()){
			return false;
		}
		
		if(!blacklistMaterials.isEmpty() && blacklistMaterials.contains(itemStack.getType())){
			return false;
		}
		
		return whitelistMaterials.isEmpty() || whitelistMaterials.contains(itemStack.getType());
	}
	
	public ShopAction getShopAction(ShopChestClickType type) {
		return clickTypeActionMap.get(type);
	}
	
	public void setMigrateOldData(boolean migrateOldData) {
		this.migrateOldData = migrateOldData;
		set("migrate-old-data", migrateOldData);
	}
	
	public boolean vacuumDatabase() {
		return vacuumDatabase;
	}
	
	public static class ShopSettings{
		@Getter
		private boolean transactionLimitEnabled;
		@Getter
		private int transactionLimitDefault;
		@Getter
		private boolean transactionCooldownEnabled;
		@Getter
		private long transactionCooldownDefault;
		@Getter
		private boolean outOfStockNotificationEnabled;
		@Getter
		private boolean isOutOfStockNotificationDefault;
		@Getter
		private boolean transactionNotificationEnabled;
		@Getter
		private boolean transactionNotificationDefault;
		@Getter
		private boolean customItemUpdaterEnabled;
		@Getter
		private boolean customItemUpdaterDefault;
		
		@Getter
		private boolean condenseCurrencyEnabled;
		@Getter
		private boolean condenseCurrencyDefault;
		
		public void reload(ConfigurationSection section) {
			transactionLimitEnabled = section.getBoolean("transaction-limit.enabled");
			transactionLimitDefault = section.getInt("transaction-limit.default-value");
			
			transactionCooldownEnabled = section.getBoolean("transaction-cooldown.enabled");
			transactionCooldownDefault = section.getLong("transaction-cooldown.default-value");
			
			outOfStockNotificationEnabled = section.getBoolean("out-of-stock-notification.enabled");
			isOutOfStockNotificationDefault = section.getBoolean("out-of-stock-notification.default-value");
			
			transactionNotificationEnabled = section.getBoolean("transaction-notification.enabled");
			transactionNotificationDefault = section.getBoolean("transaction-notification.default-value");
			
			customItemUpdaterEnabled = section.getBoolean("transaction-notification.enabled");
			customItemUpdaterDefault = section.getBoolean("transaction-notification.default-value");
			
			condenseCurrencyEnabled = section.getBoolean("condense-currency-in-shop.enabled");
			condenseCurrencyDefault = section.getBoolean("condense-currency-in-shop.default-value");
		}
	}
	
	public static class ItemNameFormatSettings{
		
		/**
		 * If custom names should be ignored if the item is player named when requested as {@link FormatUse#TEXT}
		 */
		@Getter
		private boolean ignorePlayerRenamedItemText;
		/**
		 * If custom names should be ignored if the item is player named when requested as {@link FormatUse#SIGN} if non are specified falls back to {@link #ignorePlayerRenamedItemText}
		 */
		@Getter
		private boolean ignorePlayerRenamedItemSign;
		/**
		 * In which order to check for a valid {@link ItemNameFormat} when using {@link FormatUse#TEXT} if non are specified falls back to {@link #textOrder}
		 */
		@Getter
		private List<ItemNameFormat> signOrder = new ArrayList<>();
		/**
		 * Which ItemNameFormats should be stripped when using {@link FormatUse#SIGN} if non are specified falls back to {@link #stripTextFormatting}
		 */
		@Getter
		private Set<ItemNameFormat> stripSignFormatting = new HashSet<>();
		/**
		 * In which order to check for a valid {@link ItemNameFormat} when using {@link FormatUse#TEXT}
		 */
		@Getter
		private List<ItemNameFormat> textOrder = new ArrayList<>();
		/**
		 * Which ItemNameFormats should be stripped when using {@link FormatUse#TEXT}
		 */
		@Getter
		private Set<ItemNameFormat> stripTextFormatting = new HashSet<>();
		
		//todo redo config to be per Shop type rather than one mixed with all stuff. also rename values here they changed.
		
		/**
		 * returns the matching formatter to use for the given item
		 *
		 * @return the formatter or the default {@link ItemNameFormat#MATERIAL_NAME} formatter
		 */
		public ItemNameFormat getMatchingFormatter(ItemStack itemStack, FormatUse formatUse) {
			ItemMeta meta = itemStack.getItemMeta();
			if(meta == null){
				return MATERIAL_NAME;
			}
			List<ItemNameFormat> order = getFormattingOrder(formatUse);
			if(order.isEmpty()){
				return MATERIAL_NAME;
			}
			for(var format : order){
				if(format.canBeUsedOn(formatUse, meta)){
					return format;
				}
			}
			return MATERIAL_NAME;
		}
		
		/**
		 * Gets the formatting order used for the given format use
		 */
		public List<ItemNameFormat> getFormattingOrder(FormatUse formatUse) {
			switch(formatUse) {
				case SIGN:
					if(!signOrder.isEmpty()){
						return signOrder;
					}
				
				case TEXT:
					return textOrder;
				
				default:
					return Collections.emptyList();
			}
		}
		
		/**
		 * If player named formatting is configured to be ignored on custom named items
		 */
		public boolean getIgnorePlayerNamedFormatting(FormatUse formatUse) {
			return switch(formatUse) {
				case SIGN -> ignorePlayerRenamedItemSign;
				case TEXT -> ignorePlayerRenamedItemText;
			};
		}
		
		/**
		 * If the given format should be stripped based on the provided format use
		 */
		public boolean shouldBeStripped(FormatUse formatUse, ItemNameFormat format) {
			switch(formatUse) {
				case SIGN:
					if(!stripSignFormatting.isEmpty()){
						return stripSignFormatting.contains(format);
					}
				case TEXT:
					return stripTextFormatting.contains(format);
				default:
					return false;
			}
		}
		
		public void reload(@Nullable ConfigurationSection section) {
			if(section == null){
				logger().severe("Unable to find section 'format' in config.yml");
				return;
			}
			
			ConfigurationSection textSection = section.getConfigurationSection("item-name");
			if(textSection == null){
				throw new IllegalStateException("No section 'format.item-name' found in congfig.yml");
			}
			ignorePlayerRenamedItemText = textSection.getBoolean("ignore-player-renamed-items");
			signOrder.clear();
			stripSignFormatting.clear();
			textOrder.clear();
			stripTextFormatting.clear();
			//set it to the same as the text one unless overridden below
			ignorePlayerRenamedItemSign = ignorePlayerRenamedItemText;
			
			ConfigurationSection signSection = section.getConfigurationSection("item-name-sign-override");
			if(signSection != null){
				populateSettings(signSection, signOrder, stripSignFormatting);
				if(signSection.contains("ignore-player-renamed-items")){
					ignorePlayerRenamedItemSign = signSection.getBoolean("ignore-player-renamed-items");
				}
			}
			
			populateSettings(textSection, textOrder, stripTextFormatting);
		}
		
		private void populateSettings(ConfigurationSection text, List<ItemNameFormat> textOrder, Set<ItemNameFormat> stripTextFormatting) {
			for(var order : text.getStringList("order")){
				ItemNameFormat format = fromString(order);
				if(format != null){
					textOrder.add(format);
				}
			}
			if(text.getBoolean("strip.item_name")){
				stripTextFormatting.add(ITEM_NAME);
			}
			if(text.getBoolean("strip.display_name")){
				stripTextFormatting.add(DISPLAY_NAME);
			}
			if(text.getBoolean("strip.custom_name")){
				stripTextFormatting.add(CUSTOM_NAME);
			}
			if(text.getBoolean("strip.material_name")){
				stripTextFormatting.add(MATERIAL_NAME);
			}
		}
		
		private ItemNameFormat fromString(String format) {
			if(format == null){
				return null;
			}
			format = format.toUpperCase();
			try{
				return valueOf(format.toUpperCase(Locale.ROOT));
			} catch(IllegalArgumentException e){
				logger().severe("Invalid order key '%s' expected one of:'%s'".formatted(format,
						String.join(", ", Arrays.stream(values()).map(ItemNameFormat::name).toList())));
				return null;
			}
		}
		
	}
}

