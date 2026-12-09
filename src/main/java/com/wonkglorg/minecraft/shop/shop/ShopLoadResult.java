package com.wonkglorg.minecraft.shop.shop;

import lombok.Getter;

public enum ShopLoadResult{
	ALREADY_LOADED(false),
	NO_SIGN(true),
	UNKNOWN_ERROR(true),
	DATABASE_ERROR(true),
	INVALID_CONTAINER(true),
	NO_ENTITY_PRESENT(true),
	/**
	 * If a shop with the same id or at the same location is already present indicating a wrong registration
	 */
	SHOP_ALREADY_PRESENT(true),
	OK(false);
	
	/**
	 * If this result should mark the shop being loaded as invalid and removed
	 */
	@Getter
	private final boolean indicatedRemoval;
	
	ShopLoadResult(boolean indicatedRemoval) {
		this.indicatedRemoval = indicatedRemoval;
	}
}
