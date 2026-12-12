package com.wonkglorg.minecraft.shop;

import com.wonkglorg.minecraft.shop.config.ItemConfig.CurrencyDenomination;
import com.wonkglorg.minecraft.shop.config.ItemConfigProvider;
import com.wonkglorg.minecraft.shop.config.SettingsConfig;
import com.wonkglorg.minecraft.shop.config.SettingsConfig.ShopSettings;
import com.wonkglorg.minecraft.shop.db.ShopDatabase;
import com.wonkglorg.minecraft.shop.manager.ShopManager;
import com.wonkglorg.minecraft.shop.mocks.EconomyMock;
import com.wonkglorg.minecraft.shop.mocks.MockHelper;
import com.wonkglorg.minecraft.shop.shop.TradeType;
import com.wonkglorg.minecraft.shop.shop.transaction.party.PlayerTransactionParty;
import com.wonkglorg.minecraft.shop.shop.transaction.party.ShopTransactionParty;
import com.wonkglorg.minecraft.shop.shop.transaction.party.TransactionParty;
import com.wonkglorg.minecraft.shop.shop.vendor.sign.AbstractSignShop;
import com.wonkglorg.minecraft.shop.util.CurrencyType;
import com.wonkglorg.minecraft.shop.util.ShopLogger;
import net.milkbowl.vault.economy.Economy;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.ShulkerBox;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.BlockStateMeta;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import static org.mockito.ArgumentMatchers.anyString;
import org.mockito.MockedStatic;
import org.mockito.Mockito;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public class TestBase{
	protected static ServerMock server;
	
	protected static Material CURRENCY_TYPE = Material.DIAMOND;
	protected static ItemConfigProvider itemConfigMock;
	protected static SettingsConfig settingsConfig;
	protected static ShopPlugin pluginMock;
	protected static MockedStatic<ShopPlugin> pluginStaticMock;
	protected static Location shopSignLocation;
	protected static Economy economy;
	protected static ShopManager shopManager;
	protected static ShopDatabase shopDatabase;
	
	private static ShopLogger logger;
	
	@BeforeAll
	static void setUp() {
		server = MockBukkit.mock();
		server.addSimpleWorld("world");
		server.addPlayer();
		logger = mockLogger();
		pluginMock = mock(ShopPlugin.class);
		economy = new EconomyMock();
		
		itemConfigMock = mockItemConfig();
		settingsConfig = mockSettingsConfig();
		when(pluginMock.getItemConfig()).thenReturn(itemConfigMock);
		
		when(pluginMock.getSettingsConfig()).thenReturn(settingsConfig);
		when(pluginMock.getEconomy()).thenReturn(economy);
		when(pluginMock.getDataPath()).thenReturn(Path.of("test"));
		
		pluginStaticMock = Mockito.mockStatic(ShopPlugin.class);
		
		pluginStaticMock.when(ShopPlugin::getPlugin).thenReturn(pluginMock);
		shopDatabase = mock(ShopDatabase.class);
		shopManager = mock(ShopManager.class);
		when(shopManager.getDatabase()).thenReturn(shopDatabase);
		pluginStaticMock.when(ShopPlugin::shopManager).thenReturn(shopManager);
		pluginStaticMock.when(ShopPlugin::shopDatabase).thenReturn(shopDatabase);
		
		pluginStaticMock.when(ShopPlugin::logger).thenReturn(logger);
		shopSignLocation = new Location(server.getRespawnWorld(), 0, 0, 0);
	}
	
	@AfterAll
	static void tearDown() {
		pluginStaticMock.close();
		
		MockBukkit.unmock();
	}
	
	private static ShopLogger mockLogger() {
		var mock = mock(ShopLogger.class);
		doAnswer(invocation -> {
			System.out.println("warn: " + invocation.getArgument(0));
			return null;
		}).when(mock).warning(anyString());
		
		doAnswer(invocation -> {
			System.out.println("error: " + invocation.getArgument(0));
			return null;
		}).when(mock).severe(anyString());
		doAnswer(invocation -> {
			System.out.println("debug: " + invocation.getArgument(0));
			return null;
		}).when(mock).debug(anyString());
		
		return mock;
	}
	
	private static ItemConfigProvider mockItemConfig() {
		
		ItemConfigProvider mock = mock(ItemConfigProvider.class);
		List<CurrencyDenomination> currencyDenominations = new ArrayList<>();
		currencyDenominations.add(new CurrencyDenomination(new ItemStack(Material.DIAMOND_BLOCK), 9));
		currencyDenominations.sort(Comparator.comparingInt(CurrencyDenomination::value).reversed());
		int smallestCurrencyDenominationMultiplier = currencyDenominations.getLast().value();
		
		when(mock.getCurrencyItem()).thenReturn(new ItemStack(CURRENCY_TYPE));
		when(mock.getCurrencyDenominations()).thenReturn(currencyDenominations);
		when(mock.getSmallestCurrencyDenominationMultiplier()).thenReturn(smallestCurrencyDenominationMultiplier);
		return mock;
	}
	
	private static SettingsConfig mockSettingsConfig() {
		
		SettingsConfig mock = mock(SettingsConfig.class);
		
		ShopSettings shopSettings = new ShopSettings();
		
		when(mock.getCurrencyType()).thenReturn(CurrencyType.ITEM);
		
		when(mock.getShopSettings()).thenReturn(shopSettings);
		
		return mock;
	}
	
	public static void fillInventory(Inventory inventory, Material material) {
		while(inventory.addItem(new ItemStack(material)).isEmpty()){
			// Continue until inventory is full.
		}
	}
	
	protected void setCurrencyType(CurrencyType type) {
		when(settingsConfig.getCurrencyType()).thenReturn(type);
	}
	
	protected PlayerTransactionParty createTransactionParty() {
		return new PlayerTransactionParty(server.addPlayer());
	}
	
	protected ShopTransactionParty createShopTransactionParty(boolean isAdmin) {
		return new ShopTransactionParty(createShop(TradeType.SELL, 1.0, 1, isAdmin, createCurrencyStack(1), null));
	}
	
	protected AbstractSignShop createShop(TradeType type, double price, int amount, boolean admin, ItemStack mainStack, ItemStack barterStack) {
		
		var player = server.addPlayer();
		
		AbstractSignShop shop = MockHelper.createShop(type,
				shopSignLocation,
				player.getUniqueId(),
				price,
				amount,
				admin,
				player.getInventory(),
				mainStack,
				barterStack);
		if(type == TradeType.GAMBLE){
			shop.getInventory().addItem(mainStack.clone());
		}
		
		shop.updateStock();
		
		return shop;
	}
	
	protected ItemStack createCurrencyStack(int amount) {
		return new ItemStack(CURRENCY_TYPE, amount);
	}
	
	protected void addCurrencyDenomination(Material material, int value) {
		var denominations = new ArrayList<>(itemConfigMock.getCurrencyDenominations());
		denominations.add(new CurrencyDenomination(new ItemStack(material), value));
		denominations.sort(Comparator.comparingInt(CurrencyDenomination::value).reversed());
		int smallestCurrencyDenominationMultiplier = denominations.getLast().value();
		when(itemConfigMock.getSmallestCurrencyDenominationMultiplier()).thenReturn(smallestCurrencyDenominationMultiplier);
		when(itemConfigMock.getCurrencyDenominations()).thenReturn(denominations);
	}
	
	protected void removerCurrencyDenomination(int value) {
		var denominations = new ArrayList<>(itemConfigMock.getCurrencyDenominations());
		denominations.removeIf(e -> e.value() == value);
		denominations.sort(Comparator.comparingInt(CurrencyDenomination::value).reversed());
		int smallestCurrencyDenominationMultiplier = denominations.getLast().value();
		when(itemConfigMock.getSmallestCurrencyDenominationMultiplier()).thenReturn(smallestCurrencyDenominationMultiplier);
		when(itemConfigMock.getCurrencyDenominations()).thenReturn(denominations);
	}
	
	protected TransactionParty createShulkerParty() {
		TransactionParty party = createTransactionParty();
		
		return new TransactionParty(party.getPlayer(), party.getInventory(), true);
	}
	
	protected ItemStack createShulker(ItemStack... contents) {
		ItemStack item = new ItemStack(Material.SHULKER_BOX);
		BlockStateMeta meta = (BlockStateMeta) item.getItemMeta();
		ShulkerBox shulker = (ShulkerBox) meta.getBlockState();
		
		for(int i = 0; i < contents.length; i++){
			shulker.getInventory().setItem(i, contents[i]);
		}
		
		meta.setBlockState(shulker);
		item.setItemMeta(meta);
		
		return item;
	}
	
	protected ShulkerBox getShulker(ItemStack item) {
		BlockStateMeta meta = (BlockStateMeta) item.getItemMeta();
		return (ShulkerBox) meta.getBlockState();
	}
	
	protected void setAllowCondenseCurrencyTrades(boolean value) {
		when(settingsConfig.isAllowUseCondensedCurrencyForShop()).thenReturn(value);
	}
}
