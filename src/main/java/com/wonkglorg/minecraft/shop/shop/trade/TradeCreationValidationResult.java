package com.wonkglorg.minecraft.shop.shop.trade;

import lombok.Getter;

public enum TradeCreationValidationResult{
	INVALID_AMOUNT(false),
	INVALID_PRICE(false),
	EVENT_CANCELLED(false),
	INVALID_ITEM(false),
	DATABASE_ERROR(false),
	NO_PERMISSION(false),
	NOT_COMPLETED_YET(true),
	SUCCESS(true);
	
	@Getter
	private final boolean successful;
	
	TradeCreationValidationResult(boolean successful) {
		this.successful = successful;
	}
	
	public boolean failed() {
		return !successful;
	}
}
