package com.krm.ams.lending;

import java.time.Clock;
import java.time.Instant;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.krm.ams.catalog.CatalogService;
import com.krm.ams.catalog.Item;
import com.krm.ams.catalog.Location;
import com.krm.ams.identity.User;
import com.krm.ams.identity.UserService;
import com.krm.ams.inventory.InventoryService;

/**
 * Orchestrates reservations and loans, delegating every stock change to
 * {@link InventoryService}. All time-based decisions use the injected {@link Clock}.
 */
@Service
public class LendingService {

	private static final List<LoanStatus> OPEN_LOAN_STATUSES = List.of(LoanStatus.ACTIVE, LoanStatus.PARTIALLY_RETURNED);

	private final LoanRepository loans;
	private final ReservationRepository reservations;
	private final UserService users;
	private final CatalogService catalog;
	private final InventoryService inventory;
	private final Clock clock;

	public LendingService(LoanRepository loans, ReservationRepository reservations, UserService users,
			CatalogService catalog, InventoryService inventory, Clock clock) {
		this.loans = loans;
		this.reservations = reservations;
		this.users = users;
		this.catalog = catalog;
		this.inventory = inventory;
		this.clock = clock;
	}

	// ---- Reservations ----

	@Transactional
	public Reservation requestReservation(Long requesterId, Long itemId, int quantity, Instant desiredFrom,
			Instant desiredUntil) {
		requirePositive(quantity, "Quantity");
		Instant now = clock.instant();
		if (desiredFrom == null || desiredUntil == null) {
			throw new IllegalArgumentException("Desired dates are required");
		}
		if (!desiredUntil.isAfter(desiredFrom)) {
			throw new IllegalArgumentException("desiredUntil must be after desiredFrom");
		}
		if (!desiredUntil.isAfter(now)) {
			throw new IllegalArgumentException("desiredUntil must be in the future");
		}
		User requester = users.getUser(requesterId);
		Item item = catalog.getItem(itemId);
		if (!item.isActive()) {
			throw new IllegalArgumentException("Item '" + item.getName() + "' is not active");
		}
		Reservation reservation = reservations.save(new Reservation(requester, item, quantity, desiredFrom, desiredUntil));
		return reloadReservation(reservation.getId());
	}

	@Transactional
	public Reservation approveReservation(Long reservationId, Long locationId, Long staffId) {
		Reservation reservation = lockReservation(reservationId);
		requireReservationStatus(reservation, ReservationStatus.PENDING);
		User staff = users.getUser(staffId);
		Location location = catalog.getLocation(locationId);
		inventory.reserve(reservation.getItem().getId(), location.getId(), reservation.getQuantity());
		reservation.approve(location, staff, clock.instant());
		reservations.save(reservation);
		return reloadReservation(reservationId);
	}

	@Transactional
	public Reservation rejectReservation(Long reservationId, Long staffId) {
		Reservation reservation = lockReservation(reservationId);
		requireReservationStatus(reservation, ReservationStatus.PENDING);
		User staff = users.getUser(staffId);
		reservation.reject(staff, clock.instant());
		reservations.save(reservation);
		return reloadReservation(reservationId);
	}

	@Transactional
	public Reservation cancelReservation(Long reservationId, Long actorId) {
		Reservation reservation = lockReservation(reservationId);
		if (!reservation.getRequester().getId().equals(actorId)) {
			throw new IllegalArgumentException("Only the requester can cancel this reservation");
		}
		ReservationStatus status = reservation.getStatus();
		if (status != ReservationStatus.PENDING && status != ReservationStatus.APPROVED) {
			throw new IllegalStateException("Reservation cannot be cancelled from status " + status);
		}
		if (status == ReservationStatus.APPROVED) {
			inventory.releaseReserved(reservation.getItem().getId(), reservation.getLocation().getId(),
					reservation.getQuantity());
		}
		reservation.cancel();
		reservations.save(reservation);
		return reloadReservation(reservationId);
	}

	/**
	 * Converts an APPROVED reservation into an ACTIVE loan, moving the held stock onto loan.
	 */
	@Transactional
	public Loan fulfillReservation(Long reservationId, Instant dueAt, Long staffId) {
		Reservation reservation = lockReservation(reservationId);
		requireReservationStatus(reservation, ReservationStatus.APPROVED);
		User staff = users.getUser(staffId);
		Instant now = clock.instant();
		requireDueDateAfter(dueAt, now);

		Item item = reservation.getItem();
		Location location = reservation.getLocation();
		inventory.checkoutFromReservation(item.getId(), location.getId(), reservation.getQuantity());

		Loan loan = new Loan(reservation.getRequester(), staff, now, dueAt, "Reservation #" + reservationId);
		loan.addLine(new LoanLine(loan, item, location, reservation.getQuantity()));
		reservation.fulfill();
		reservations.save(reservation);
		loans.save(loan);
		return reloadLoan(loan.getId());
	}

	/**
	 * Expires APPROVED reservations whose holding period has passed and releases their stock.
	 *
	 * @return the number of reservations expired
	 */
	@Transactional
	public int expireReservations() {
		Instant now = clock.instant();
		List<Reservation> expired = reservations.findByStatusAndDesiredUntilBefore(ReservationStatus.APPROVED, now);
		for (Reservation reservation : expired) {
			inventory.releaseReserved(reservation.getItem().getId(), reservation.getLocation().getId(),
					reservation.getQuantity());
			reservation.expire();
			reservations.save(reservation);
		}
		return expired.size();
	}

	@Transactional(readOnly = true)
	public Reservation getReservation(Long reservationId) {
		return reservations.findByIdWithDetails(reservationId)
			.orElseThrow(() -> new ReservationNotFoundException("Reservation " + reservationId + " not found"));
	}

	@Transactional(readOnly = true)
	public List<Reservation> listReservationsForRequester(Long requesterId) {
		return reservations.findByRequesterIdWithDetails(requesterId);
	}

	@Transactional(readOnly = true)
	public List<Reservation> listReservationsByStatus(ReservationStatus status) {
		return reservations.findByStatusWithDetails(status);
	}

	// ---- Loans ----

	@Transactional
	public Loan createLoan(Long borrowerId, Long staffId, List<LoanLineRequest> lineRequests, Instant dueAt,
			String notes) {
		if (lineRequests == null || lineRequests.isEmpty()) {
			throw new IllegalArgumentException("At least one loan line is required");
		}
		Instant now = clock.instant();
		requireDueDateAfter(dueAt, now);
		User borrower = users.getUser(borrowerId);
		User staff = users.getUser(staffId);

		Loan loan = new Loan(borrower, staff, now, dueAt, trimToNull(notes));
		for (LoanLineRequest request : lineRequests) {
			if (request == null) {
				throw new IllegalArgumentException("Loan line request is required");
			}
			requirePositive(request.quantity(), "Quantity");
			Item item = catalog.getItem(request.itemId());
			Location location = catalog.getLocation(request.locationId());
			inventory.checkoutDirect(item.getId(), location.getId(), request.quantity());
			loan.addLine(new LoanLine(loan, item, location, request.quantity()));
		}
		loans.save(loan);
		return reloadLoan(loan.getId());
	}

	@Transactional
	public Loan returnLoanLine(Long loanId, Long lineId, int quantity) {
		requirePositive(quantity, "Return quantity");
		Loan loan = lockLoan(loanId);
		if (loan.getStatus() == LoanStatus.RETURNED) {
			throw new IllegalStateException("Loan " + loanId + " is already fully returned");
		}
		LoanLine line = loan.getLines().stream()
			.filter(candidate -> candidate.getId().equals(lineId))
			.findFirst()
			.orElseThrow(() -> new IllegalArgumentException("Loan line " + lineId + " does not belong to loan " + loanId));
		line.recordReturn(quantity);
		inventory.checkin(line.getItem().getId(), line.getLocation().getId(), quantity);
		loan.refreshReturnState(clock.instant());
		loans.save(loan);
		return reloadLoan(loanId);
	}

	/**
	 * Returns every outstanding unit on a loan.
	 */
	@Transactional
	public Loan returnLoanFully(Long loanId) {
		Loan loan = lockLoan(loanId);
		if (loan.getStatus() == LoanStatus.RETURNED) {
			throw new IllegalStateException("Loan " + loanId + " is already fully returned");
		}
		for (LoanLine line : loan.getLines()) {
			int remaining = line.getRemaining();
			if (remaining > 0) {
				line.recordReturn(remaining);
				inventory.checkin(line.getItem().getId(), line.getLocation().getId(), remaining);
			}
		}
		loan.refreshReturnState(clock.instant());
		loans.save(loan);
		return reloadLoan(loanId);
	}

	@Transactional(readOnly = true)
	public Loan getLoan(Long loanId) {
		return loans.findByIdWithLines(loanId)
			.orElseThrow(() -> new LoanNotFoundException("Loan " + loanId + " not found"));
	}

	@Transactional(readOnly = true)
	public List<Loan> listLoansForBorrower(Long borrowerId) {
		return loans.findByBorrowerIdWithLines(borrowerId);
	}

	@Transactional(readOnly = true)
	public List<Loan> listAllLoans() {
		return loans.findAllWithLines();
	}

	@Transactional(readOnly = true)
	public List<Loan> listActiveLoans() {
		return loans.findByStatusInWithLines(OPEN_LOAN_STATUSES);
	}

	@Transactional(readOnly = true)
	public List<Loan> listOverdueLoans() {
		return loans.findOverdueWithLines(OPEN_LOAN_STATUSES, clock.instant());
	}

	public boolean isOverdue(Loan loan) {
		return loan.isOverdue(clock.instant());
	}

	// ---- Helpers ----

	private Reservation lockReservation(Long reservationId) {
		return reservations.findByIdForUpdate(reservationId)
			.orElseThrow(() -> new ReservationNotFoundException("Reservation " + reservationId + " not found"));
	}

	private Loan lockLoan(Long loanId) {
		return loans.findByIdForUpdate(loanId)
			.orElseThrow(() -> new LoanNotFoundException("Loan " + loanId + " not found"));
	}

	private Reservation reloadReservation(Long reservationId) {
		return reservations.findByIdWithDetails(reservationId)
			.orElseThrow(() -> new ReservationNotFoundException("Reservation " + reservationId + " not found"));
	}

	private Loan reloadLoan(Long loanId) {
		return loans.findByIdWithLines(loanId)
			.orElseThrow(() -> new LoanNotFoundException("Loan " + loanId + " not found"));
	}

	private static void requireReservationStatus(Reservation reservation, ReservationStatus expected) {
		if (reservation.getStatus() != expected) {
			throw new IllegalStateException("Reservation must be " + expected + " but is " + reservation.getStatus());
		}
	}

	private static void requireDueDateAfter(Instant dueAt, Instant now) {
		if (dueAt == null || !dueAt.isAfter(now)) {
			throw new IllegalArgumentException("Due date must be in the future");
		}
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
