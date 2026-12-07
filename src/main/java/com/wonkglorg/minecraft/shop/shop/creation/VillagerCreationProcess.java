package com.wonkglorg.minecraft.shop.shop.creation;

import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.Sign;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

public class VillagerCreationProcess extends ShopCreationProcess{
	protected VillagerCreationProcess(@NotNull Player player, @NotNull Sign sign, @NotNull Block container, @NotNull BlockFace signDirection) {
		super(player, sign, container, signDirection);
	}
}
