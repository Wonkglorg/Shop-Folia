package com.wonkglorg.minecraft.shop.shop.transaction.party;

import com.wonkglorg.minecraft.shop.ShopPlugin;
import static com.wonkglorg.minecraft.shop.ShopPlugin.logger;
import com.wonkglorg.minecraft.shop.config.ItemConfig.CurrencyDenomination;
import com.wonkglorg.minecraft.shop.manager.PlayerManager;
import com.wonkglorg.minecraft.shop.manager.player.PlayerProfile;
import com.wonkglorg.minecraft.shop.util.CurrencyType;
import static com.wonkglorg.minecraft.shop.util.ExperienceUtils.getTotalExperience;
import lombok.Getter;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.block.ShulkerBox;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.BlockStateMeta;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiPredicate;

/**
 * A party in a transaction
 */
public class TransactionParty{
	/**
	 * The player representing this party
	 */
	@Getter
	protected final OfflinePlayer player;
	/**
	 * The inventory of the party
	 */
	@Getter
	protected final Inventory inventory;
	
	/**
	 * If the contents of shulker boxes should also be considered when doing the transaction
	 */
	@Getter
	private final boolean includeShulkerContents;
	
	public TransactionParty(OfflinePlayer player, Inventory inventory, boolean includeShulkerContents) {
		this.player = player;
		this.inventory = inventory;
		this.includeShulkerContents = includeShulkerContents;
	}
	
	/**
	 * Gets the parties funds based on the servers specified currency
	 *
	 * @param itemStack the currency item if {@link CurrencyType#ITEM}
	 */
	public double getAvailableFunds(ItemStack itemStack, BiPredicate<ItemStack, ItemStack> matcher) {
		return switch(ShopPlugin.getPlugin().getSettingsConfig().getCurrencyType()) {
			case ITEM -> getAvailableItemFunds(itemStack, matcher);
			case VAULT -> getAvailableVaultFunds();
			case EXPERIENCE -> getAvailableExperienceFunds();
		};
	}
	
	/**
	 * The funds available to the party when using {@link CurrencyType#EXPERIENCE} {@link CurrencyType#VAULT}
	 */
	public double getAvailableExperienceFunds() {
		logger().debug("Checking available experience for party");
		double experience;
		if(player.getPlayer() != null){
			logger().debug("Party is online taking their experience directly");
			experience = getTotalExperience(player.getPlayer());
		} else {
			PlayerProfile data = PlayerProfile.offline(player);
			logger().debug("Party is not online taking their experience from exp cache");
			experience = data.getExperience();
		}
		return experience;
	}
	
	/**
	 * The funds available to the party when using {@link CurrencyType#VAULT}
	 */
	public double getAvailableVaultFunds() {
		return ShopPlugin.getPlugin().getEconomy().getBalance(player);
	}
	
	/**
	 * The item funds available to the party when using {@link CurrencyType#ITEM}.
	 *
	 * @param itemStack the item used as funds
	 * @param matcher the predicate used to match items
	 */
	public int getAvailableItemFunds(ItemStack itemStack, BiPredicate<ItemStack, ItemStack> matcher) {
		return getAvailableItemFunds(inventory, itemStack, matcher, includeShulkerContents);
	}
	
	/**
	 * The item funds available to the party when using {@link CurrencyType#ITEM}.
	 *
	 * @param itemStack the item used as funds
	 * @param matcher the predicate used to match items
	 */
	public static int getAvailableItemFunds(Inventory inventory,
											ItemStack itemStack,
											BiPredicate<ItemStack, ItemStack> matcher,
											boolean includeShulkerContents) {
		logger().debug("Checking available items for party");
		
		int amount = 0;
		
		for(var item : inventory){
			if(item == null){
				continue;
			}
			
			if(matcher.test(itemStack, item)){
				amount += item.getAmount();
			}
			
			if(includeShulkerContents){
				if(item.getItemMeta() instanceof BlockStateMeta meta && meta.getBlockState() instanceof ShulkerBox shulker){
					for(var shulkerItem : shulker.getInventory().getContents()){
						if(shulkerItem != null && matcher.test(itemStack, shulkerItem)){
							amount += shulkerItem.getAmount();
						}
					}
				}
			}
		}
		
		return amount;
	}
	
	/**
	 * Gets the total item currency value available to the party.
	 *
	 * @param baseCurrency the base currency, worth 1 unit
	 * @param condensedCurrencies optional currencies worth multiples
	 * of the base currency
	 * @return total currency value in base currency units
	 */
	public long getAvailableItemFunds(ItemStack baseCurrency, List<CurrencyDenomination> condensedCurrencies) {
		logger().debug("Checking available items for party");
		
		long total = 0;
		
		for(ItemStack item : inventory.getStorageContents()){
			if(item == null || item.getAmount() <= 0){
				continue;
			}
			
			total += getItemCurrencyValue(item, baseCurrency, condensedCurrencies);
			
			if(includeShulkerContents){
				if(item.getItemMeta() instanceof BlockStateMeta meta && meta.getBlockState() instanceof ShulkerBox shulker){
					
					for(ItemStack shulkerItem : shulker.getInventory().getContents()){
						if(shulkerItem == null || shulkerItem.getAmount() <= 0){
							continue;
						}
						
						total += getItemCurrencyValue(shulkerItem, baseCurrency, condensedCurrencies);
					}
				}
			}
			
		}
		return total;
	}
	
	private long getItemCurrencyValue(ItemStack item, ItemStack baseCurrency, List<CurrencyDenomination> condensedCurrencies) {
		if(baseCurrency.isSimilar(item)){
			return item.getAmount();
		}
		
		for(CurrencyDenomination denomination : condensedCurrencies){
			if(denomination.item().isSimilar(item)){
				return (long) item.getAmount() * denomination.value();
			}
		}
		
		return 0;
	}
	
	/**
	 * @param itemStack the currency item if {@link CurrencyType#ITEM}
	 * @param amount how much the payment will be
	 * @return if the party can accept this payment
	 */
	public boolean canAcceptPayment(ItemStack itemStack, double amount) {
		return switch(ShopPlugin.getPlugin().getSettingsConfig().getCurrencyType()) {
			case ITEM -> canAcceptItem(itemStack, (int) amount);
			case VAULT -> canAcceptVaultPayment(amount);
			case EXPERIENCE -> canAcceptExperiencePayment(amount);
		};
	}
	
	/**
	 * If the party can accept payment when using {@link CurrencyType#EXPERIENCE}
	 */
	public boolean canAcceptExperiencePayment(double amount) {
		logger().debug("Party can accept experience payment");
		return true; // exp can always be accepted
	}
	
	/**
	 * If the party can accept payment when using {@link CurrencyType#VAULT}
	 */
	public boolean canAcceptVaultPayment(double amount) {
		logger().debug("Party can accept vault payment");
		return true; //vault can always accept payment
	}
	
	/**
	 * If the party can accept item based payment when using {@link CurrencyType#ITEM}
	 *
	 * @param itemStack the item stack thats used as payment
	 * @param amount how much of this items stack will be used as payment
	 */
	public boolean canAcceptItem(ItemStack itemStack, int amount) {
		logger().debug("Checking if party can accept item payment");
		if(amount <= 0){
			logger().debug("Payment is 0 no check needed");
			return true;
		}
		
		ItemStack currency = itemStack.clone();
		currency.setAmount(amount);
		
		//let minecraft handle the checking and confirming, if it has room the returned map will be empty
		boolean empty = createVirtualInventory().addItem(itemStack).isEmpty();
		if(empty){
			logger().debug("Party can accept payment");
		} else {
			logger().debug("Party cannot accept payment");
		}
		return empty;
	}
	
	/**
	 * Checks whether the party can receive these actual payment stacks.
	 */
	public boolean canAcceptItem(List<ItemStack> paymentStacks) {
		Inventory virtualInventory = createVirtualInventory();
		
		for(ItemStack stack : paymentStacks){
			if(stack == null || stack.getAmount() <= 0){
				continue;
			}
			
			if(!virtualInventory.addItem(stack.clone()).isEmpty()){
				return false;
			}
		}
		
		return true;
	}
	
	/**
	 * Adds currency to the party based on the servers defined {@link CurrencyType}
	 *
	 * @param stack the itemstack if item is defined
	 * @param amount the amount to add
	 */
	public void add(ItemStack stack, double amount) {
		switch(ShopPlugin.getPlugin().getSettingsConfig().getCurrencyType()) {
			case ITEM -> addItem(stack, (int) amount);
			case VAULT -> addCurrency(amount);
			case EXPERIENCE -> addExperience((int) amount);
		}
	}
	
	/**
	 * Adds experience to the party
	 *
	 * @param amount the amount to add
	 */
	public void addExperience(int amount) {
		PlayerProfile profile;
		if(player.getPlayer() != null){
			logger().debug("Party is online, granting experience directly");
			profile = PlayerManager.getOnlineProfile(player.getPlayer());
		} else {
			logger().debug("Party is offline, writing experience to cache");
			profile = PlayerManager.getOfflineProfile(player);
		}
		logger().debug("Adding " + amount + " experience points to " + this);
		profile.addExperienceAmount(amount);
	}
	
	/**
	 * Removes experience from the party
	 *
	 * @param amount the amount to remove
	 */
	public void removeExperience(int amount) {
		PlayerProfile profile;
		if(player.getPlayer() != null){
			logger().debug("Party is online, removing experience directly");
			profile = PlayerManager.getOnlineProfile(player.getPlayer());
		} else {
			logger().debug("Party is offline, removing experience from cache");
			profile = PlayerManager.getOfflineProfile(player);
		}
		logger().debug("Removing " + amount + " experience points from " + this);
		profile.removeExperienceAmount(amount);
	}
	
	/**
	 * Adds currency to the party
	 *
	 * @param amount the amount to add
	 */
	public void addCurrency(double amount) {
		logger().debug("Adding " + amount + " vault currency to " + this);
		ShopPlugin.getPlugin().getEconomy().depositPlayer(player, amount);
	}
	
	/**
	 * Removes currency from the party based on the servers defined {@link CurrencyType}
	 *
	 * @param stack the itemstack if item is defined
	 * @param amount the amount to remove
	 */
	public void remove(ItemStack stack, double amount, BiPredicate<ItemStack, ItemStack> matches) {
		switch(ShopPlugin.getPlugin().getSettingsConfig().getCurrencyType()) {
			case ITEM -> removeItem(stack, (int) amount, matches);
			case VAULT -> removeCurrency(amount);
			case EXPERIENCE -> removeExperience((int) amount);
		}
	}
	
	/**
	 * Removes currency from the party
	 *
	 * @param amount the amount to remove
	 */
	public void removeCurrency(double amount) {
		ShopPlugin.getPlugin().getEconomy().withdrawPlayer(player, amount);
	}
	
	/**
	 * Adds items to the party
	 *
	 * @param itemStack the item to add
	 * @param amount how much of the item to add
	 */
	public void addItem(ItemStack itemStack, int amount) {
		ItemStack clone = itemStack.clone();
		clone.setAmount(amount);
		inventory.addItem(clone);
	}
	
	/**
	 * Adds all the items from the provided removal result to the given inventory
	 *
	 * @param result the items to add
	 * @return a map of all items that could not fit specified by {@link Inventory#addItem(ItemStack...)}
	 */
	public Map<Integer, ItemStack> addItems(ItemRemovalResult result) {
		return addItems(inventory, result);
	}
	
	/**
	 * Adds all the items from the provided removal result to the given inventory
	 *
	 * @param inventory the inventory to add them to
	 * @param result the items to add
	 * @return a map of all items that could not fit specified by {@link Inventory#addItem(ItemStack...)}
	 */
	public static Map<Integer, ItemStack> addItems(Inventory inventory, ItemRemovalResult result) {
		Map<Integer, ItemStack> leftovers = new HashMap<>();
		
		for(RemovedItem removed : result.removedItems()){
			ItemStack stack = removed.stack().clone();
			stack.setAmount(removed.amount());
			
			Map<Integer, ItemStack> overflow = inventory.addItem(stack);
			
			for(var entry : overflow.entrySet()){
				leftovers.put(leftovers.size(), entry.getValue());
			}
		}
		
		return leftovers;
	}
	
	/**
	 * Removes items from the party
	 *
	 * @param itemStack the item to remove
	 * @param amount how much of the item to remove
	 * @return the amount of items that could not be removed
	 */
	public ItemRemovalResult removeItem(ItemStack itemStack, int amount, BiPredicate<ItemStack, ItemStack> predicate) {
		return removeItem(inventory, itemStack, amount, predicate, includeShulkerContents);
	}
	
	/**
	 * Removes items from the given inventory
	 *
	 * @param inventory the inventory to remove the items from
	 * @param itemStack the item to remove
	 * @param amount how much of the item to remove
	 * @return the amount of items that could not be removed
	 */
	public static ItemRemovalResult removeItem(Inventory inventory,
											   ItemStack itemStack,
											   int amount,
											   BiPredicate<ItemStack, ItemStack> predicate,
											   boolean includeShulkerContents) {
		ItemStack clone = itemStack.clone();
		clone.setAmount(amount);
		return removeItemSmallestStacksFirst(inventory, clone, amount, predicate, includeShulkerContents);
	}
	
	/**
	 * Removes items from the inventory, consuming the smallest matching
	 * stacks first.
	 *
	 * @param item the item to remove
	 * @param amount the amount to remove
	 * @return the amount of items that could not be removed
	 */
	private static ItemRemovalResult removeItemSmallestStacksFirst(@NotNull Inventory inventory,
																   @NotNull ItemStack item,
																   int amount,
																   @NotNull BiPredicate<ItemStack, ItemStack> predicate,
																   boolean includeShulkers) {
		if(amount <= 0){
			return new ItemRemovalResult(0, Collections.emptyList());
		}
		
		List<RemovalSlot> matchingSlots = new ArrayList<>();
		Map<Integer, ShulkerBox> modifiedShulkers = new HashMap<>();
		
		for(int slot = 0; slot < inventory.getSize(); slot++){
			ItemStack stack = inventory.getItem(slot);
			
			if(stack == null || stack.getAmount() <= 0){
				continue;
			}
			
			// Check the regular inventory item.
			if(predicate.test(stack, item)){
				matchingSlots.add(new RemovalSlot(inventory, slot));
			}
			
			// Check shulker contents.
			if(includeShulkers && stack.getItemMeta() instanceof BlockStateMeta meta && meta.getBlockState() instanceof ShulkerBox shulker){
				
				Inventory shulkerInventory = shulker.getInventory();
				
				for(int shulkerSlot = 0; shulkerSlot < shulkerInventory.getSize(); shulkerSlot++){
					ItemStack shulkerItem = shulkerInventory.getItem(shulkerSlot);
					
					if(shulkerItem == null || shulkerItem.getAmount() <= 0){
						continue;
					}
					
					if(predicate.test(shulkerItem, item)){
						matchingSlots.add(new RemovalSlot(shulkerInventory, shulkerSlot));
						modifiedShulkers.put(slot, shulker);
					}
				}
			}
		}
		
		// Sort all matching stacks together, smallest first.
		matchingSlots.sort(Comparator.comparingInt(slot -> slot.inventory().getItem(slot.slot()).getAmount()));
		
		List<RemovedItem> removedItems = new ArrayList<>();
		int remaining = amount;
		
		for(RemovalSlot removalSlot : matchingSlots){
			if(remaining <= 0){
				break;
			}
			
			Inventory targetInventory = removalSlot.inventory();
			int slot = removalSlot.slot();
			
			ItemStack stack = targetInventory.getItem(slot);
			
			int removeAmount = Math.min(stack.getAmount(), remaining);
			
			ItemStack removed = stack.clone();
			removed.setAmount(1);
			
			RemovedItem existing = removedItems.stream().filter(r -> r.stack().isSimilar(removed)).findFirst().orElse(null);
			
			if(existing != null){
				removedItems.remove(existing);
				removedItems.add(new RemovedItem(existing.stack(), existing.amount() + removeAmount));
			} else {
				removedItems.add(new RemovedItem(removed, removeAmount));
			}
			
			int newAmount = stack.getAmount() - removeAmount;
			
			if(newAmount <= 0){
				targetInventory.setItem(slot, null);
			} else {
				stack.setAmount(newAmount);
			}
			
			remaining -= removeAmount;
		}
		
		// Persist modified shulker inventories back into their item metadata.
		for(var entry : modifiedShulkers.entrySet()){
			ItemStack shulkerItem = inventory.getItem(entry.getKey());
			
			if(shulkerItem == null){
				continue;
			}
			
			if(shulkerItem.getItemMeta() instanceof BlockStateMeta meta){
				meta.setBlockState(entry.getValue());
				shulkerItem.setItemMeta(meta);
			}
		}
		
		return new ItemRemovalResult(remaining, removedItems);
	}
	
	private record RemovalSlot(Inventory inventory, int slot){}
	
	public Inventory createVirtualInventory() {
		return createVirtualInventory(inventory);
	}
	
	/**
	 * Gets a virtual copy of the inventory to modify without changing the real inventory yet
	 */
	public static Inventory createVirtualInventory(Inventory inventory) {
		// Check a cloned inventory instead of manipulating the original inventory
		Inventory clonedInv = Bukkit.createInventory(null, inventory.getStorageContents().length);
		clonedInv.setContents(inventory.getStorageContents());
		
		return clonedInv;
	}
	
	@Override
	public String toString() {
		return "TransactionParty{uuid=" + player.getUniqueId() + ", name=" + player.getName() + "}";
	}
}
