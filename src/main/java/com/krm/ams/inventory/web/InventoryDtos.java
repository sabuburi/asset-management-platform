package com.krm.ams.inventory.web;

import java.time.Instant;

import com.krm.ams.inventory.AdjustmentType;
import com.krm.ams.inventory.StockAdjustment;
import com.krm.ams.inventory.StockEntry;

import jakarta.validation.constraints.NotNull;

public final class InventoryDtos {

	private InventoryDtos() {
	}

	public record AdjustStockRequest(@NotNull Long itemId, @NotNull Long locationId, @NotNull AdjustmentType type,
			@NotNull Integer quantity, String reason) {
	}

	public record StockEntryResponse(Long id, Long itemId, String itemName, Long locationId, String locationCode,
			int onHand, int reserved, int onLoan, int available, long version) {

		public static StockEntryResponse from(StockEntry entry) {
			return new StockEntryResponse(entry.getId(), entry.getItem().getId(), entry.getItem().getName(),
					entry.getLocation().getId(), entry.getLocation().getCode(), entry.getOnHand(),
					entry.getReserved(), entry.getOnLoan(), entry.available(), entry.getVersion());
		}

	}

	public record StockAdjustmentResponse(Long id, Long itemId, String itemName, Long locationId, String locationCode,
			AdjustmentType type, int quantityDelta, String reason, Long performedById, String performedByName,
			Instant createdAt) {

		public static StockAdjustmentResponse from(StockAdjustment adjustment) {
			return new StockAdjustmentResponse(adjustment.getId(), adjustment.getItem().getId(),
					adjustment.getItem().getName(), adjustment.getLocation().getId(),
					adjustment.getLocation().getCode(), adjustment.getType(), adjustment.getQuantityDelta(),
					adjustment.getReason(), adjustment.getPerformedBy().getId(),
					adjustment.getPerformedBy().getFullName(), adjustment.getCreatedAt());
		}

	}

}
