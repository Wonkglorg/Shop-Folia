package com.wonkglorg.minecraft.shop.shop.creation.vendor.sign;

import com.wonkglorg.minecraft.shop.ShopPlugin;
import static com.wonkglorg.minecraft.shop.ShopPlugin.logger;
import com.wonkglorg.minecraft.shop.manager.player.PlayerProfile;
import com.wonkglorg.minecraft.shop.shop.TradeType;
import com.wonkglorg.minecraft.shop.shop.creation.CreationValidationResult;
import static com.wonkglorg.minecraft.shop.shop.creation.CreationValidationResult.LACKS_CREATION_PERMISSION;
import static com.wonkglorg.minecraft.shop.shop.creation.CreationValidationResult.SUCCESS;
import com.wonkglorg.minecraft.shop.shop.creation.ShopCreationProcess;
import com.wonkglorg.minecraft.shop.shop.creation.vendor.sign.SignCreationLayoutParser.CreationMatch;
import com.wonkglorg.minecraft.shop.shop.vendor.chest.AbstractSignShop;
import com.wonkglorg.minecraft.util.Components;
import lombok.Getter;
import net.kyori.adventure.text.Component;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.Sign;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.List;

public class SignShopCreationProcess extends ShopCreationProcess{
	
	/**
	 * The sign this shop is related to
	 */
	@Getter
	protected Sign sign;
	/**
	 * The container this shop references
	 */
	@Getter
	protected Block container;
	protected BlockFace signDirection;
	
	@Getter
	protected TradeType type = TradeType.SELL;
	/**
	 * How much this shop sells
	 */
	@Getter
	protected int amount = 0;
	/**
	 * For what price
	 */
	@Getter
	protected double price = 0;
	
	@Getter
	protected ItemStack itemStack = null;
	@Getter
	protected ItemStack secondaryStack = null;
	/**
	 * If the shop was created via a method that required no sign
	 */
	protected boolean isFakeSign = false;
	
	public SignShopCreationProcess(Player player, Sign sign, Block container) {
		super(player, sign.getLocation());
		this.sign = sign;
		this.container = container;
	}
	
	/**
	 * Reads and validates the four sign lines.
	 */
	public boolean readSignLines(List<Component> components) {
		if(components.size() < 4){
			return false;
		}
		
		String[] lines = new String[4];
		
		for(int i = 0; i < 4; i++){
			lines[i] = Components.toPlainText(components.get(i)).trim();
		}
		
		CreationMatch match = SignCreationLayoutParser.match(lines);
		if(match == null){
			logger().debug("No match Found for lines!");
			return false;
		}
		type = match.shopType();
		amount = match.amount();
		price = match.price();
		
		//gamble shops have no amount
		if(type != TradeType.GAMBLE){
			if(amount < 1){
				lang.request("interaction.issues.create.line-amount").sendToAudience(player);
				return false;
			}
		}
		
		if(type == TradeType.BARTER){
			//barter uses 2 items so price needs to be a valid int
			price = (int) match.price();
			if(price < 1){
				lang.request("interaction.issues.create.line-price").sendToAudience(player);
				return false;
			}
		} else {
			if(price < 0){
				lang.request("interaction.issues.create.line-price").sendToAudience(player);
				return false;
			}
		}
		
		adminShop = match.admin();
		hasData = true;
		return true;
	}
	
	public void setItemStack(ItemStack itemStack) {
		this.itemStack = itemStack.clone();
	}
	
	public void setSecondaryStack(ItemStack secondaryStack) {
		this.secondaryStack = secondaryStack.clone();
	}
	
	@Override
	public String toString() {
		return "SignCreationProcess{" +
			   "player=" +
			   player +
			   ", playerIsOperator=" +
			   playerIsOperator +
			   ", playerUUID=" +
			   playerUUID +
			   ", shopId=" +
			   shopId +
			   ", sign=" +
			   sign +
			   ", container=" +
			   container +
			   ", signDirection=" +
			   signDirection +
			   ", type=" +
			   type +
			   ", amount=" +
			   amount +
			   ", price=" +
			   price +
			   ", adminShop=" +
			   adminShop +
			   ", isFakeSign=" +
			   isFakeSign +
			   ", itemStack=" +
			   itemStack +
			   ", secondaryStack=" +
			   secondaryStack +
			   ", finishedInitialisation=" +
			   finishedInitialisation +
			   ", isCancelled=" +
			   isCancelled +
			   '}';
	}
	
	@Override
	public ImmutableSignShopCreationProcess toImmutableProgress() {
		return new ImmutableSignShopCreationProcess(player,
				playerIsOperator,
				playerUUID,
				shopId,
				location,
				sign,
				container,
				signDirection,
				type,
				amount,
				price,
				adminShop,
				isFakeSign,
				itemStack,
				secondaryStack,
				finishedInitialisation,
				isCancelled);
	}
	
	@Override
	public AbstractSignShop createShop() {
		return AbstractSignShop.create(shopId,
				sign.getLocation(),
				player.getUniqueId(),
				type,
				adminShop,
				System.currentTimeMillis(),
				ShopPlugin.getPlugin().getSettingsConfig().getDisplayTypeDefault());
	}
	
	@Override
	protected CreationValidationResult validate() {
		//no create permissions for any shop
		if(!PlayerProfile.isAllowedToCreateShop(player, type)){
			logger().debug("Player lacks permission to create shop of type " + type);
			return LACKS_CREATION_PERMISSION;
		}
		return SUCCESS;
	}
}