package com.wonkglorg.minecraft.shop.shop.creation.vendor.chest;

import com.wonkglorg.minecraft.config.lang.LangRequest;
import com.wonkglorg.minecraft.shop.ShopPlugin;
import static com.wonkglorg.minecraft.shop.ShopPlugin.langManager;
import static com.wonkglorg.minecraft.shop.ShopPlugin.logger;
import com.wonkglorg.minecraft.shop.item.ItemNameFormat.FormatUse;
import static com.wonkglorg.minecraft.shop.item.ItemNameFormat.itemName;
import com.wonkglorg.minecraft.shop.manager.player.PlayerProfile;
import com.wonkglorg.minecraft.shop.shop.SingleTradeShop;
import com.wonkglorg.minecraft.shop.shop.ShopLoadResult;
import static com.wonkglorg.minecraft.shop.shop.TradeState.OK;
import com.wonkglorg.minecraft.shop.shop.TradeType;
import com.wonkglorg.minecraft.shop.shop.creation.CreationValidationResult;
import static com.wonkglorg.minecraft.shop.shop.creation.CreationValidationResult.LACKS_CREATION_PERMISSION;
import static com.wonkglorg.minecraft.shop.shop.creation.CreationValidationResult.SUCCESS;
import com.wonkglorg.minecraft.shop.shop.creation.ShopCreationProcess;
import com.wonkglorg.minecraft.shop.shop.creation.vendor.chest.SignCreationLayoutParser.CreationMatch;
import com.wonkglorg.minecraft.shop.shop.trade.TradeOffer;
import com.wonkglorg.minecraft.shop.shop.vendor.chest.AbstractChestShop;
import com.wonkglorg.minecraft.util.Components;
import lombok.Getter;
import net.kyori.adventure.text.Component;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.Sign;
import org.bukkit.block.sign.Side;
import org.bukkit.block.sign.SignSide;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;

public class SignCreationProcess extends ShopCreationProcess{
	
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
	
	public SignCreationProcess(Player player, Sign sign, Block container, BlockFace signDirection) {
		super(player, sign.getLocation());
		this.sign = sign;
		this.container = container;
		this.signDirection = signDirection;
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
	
	/**
	 * Gets the initialize context sign lines
	 */
	private static List<Component> getSignLines(SignCreationProcess context) {
		List<Component> lines = new ArrayList<>(4);
		for(var i = 1; i < 5; i++){
			//@formatter:off
			LangRequest request = langManager().request("sign.text." + context.getType() + ".initialise." + i);
			
			if(context.getItemStack() != null){
				request.replace("%item%",() -> itemName(context.getItemStack(),FormatUse.SIGN));
			}else{
				request.replace("%item%","");
			}
			
			if(context.getSecondaryStack() != null){
				request.replace("%barter-item%",()->itemName(context.getSecondaryStack(),FormatUse.SIGN));
			}else{
				request.replace("%barter-item%","");
			}
			
			request.replace("%amount%",context.getAmount())
				   .replace("%stock-state%",OK)
				   .replace("%price%",TradeOffer.formatPrice(context.getPrice()))
				   .replace("%owner%",context.getPlayer().getName())
				   .replace("%stock%",0);
			lines.add(request.toSingleComponent());
			//@formatter:on
		}
		
		return lines;
	}
	
	public void updateSignText() {
		//schedule one tick later, otherwise sign change event can overwrite the text
		ShopPlugin.getPlugin().getFoliaLib().getScheduler().runAtLocationLater(sign.getLocation(), () -> {
			if(!(sign.getBlock().getState() instanceof Sign currentSign)){
				return;
			}
			
			currentSign.setWaxed(true);
			
			SignSide side = currentSign.getSide(Side.FRONT);
			List<Component> lines = getSignLines(this);
			
			for(int i = 0; i < 4; i++){
				side.line(i, lines.get(i));
			}
			
			currentSign.update(true);
		}, 1);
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
	public SingleTradeShop createShop() {
		final AbstractChestShop shop = AbstractChestShop.create(shopId,
				sign.getLocation(),
				player.getUniqueId(),
				price,
				amount,
				adminShop,
				type,
				signDirection,
				System.currentTimeMillis(),
				ShopPlugin.getPlugin().getSettingsConfig().getDisplayTypeDefault());
		shop.setFakeSign(isFakeSign);
		
		if(type != TradeType.GAMBLE){
			shop.setItemStack(itemStack);
			if(secondaryStack != null){
				shop.setSecondaryItemStack(secondaryStack);
			}
		}
		try{
			ShopLoadResult result = shop.loadFromRegionThread(); //wait for the result of the shop loading.
			if(result.isIndicatedRemoval()){
				logger().warning("Shop creation failed, unable to load the shop. Aborting shop creation."); // only seen this happen in tests
				return null;
			}
			shop.updateSign();
			finishedInitialisation = true;
			return shop;
		} catch(Exception e){
			logger().severe("Unable to create Shop from creation process", e);
			Thread.currentThread().interrupt();
			return null;
		}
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