package com.wonkglorg.minecraft.shop.command;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import com.wonkglorg.minecraft.command.AbstractCommand;
import com.wonkglorg.minecraft.command.completion.Argument;
import com.wonkglorg.minecraft.command.completion.ArgumentBuilder;
import com.wonkglorg.minecraft.config.LangManager;
import com.wonkglorg.minecraft.config.lang.LangRequest;
import static com.wonkglorg.minecraft.shop.Constants.SHOP_COMMAND;
import static com.wonkglorg.minecraft.shop.Constants.SHOP_PERMISSION_COMMAND;
import static com.wonkglorg.minecraft.shop.Constants.SHOP_PERMISSION_OPERATOR;
import com.wonkglorg.minecraft.shop.ShopPlugin;
import static com.wonkglorg.minecraft.shop.ShopPlugin.logger;
import static com.wonkglorg.minecraft.shop.ShopPlugin.shopDatabase;
import static com.wonkglorg.minecraft.shop.ShopPlugin.shopManager;
import com.wonkglorg.minecraft.shop.command.subcommand.ShopLookupSubCommand;
import com.wonkglorg.minecraft.shop.command.subcommand.ShopLookupSubCommand.ShopHistoryAction;
import com.wonkglorg.minecraft.shop.item.ItemNameFormat.FormatUse;
import static com.wonkglorg.minecraft.shop.item.ItemNameFormat.itemName;
import com.wonkglorg.minecraft.shop.manager.PlayerManager;
import com.wonkglorg.minecraft.shop.manager.PlayerNameCache;
import static com.wonkglorg.minecraft.shop.manager.player.PlayerProfile.getShopBuildLimit;
import static com.wonkglorg.minecraft.shop.manager.player.PlayerProfile.isAllowedToChangeShopBans;
import static com.wonkglorg.minecraft.shop.manager.player.PlayerProfile.isAllowedToChangeShopBansOther;
import static com.wonkglorg.minecraft.shop.manager.player.PlayerProfile.isAllowedToChangeTrustShops;
import static com.wonkglorg.minecraft.shop.manager.player.PlayerProfile.isAllowedToChangeTrustShopsOther;
import static com.wonkglorg.minecraft.shop.manager.player.PlayerProfile.isOperator;
import com.wonkglorg.minecraft.shop.shop.AbstractShop;
import com.wonkglorg.minecraft.shop.shop.SingleTradeShop;
import static com.wonkglorg.minecraft.shop.shop.SingleTradeShop.shopPlaceholders;
import com.wonkglorg.minecraft.shop.shop.vendor.sign.AbstractSignShop;
import com.wonkglorg.minecraft.shop.util.CurrencyType;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import static io.papermc.paper.command.brigadier.Commands.argument;
import static io.papermc.paper.command.brigadier.Commands.literal;
import org.bukkit.Bukkit;
import org.bukkit.FluidCollisionMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.block.Block;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.RayTraceResult;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.UUID;

public class ShopCommand extends AbstractCommand{
	
	private final ShopPlugin plugin;
	private final LangManager lang;
	private final ArgumentBuilder argumentBuilder;
	private static final List<String> actions = Arrays.stream(ShopHistoryAction.values()).map(Enum::name).toList();
	
	public ShopCommand() {
		this.plugin = ShopPlugin.getPlugin();
		this.lang = ShopPlugin.langManager();
		argumentBuilder = new ArgumentBuilder(new ShopLookupSubCommand()::lookup);
		argumentBuilder.addArgument(new Argument("user", false, () -> Bukkit.getOnlinePlayers().stream().map(Player::getName).toList()));
		argumentBuilder.addArgument(new Argument("owner", false, () -> Bukkit.getOnlinePlayers().stream().map(Player::getName).toList()));
		argumentBuilder.addArgument(new Argument("transactor", false, () -> Bukkit.getOnlinePlayers().stream().map(Player::getName).toList()));
		argumentBuilder.addArgument(new Argument("radius", false, () -> List.of("10", "25", "50", "100")));
		argumentBuilder.addArgument(new Argument("action", false, () -> actions));
		argumentBuilder.addArgument(new Argument("before", false));
		argumentBuilder.addArgument(new Argument("after", false));
	}
	
	@Override
	public LiteralArgumentBuilder<CommandSourceStack> argumentBuilder() {
		//@formatter:off
		return literal(SHOP_COMMAND)
				.requires(permissions(SHOP_PERMISSION_COMMAND))
				.executes(this::usageMessage)
				.then(literal("list").executes(this::list))
				.then(literal("currency").executes(this::currency))
				.then(literal("notify")
						.executes(this::usageNotify)
						.then(literal("transaction").executes(this::notifyTransaction))
						.then(literal("stock").executes(this::notifyStock))
					 )
				.then(literal("gui").executes(this::openGui))
				.then(literal("ban")
						.then(literal("add")
								.then(suggestedArgument("player",StringArgumentType.greedyString(),Bukkit.getOnlinePlayers(),Player::getName)
										.executes(this::addBannedPlayer)))
						.then(literal("remove")
								.then(argument("player",StringArgumentType.word()).suggests(suggestBannedPlayer())
																				  .executes((this::removeBannedPlayer))))
						.then(literal("list").executes(this::showBanList))
						.executes(this::usageBan))
				.then(literal("trust")
						.then(literal("add")
								.then(suggestedArgument("player",StringArgumentType.greedyString(),Bukkit.getOnlinePlayers(),Player::getName)
										.executes(this::addTrustedPlayer)))
						.then(literal("remove")
								.then(argument("player",StringArgumentType.word()).suggests(suggestTrustedPlayer())
																				  .executes((this::removeTrustedPlayer))))
						.then(literal("list").executes(this::showTrustList))
						.executes(this::usageTrust))
				.then(literal("transactions").executes(this::showTransactions))
				.then(literal("reload").requires(permissions(SHOP_PERMISSION_OPERATOR))
						.then(literal("lang").executes(this::reloadLang))
						.then(literal("config").executes(this::reloadConfig))
						.executes(this::reload))
				.then(literal("debug").requires(permissions(SHOP_PERMISSION_OPERATOR))
					    .executes(this::debugUsage)
					    .then(literal("player").then(argument("player",StringArgumentType.string()).executes(this::debugPlayer)))
					    .then(literal("nearby")
					  		  .executes(this::debugNearby)
					  		  .then(argument("radius",IntegerArgumentType.integer(1, 32)).executes(this::debugNearby)))
					    .then(literal("location").executes(this::debugLocation))
					    .then(literal("stats").executes(this::debugStats))
						.then(literal("refill").executes(this::refillShopOnCursor))
						.then(literal("shop")
								.executes(this::debugShopOnCursor)
								.then(argument("shop-id",StringArgumentType.greedyString()).executes(this::debugShop))))
				.then(literal("setcurrency").requires(permissions(SHOP_PERMISSION_OPERATOR)).executes(this::setCurrency))
				.then(literal("setgamble").requires(permissions(SHOP_PERMISSION_OPERATOR)).executes(this::setGamble))
				.then(literal("lookup").requires(permissions("shop.lookup")).then(argumentBuilder.constructArguments()));
		//@formatter:on
	}
	
	private int openGui(CommandContext<CommandSourceStack> ctx) {
		if(!(ctx.getSource().getSender() instanceof Player player)){
			return -1;
		}
		AbstractSignShop shop = getTargetingShop(player);
		if(shop == null){
			lang.request("command.shop.gui.not-at-cursor").sendToAudience(player);
			return -1;
		}
		shop.openShopSettingsUi(player);
		return 1;
	}
	
	private int refillShopOnCursor(CommandContext<CommandSourceStack> ctx) {
		if(!(ctx.getSource().getSender() instanceof Player player)){
			return -1;
		}
		
		AbstractSignShop shop = getTargetingShop(player);
		if(shop == null){
			lang.request("command.shop.debug.refill.not-at-cursor").sendToAudience(player);
			return -1;
		}
		ItemStack stack = shop.getItemStack();
		if(stack == null){
			lang.request("command.shop.debug.refill.no-item").sendToAudience(player);
			return -1;
		}
		Inventory inventory = shop.getInventory();
		
		for(int i = 0; i < inventory.getSize(); i++){
			ItemStack existing = inventory.getItem(i);
			
			if(existing == null || existing.getType().isAir()){
				ItemStack clone = stack.clone();
				clone.setAmount(clone.getMaxStackSize());
				inventory.setItem(i, clone);
			} else if(existing.isSimilar(stack)){
				int space = existing.getMaxStackSize() - existing.getAmount();
				int amount = Math.min(space, stack.getAmount());
				
				existing.setAmount(existing.getAmount() + amount);
			}
		}
		shop.updateStock();
		lang.request("command.shop.debug.refill.success").sendToAudience(player);
		return 1;
	}
	
	private int usageBan(CommandContext<CommandSourceStack> ctx) {
		lang.request("command.shop.ban.usage").sendToAudience(ctx.getSource().getSender());
		return 1;
	}
	
	private @NotNull SuggestionProvider<CommandSourceStack> suggestBannedPlayer() {
		return (ctx, builder) -> {
			if(!(ctx.getSource().getSender() instanceof Player player)){
				return builder.buildFuture();
			}
			AbstractSignShop shop = getTargetingShop(player);
			if(shop == null){
				return builder.buildFuture();
			}
			
			if(shop.isOwner(player.getUniqueId()) && !isAllowedToChangeShopBans(player)){
				return builder.buildFuture();
			}
			
			if(!shop.isOwner(player.getUniqueId()) && !isAllowedToChangeShopBansOther(player)){
				return builder.buildFuture();
			}
			
			for(var banned : shop.getBannedPlayers()){
				builder.suggest(PlayerNameCache.getName(banned));
			}
			
			return builder.buildFuture();
		};
	}
	
	private @NotNull SuggestionProvider<CommandSourceStack> suggestTrustedPlayer() {
		return (ctx, builder) -> {
			if(!(ctx.getSource().getSender() instanceof Player player)){
				return builder.buildFuture();
			}
			AbstractSignShop shop = getTargetingShop(player);
			if(shop == null){
				return builder.buildFuture();
			}
			
			if(shop.isOwner(player.getUniqueId()) && !isAllowedToChangeTrustShops(player)){
				return builder.buildFuture();
			}
			
			if(!shop.isOwner(player.getUniqueId()) && !isAllowedToChangeTrustShopsOther(player)){
				return builder.buildFuture();
			}
			
			for(var banned : shop.getTrustedPlayers()){
				builder.suggest(PlayerNameCache.getName(banned));
			}
			
			return builder.buildFuture();
		};
	}
	
	private @Nullable AbstractSignShop getTargetingShop(Player player) {
		RayTraceResult rayTraceResult = player.rayTraceBlocks(5, FluidCollisionMode.NEVER);
		if(rayTraceResult == null){
			return null;
		}
		
		Block hitBlock = rayTraceResult.getHitBlock();
		if(hitBlock == null){
			return null;
		}
		
		AbstractSignShop shopBySign = shopManager().getShopBySign(hitBlock.getLocation());
		if(shopBySign == null){
			return shopManager().getShopByContainer(hitBlock.getLocation());
		}
		return shopBySign;
	}
	
	private int removeBannedPlayer(CommandContext<CommandSourceStack> ctx) {
		if(!(ctx.getSource().getSender() instanceof Player player)){
			return -1;
		}
		
		AbstractSignShop targetShop = getTargetingShop(player);
		if(targetShop == null){
			lang.request("command.shop.ban.no-valid-shop").sendToAudience(player);
			return -1;
		}
		
		if(targetShop.isOwner(player.getUniqueId()) && !isAllowedToChangeShopBans(player)){
			lang.request("command.shop.ban.no-permission").sendToAudience(player);
			return -1;
		}
		
		if(!targetShop.isOwner(player.getUniqueId()) && !isAllowedToChangeShopBansOther(player)){
			lang.request("command.shop.ban.not-shop-owner").sendToAudience(player);
			return -1;
		}
		
		String playerName = getArgument(ctx, "player", String.class, "");
		
		UUID uuid = PlayerNameCache.getUUID(playerName);
		if(uuid == null){
			lang.request("command.shop.ban.remove.not-valid-player").sendToAudience(player);
			return 1;
		}
		
		Set<UUID> bannedPlayers = targetShop.getBannedPlayers();
		
		if(!bannedPlayers.contains(uuid)){
			lang.request("command.shop.ban.remove.not-banned").replace("%player-name%", playerName).sendToAudience(player);
			return 1;
		}
		lang.request("command.shop.ban.remove.success").replace("%player-name%", playerName).sendToAudience(player);
		targetShop.removePlayerBan(uuid);
		return 1;
	}
	
	private int addBannedPlayer(CommandContext<CommandSourceStack> ctx) {
		if(!(ctx.getSource().getSender() instanceof Player player)){
			return -1;
		}
		
		AbstractSignShop targetShop = getTargetingShop(player);
		if(targetShop == null){
			lang.request("command.shop.ban.no-valid-shop").sendToAudience(player);
			return -1;
		}
		
		if(targetShop.isOwner(player.getUniqueId()) && !isAllowedToChangeShopBans(player)){
			lang.request("command.shop.ban.no-permission").sendToAudience(player);
			return -1;
		}
		
		if(!targetShop.isOwner(player.getUniqueId()) && !isAllowedToChangeShopBansOther(player)){
			lang.request("command.shop.ban.not-shop-owner").sendToAudience(player);
			return -1;
		}
		
		String playerName = getArgument(ctx, "player", String.class, "");
		
		UUID uuid = PlayerNameCache.getUUID(playerName);
		if(uuid == null){
			lang.request("command.shop.ban.add.not-valid-player").sendToAudience(player);
			return 1;
		}
		
		if(targetShop.isOwner(uuid)){
			lang.request("command.shop.ban.add.owner-invalid").sendToAudience(player);
			return 1;
		}
		
		Set<UUID> bannedPlayers = targetShop.getBannedPlayers();
		
		if(bannedPlayers.contains(uuid)){
			lang.request("command.shop.ban.add.already-banned").replace("%player-name%", playerName).sendToAudience(player);
			return 1;
		}
		lang.request("command.shop.ban.add.success").replace("%player-name%", playerName).sendToAudience(player);
		targetShop.addPlayerBan(uuid);
		return 1;
	}
	
	private int showBanList(CommandContext<CommandSourceStack> ctx) {
		if(!(ctx.getSource().getSender() instanceof Player player)){
			return -1;
		}
		
		AbstractSignShop targetShop = getTargetingShop(player);
		if(targetShop == null){
			lang.request("command.shop.ban.no-valid-shop").sendToAudience(player);
			return -1;
		}
		
		if(targetShop.isOwner(player.getUniqueId()) && !isAllowedToChangeShopBans(player)){
			lang.request("command.shop.ban.no-permission").sendToAudience(player);
			return -1;
		}
		
		if(!targetShop.isOwner(player.getUniqueId()) && !isAllowedToChangeShopBansOther(player)){
			lang.request("command.shop.ban.not-shop-owner").sendToAudience(player);
			return -1;
		}
		
		Set<UUID> bannedPlayers = targetShop.getBannedPlayers();
		if(bannedPlayers.isEmpty()){
			lang.request("command.shop.ban.list.no-entries").sendToAudience(player);
			return 1;
		}
		lang.request("command.shop.ban.list.header").sendToAudience(player);
		
		for(var entry : bannedPlayers){
			lang.request("command.shop.ban.list.entry").replace("%player-name%", PlayerNameCache.getName(entry)).replace("%player-uuid%",
					entry.toString()).sendToAudience(player);
		}
		
		return 1;
	}
	
	private int addTrustedPlayer(CommandContext<CommandSourceStack> ctx) {
		if(!(ctx.getSource().getSender() instanceof Player player)){
			return -1;
		}
		
		AbstractSignShop targetShop = getTargetingShop(player);
		if(targetShop == null){
			lang.request("command.shop.trust.no-valid-shop").sendToAudience(player);
			return -1;
		}
		
		if(targetShop.isOwner(player.getUniqueId()) && !isAllowedToChangeTrustShops(player)){
			lang.request("command.shop.trust.no-permission").sendToAudience(player);
			return -1;
		}
		
		if(!targetShop.isOwner(player.getUniqueId()) && !isAllowedToChangeShopBansOther(player)){
			lang.request("command.shop.trust.not-shop-owner").sendToAudience(player);
			return -1;
		}
		
		String playerName = getArgument(ctx, "player", String.class, "");
		
		UUID uuid = PlayerNameCache.getUUID(playerName);
		if(uuid == null){
			lang.request("command.shop.trust.add.not-valid-player").sendToAudience(player);
			return 1;
		}
		
		if(targetShop.isOwner(uuid)){
			lang.request("command.shop.trust.add.owner-invalid").sendToAudience(player);
			return 1;
		}
		
		Set<UUID> trustedPlayers = targetShop.getTrustedPlayers();
		
		if(trustedPlayers.contains(uuid)){
			lang.request("command.shop.trust.add.already-trusted").replace("%player-name%", playerName).sendToAudience(player);
			return 1;
		}
		lang.request("command.shop.trust.add.success").replace("%player-name%", playerName).sendToAudience(player);
		targetShop.addPlayerTrust(uuid);
		return 1;
	}
	
	private int removeTrustedPlayer(CommandContext<CommandSourceStack> ctx) {
		if(!(ctx.getSource().getSender() instanceof Player player)){
			return -1;
		}
		
		AbstractSignShop targetShop = getTargetingShop(player);
		if(targetShop == null){
			lang.request("command.shop.trust.no-valid-shop").sendToAudience(player);
			return -1;
		}
		
		if(targetShop.isOwner(player.getUniqueId()) && !isAllowedToChangeShopBans(player)){
			lang.request("command.shop.trust.no-permission").sendToAudience(player);
			return -1;
		}
		
		if(!targetShop.isOwner(player.getUniqueId()) && !isAllowedToChangeShopBansOther(player)){
			lang.request("command.shop.trust.not-shop-owner").sendToAudience(player);
			return -1;
		}
		
		String playerName = getArgument(ctx, "player", String.class, "");
		
		UUID uuid = PlayerNameCache.getUUID(playerName);
		if(uuid == null){
			lang.request("command.shop.trust.remove.not-valid-player").sendToAudience(player);
			return 1;
		}
		
		Set<UUID> trustedPlayers = targetShop.getTrustedPlayers();
		
		if(!trustedPlayers.contains(uuid)){
			lang.request("command.shop.trust.remove.not-trusted").replace("%player-name%", playerName).sendToAudience(player);
			return 1;
		}
		lang.request("command.shop.trust.remove.success").replace("%player-name%", playerName).sendToAudience(player);
		targetShop.removePlayerTrust(uuid);
		return 1;
	}
	
	private int showTrustList(CommandContext<CommandSourceStack> ctx) {
		if(!(ctx.getSource().getSender() instanceof Player player)){
			return -1;
		}
		
		AbstractSignShop targetShop = getTargetingShop(player);
		if(targetShop == null){
			lang.request("command.shop.trust.no-valid-shop").sendToAudience(player);
			return -1;
		}
		
		if(targetShop.isOwner(player.getUniqueId()) && !isAllowedToChangeShopBans(player)){
			lang.request("command.shop.trust.no-permission").sendToAudience(player);
			return -1;
		}
		
		if(!targetShop.isOwner(player.getUniqueId()) && !isAllowedToChangeShopBansOther(player)){
			lang.request("command.shop.trust.not-shop-owner").sendToAudience(player);
			return -1;
		}
		
		Set<UUID> trustedPlayers = targetShop.getTrustedPlayers();
		if(trustedPlayers.isEmpty()){
			lang.request("command.shop.trust.list.no-entries").sendToAudience(player);
			return 1;
		}
		lang.request("command.shop.trust.list.header").sendToAudience(player);
		
		for(var entry : trustedPlayers){
			lang.request("command.shop.trust.list.entry").replace("%player-name%", PlayerNameCache.getName(entry)).replace("%player-uuid%",
					entry.toString()).sendToAudience(player);
		}
		
		return 1;
	}
	
	private int usageTrust(CommandContext<CommandSourceStack> ctx) {
		lang.request("command.shop.trust.usage").sendToAudience(ctx.getSource().getSender());
		return 1;
	}
	
	private int showTransactions(CommandContext<CommandSourceStack> ctx) {
		if(!(ctx.getSource().getSender() instanceof Player player)){
			return -1;
		}
		
		AbstractSignShop targetShop = getTargetingShop(player);
		if(targetShop == null){
			lang.request("command.shop.transactions.no-valid-shop").sendToAudience(player);
			return -1;
		}
		
		if(!targetShop.isAllowedToViewShopTransactions(player)){
			lang.request("command.shop.transactions.no-permission").sendToAudience(player);
			return -1;
		}
		
		shopDatabase().getTransactionStats(targetShop).thenAccept(stats -> {
			
			LangRequest request = lang.request("command.shop.transactions.shop-entry-%s".formatted(targetShop.getShopType()));
			
			shopPlaceholders(request, targetShop, true, player);
			
			//@formatter:off
			request.replace("%sales-1d%", stats.day1())
				   .replace("%sales-7d%", stats.day7())
				   .replace("%sales-30d%", stats.day30())
				   .replace("%sales-all-time%", stats.allTime())
				   .replace("%amount%", targetShop.getAmount())
				   .replace("%price%", (int) targetShop.getPrice());
			//@formatter:on
			request.sendToAudience(player);
		});
		return 1;
	}
	
	private int debugShop(CommandContext<CommandSourceStack> ctx) {
		CommandSender sender = ctx.getSource().getSender();
		
		if(!(sender instanceof Player player)){
			lang.request("command.shop.debug.shop.error-no-console").sendToAudience(sender);
			return -1;
		}
		
		String shopIdString = ctx.getArgument("shop-id", String.class);
		
		UUID shopId;
		try{
			shopId = UUID.fromString(shopIdString);
		} catch(IllegalArgumentException e){
			lang.request("command.shop.debug.shop.not-found").replace("%shop-id%", shopIdString).sendToAudience(sender);
			return -1;
		}
		
		AbstractShop shop = shopManager().getAllShops().get(shopId);
		
		if(shop == null){
			lang.request("command.shop.debug.shop.not-found").replace("%shop-id%", shopIdString).sendToAudience(sender);
			return 1;
		}
		
		if(shop instanceof AbstractSignShop signShop){
			return sendShopDebug(player, signShop);
		}
		
		logger().warning("Only Sign shops are currently valid for shop command!");
		
		return 1;
	}
	
	private int debugShopOnCursor(CommandContext<CommandSourceStack> ctx) {
		if(!(ctx.getSource().getSender() instanceof Player player)){
			return -1;
		}
		
		AbstractSignShop shop = getTargetingShop(player);
		if(shop == null){
			lang.request("command.shop.debug.shop.not-at-cursor").sendToAudience(player);
			return -1;
		}
		sendShopDebug(player, shop);
		return 0;
	}
	
	private int sendShopDebug(Player player, AbstractSignShop shop) {
		LangRequest request = lang.request("command.shop.debug.shop.result");
		
		shopPlaceholders(request, shop, true, player);
		//@formatter:off
		request.replace("%shop-id%", String.valueOf(shop.getId()))
				.replace("%shop-type%", shop.getShopType())
				.replace("%owner%", shop.getOwnerName())
				.replace("%owner-uuid%", String.valueOf(shop.getOwnerUUID()))
				.replace("%admin%", shop.isAdmin())
				.replace("%loaded%", shop.isLoaded())
				.replace("%chunk-loaded%", shop.isChunkLoaded())
				.replace("%needs-save%", shop.needsSave())
				.replace("%banned-players%",String.join(",",shop.getBannedPlayers().stream().map(Object::toString).toList()))
				.replace("%trusted-players%",String.join(",",shop.getTrustedPlayers().stream().map(Object::toString).toList()))
				.replace("%performing-transaction%", shop.isPerformingTransaction())
				.replace("%facing%", shop.getFacing())
				.replace("%price%", shop.getPriceFormatted())
				.replace("%amount%", shop.getAmount())
				.replace("%stock%", shop.getTrade().getStock())
				.replace("%stock-state%", shop.getTrade().getTradeState())
				.replace("%creation-date%", shop.getCreationDate())
				.replace("%sign-location%", formatLocation(shop.getSignLocation()))
				.replace("%container-location%", formatLocation(shop.getContainerLocation()))
				.replace("%secondary-container-location%",
						shop.getSecondaryContainerLocation() == null
						? "none"
						: formatLocation(shop.getSecondaryContainerLocation()))
				.replace("%item%", formatItem(shop.getItemStack()))
				.replace("%secondary-item%", formatItem(shop.getSecondaryItemStack()))
				.replace("%display%", shop.getDisplay().getType())
				.sendToAudience(player);
		//@formatter:om
		return 1;}
	
	private String formatLocation(Location location) {
		if (location == null || location.getWorld() == null) {
			return "null";
		}
		
		return location.getWorld().getName()
			   + ":"
			   + location.getBlockX()
			   + "/"
			   + location.getBlockY()
			   + "/"
			   + location.getBlockZ();
	}
	
	private String formatItem(ItemStack item) {
		if (item == null) {
			return "none";
		}
		
		return item.getType() + " x" + item.getAmount();
	}
	
	private int reloadConfig(CommandContext<CommandSourceStack> ctx) {
		ShopPlugin.getPlugin().getSettingsConfig().silentLoad();
		ShopPlugin.getPlugin().getItemConfig().silentLoad();
		lang.request("command.shop.reload.success").sendToAudience(ctx.getSource().getSender());
		return 0;
	}
	
	private int reloadLang(CommandContext<CommandSourceStack> ctx) {
		lang.silentLoad();
		lang.request("command.shop.reload.success").sendToAudience(ctx.getSource().getSender());
		return 0;
	}
	
	private int usageNotify(CommandContext<CommandSourceStack> ctx) {
		lang.request("command.shop.notify.usage").sendToAudience(ctx.getSource().getSender());
		return 0;
	}
	
	private int notifyTransaction(CommandContext<CommandSourceStack> ctx) {
		
		if(!(ctx.getSource().getSender() instanceof Player player)){
			return -1;
		}
		
		String state = PlayerManager.getOnlineProfile(player).toggleNotifyTransaction() ? "<green>On" : "<red>Off";
		lang.request("command.shop.notify.transaction.success").replace("%notify-state%", state).sendToAudience(ctx.getSource().getSender());
		return 0;
	}
	
	private int notifyStock(CommandContext<CommandSourceStack> ctx) {
		if(!(ctx.getSource().getSender() instanceof Player player)){
			return -1;
		}
		
		String state = PlayerManager.getOnlineProfile(player).toggleNotifyStock() ? "<green>On" : "<red>Off";
		lang.request("command.shop.notify.stock.success").replace("%notify-state%", state).sendToAudience(ctx.getSource().getSender());
		return 0;
	}
	
	private int setGamble(CommandContext<CommandSourceStack> ctx) {
		CommandSender sender = ctx.getSource().getSender();
		
		if(!(sender instanceof Player player)){
			lang.request("command.shop.set-gamble.error-no-console").sendToAudience(sender);
			return -1;
		}
		
		ItemStack heldItem = player.getInventory().getItemInMainHand().clone();
		if(heldItem.getType() == Material.AIR){
			lang.request("command.shop.set-gamble.error-no-item-in-hand").sendToAudience(sender);
			return 1;
		}
		heldItem.setAmount(1);
		plugin.getItemConfig().setGambleDisplayItem(player.getInventory().getItemInMainHand());
		lang.request("command.shop.set-gamble.success")
			.replace("%held-item%", itemName(plugin.getItemConfig().getGambleDisplayItem(), FormatUse.TEXT))
			.sendToAudience(sender);
		return 0;
	}
	
	private int setCurrency(CommandContext<CommandSourceStack> ctx) {
		CommandSender sender = ctx.getSource().getSender();
		
		if(!(sender instanceof Player player)){
			lang.request("command.shop.set-currency.error-no-console").sendToAudience(sender);
			return -1;
		}
		
		if(plugin.getSettingsConfig().getCurrencyType() != CurrencyType.ITEM){
			lang.request("command.shop.set-currency.error-digital-currency").sendToAudience(sender);
			return 1;
		}
		
		ItemStack heldItem = player.getInventory().getItemInMainHand().clone();
		if(heldItem.getType() == Material.AIR){
			lang.request("command.shop.set-currency.error-no-item-in-hand").sendToAudience(sender);
			return 1;
		}
		heldItem.setAmount(1);
		plugin.getItemConfig().setCurrencyItem(heldItem);
		lang.request("command.shop.set-currency.success")
			.replace("%held-item%", () -> itemName(plugin.getItemConfig().getCurrencyItem(),FormatUse.TEXT))
			.sendToAudience(sender);
		return 0;
	}
	
	private int currency(CommandContext<CommandSourceStack> ctx) {
		CommandSender sender = ctx.getSource().getSender();
		lang.request("command.shop.currency.success").sendToAudience(sender);
		if(sender.hasPermission(SHOP_PERMISSION_OPERATOR)){
			lang.request("command.shop.currency.tip").sendToAudience(sender);
		}
		return 0;
	}
	
	private int reload(CommandContext<CommandSourceStack> ctx) {
		plugin.reload();
		lang.request("command.shop.reload.success").sendToAudience(ctx.getSource().getSender());
		return 0;
	}
	
	private int usageMessage(CommandContext<CommandSourceStack> ctx) {
		CommandSender sender = ctx.getSource().getSender();
		lang.request("command.shop.usage.user").sendToAudience(sender);
		if(isOperator(sender)){
			lang.request("command.shop.usage.admin").sendToAudience(sender);
		}
		return 1;
	}
	
	private int list(CommandContext<CommandSourceStack> ctx) {
		CommandSender sender = ctx.getSource().getSender();
		
		if(sender instanceof Player player){
			//@formatter:off
			lang.request("command.shop.list.success-player")
				.replace("%total-shops%", shopManager().getNumberOfShops())
				.replace("%user-amount%", shopManager().getNumberOfShops(player.getUniqueId()))
				.lazyReplace("%build-limit%",() -> String.valueOf(getShopBuildLimit(player)))
				.sendToAudience(sender);
			//@formatter:on
			List<SingleTradeShop> shops = new ArrayList<>(shopManager().getShops(player.getUniqueId())
																	   .stream()
																	   .filter(SingleTradeShop.class::isInstance)
																	   .map(SingleTradeShop.class::cast)
																	   .toList());
			
			shops.sort(Comparator.comparingInt(SingleTradeShop::getStock).thenComparing(SingleTradeShop::getTradeType));
			
			for(var shop : shops){
				LangRequest request = switch(shop.getTradeType()) {
					case SELL -> lang.request("command.shop.list.entry.sell");
					case BUY -> lang.request("command.shop.list.entry.buy");
					case BARTER -> lang.request("command.shop.list.entry.barter");
					case GAMBLE -> null;
				};
				if(request == null){
					continue;
				}
				shopPlaceholders(request, shop, true, player);
				request.sendToAudience(player);
			}
		} else {
			lang.request("command.shop.list.success-console").replace("%total-shops%", shopManager().getNumberOfShops()).sendToAudience(sender);
		}
		return 1;
	}
	
	private int debugUsage(CommandContext<CommandSourceStack> ctx) {
		CommandSender sender = ctx.getSource().getSender();
		lang.request("command.shop.debug.usage").sendToAudience(sender);
		return 1;
	}
	
	private int debugPlayer(CommandContext<CommandSourceStack> ctx) {
		CommandSender sender = ctx.getSource().getSender();
		String targetString = ctx.getArgument("player", String.class);
		
		OfflinePlayer offlinePlayer = Bukkit.getOfflinePlayer(targetString);
		
		var shops = shopManager().getShops(offlinePlayer.getUniqueId());
		
		lang.request("command.shop.debug.player.header")
			.replace("%player%", offlinePlayer.getName())
			.replace("%uuid%",
					String.valueOf(offlinePlayer.getUniqueId()))
			.replace("%online%", offlinePlayer.isOnline())
			.replace("%shop-count%", shops.size())
			.sendToAudience(sender);
		
		if(shops.isEmpty()){
			lang.request("command.shop.debug.player.no-shops").sendToAudience(sender);
			
			return 1;
		}
		
		for(var shop : shops){
			Location location = shop.getLocation();
			
			lang.request("command.shop.debug.player.shop").replace("%shop-id%", String.valueOf(shop.getId())).replace("%shop-type%",
					shop.getShopType()).replace("%world%", location.getWorld().getName()).replace("%x%", location.getBlockX()).replace("%y%",
					location.getBlockY()).replace("%z%", location.getBlockZ()).sendToAudience(sender);
		}
		
		return 1;
	}
	
	private int debugNearby(CommandContext<CommandSourceStack> ctx) {
		CommandSender sender = ctx.getSource().getSender();
		
		if(!(sender instanceof Player player)){
			lang.request("command.shop.debug.nearby.error-no-console").sendToAudience(sender);
			
			return -1;
		}
		
		int radius = getArgument(ctx, "radius", Integer.class, 3);
		
		Location location = player.getLocation();
		var shops = shopManager().getShopsNearLocation(location, radius);
		
		lang.request("command.shop.debug.nearby.header")
			.replace("%world%", location.getWorld().getName())
			.replace("%x%", location.getBlockX())
			.replace("%y%", location.getBlockY())
			.replace("%z%", location.getBlockZ())
			.replace("%radius%", radius)
			.replace("%shop-count%", shops.size())
			.sendToAudience(sender);
		
		for(var shop : shops){
			Location shopLocation = shop.getLocation();
			
			lang.request("command.shop.debug.nearby.shop")
				.replace("%shop-id%", String.valueOf(shop.getId()))
				.replace("%world%",
						shopLocation.getWorld().getName())
				.replace("%x%", shopLocation.getBlockX())
				.replace("%y%", shopLocation.getBlockY())
				.replace("%z%", shopLocation.getBlockZ())
				.sendToAudience(sender);
		}
		
		return 1;
	}
	
	private int debugLocation(CommandContext<CommandSourceStack> ctx) {
		CommandSender sender = ctx.getSource().getSender();
		
		if(!(sender instanceof Player player)){
			sender.sendMessage("No console allowed!");
			return -1;
		}
		
		Location location = player.getLocation();
		
		var signShop = shopManager().getShopBySign(location);
		var containerShop = shopManager().getShopByContainer(location);
		
		lang.request("command.shop.debug.location.header")
			.replace("%world%", location.getWorld().getName())
			.replace("%x%", location.getBlockX())
			.replace("%y%", location.getBlockY())
			.replace("%z%", location.getBlockZ())
			.sendToAudience(sender);
		
		if(signShop == null){
			lang.request("command.shop.debug.location.sign.none").sendToAudience(sender);
		} else {
			lang.request("command.shop.debug.location.sign.found").replace("%shop-id%", String.valueOf(signShop.getId())).sendToAudience(sender);
		}
		
		if(containerShop == null){
			lang.request("command.shop.debug.location.container.none").sendToAudience(sender);
		} else {
			lang.request("command.shop.debug.location.container.found").replace("%shop-id%", String.valueOf(containerShop.getId())).sendToAudience(
					sender);
		}
		
		if(signShop != null && containerShop != null && signShop != containerShop){
			
			lang.request("command.shop.debug.location.mismatch").sendToAudience(sender);
		}
		
		return 1;
	}
	
	private int debugStats(CommandContext<CommandSourceStack> ctx) {
		CommandSender sender = ctx.getSource().getSender();
		
		lang.request("command.shop.debug.stats.header").replace("%total-shops%", shopManager().getNumberOfShops()).sendToAudience(sender);
		
		return 1;
	}
	
	@Override
	public String description() {
		return "Command to view and modify the shop plugin data.";
	}
	
}
