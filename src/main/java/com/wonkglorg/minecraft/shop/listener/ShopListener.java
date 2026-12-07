package com.wonkglorg.minecraft.shop.listener;

import com.wonkglorg.minecraft.config.LangManager;
import com.wonkglorg.minecraft.shop.ShopPlugin;
import static com.wonkglorg.minecraft.shop.ShopPlugin.langManager;
import static com.wonkglorg.minecraft.shop.ShopPlugin.logger;
import static com.wonkglorg.minecraft.shop.ShopPlugin.shopManager;
import com.wonkglorg.minecraft.shop.config.SettingsConfig;
import com.wonkglorg.minecraft.shop.manager.PlayerManager;
import com.wonkglorg.minecraft.shop.manager.PlayerNameCache;
import com.wonkglorg.minecraft.shop.manager.ShopManager;
import com.wonkglorg.minecraft.shop.shop.AbstractShop;
import com.wonkglorg.minecraft.shop.shop.SingleTradeShop;
import com.wonkglorg.minecraft.shop.shop.TradeState;
import com.wonkglorg.minecraft.shop.shop.TradeType;
import com.wonkglorg.minecraft.shop.shop.vendor.chest.AbstractSignShop;
import com.wonkglorg.minecraft.shop.util.ShopLogger;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.world.ChunkLoadEvent;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * General listener for global shop related handling
 */
public class ShopListener implements Listener{
	private final ShopPlugin plugin;
	private final LangManager lang;
	private final SettingsConfig settingsConfig;
	private final ShopManager shopManager;
	private final ShopLogger logger;
	
	public ShopListener(ShopPlugin instance) {
		plugin = instance;
		lang = langManager();
		settingsConfig = plugin.getSettingsConfig();
		shopManager = shopManager();
		logger = logger();
	}
	
	@EventHandler
	public void onChunkLoad(ChunkLoadEvent event) {
		shopManager.processUnloadedShopsInChunk(event.getChunk());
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
	
	@EventHandler
	public void onLogout(PlayerQuitEvent event) {
		Player player = event.getPlayer();
		PlayerManager.removeProfile(player);
		shopManager.getShopClientManager().handlePlayerQuit(player);
		shopManager.getDatabase().setPlayerLastSeen(player.getUniqueId(), System.currentTimeMillis());
	}
	
	private void sendOfflineTransaction(Player player) {
		shopManager.getOfflineTransactions(player.getUniqueId()).thenAccept(transactions -> {
			
			if(transactions.isEmpty()){
				return;
			}
			
			Map<TradeState, List<AbstractShop>> grouped = new EnumMap<>(TradeState.class);
			
			long totalSpending = 0;
			long totalEarning = 0;
			
			for(var entry : transactions.entrySet()){
				UUID shopId = entry.getKey();
				long transactionCount = entry.getValue();
				
				AbstractShop shop = shopManager.getAllShops().get(shopId);
				if(!(shop instanceof SingleTradeShop singleTradeShop)){
					continue;
				}
				
				if(singleTradeShop.getTrade().getType() == TradeType.GAMBLE){
					continue;
				}
				
				grouped.computeIfAbsent(singleTradeShop.getTrade().getTradeState(), _ -> new ArrayList<>()).add(shop);
				
				long total = (long) singleTradeShop.getTrade().getPrice() * transactionCount;
				
				if(singleTradeShop.getTradeType() == TradeType.BUY){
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
				
				List<AbstractShop> group = grouped.get(type);
				
				if(group == null || group.isEmpty()){
					continue;
				}
				
				for(var shop : group){
					var request = lang.request("transaction.offline-summary.entry." + shop.getShopType().toString().toLowerCase());
					
					AbstractSignShop.shopPlaceholders(request, shop, true, player);
					request.replace("%total-transactions%", transactions.get(shop.getId())).sendToAudience(player);
				}
			}
			
			lang.request("transaction.offline-summary.footer")
				.replace("%total-profits%", totalEarning)
				.replace("%total-spending%", totalSpending)
				.sendToAudience(player);
		});
	}
	
}
