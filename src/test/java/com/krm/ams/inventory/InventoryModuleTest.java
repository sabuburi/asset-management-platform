package com.krm.ams.inventory;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import com.krm.ams.catalog.CatalogService;
import com.krm.ams.catalog.Item;
import com.krm.ams.catalog.Location;
import com.krm.ams.identity.Role;
import com.krm.ams.identity.User;
import com.krm.ams.identity.UserService;

@SpringBootTest
@Transactional
class InventoryModuleTest {

	@Autowired
	private InventoryService inventoryService;

	@Autowired
	private CatalogService catalogService;

	@Autowired
	private UserService userService;

	private User staff;
	private Item gluegun;
	private Location shelf;

	@BeforeEach
	void setUp() {
		staff = userService.createUser("staff@example.com", "password-1", "Staff Member", Role.STAFF, null);
		gluegun = catalogService.createItem("Gluegun", null, null, null);
		shelf = catalogService.createLocation("R1-C2", "Top shelf");
	}

	@Test
	void newStockCreatesEntryAndRecordsPositiveAdjustment() {
		StockEntry entry = inventoryService.adjustStock(gluegun.getId(), shelf.getId(), AdjustmentType.NEW, 10,
				"  Initial delivery  ", staff.getId());

		assertThat(entry.getId()).isNotNull();
		assertThat(entry.getOnHand()).isEqualTo(10);
		assertThat(entry.getReserved()).isZero();
		assertThat(entry.getOnLoan()).isZero();
		assertThat(entry.available()).isEqualTo(10);

		List<StockAdjustment> log = inventoryService.listAdjustmentsForItem(gluegun.getId());
		assertThat(log).hasSize(1);
		assertThat(log.get(0).getType()).isEqualTo(AdjustmentType.NEW);
		assertThat(log.get(0).getQuantityDelta()).isEqualTo(10);
		assertThat(log.get(0).getReason()).isEqualTo("Initial delivery");
		assertThat(log.get(0).getPerformedBy().getId()).isEqualTo(staff.getId());
		assertThat(log.get(0).getCreatedAt()).isNotNull();
	}

	@Test
	void brokenStockReducesOnHandAndRecordsNegativeDelta() {
		inventoryService.adjustStock(gluegun.getId(), shelf.getId(), AdjustmentType.NEW, 10, null, staff.getId());

		StockEntry entry = inventoryService.adjustStock(gluegun.getId(), shelf.getId(), AdjustmentType.BROKEN, 3,
				"cracked casing", staff.getId());

		assertThat(entry.getOnHand()).isEqualTo(7);
		assertThat(inventoryService.listAdjustmentsForItem(gluegun.getId()))
			.extracting(StockAdjustment::getQuantityDelta)
			.contains(10, -3);
	}

	@Test
	void correctionAppliesSignedDelta() {
		inventoryService.adjustStock(gluegun.getId(), shelf.getId(), AdjustmentType.NEW, 10, null, staff.getId());

		StockEntry entry = inventoryService.adjustStock(gluegun.getId(), shelf.getId(), AdjustmentType.CORRECTION, -2,
				"miscount", staff.getId());

		assertThat(entry.getOnHand()).isEqualTo(8);
		assertThatThrownBy(() -> inventoryService.adjustStock(gluegun.getId(), shelf.getId(),
				AdjustmentType.CORRECTION, 0, null, staff.getId()))
			.isInstanceOf(IllegalArgumentException.class);
	}

	@Test
	void adjustmentValidationRejectsBadQuantities() {
		assertThatThrownBy(() -> inventoryService.adjustStock(gluegun.getId(), shelf.getId(),
				AdjustmentType.NEW, 0, null, staff.getId()))
			.isInstanceOf(IllegalArgumentException.class);
		assertThatThrownBy(() -> inventoryService.adjustStock(gluegun.getId(), shelf.getId(),
				AdjustmentType.BROKEN, -1, null, staff.getId()))
			.isInstanceOf(IllegalArgumentException.class);
	}

	@Test
	void removingMoreThanAvailableIsRejected() {
		inventoryService.adjustStock(gluegun.getId(), shelf.getId(), AdjustmentType.NEW, 5, null, staff.getId());

		assertThatThrownBy(() -> inventoryService.adjustStock(gluegun.getId(), shelf.getId(),
				AdjustmentType.BROKEN, 6, null, staff.getId()))
			.isInstanceOf(InsufficientStockException.class);
		assertThat(inventoryService.getStock(gluegun.getId(), shelf.getId()).getOnHand()).isEqualTo(5);
	}

	@Test
	void cannotBreakUnitsThatAreReservedOrOnLoan() {
		inventoryService.adjustStock(gluegun.getId(), shelf.getId(), AdjustmentType.NEW, 5, null, staff.getId());
		inventoryService.reserve(gluegun.getId(), shelf.getId(), 3);
		inventoryService.checkoutFromReservation(gluegun.getId(), shelf.getId(), 1);

		// 2 free (5 - 2 reserved - 1 on loan)
		assertThatThrownBy(() -> inventoryService.adjustStock(gluegun.getId(), shelf.getId(),
				AdjustmentType.BROKEN, 3, null, staff.getId()))
			.isInstanceOf(InsufficientStockException.class);
		assertThat(inventoryService.adjustStock(gluegun.getId(), shelf.getId(), AdjustmentType.BROKEN, 2, null,
				staff.getId()).getOnHand()).isEqualTo(3);
	}

	@Test
	void reserveAndReleaseMoveReservedQuantity() {
		inventoryService.adjustStock(gluegun.getId(), shelf.getId(), AdjustmentType.NEW, 10, null, staff.getId());

		StockEntry reserved = inventoryService.reserve(gluegun.getId(), shelf.getId(), 4);
		assertThat(reserved.getReserved()).isEqualTo(4);
		assertThat(reserved.available()).isEqualTo(6);

		StockEntry released = inventoryService.releaseReserved(gluegun.getId(), shelf.getId(), 1);
		assertThat(released.getReserved()).isEqualTo(3);
		assertThat(released.available()).isEqualTo(7);
	}

	@Test
	void overReservingIsRejected() {
		inventoryService.adjustStock(gluegun.getId(), shelf.getId(), AdjustmentType.NEW, 4, null, staff.getId());
		inventoryService.reserve(gluegun.getId(), shelf.getId(), 3);

		assertThatThrownBy(() -> inventoryService.reserve(gluegun.getId(), shelf.getId(), 2))
			.isInstanceOf(InsufficientStockException.class);
		assertThat(inventoryService.getStock(gluegun.getId(), shelf.getId()).getReserved()).isEqualTo(3);
	}

	@Test
	void checkoutFromReservationMovesReservedToOnLoan() {
		inventoryService.adjustStock(gluegun.getId(), shelf.getId(), AdjustmentType.NEW, 10, null, staff.getId());
		inventoryService.reserve(gluegun.getId(), shelf.getId(), 4);

		StockEntry checkedOut = inventoryService.checkoutFromReservation(gluegun.getId(), shelf.getId(), 4);

		assertThat(checkedOut.getReserved()).isZero();
		assertThat(checkedOut.getOnLoan()).isEqualTo(4);
		assertThat(checkedOut.available()).isEqualTo(6);
	}

	@Test
	void directCheckoutConsumesAvailabilityAndCheckinRestoresIt() {
		inventoryService.adjustStock(gluegun.getId(), shelf.getId(), AdjustmentType.NEW, 10, null, staff.getId());

		StockEntry checkedOut = inventoryService.checkoutDirect(gluegun.getId(), shelf.getId(), 6);
		assertThat(checkedOut.getOnLoan()).isEqualTo(6);
		assertThat(checkedOut.available()).isEqualTo(4);

		assertThatThrownBy(() -> inventoryService.checkoutDirect(gluegun.getId(), shelf.getId(), 5))
			.isInstanceOf(InsufficientStockException.class);

		StockEntry checkedIn = inventoryService.checkin(gluegun.getId(), shelf.getId(), 2);
		assertThat(checkedIn.getOnLoan()).isEqualTo(4);
		assertThat(checkedIn.available()).isEqualTo(6);
	}

	@Test
	void overReleasingOrOverCheckingInIsRejected() {
		inventoryService.adjustStock(gluegun.getId(), shelf.getId(), AdjustmentType.NEW, 10, null, staff.getId());
		inventoryService.reserve(gluegun.getId(), shelf.getId(), 2);
		inventoryService.checkoutDirect(gluegun.getId(), shelf.getId(), 1);

		assertThatThrownBy(() -> inventoryService.releaseReserved(gluegun.getId(), shelf.getId(), 3))
			.isInstanceOf(IllegalStateException.class);
		assertThatThrownBy(() -> inventoryService.checkoutFromReservation(gluegun.getId(), shelf.getId(), 3))
			.isInstanceOf(IllegalStateException.class);
		assertThatThrownBy(() -> inventoryService.checkin(gluegun.getId(), shelf.getId(), 2))
			.isInstanceOf(IllegalStateException.class);
	}

	@Test
	void missingStockEntryIsReportedForOperationsOtherThanNewStock() {
		assertThatThrownBy(() -> inventoryService.reserve(gluegun.getId(), shelf.getId(), 1))
			.isInstanceOf(StockEntryNotFoundException.class);
		assertThatThrownBy(() -> inventoryService.adjustStock(gluegun.getId(), shelf.getId(),
				AdjustmentType.BROKEN, 1, null, staff.getId()))
			.isInstanceOf(StockEntryNotFoundException.class);
		assertThatThrownBy(() -> inventoryService.getStock(gluegun.getId(), shelf.getId()))
			.isInstanceOf(StockEntryNotFoundException.class);
	}

	@Test
	void listStockReturnsEntriesWithItemAndLocationLoaded() {
		Location otherShelf = catalogService.createLocation("R2-C1", null);
		Item stapler = catalogService.createItem("Stapler", null, null, null);
		inventoryService.adjustStock(gluegun.getId(), shelf.getId(), AdjustmentType.NEW, 2, null, staff.getId());
		inventoryService.adjustStock(stapler.getId(), otherShelf.getId(), AdjustmentType.NEW, 5, null, staff.getId());

		List<StockEntry> all = inventoryService.listStock();

		assertThat(all).extracting(e -> e.getItem().getName() + "@" + e.getLocation().getCode())
			.containsExactly("Gluegun@R1-C2", "Stapler@R2-C1");
		assertThat(inventoryService.listStockForItem(stapler.getId()))
			.singleElement()
			.satisfies(e -> assertThat(e.getOnHand()).isEqualTo(5));
	}

}
