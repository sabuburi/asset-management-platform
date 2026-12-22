package com.krm.ams.inventory;

import java.util.List;
import java.util.Objects;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.krm.ams.catalog.CatalogService;
import com.krm.ams.catalog.Item;
import com.krm.ams.catalog.Location;
import com.krm.ams.identity.User;
import com.krm.ams.identity.UserService;

/**
 * Single entry point for all stock changes. Every mutation locks the affected
 * {@link StockEntry} row and enforces the stock invariants inside a transaction.
 */
@Service
public class InventoryService {

	private final StockEntryRepository stockEntries;
	private final StockAdjustmentRepository adjustments;
	private final CatalogService catalog;
	private final UserService users;

	public InventoryService(StockEntryRepository stockEntries, StockAdjustmentRepository adjustments,
			CatalogService catalog, UserService users) {
		this.stockEntries = stockEntries;
		this.adjustments = adjustments;
		this.catalog = catalog;
		this.users = users;
	}

	// ---- Manual adjustments ----

	/**
	 * Records a manual stock adjustment.
	 *
	 * @param quantity for NEW/BROKEN this is a positive amount; for CORRECTION it is a signed delta
	 */
	@Transactional
	public StockEntry adjustStock(Long itemId, Long locationId, AdjustmentType type, int quantity, String reason,
			Long performedByUserId) {
		Objects.requireNonNull(type, "Adjustment type is required");
		int delta = switch (type) {
			case NEW -> {
				requirePositive(quantity, "Quantity");
				yield quantity;
			}
			case BROKEN -> {
				requirePositive(quantity, "Quantity");
				yield -quantity;
			}
			case CORRECTION -> {
				if (quantity == 0) {
					throw new IllegalArgumentException("Correction quantity must not be zero");
				}
				yield quantity;
			}
		};

		Item item = catalog.getItem(itemId);
		Location location = catalog.getLocation(locationId);
		User actor = users.getUser(performedByUserId);

		StockEntry entry = stockEntries.findByItemAndLocationForUpdate(itemId, locationId).orElse(null);
		if (entry == null) {
			if (delta < 0) {
				throw new StockEntryNotFoundException(
						"No stock entry for item " + itemId + " at location " + locationId);
			}
			entry = new StockEntry(item, location);
		}
		if (delta > 0) {
			entry.addOnHand(delta);
		}
		else {
			entry.removeOnHand(-delta);
		}
		StockEntry saved = stockEntries.save(entry);
		adjustments.save(new StockAdjustment(item, location, type, delta, trimToNull(reason), actor));
		return saved;
	}

	// ---- Reservation holds ----

	@Transactional
	public StockEntry reserve(Long itemId, Long locationId, int quantity) {
		StockEntry entry = lockEntry(itemId, locationId);
		entry.reserve(quantity);
		return stockEntries.save(entry);
	}

	@Transactional
	public StockEntry releaseReserved(Long itemId, Long locationId, int quantity) {
		StockEntry entry = lockEntry(itemId, locationId);
		entry.releaseReserved(quantity);
		return stockEntries.save(entry);
	}

	// ---- Loans ----

	@Transactional
	public StockEntry checkoutFromReservation(Long itemId, Long locationId, int quantity) {
		StockEntry entry = lockEntry(itemId, locationId);
		entry.checkoutFromReservation(quantity);
		return stockEntries.save(entry);
	}

	@Transactional
	public StockEntry checkoutDirect(Long itemId, Long locationId, int quantity) {
		StockEntry entry = lockEntry(itemId, locationId);
		entry.checkoutDirect(quantity);
		return stockEntries.save(entry);
	}

	@Transactional
	public StockEntry checkin(Long itemId, Long locationId, int quantity) {
		StockEntry entry = lockEntry(itemId, locationId);
		entry.checkin(quantity);
		return stockEntries.save(entry);
	}

	// ---- Queries ----

	@Transactional(readOnly = true)
	public StockEntry getStock(Long itemId, Long locationId) {
		return stockEntries.findByItemIdAndLocationId(itemId, locationId)
			.orElseThrow(() -> new StockEntryNotFoundException(
					"No stock entry for item " + itemId + " at location " + locationId));
	}

	@Transactional(readOnly = true)
	public List<StockEntry> listStock() {
		return stockEntries.findAllWithDetails();
	}

	@Transactional(readOnly = true)
	public List<StockEntry> listStockForItem(Long itemId) {
		return stockEntries.findByItemIdWithDetails(itemId);
	}

	@Transactional(readOnly = true)
	public List<StockAdjustment> listAdjustments() {
		return adjustments.findAllByOrderByCreatedAtDesc();
	}

	@Transactional(readOnly = true)
	public List<StockAdjustment> listAdjustmentsForItem(Long itemId) {
		return adjustments.findByItemIdOrderByCreatedAtDesc(itemId);
	}

	// ---- Helpers ----

	private StockEntry lockEntry(Long itemId, Long locationId) {
		return stockEntries.findByItemAndLocationForUpdate(itemId, locationId)
			.orElseThrow(() -> new StockEntryNotFoundException(
					"No stock entry for item " + itemId + " at location " + locationId));
	}

	private static void requirePositive(int quantity, String field) {
		if (quantity <= 0) {
			throw new IllegalArgumentException(field + " must be positive");
		}
	}

	private static String trimToNull(String value) {
		if (value == null) {
			return null;
		}
		String trimmed = value.trim();
		return trimmed.isEmpty() ? null : trimmed;
	}

}
