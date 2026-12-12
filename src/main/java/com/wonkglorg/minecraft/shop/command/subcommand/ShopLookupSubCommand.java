package com.wonkglorg.minecraft.shop.command.subcommand;

import com.mojang.brigadier.context.CommandContext;
import com.wonkglorg.minecraft.command.paged.ChatPagination;
import com.wonkglorg.minecraft.command.paged.PageResult;
import com.wonkglorg.minecraft.command.paged.data.DataManager;
import com.wonkglorg.minecraft.config.LangManager;
import com.wonkglorg.minecraft.config.lang.LangRequest;
import com.wonkglorg.minecraft.shop.ShopPlugin;
import com.wonkglorg.minecraft.shop.db.ShopDatabase.ShopHistoryData;
import com.wonkglorg.minecraft.shop.item.ItemNameFormat.FormatUse;
import static com.wonkglorg.minecraft.shop.item.ItemNameFormat.getItemHover;
import static com.wonkglorg.minecraft.shop.item.ItemNameFormat.itemName;
import com.wonkglorg.minecraft.shop.manager.PlayerNameCache;
import com.wonkglorg.minecraft.shop.shop.AbstractShop.TradeOffer;
import com.wonkglorg.minecraft.util.date.DurationBuilder;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import lombok.Getter;
import net.kyori.adventure.text.Component;
import static net.kyori.adventure.text.Component.empty;
import static net.kyori.adventure.text.Component.space;
import static net.kyori.adventure.text.Component.text;
import static net.kyori.adventure.text.event.ClickEvent.runCommand;
import net.kyori.adventure.text.event.HoverEvent;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.BiFunction;

public class ShopLookupSubCommand{
	
	private final ShopPlugin plugin;
	private final LangManager lang;
	
	private final DataManager<ShopHistoryPagination> dataManager = new DataManager<>(-1);
	
	public ShopLookupSubCommand() {
		this.plugin = ShopPlugin.getPlugin();
		this.lang = ShopPlugin.langManager();
	}
	
	public int lookup(CommandContext<CommandSourceStack> ctx, Map<String, String> args) {
		
		if(!(ctx.getSource().getSender() instanceof Player player)){
			return -1;
		}
		
		/*
		 * If page is present AND there are no other arguments,
		 * use the existing pagination result.
		 */
		boolean hasPage = args.containsKey("page");
		
		boolean hasFilters = args.keySet().stream().anyMatch(key -> !key.equals("page"));
		
		if(hasPage && !hasFilters){
			dataManager.get(player.getUniqueId()).ifPresent(d -> {
				try{
					int page = Integer.parseInt(args.get("page")) - 1;
					
					d.setPage(page).thenAccept(_ -> d.sendToAudience(player));
					
				} catch(Exception ignored){
				}
			});
			
			return 1;
		}
		
		UUID owner = PlayerNameCache.getUUID(args.get("owner"));
		if(args.containsKey("owner") && owner == null){
			lang.request("command.shop.lookup.invalid-owner").sendToAudience(player);
			return -1;
		}
		
		UUID transactor = PlayerNameCache.getUUID(args.get("transactor"));
		if(args.containsKey("transactor") && transactor == null){
			lang.request("command.shop.lookup.invalid-transactor").sendToAudience(player);
			return -1;
		}
		UUID user = PlayerNameCache.getUUID(args.get("user"));
		if(args.containsKey("user") && user == null){
			lang.request("command.shop.lookup.invalid-user").sendToAudience(player);
			return -1;
		}
		Integer radius = null;
		
		Long before = null;
		Long after = null;
		
		ShopHistoryAction action = null;
		
		if(args.containsKey("radius")){
			
			try{
				radius = Integer.parseInt(args.get("radius"));
			} catch(NumberFormatException e){
				return -1;
			}
		}
		
		if(args.containsKey("before")){
			before = parseTime(args.get("before"));
		}
		
		if(args.containsKey("after")){
			after = parseTime(args.get("after"));
		}
		
		if(args.containsKey("action")){
			
			try{
				action = ShopHistoryAction.valueOf(args.get("action").toUpperCase());
			} catch(IllegalArgumentException ignored){
			}
		}
		
		int page = 0;
		
		if(hasPage){
			try{
				page = Integer.parseInt(args.get("page")) - 1;
			} catch(Exception _){
			}
		}
		
		ShopHistoryPagination pagination = new ShopHistoryPagination(25,
				radius,
				action,
				before,
				after,
				(parent, providedPage) -> ShopPlugin.shopManager()
													.getDatabase()
													.getHistory(user,
															transactor,
															owner,
															player.getLocation(),
															parent.radius,
															parent.action,
															parent.after,
															parent.before,
															parent.getRequestTime(),
															25,
															providedPage));
		
		dataManager.add(player.getUniqueId(), pagination);
		pagination.setPage(page).thenAccept(_ -> pagination.sendToAudience(player));
		return 1;
	}
	
	private long parseTime(String input) {
		return System.currentTimeMillis() - DurationBuilder.create(input).toMillis();
	}
	
	private class ShopHistoryPagination extends ChatPagination<ShopHistoryData, ShopHistoryPagination>{
		
		@Getter
		private final Integer radius;
		@Getter
		private final ShopHistoryAction action;
		@Getter
		private final Long before;
		@Getter
		private final Long after;
		
		public ShopHistoryPagination(int pageSize,
									 Integer radius,
									 ShopHistoryAction action,
									 Long before,
									 Long after,
									 BiFunction<ShopHistoryPagination, Integer, CompletableFuture<PageResult<ShopHistoryData>>> entries) {
			super(pageSize, entries);
			this.radius = radius;
			this.action = action;
			this.before = before;
			this.after = after;
		}
		
		@Override
		protected @NotNull List<Component> constructHeader() {
			return lang.request("command.shop.lookup.header").toComponent();
		}
		
		@Override
		protected @NotNull List<Component> constructHeaderEmpty() {
			return lang.request("command.shop.lookup.data-no-results").toComponent();
		}
		
		@Override
		protected @NotNull List<Component> constructEntry(int entryCount, ShopHistoryData data) {
			try{
				LangRequest entryRequest = switch(data.action()) {
					case BUY -> lang.request("command.shop.lookup.entry.buy.text");
					case SELL -> lang.request("command.shop.lookup.entry.sell.text");
					case BARTER -> lang.request("command.shop.lookup.entry.barter.text");
					case GAMBLE -> lang.request("command.shop.lookup.entry.gamble.text");
					case SHOP_CREATE -> lang.request("command.shop.lookup.entry.create.text");
					case SHOP_DESTROY -> lang.request("command.shop.lookup.entry.destroy.text");
					case TRADE_ADD -> lang.request("command.shop.lookup.entry.trade.add.text");
					case TRADE_REMOVE -> lang.request("command.shop.lookup.entry.trade.remove.text");
					case RESIZE -> lang.request("command.shop.lookup.entry.resize.text");
				};
				
				List<Component> entry = applyChanges(entryRequest, data).toComponent();
				
				LangRequest entryHover = switch(data.action()) {
					case BUY -> lang.request("command.shop.lookup.entry.buy.hover");
					case SELL -> lang.request("command.shop.lookup.entry.sell.hover");
					case BARTER -> lang.request("command.shop.lookup.entry.barter.hover");
					case GAMBLE -> lang.request("command.shop.lookup.entry.gamble.hover");
					case SHOP_CREATE -> lang.request("command.shop.lookup.entry.create.hover");
					case SHOP_DESTROY -> lang.request("command.shop.lookup.entry.destroy.hover");
					case TRADE_ADD -> lang.request("command.shop.lookup.entry.trade.add.hover");
					case TRADE_REMOVE -> lang.request("command.shop.lookup.entry.trade.remove.hover");
					case RESIZE -> lang.request("command.shop.lookup.entry.resize.hover");
				};
				
				List<Component> hover = applyChanges(entryHover, data).toComponent();
				
				if(entry.isEmpty()){
					return entry;
				}
				
				if(hover.isEmpty()){
					return entry;
				}
				
				return entry.stream().map(component -> component.hoverEvent(HoverEvent.showText(hover.getFirst()))
																.clickEvent(runCommand("tp %s %s %s %s".formatted(data.worldName(),
																		data.x(),
																		data.y(),
																		data.z())))).toList();
			} catch(Exception e){
				ShopPlugin.logger().severe(e.getMessage(), e);
				throw new RuntimeException(e);
			}
		}
		
		private LangRequest applyChanges(LangRequest request, ShopHistoryData data) {
			//@formatter:off
			request = request
					.replace("%timestamp%", data.timestamp())
					.replace("%time-formatted%", data.formattedTime(requestTime))
					.replace("%player%", data.playerName())
					.replace("%player-uuid%", data.playerUuid().toString())
					.replace("%shop%", data.shopUuid().toString())
					.replace("%world%", data.worldName())
					.replace("%x%", data.x())
					.replace("%y%", data.y())
					.replace("%z%", data.z());
			
			if(data.item() != null){
				request.replace("%item%",()-> itemName(data.item(),FormatUse.TEXT).hoverEvent(getItemHover(data.item())));
			}
			
			if(data.barterItem() != null){
				request.replace("%barter-item%", ()->itemName(data.barterItem(),FormatUse.TEXT).hoverEvent(getItemHover(data.barterItem())));
			}
			
			switch(data.action()) {
				case BUY, SELL, BARTER -> {
					request = request
							.replace("%owner%", data.ownerName())
							.replace("%owner-uuid%", data.ownerUuid().toString())
							.replace("%price%", TradeOffer.formatPrice(data.price()))
							.replace("%amount%", data.amount())
							.replace("%transaction-count%", data.transactionCount());
				}
				
				case GAMBLE -> {
					request = request
							.replace("%owner%", data.ownerName())
							.replace("%owner-uuid%", data.ownerUuid().toString())
							.replace("%price%", TradeOffer.formatPrice(data.price()))
							.replace("%amount%", data.amount());
					if(data.gambleReward() != null){
						request.replace("%reward%", ()->itemName(data.gambleReward(),FormatUse.TEXT).hoverEvent(getItemHover(data.gambleReward())));
					}
				}
				
				case SHOP_CREATE, SHOP_DESTROY , RESIZE, TRADE_ADD,TRADE_REMOVE -> {
					request = request
							.replace("%owner%", data.ownerName())
							.replace("%owner-uuid%", data.ownerUuid().toString())
							.replace("%price%", TradeOffer.formatPrice(data.price()))
							.replace("%amount%", data.amount());
				}
			//@formatter:on
			}
			return request;
		}
		
		@Override
		protected @NotNull List<Component> constructFooter() {
			return lang.request("command.shop.lookup.footer").replace("%page%", getPageDisplay()).toComponent();
		}
		
		@Override
		protected @NotNull List<Component> constructFooterEmpty() {
			return List.of();
		}
		
		@Override
		protected @NotNull List<Component> pageControls() {
			
			int page = getPage();
			
			if(page < 0){
				return List.of();
			}
			
			Component back = page > 0 ? text("⬅ Previous").clickEvent(runCommand("shop lookup page:" + (getPageDisplay() - 1))) : empty();
			
			Component forward = hasNextPage() ? text(" Next ➡").clickEvent(runCommand("shop lookup page:" + (getPageDisplay() + 1))) : empty();
			
			return List.of(back.append(space()).append(forward));
		}
		
	}
	
	public enum ShopHistoryAction{
		
		BUY,
		SELL,
		BARTER,
		GAMBLE,
		
		SHOP_CREATE,
		SHOP_DESTROY,
		TRADE_ADD,
		TRADE_REMOVE,
		RESIZE
	}
}