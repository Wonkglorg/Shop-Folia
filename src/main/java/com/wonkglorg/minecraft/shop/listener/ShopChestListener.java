package com.wonkglorg.minecraft.shop.listener;

import com.wonkglorg.minecraft.config.LangManager;
import com.wonkglorg.minecraft.shop.ShopPlugin;
import static com.wonkglorg.minecraft.shop.ShopPlugin.langManager;
import static com.wonkglorg.minecraft.shop.ShopPlugin.logger;
import static com.wonkglorg.minecraft.shop.ShopPlugin.shopClientManager;
import static com.wonkglorg.minecraft.shop.ShopPlugin.shopManager;
import com.wonkglorg.minecraft.shop.config.SettingsConfig;
import com.wonkglorg.minecraft.shop.event.PlayerCreateShopEvent;
import com.wonkglorg.minecraft.shop.event.PlayerDestroyShopEvent;
import com.wonkglorg.minecraft.shop.event.vendor.chest.PlayerResizeChestShopEvent;
import com.wonkglorg.minecraft.shop.manager.PlayerManager;
import com.wonkglorg.minecraft.shop.manager.PlayerNameCache;
import com.wonkglorg.minecraft.shop.manager.ShopManager;
import com.wonkglorg.minecraft.shop.manager.client.SignUpdateHandler;
import static com.wonkglorg.minecraft.shop.manager.player.PlayerProfile.isAllowedToDestroyShop;
import static com.wonkglorg.minecraft.shop.manager.player.PlayerProfile.isAllowedToDestroyShopOther;
import static com.wonkglorg.minecraft.shop.manager.player.PlayerProfile.isOperator;
import com.wonkglorg.minecraft.shop.shop.vendor.chest.AbstractChestShop;
import com.wonkglorg.minecraft.shop.shop.ShopActionType;
import com.wonkglorg.minecraft.shop.shop.vendor.chest.ShopChestClickType;
import com.wonkglorg.minecraft.shop.shop.TradeState;
import com.wonkglorg.minecraft.shop.shop.TradeType;
import static com.wonkglorg.minecraft.shop.shop.creation.CreationValidationResult.SUCCESS;
import com.wonkglorg.minecraft.shop.shop.creation.ShopCreationProcess;
import com.wonkglorg.minecraft.shop.shop.creation.vendor.chest.SignCreationLayoutParser;
import com.wonkglorg.minecraft.shop.shop.creation.vendor.chest.SignCreationProcess;
import com.wonkglorg.minecraft.shop.shop.vendor.chest.display.DisplayType;
import com.wonkglorg.minecraft.shop.shop.transaction.party.PlayerTransactionParty;
import static com.wonkglorg.minecraft.shop.util.ChestUtil.getOtherChestDirection;
import com.wonkglorg.minecraft.shop.util.CurrencyType;
import com.wonkglorg.minecraft.shop.util.ShopLogger;
import com.wonkglorg.minecraft.util.Components;
import lombok.extern.slf4j.Slf4j;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Tag;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.Container;
import org.bukkit.block.DoubleChest;
import org.bukkit.block.Sign;
import org.bukkit.block.data.type.Chest;
import org.bukkit.block.data.type.Chest.Type;
import org.bukkit.block.data.type.WallSign;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockFromToEvent;
import org.bukkit.event.block.BlockPistonExtendEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.block.SignChangeEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.player.PlayerBucketEmptyEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.world.ChunkLoadEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.jspecify.annotations.NonNull;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Slf4j
public class ShopChestListener implements Listener{
	
	private final ShopPlugin plugin;
	private final LangManager lang;
	private final SettingsConfig settingsConfig;
	private final ShopManager shopManager;
	private final ShopLogger logger;
	
	public ShopChestListener(ShopPlugin instance) {
		plugin = instance;
		lang = langManager();
		settingsConfig = plugin.getSettingsConfig();
		shopManager = shopManager();
		logger = logger();
	}
	
	@EventHandler(priority = EventPriority.HIGHEST)
	public void onShopCreation(SignChangeEvent event) {
		final Block block = event.getBlock();
		final Player player = event.getPlayer();
		logger.debug("====POTENTIAL SHOP CREATION START====");
		logger.debug("Player " + player.getName() + " writing on sign");
		
		if(!(block.getBlockData() instanceof WallSign wallSign)){
			logger.debug("Sign is not a wall sign");
			logger.debug("====POTENTIAL SHOP CREATION CANCEL====");
			return;
		}
		
		Sign sign = (Sign) block.getState();
		
		BlockFace signDirection = wallSign.getFacing();
		Block chest = block.getRelative(signDirection.getOppositeFace());
		
		if(!shopManager.isAllowedContainer(chest)){
			logger.debug("Container is not allowed shop");
			logger.debug("====POTENTIAL SHOP CREATION CANCEL====");
			return;
		}
		
		if(shopManager.isCreatingShop(player)){
			logger.debug("CANCEL: Player already creating shop");
			logger.debug("====POTENTIAL SHOP CREATION CANCEL====");
			//player is already creating another shop do nothing here
			return;
		}
		
		//no creation word is present not a shop creation.
		String firstLine = Components.toPlainText(event.line(0)).toLowerCase();
		if(!SignCreationLayoutParser.hasFirstLine(firstLine)){
			logger.debug("Sign Text first line does not match any valid permutation defined");
			logger.debug("====POTENTIAL SHOP CREATION CANCEL====");
			return;
		}
		
		if(shopManager.getShopIfPrimaryContainer(chest.getLocation()) != null){
			logger.debug("Container is already a registered shop");
			logger.debug("====SHOP CREATION CANCEL====");
			lang.request("interaction.issues.create.initialize-chest-other").sendToAudience(player);
			event.setCancelled(true);
			return;
		}
		
		final SignCreationProcess process = new SignCreationProcess(player, sign, chest, signDirection);
		if(!process.readSignLines(event.lines())){
			logger.debug("Error reading sign lines");
			logger.debug("====SHOP CREATION CANCEL====");
			return;
		}
		
		var result = process.validateProcess();
		
		if(result != SUCCESS){
			switch(result) {
				case NO_DATA -> {
				
				}
				case DIMENSION_BLACKLIST -> lang.request("interaction.issues.create.world-blacklist").sendToAudience(player);
				case LACKS_CREATION_PERMISSION -> lang.request("permission.error.create-type")
													  .replace("%shop-type%", process.getType().toString())
													  .sendToAudience(player);
				case LACKS_ADMIN_CREATION_PERMISSION -> { //just do nothing
				}
				case SHOP_LIMIT_REACHED -> lang.request("permission.error.buildLimit").sendToAudience(player);
				case INSUFFICIENT_FUNDS -> lang.request("interaction.issues.create.insufficient-funds").sendToAudience(player);
			}
			logger.debug("====SHOP CREATION CANCEL====");
			return;
		}
		
		logger.debug("Sending Shop Creation Event");
		PlayerCreateShopEvent e = new PlayerCreateShopEvent(player, process.toImmutableProgress());
		ShopPlugin.getPlugin().getServer().getPluginManager().callEvent(e);
		if(e.isCancelled()){
			logger.debug("Event was cancelled by third party plugin");
			logger.debug("====SHOP CREATION CANCEL====");
			e.setCancelled(true);
			return;
		}
		shopManager.getDatabase().logAction(player, process.getShopId(), ShopActionType.CREATE);
		
		if(process.getType() == TradeType.GAMBLE){
			event.setCancelled(true);
			if(shopManager.shopInitialisation(process, player, ShopPlugin.getPlugin().getItemConfig().getGambleDisplayItem())){
				logger.debug("=====SHOP CREATION SUCCESS====");
			} else {
				logger.debug("====SHOP CREATION CANCEL====");
			}
			return;
		}
		
		shopManager.addPlayerShopCreation(player, process);
		process.updateSignText();
		lang.request("interaction.success." + process.getType() + ".initialize").sendToAudience(player);
		logger.debug("=====SHOP CREATION SUCCESS====");
	}
	
	@EventHandler
	public void onShopInitialisation(PlayerInteractEvent event) {
		
		if(event.getHand() != EquipmentSlot.HAND){
			return; //only check main hand.
		}
		
		if(event.getAction() != Action.LEFT_CLICK_BLOCK){
			return;
		}
		
		final Block clicked = event.getClickedBlock();
		
		if(clicked == null){
			logger.debug("Click was not a block");
			return;
		}
		
		final Player player = event.getPlayer();
		
		if(!shopManager.isCreatingShop(player)){
			logger.debug("Player is not in active shop creation");
			return;
		}
		
		logger.debug("====SHOP INITIALISATION START====");
		if(!(clicked.getBlockData() instanceof WallSign)){
			logger.debug("Sign is not a wall sign");
			logger.debug("====SHOP INITIALISATION CANCEL====");
			return;
		}
		
		ShopCreationProcess process = shopManager.getShopCreationProcess(player);
		
		if(!(process instanceof SignCreationProcess signProcess)){
			logger.debug("Current player process is not a sign process");
			logger.debug("====SHOP INITIALISATION CANCEL====");
			return;
		}
		
		logger.debug("Current player process data: " + process);
		
		if(!process.getSign().getLocation().equals(event.getClickedBlock().getLocation())){
			logger.debug("Click was not on the shop creations sign");
			logger.debug("====SHOP INITIALISATION CANCEL====");
			return;
		}
		
		//creative selection listener will handle if item is null
		ItemStack item = event.getItem();
		if(item == null || item.getType() == Material.AIR){
			logger.debug("Air is not an allowed item");
			logger.debug("====SHOP INITIALISATION CANCEL====");
			return;
		}
		//clone item instead of referencing the original some auto swap mods can influence this afterwards
		item = item.clone();
		
		logger.debug("Clicked using " + item);
		event.setCancelled(true);
		if(shopManager.shopInitialisation(signProcess, player, item)){
			logger.debug("====SHOP INITIALISATION DONE====");
		} else {
			logger.debug("====SHOP INITIALISATION CANCEL====");
		}
	}
	
	/**
	 * Prevents the item display from flowing away or otherwise being affected by fluids flowing (if there ever will be a way to disable {@link DisplayType#ITEM} and {@link DisplayType#GLASS_CASE}'s spawned itemstack from being immune to pushing this can be removed)
	 */
	@EventHandler
	public void onWaterFlow(BlockFromToEvent event) {
		AbstractChestShop shop = shopManager().getShopByContainer(event.getToBlock().getRelative(BlockFace.DOWN));
		if(shop != null){
			event.setCancelled(true);
		}
	}
	
	/**
	 * Prevents any piston movement from interfering with shop signs or shop containers
	 */
	@EventHandler
	public void onPistonExtend(BlockPistonExtendEvent event) {
		if(isPushedBlockPartOfShop(event.getBlock(), event.getDirection())){
			event.setCancelled(true);
			return;
		}
		
		for(Block pushedBlock : event.getBlocks()){
			if(isPushedBlockPartOfShop(pushedBlock, event.getDirection())){
				event.setCancelled(true);
				return;
			}
		}
	}
	
	@EventHandler(priority = EventPriority.HIGH)
	public void onBlockPlace(BlockPlaceEvent event) {
		AbstractChestShop shop = shopManager().getShopByContainer(event.getBlock().getRelative(BlockFace.DOWN));
		if(shop != null && shop.getDisplay().getType() != DisplayType.NONE){
			event.setCancelled(true);
		}
	}
	
	private static final Set<Material> SIGNS = Arrays.stream(Material.values())
													 .filter(Tag.WALL_SIGNS::isTagged)
													 .collect(Collectors.toUnmodifiableSet());
	
	@EventHandler
	public void onExplosion(EntityExplodeEvent event) {
		//save all potential shop blocks
		Iterator<Block> blockIterator = event.blockList().iterator();
		AbstractChestShop shop = null;
		while(blockIterator.hasNext()){
			Block block = blockIterator.next();
			if(SIGNS.contains(block.getType())){
				shop = shopManager.getShopBySign(block.getLocation());
			} else if(shopManager.isAllowedContainer(block)){
				shop = shopManager.getShopByContainer(block);
			}
			
			if(shop != null){
				blockIterator.remove();
			}
		}
	}
	
	@EventHandler
	public void onHopperPlacementShop(BlockPlaceEvent event) {
		Block b = event.getBlockPlaced();
		Player player = event.getPlayer();
		
		if(b.getType() == Material.HOPPER){
			//if below or above is a shop cancel event if not owner.
			AbstractChestShop shop = shopManager.getShopByContainer(b.getRelative(BlockFace.UP));
			if(shop != null){
				if(!player.isOp() && !shop.isOwner(player.getUniqueId())){
					event.setCancelled(true);
				}
			}
			shop = shopManager.getShopByContainer(b.getRelative(BlockFace.DOWN));
			if(shop != null){
				if(!player.isOp() && !shop.isOwner(player.getUniqueId())){
					event.setCancelled(true);
				}
			}
		}
	}
	
	@EventHandler
	public void onLogout(PlayerQuitEvent event) {
		Player player = event.getPlayer();
		PlayerManager.removeProfile(player);
		shopManager.getShopClientManager().handlePlayerQuit(player);
		shopManager.getDatabase().setPlayerLastSeen(player.getUniqueId(), System.currentTimeMillis());
	}
	
	@EventHandler
	public void onChunkLoad(ChunkLoadEvent event) {
		shopManager.processUnloadedShopsInChunk(event.getChunk());
	}
	
	@EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
	public void onShopDestroy(BlockBreakEvent event) {
		Block b = event.getBlock();
		Player player = event.getPlayer();
		
		if(b.getBlockData() instanceof WallSign){
			AbstractChestShop shop = shopManager.getShopBySign(b.getLocation());
			if(shop == null){
				var process = shopManager.getShopCreationProcessForSign(b.getLocation());
				if(process == null){
					logger.debug("Broken sign is not a shop in creation process");
					return;
				}
				if(!process.getPlayerUUID().equals(event.getPlayer().getUniqueId())){
					logger.debug("Broken sign was in shop creation process by another player, cancelling");
					event.setCancelled(true);
					return;
				}
				//this only happens if the shop sign in initialisation is either clicked with a blacklisted item or an empty hand, the event onShopInitialisation takes priority to this and resolves the sign with the clicked item in process
				shopManager.cancelShopCreationProcess(player);
				return;
			}
			breakShopSign(event, shop);
			return;
		}
		
		if(shopManager.isAllowedContainer(b)){
			// Shop will not exist in ShopHandler if it is in the middle of a shop creation process
			// protect shops that are in the middle of a shop creation process from being destroyed
			if(shopManager.isContainerInShopCreationProcess(b.getLocation())){
				lang.request("interaction.issues.destroy.uninitialized-chest").sendToAudience(player);
				event.setCancelled(true); // don't break chest
				return;
			}
			
			AbstractChestShop shop = shopManager.getShopByContainer(b);
			if(shop == null){
				return;
			}
			breakShopContainer(event, shop);
		}
	}
	
	@EventHandler
	public void onShopContainerExpansion(BlockPlaceEvent event) {
		Block b = event.getBlockPlaced();
		Player player = event.getPlayer();
		
		//not whitelisted by the config
		if(!shopManager.isAllowedContainer(b)){
			return;
		}
		
		//only chests can be expanded
		if(!(b.getBlockData() instanceof Chest placedChest)){
			return;
		}
		
		logger.debug("Player " + player.getName() + "placing chest");
		
		//its a single chest after placement, no need to further check
		if(placedChest.getType() == Type.SINGLE){
			logger.debug("Chest is single chest no expansion check");
			return;
		}
		
		//calculate the other half of the chest if its a double chest
		BlockFace otherChestDirection = getOtherChestDirection(placedChest.getType(), placedChest.getFacing());
		logger.debug("Other chest direction");
		
		if(otherChestDirection == null){
			return;
		}
		
		Block otherChest = b.getRelative(otherChestDirection);
		
		AbstractChestShop shop = shopManager.getShopByContainer(otherChest);
		
		//check if a shop is there and if its the same chest type (should not be the case but just in case)
		if(shop == null || (b.getType() != shop.getContainerLocation().getBlock().getType())){
			logger.debug("Other chest half is not a container");
			return;
		}
		
		// if placer is not owner and not op they are not allowed to place it
		if(!shop.isOwner(player.getUniqueId()) && !isOperator(player)){
			logger.debug("Shop owner is not same as placing player, cancel");
			event.setCancelled(true);
			return;
		}
		
		logger.debug("Call resize event");
		Location location = b.getLocation();
		PlayerResizeChestShopEvent resizeEvent = new PlayerResizeChestShopEvent(player, shop, location, true);
		Bukkit.getPluginManager().callEvent(resizeEvent);
		
		if(resizeEvent.isCancelled()){
			logger.debug("Resize was cancelled by external plugin");
			event.setCancelled(true);
		}
		shop.addSecondaryContainerLocation(location);
	}
	
	@EventHandler(priority = EventPriority.HIGHEST)
	public void onBucketEmpty(PlayerBucketEmptyEvent event) {
		if(event.isCancelled()){
			return;
		}
		
		Block b = event.getBlockClicked();
		
		if(b.getBlockData() instanceof WallSign){
			AbstractChestShop shop = shopManager.getShopBySign(b.getLocation());
			if(shop != null){
				event.setCancelled(true);
			}
		}
		Block blockToFill = event.getBlockClicked().getRelative(event.getBlockFace());
		AbstractChestShop shop = shopManager.getShopByContainer(blockToFill.getRelative(BlockFace.DOWN));
		if(shop != null){
			event.setCancelled(true);
		}
	}
	
	@EventHandler(priority = EventPriority.HIGHEST)
	public void onShopInventoryClose(InventoryCloseEvent event) {
		InventoryHolder holder = event.getInventory().getHolder();
		if(holder instanceof Container container){
			AbstractChestShop shop = shopManager.getShopByContainer(container.getBlock());
			
			if(shop != null){
				shop.updateStock();
			}
			return;
		}
		
		//double chest is its own thing and not a Container
		if(holder instanceof DoubleChest chest){
			InventoryHolder leftSide = chest.getLeftSide();
			if(leftSide == null){
				return;
			}
			Block block = leftSide.getInventory().getLocation().getBlock();
			AbstractChestShop shop = shopManager.getShopByContainer(block);
			
			if(shop != null){
				shop.updateStock();
			}
		}
		
	}
	
	@EventHandler
	public void onLogin(PlayerJoinEvent event) {
		final Player player = event.getPlayer();
		PlayerManager.loadProfile(player);
		PlayerNameCache.cacheName(player.getUniqueId(), player.getName());
		
		shopManager.getShopClientManager().handlePlayerJoin(player);
		if(!player.hasPlayedBefore()){
			return;
		}
		
		if(settingsConfig.isSendOfflineTransactionsOnJoin()){
			sendOfflineTransaction(player);
		}
	}
	
	@EventHandler(ignoreCancelled = true, priority = EventPriority.LOW)
	public void onShopSignClick(PlayerInteractEvent event) {
		//only do main hand, otherwise it fires twice
		if(event.getHand() != EquipmentSlot.HAND){
			return;
		}
		
		if(event.getAction() != Action.LEFT_CLICK_BLOCK && event.getAction() != Action.RIGHT_CLICK_BLOCK){
			return;
		}
		
		Block block = event.getClickedBlock();
		if(block == null){
			return;
		}
		
		if(!(block.getBlockData() instanceof WallSign)){
			return;
		}
		
		AbstractChestShop shop = shopManager.getShopBySign(block.getLocation());
		if(shop == null){
			return;
		}
		
		logger.debug("Player " + event.getPlayer() + " clicking shop sign " + shop);
		
		Player player = event.getPlayer();
		
		boolean actionPerformed;
		if(player.isSneaking()){
			if(event.getAction() == Action.RIGHT_CLICK_BLOCK){
				actionPerformed = shop.executeClickAction(player, ShopChestClickType.SHIFT_RIGHT_CLICK_SIGN);
			} else {
				actionPerformed = shop.executeClickAction(player, ShopChestClickType.SHIFT_LEFT_CLICK_SIGN);
			}
		} else {
			if(event.getAction() == Action.RIGHT_CLICK_BLOCK){
				actionPerformed = shop.executeClickAction(player, ShopChestClickType.RIGHT_CLICK_SIGN);
			} else {
				actionPerformed = shop.executeClickAction(player, ShopChestClickType.LEFT_CLICK_SIGN);
			}
		}
		
		if(actionPerformed){
			event.setCancelled(true);
		}
		
	}
	
	@EventHandler(priority = EventPriority.HIGHEST)
	public void onShopContainerClick(PlayerInteractEvent event) {
		//only do main hand, otherwise it fires twice
		if(event.getHand() != EquipmentSlot.HAND){
			return;
		}
		
		if(event.getAction() != Action.LEFT_CLICK_BLOCK && event.getAction() != Action.RIGHT_CLICK_BLOCK){
			return;
		}
		
		Block block = event.getClickedBlock();
		if(block == null){
			return;
		}
		
		if(!shopManager.isAllowedContainer(block)){
			return;
		}
		
		AbstractChestShop shop = shopManager.getShopByContainer(block);
		if(shop == null){
			return;
		}
		
		logger.debug("Player " + event.getPlayer() + " clicking shop container " + shop);
		logger.debug("Clicking shop container " + event.getAction());
		
		final Player player = event.getPlayer();
		switch(event.getAction()) {
			case LEFT_CLICK_BLOCK -> leftClickShopContainer(event, shop, player);
			case RIGHT_CLICK_BLOCK -> rightClickShopContainer(event, shop, player);
			default -> throw new IllegalStateException("Unexpected click action during container click event: " + event.getAction());
		}
	}
	
	private void leftClickShopContainer(PlayerInteractEvent event, AbstractChestShop shop, Player player) {
		boolean actionPerformed;
		if(player.isSneaking()){
			actionPerformed = shop.executeClickAction(player, ShopChestClickType.SHIFT_LEFT_CLICK_CHEST);
		} else {
			actionPerformed = shop.executeClickAction(player, ShopChestClickType.LEFT_CLICK_CHEST);
		}
		if(actionPerformed){
			event.setCancelled(true);
		}
	}
	
	private void rightClickShopContainer(PlayerInteractEvent event, AbstractChestShop shop, Player player) {
		if((!shopManager.isAllowedContainer(shop.getContainerLocation().getBlock())) ||
		   !(shop.getSignLocation().getBlock().getBlockData() instanceof WallSign)){
			logger.warning("Deleting Shop because chest does not exist, or sign is not exist! " + shop);
			shopManager.unregisterShop(shop);
			return;
		}
		
		//player is sneaking and clicks a chest of a shop
		if(player.isSneaking()){
			if(Tag.SIGNS.isTagged(player.getInventory().getItemInMainHand().getType())){
				logger.debug("Player trying to place sign on shop chest");
				return;
			}
			
			if(player.getInventory().getItemInMainHand().getType() == Material.HOPPER){
				if((isOperator(player) || shop.isOwner(player.getUniqueId()))){
					logger.debug("Player trying to place hopper on shop chest");
					return;
				}
			}
			
			boolean actionPerformed = shop.executeClickAction(player, ShopChestClickType.SHIFT_RIGHT_CLICK_CHEST);
			if(actionPerformed){
				event.setCancelled(true);
				// Stop processing since we cancelled the event, if no action was performed, continue with logic below
				return;
			}
			
		}
		
		if(shop.isAllowedToOpenShopChest(player)){
			//extra log message if the shop is opened via the .other permission
			if(!shop.isOwner(player.getUniqueId())){
				if(!shop.isAdmin()){
					lang.request("interaction.success." + shop.getType() + ".open-other")
						.replace("%owner%", shop.getOwner().getName())
						.sendToAudience(player);
				}
			}
			return;
		}
		
		boolean actionPerformed = shop.executeClickAction(player, ShopChestClickType.RIGHT_CLICK_CHEST);
		if(!actionPerformed){
			lang.request("permission.error.openOther").sendToAudience(player);
		}
		event.setCancelled(true);
	}
	
	//for optimisations extract the tagged materials into a set rather than checking for tags on each request
	private static final Set<Material> PISTON_AFFECTED_CONTAINER_MATERIALS = Arrays.stream(Material.values())
																				   .filter(Material::isItem)
																				   .filter(Tag.SHULKER_BOXES::isTagged)
																				   .collect(Collectors.toUnmodifiableSet());
	
	private static boolean isPushedBlockPartOfShop(Block block, BlockFace direction) {
		AbstractChestShop shop = shopManager().getShopByContainer(block.getRelative(direction).getRelative(BlockFace.DOWN));
		if(shop != null && shop.getDisplay().getType() != DisplayType.NONE){
			return true;  //prevent piston movement if the display is active and a piston tries to push the block above it
		}
		if(PISTON_AFFECTED_CONTAINER_MATERIALS.contains(block.getType())){
			shop = shopManager().getShopByContainer(block);
			if(shop != null){
				return true; //in case the container is a container that is affected by piston pushing prevent it.
			}
		}
		
		return false;
	}
	
	private void sendOfflineTransaction(Player player) {
		shopManager.getOfflineTransactions(player.getUniqueId()).thenAccept(transactions -> {
			
			if(transactions.isEmpty()){
				return;
			}
			
			Map<TradeState, List<AbstractChestShop>> grouped = new EnumMap<>(TradeState.class);
			
			long totalSpending = 0;
			long totalEarning = 0;
			
			for(var entry : transactions.entrySet()){
				UUID shopId = entry.getKey();
				long transactionCount = entry.getValue();
				
				AbstractChestShop shop = shopManager.getAllShops().get(shopId);
				
				if(shop == null || shop.getType() == TradeType.GAMBLE){
					continue;
				}
				
				grouped.computeIfAbsent(shop.getShopState(), _ -> new ArrayList<>()).add(shop);
				
				long total = (long) shop.getPrice() * transactionCount;
				
				if(shop.getType() == TradeType.BUY){
					totalSpending += total;
				} else {
					totalEarning += total;
				}
			}
			
			lang.request("transaction.offline-summary.header")
				.replace("%total-profits%", totalEarning)
				.replace("%total-spending%", totalSpending)
				.sendToAudience(player);
			
			for(TradeState type : TradeState.values()){
				
				List<AbstractChestShop> group = grouped.get(type);
				
				if(group == null || group.isEmpty()){
					continue;
				}
				
				for(var shop : group){
					var request = lang.request("transaction.offline-summary.entry." + shop.getType().toString().toLowerCase());
					
					AbstractChestShop.shopPlaceholders(request, shop, true, player);
					request.replace("%total-transactions%", transactions.get(shop.getId())).sendToAudience(player);
				}
			}
			
			lang.request("transaction.offline-summary.footer")
				.replace("%total-profits%", totalEarning)
				.replace("%total-spending%", totalSpending)
				.sendToAudience(player);
		});
	}
	
	/**
	 * Called when a shop sign is trying to be broken
	 */
	private void breakShopSign(@NonNull BlockBreakEvent event, AbstractChestShop shop) {
		Player player = event.getPlayer();
		// Disable dropping sign if its fake
		if(shop.isFakeSign()){
			event.setDropItems(false);
		}
		if(!shop.isInitialized()){
			event.setCancelled(true);
			return;
		}
		
		boolean isOwner = shop.isOwner(player.getUniqueId());
		
		if(isOwner && !isAllowedToDestroyShop(player, shop.getType())){
			logger.debug("Owner %s without permission trying to break shop container".formatted(player.getName()));
			lang.request("permission.error.destroy").replace("%shop-type%", shop.getType().toString().toLowerCase()).sendToAudience(player);
			//send an update for the sign on cancle otherwise it reverts back to the "initial sign" without the custom sending part
			shopClientManager().updateShop(SignUpdateHandler.class, shop);
			event.setCancelled(true);
			return;
		}
		
		if(!isOwner && !isAllowedToDestroyShopOther(player)){
			logger.debug("Player %s without destroy other permission trying to break shop container of %s".formatted(player.getName(),
					shop.getOwner().getName()));
			lang.request("permission.error.destroyOther").sendToAudience(player);
			shopClientManager().updateShop(SignUpdateHandler.class, shop);
			event.setCancelled(true);
			return;
		}
		
		if(settingsConfig.isDestroyShopRequiresSneak() && !player.isSneaking()){
			lang.request("interaction.issues.destroy.sign-requires-sneak").sendToAudience(player);
			shopClientManager().updateShop(SignUpdateHandler.class, shop);
			event.setCancelled(true);
			return;
		}
		
		PlayerDestroyShopEvent e = new PlayerDestroyShopEvent(player, shop);
		plugin.getServer().getPluginManager().callEvent(e);
		if(e.isCancelled()){
			shopClientManager().updateShop(SignUpdateHandler.class, shop);
			event.setCancelled(true);
			return;
		}
		
		//if no one canceled the destroy event remove any cost if one exists.
		double cost = settingsConfig.getDestructionCost();
		PlayerTransactionParty party = new PlayerTransactionParty(player);
		if(cost > 0){
			// Check for funds
			if(party.getAvailableFunds(ShopPlugin.getPlugin().getItemConfig().getCurrencyItem(), ItemStack::isSimilar) < cost){
				lang.request("interaction.issues.destroy.insufficient-funds").sendToAudience(player);
				shopClientManager().updateShop(SignUpdateHandler.class, shop);
				event.setCancelled(true);
				return;
			}
			// Remove funds
			party.remove(ShopPlugin.getPlugin().getItemConfig().getCurrencyItem(), cost, ItemStack::isSimilar);
		}
		
		shopManager.getDatabase().logAction(player, shop, ShopActionType.DESTROY);
		
		if((!shop.isAdmin()) && settingsConfig.isReturnCreationCost() && settingsConfig.getCreationCost() > 0){
			if(settingsConfig.getCurrencyType() != CurrencyType.ITEM){
				party.add(ShopPlugin.getPlugin().getItemConfig().getCurrencyItem(), settingsConfig.getCreationCost());
			} else {
				ItemStack currencyDrop = plugin.getItemConfig().getCurrencyItem().clone();
				currencyDrop.setAmount((int) settingsConfig.getCreationCost());
				shop.getContainerLocation().getWorld().dropItemNaturally(shop.getContainerLocation(), currencyDrop);
			}
		}
		if(isOwner){
			lang.request("interaction.success." + shop.getType().toString() + ".destroy").sendToAudience(player);
		} else {
			lang.request("interaction.success." + shop.getType().toString() + ".destroy-other")
				.replace("%owner%", shop.getOwner().getName())
				.sendToAudience(player);
		}
		
		//remove the whole shop registration
		shopManager.unregisterShop(shop);
	}
	
	/**
	 * Called when a shop container is being broken
	 */
	private void breakShopContainer(BlockBreakEvent event, AbstractChestShop shop) {
		Player player = event.getPlayer();
		// since we are dealing with an existing shop, cancel the event so that
		// we can explicitly "uncancel" it later if we want to allow the chest to be broken.
		event.setCancelled(true);
		
		//this is the primary container of the shop, do not allow destruction, the sign needs to be broken not the chest.
		Location blockLocation = event.getBlock().getLocation();
		
		boolean isOwner = shop.isOwner(player.getUniqueId());
		
		if(isOwner && !isAllowedToDestroyShop(player, shop.getType())){
			logger.debug("Owner %s without permission trying to break shop container".formatted(player.getName()));
			lang.request("permission.error.destroy").sendToAudience(player);
			return;
		}
		
		if(!isOwner && !isAllowedToDestroyShopOther(player)){
			logger.debug("Player %s without destroy other permission trying to break shop container of %s".formatted(player.getName(),
					shop.getOwner().getName()));
			lang.request("permission.error.destroyOther").sendToAudience(player);
			return;
		}
		
		if(shop.getContainerLocation().equals(blockLocation)){
			logger.debug("Trying to break main shop container, only destroying sign is allowed");
			lang.request("interaction.issues.destroy.chest").sendToAudience(player);
			shop.sendEffects(false, player);
			return;
		}
		
		logger.debug("Trying to downsize shop");
		PlayerResizeChestShopEvent e = new PlayerResizeChestShopEvent(player, shop, blockLocation, false);
		Bukkit.getPluginManager().callEvent(e);
		
		if(e.isCancelled()){
			logger.debug("Resize event was cancelled by third party plugin");
			event.setCancelled(true);
			return;
		}
		// Explicitly allow the chest to be broken since it is the "Expansion" chest
		// we need to uncancel the event so that the chest can be broken.
		event.setCancelled(false);
		shop.removeSecondaryContainerLocation();
	}
}