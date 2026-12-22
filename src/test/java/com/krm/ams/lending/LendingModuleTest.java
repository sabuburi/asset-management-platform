package com.krm.ams.lending;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.transaction.annotation.Transactional;

import com.krm.ams.catalog.CatalogService;
import com.krm.ams.catalog.Item;
import com.krm.ams.catalog.Location;
import com.krm.ams.identity.Role;
import com.krm.ams.identity.User;
import com.krm.ams.identity.UserService;
import com.krm.ams.inventory.AdjustmentType;
import com.krm.ams.inventory.InsufficientStockException;
import com.krm.ams.inventory.InventoryService;
import com.krm.ams.inventory.StockEntry;

@SpringBootTest
@Import(LendingModuleTest.ClockTestConfig.class)
@Transactional
class LendingModuleTest {

	private static final Instant BASE = Instant.parse("2026-01-15T08:00:00Z");

	@TestConfiguration(proxyBeanMethods = false)
	static class ClockTestConfig {

		@Bean
		@Primary
		MutableClock mutableClock() {
			return new MutableClock(BASE);
		}

	}

	static final class MutableClock extends Clock {

		private Instant instant;

		MutableClock(Instant instant) {
			this.instant = instant;
		}

		void setInstant(Instant instant) {
			this.instant = instant;
		}

		void advance(Duration duration) {
			this.instant = this.instant.plus(duration);
		}

		@Override
		public ZoneId getZone() {
			return ZoneOffset.UTC;
		}

		@Override
		public Clock withZone(ZoneId zone) {
			throw new UnsupportedOperationException();
		}

		@Override
		public Instant instant() {
			return instant;
		}

	}

	@Autowired
	private LendingService lendingService;

	@Autowired
	private InventoryService inventoryService;

	@Autowired
	private CatalogService catalogService;

	@Autowired
	private UserService userService;

	@Autowired
	private Clock clock;

	private User staff;
	private User student;
	private User otherStudent;
	private Item gluegun;
	private Location shelf;

	@BeforeEach
	void setUp() {
		((MutableClock) clock).setInstant(BASE);
		staff = userService.createUser("staff@example.com", "password-1", "Staff Member", Role.STAFF, null);
		student = userService.createUser("student@example.com", "password-1", "Student One", Role.STUDENT, "S-001");
		otherStudent = userService.createUser("other@example.com", "password-1", "Student Two", Role.STUDENT, "S-002");
		gluegun = catalogService.createItem("Gluegun", null, null, null);
		shelf = catalogService.createLocation("R1-C2", null);
		inventoryService.adjustStock(gluegun.getId(), shelf.getId(), AdjustmentType.NEW, 10, "initial", staff.getId());
	}

	private MutableClock mutableClock() {
		return (MutableClock) clock;
	}

	private StockEntry stock() {
		return inventoryService.getStock(gluegun.getId(), shelf.getId());
	}

	private Reservation requestedApprovedReservation(int quantity) {
		Reservation reservation = lendingService.requestReservation(student.getId(), gluegun.getId(), quantity,
				clock.instant(), clock.instant().plus(Duration.ofDays(2)));
		return lendingService.approveReservation(reservation.getId(), shelf.getId(), staff.getId());
	}

	private Loan createLoan(int quantity, Duration untilDue) {
		return lendingService.createLoan(student.getId(), staff.getId(),
				List.of(new LoanLineRequest(gluegun.getId(), shelf.getId(), quantity)),
				clock.instant().plus(untilDue), "test loan");
	}

	// ---- Reservations ----

	@Test
	void requestReservationStartsPendingAndHoldsNoStock() {
		Reservation reservation = lendingService.requestReservation(student.getId(), gluegun.getId(), 3,
				BASE.plus(Duration.ofHours(1)), BASE.plus(Duration.ofDays(2)));

		assertThat(reservation.getId()).isNotNull();
		assertThat(reservation.getStatus()).isEqualTo(ReservationStatus.PENDING);
		assertThat(reservation.getLocation()).isNull();
		assertThat(reservation.getQuantity()).isEqualTo(3);
		assertThat(reservation.getRequester().getId()).isEqualTo(student.getId());
		assertThat(stock().getReserved()).isZero();
		assertThat(lendingService.listReservationsForRequester(student.getId())).hasSize(1);
		assertThat(lendingService.listReservationsByStatus(ReservationStatus.PENDING)).hasSize(1);
	}

	@Test
	void requestReservationValidatesInput() {
		assertThatThrownBy(() -> lendingService.requestReservation(student.getId(), gluegun.getId(), 0, BASE,
				BASE.plus(Duration.ofDays(1))))
			.isInstanceOf(IllegalArgumentException.class);
		assertThatThrownBy(() -> lendingService.requestReservation(student.getId(), gluegun.getId(), 1, BASE,
				BASE))
			.isInstanceOf(IllegalArgumentException.class);
		assertThatThrownBy(() -> lendingService.requestReservation(student.getId(), gluegun.getId(), 1, BASE,
				BASE.minus(Duration.ofHours(1))))
			.isInstanceOf(IllegalArgumentException.class);

		catalogService.setItemActive(gluegun.getId(), false);
		assertThatThrownBy(() -> lendingService.requestReservation(student.getId(), gluegun.getId(), 1, BASE,
				BASE.plus(Duration.ofDays(1))))
			.isInstanceOf(IllegalArgumentException.class);
	}

	@Test
	void approveReservationReservesStockAndRecordsDecision() {
		Reservation reservation = requestedApprovedReservation(4);

		assertThat(reservation.getStatus()).isEqualTo(ReservationStatus.APPROVED);
		assertThat(reservation.getLocation().getId()).isEqualTo(shelf.getId());
		assertThat(reservation.getDecidedBy().getId()).isEqualTo(staff.getId());
		assertThat(reservation.getDecidedAt()).isEqualTo(BASE);
		assertThat(stock().getReserved()).isEqualTo(4);
		assertThat(stock().available()).isEqualTo(6);
	}

	@Test
	void approveFailsWhenStockUnavailableAndLeavesReservationPending() {
		Reservation reservation = lendingService.requestReservation(student.getId(), gluegun.getId(), 11,
				BASE, BASE.plus(Duration.ofDays(2)));

		assertThatThrownBy(
				() -> lendingService.approveReservation(reservation.getId(), shelf.getId(), staff.getId()))
			.isInstanceOf(InsufficientStockException.class);

		Reservation reloaded = lendingService.getReservation(reservation.getId());
		assertThat(reloaded.getStatus()).isEqualTo(ReservationStatus.PENDING);
		assertThat(reloaded.getLocation()).isNull();
		assertThat(stock().getReserved()).isZero();
	}

	@Test
	void rejectReservationMarksRejectedAndCannotBeApprovedAfterwards() {
		Reservation reservation = lendingService.requestReservation(student.getId(), gluegun.getId(), 2,
				BASE, BASE.plus(Duration.ofDays(2)));

		Reservation rejected = lendingService.rejectReservation(reservation.getId(), staff.getId());

		assertThat(rejected.getStatus()).isEqualTo(ReservationStatus.REJECTED);
		assertThat(rejected.getDecidedBy().getId()).isEqualTo(staff.getId());
		assertThat(rejected.getDecidedAt()).isEqualTo(BASE);
		assertThatThrownBy(
				() -> lendingService.approveReservation(reservation.getId(), shelf.getId(), staff.getId()))
			.isInstanceOf(IllegalStateException.class);
	}

	@Test
	void cancelPendingReservationDoesNotTouchStock() {
		Reservation reservation = lendingService.requestReservation(student.getId(), gluegun.getId(), 2,
				BASE, BASE.plus(Duration.ofDays(2)));

		Reservation cancelled = lendingService.cancelReservation(reservation.getId(), student.getId());

		assertThat(cancelled.getStatus()).isEqualTo(ReservationStatus.CANCELLED);
		assertThat(stock().getReserved()).isZero();
	}

	@Test
	void cancelApprovedReservationReleasesReservedStockAndOnlyRequesterMayCancel() {
		Reservation reservation = requestedApprovedReservation(3);
		assertThat(stock().getReserved()).isEqualTo(3);

		assertThatThrownBy(() -> lendingService.cancelReservation(reservation.getId(), otherStudent.getId()))
			.isInstanceOf(IllegalArgumentException.class);
		assertThat(stock().getReserved()).isEqualTo(3);

		Reservation cancelled = lendingService.cancelReservation(reservation.getId(), student.getId());

		assertThat(cancelled.getStatus()).isEqualTo(ReservationStatus.CANCELLED);
		assertThat(stock().getReserved()).isZero();
		assertThat(stock().available()).isEqualTo(10);
		assertThatThrownBy(() -> lendingService.cancelReservation(reservation.getId(), student.getId()))
			.isInstanceOf(IllegalStateException.class);
	}

	@Test
	void fulfillReservationCreatesActiveLoanAndMovesStockToOnLoan() {
		Reservation reservation = requestedApprovedReservation(4);
		Instant dueAt = clock.instant().plus(Duration.ofDays(3));

		Loan loan = lendingService.fulfillReservation(reservation.getId(), dueAt, staff.getId());

		assertThat(loan.getStatus()).isEqualTo(LoanStatus.ACTIVE);
		assertThat(loan.getBorrower().getId()).isEqualTo(student.getId());
		assertThat(loan.getCreatedBy().getId()).isEqualTo(staff.getId());
		assertThat(loan.getBorrowedAt()).isEqualTo(BASE);
		assertThat(loan.getDueAt()).isEqualTo(dueAt);
		assertThat(loan.getLines()).singleElement().satisfies(line -> {
			assertThat(line.getItem().getId()).isEqualTo(gluegun.getId());
			assertThat(line.getLocation().getId()).isEqualTo(shelf.getId());
			assertThat(line.getQuantity()).isEqualTo(4);
		});
		assertThat(lendingService.getReservation(reservation.getId()).getStatus()).isEqualTo(ReservationStatus.FULFILLED);
		assertThat(stock().getReserved()).isZero();
		assertThat(stock().getOnLoan()).isEqualTo(4);
		assertThat(stock().available()).isEqualTo(6);
	}

	@Test
	void fulfillReservationRejectsPastDueDate() {
		Reservation reservation = requestedApprovedReservation(2);

		assertThatThrownBy(() -> lendingService.fulfillReservation(reservation.getId(),
				clock.instant().minus(Duration.ofHours(1)), staff.getId()))
			.isInstanceOf(IllegalArgumentException.class);
		assertThat(lendingService.getReservation(reservation.getId()).getStatus()).isEqualTo(ReservationStatus.APPROVED);
		assertThat(stock().getReserved()).isEqualTo(2);
	}

	@Test
	void expireReservationsReleasesStockOnlyAfterHoldingPeriod() {
		requestedApprovedReservation(5);
		assertThat(stock().getReserved()).isEqualTo(5);

		assertThat(lendingService.expireReservations()).isZero();
		assertThat(stock().getReserved()).isEqualTo(5);

		mutableClock().advance(Duration.ofDays(3));

		assertThat(lendingService.expireReservations()).isEqualTo(1);
		assertThat(stock().getReserved()).isZero();
		assertThat(stock().available()).isEqualTo(10);
		assertThat(lendingService.listReservationsByStatus(ReservationStatus.EXPIRED)).hasSize(1);
		assertThat(lendingService.expireReservations()).isZero();
	}

	@Test
	void expiryJobExpiresApprovedReservationsAndReleasesStock() {
		requestedApprovedReservation(5);
		ReservationExpiryJob job = new ReservationExpiryJob(lendingService);

		mutableClock().advance(Duration.ofDays(3));
		job.expireReservations();
		job.expireReservations();

		assertThat(stock().getReserved()).isZero();
		assertThat(stock().available()).isEqualTo(10);
		assertThat(lendingService.listReservationsByStatus(ReservationStatus.EXPIRED)).hasSize(1);
	}

	// ---- Loans ----

	@Test
	void createLoanChecksOutStockAndCreatesLines() {
		Loan loan = createLoan(6, Duration.ofDays(2));

		assertThat(loan.getId()).isNotNull();
		assertThat(loan.getStatus()).isEqualTo(LoanStatus.ACTIVE);
		assertThat(loan.getLines()).singleElement().satisfies(line -> {
			assertThat(line.getId()).isNotNull();
			assertThat(line.getQuantity()).isEqualTo(6);
			assertThat(line.getQuantityReturned()).isZero();
			assertThat(line.getRemaining()).isEqualTo(6);
		});
		assertThat(stock().getOnLoan()).isEqualTo(6);
		assertThat(stock().available()).isEqualTo(4);
		assertThat(loan.getNotes()).isEqualTo("test loan");
	}

	@Test
	void createLoanValidatesLinesAndDueDate() {
		assertThatThrownBy(() -> lendingService.createLoan(student.getId(), staff.getId(), List.of(),
				clock.instant().plus(Duration.ofDays(1)), null))
			.isInstanceOf(IllegalArgumentException.class);
		assertThatThrownBy(() -> lendingService.createLoan(student.getId(), staff.getId(),
				List.of(new LoanLineRequest(gluegun.getId(), shelf.getId(), 1)), clock.instant(), null))
			.isInstanceOf(IllegalArgumentException.class);
		assertThatThrownBy(() -> lendingService.createLoan(student.getId(), staff.getId(),
				List.of(new LoanLineRequest(gluegun.getId(), shelf.getId(), 0)), clock.instant().plus(Duration.ofDays(1)),
				null))
			.isInstanceOf(IllegalArgumentException.class);
		assertThatThrownBy(() -> lendingService.createLoan(student.getId(), staff.getId(),
				List.of(new LoanLineRequest(gluegun.getId(), shelf.getId(), 11)),
				clock.instant().plus(Duration.ofDays(1)), null))
			.isInstanceOf(InsufficientStockException.class);
		assertThat(stock().getOnLoan()).isZero();
	}

	@Test
	void partialAndFullReturnUpdateStatusAndStock() {
		Loan loan = createLoan(5, Duration.ofDays(2));
		Long lineId = loan.getLines().get(0).getId();

		Loan partial = lendingService.returnLoanLine(loan.getId(), lineId, 2);

		assertThat(partial.getStatus()).isEqualTo(LoanStatus.PARTIALLY_RETURNED);
		assertThat(partial.getReturnedAt()).isNull();
		assertThat(partial.getLines().get(0).getRemaining()).isEqualTo(3);
		assertThat(stock().getOnLoan()).isEqualTo(3);
		assertThat(stock().available()).isEqualTo(7);

		mutableClock().advance(Duration.ofHours(1));
		Loan closed = lendingService.returnLoanLine(loan.getId(), lineId, 3);

		assertThat(closed.getStatus()).isEqualTo(LoanStatus.RETURNED);
		assertThat(closed.getReturnedAt()).isEqualTo(clock.instant());
		assertThat(closed.getLines().get(0).getRemaining()).isZero();
		assertThat(stock().getOnLoan()).isZero();
		assertThat(stock().available()).isEqualTo(10);
	}

	@Test
	void returnLoanFullyReturnsAllLines() {
		Item stapler = catalogService.createItem("Stapler", null, null, null);
		inventoryService.adjustStock(stapler.getId(), shelf.getId(), AdjustmentType.NEW, 4, null, staff.getId());
		Loan loan = lendingService.createLoan(student.getId(), staff.getId(),
				List.of(new LoanLineRequest(gluegun.getId(), shelf.getId(), 2),
						new LoanLineRequest(stapler.getId(), shelf.getId(), 3)),
				clock.instant().plus(Duration.ofDays(1)), null);
		lendingService.returnLoanLine(loan.getId(), loan.getLines().get(0).getId(), 1);

		Loan closed = lendingService.returnLoanFully(loan.getId());

		assertThat(closed.getStatus()).isEqualTo(LoanStatus.RETURNED);
		assertThat(closed.getLines()).allSatisfy(line -> assertThat(line.getRemaining()).isZero());
		assertThat(stock().getOnLoan()).isZero();
		assertThat(inventoryService.getStock(stapler.getId(), shelf.getId()).getOnLoan()).isZero();
	}

	@Test
	void cannotReturnMoreThanOutstandingOrReturnClosedLoan() {
		Loan loan = createLoan(3, Duration.ofDays(2));
		Long lineId = loan.getLines().get(0).getId();

		assertThatThrownBy(() -> lendingService.returnLoanLine(loan.getId(), lineId, 4))
			.isInstanceOf(IllegalArgumentException.class);
		assertThatThrownBy(() -> lendingService.returnLoanLine(loan.getId(), 999L, 1))
			.isInstanceOf(IllegalArgumentException.class);

		lendingService.returnLoanFully(loan.getId());

		assertThatThrownBy(() -> lendingService.returnLoanLine(loan.getId(), lineId, 1))
			.isInstanceOf(IllegalStateException.class);
		assertThatThrownBy(() -> lendingService.returnLoanFully(loan.getId()))
			.isInstanceOf(IllegalStateException.class);
	}

	@Test
	void overdueLoansAreDerivedFromClock() {
		Loan loan = createLoan(2, Duration.ofHours(1));
		assertThat(lendingService.isOverdue(loan)).isFalse();
		assertThat(lendingService.listOverdueLoans()).isEmpty();

		mutableClock().advance(Duration.ofHours(2));

		assertThat(lendingService.isOverdue(loan)).isTrue();
		assertThat(lendingService.listOverdueLoans()).extracting(Loan::getId).containsExactly(loan.getId());
		assertThat(lendingService.listActiveLoans()).hasSize(1);

		lendingService.returnLoanFully(loan.getId());
		assertThat(lendingService.listOverdueLoans()).isEmpty();
		assertThat(lendingService.listActiveLoans()).isEmpty();
	}

	@Test
	void loanListingsAreScopedCorrectly() {
		Loan studentLoan = createLoan(1, Duration.ofDays(1));
		Loan otherLoan = lendingService.createLoan(otherStudent.getId(), staff.getId(),
				List.of(new LoanLineRequest(gluegun.getId(), shelf.getId(), 1)),
				clock.instant().plus(Duration.ofDays(1)), null);

		assertThat(lendingService.listLoansForBorrower(student.getId())).extracting(Loan::getId)
			.containsExactly(studentLoan.getId());
		assertThat(lendingService.listLoansForBorrower(otherStudent.getId())).extracting(Loan::getId)
			.containsExactly(otherLoan.getId());
		assertThat(lendingService.listAllLoans()).hasSize(2);
	}

	@Test
	void unknownIdentifiersThrowNotFound() {
		assertThatThrownBy(() -> lendingService.getReservation(999L)).isInstanceOf(ReservationNotFoundException.class);
		assertThatThrownBy(() -> lendingService.getLoan(999L)).isInstanceOf(LoanNotFoundException.class);
		assertThatThrownBy(() -> lendingService.approveReservation(999L, shelf.getId(), staff.getId()))
			.isInstanceOf(ReservationNotFoundException.class);
		assertThatThrownBy(() -> lendingService.returnLoanFully(999L)).isInstanceOf(LoanNotFoundException.class);
	}

}
