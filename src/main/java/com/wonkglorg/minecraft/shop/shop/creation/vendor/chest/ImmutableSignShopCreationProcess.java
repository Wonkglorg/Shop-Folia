package com.wonkglorg.minecraft.shop.shop.creation.vendor.chest;

import com.wonkglorg.minecraft.shop.shop.TradeType;
import com.wonkglorg.minecraft.shop.shop.creation.ImmutableShopCreationProcess;
import org.bukkit.Location;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.Sign;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

public record ImmutableSignShopCreationProcess(Player player, boolean playerIsOperator, UUID playerUUID, UUID shopId, Location location, Sign sign,
											   Block container, BlockFace signDirection, TradeType type, int amount, double price, boolean adminShop,
											   boolean isFakeSign, @Nullable ItemStack itemStack, @Nullable ItemStack barterStack,
											   boolean finishedInitialisation, boolean isCancelled) implements ImmutableShopCreationProcess{}