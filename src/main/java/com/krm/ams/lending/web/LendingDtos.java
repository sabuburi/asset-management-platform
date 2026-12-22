package com.krm.ams.lending.web;

import java.time.Instant;
import java.util.List;

import com.krm.ams.lending.Loan;
import com.krm.ams.lending.LoanLine;
import com.krm.ams.lending.LoanStatus;
import com.krm.ams.lending.Reservation;
import com.krm.ams.lending.ReservationStatus;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public final class LendingDtos {

	private LendingDtos() {
	}

	public record CreateReservationRequest(@NotNull Long itemId, @NotNull @Positive Integer quantity,
			@NotNull Instant desiredFrom, @NotNull Instant desiredUntil) {
	}

	public record ApproveReservationRequest(@NotNull Long locationId) {
	}

	public record FulfillReservationRequest(@NotNull Instant dueAt) {
	}

	public record LoanLineRequestDto(@NotNull Long itemId, @NotNull Long locationId,
			@NotNull @Positive Integer quantity) {
	}

	public record CreateLoanRequest(@NotNull Long borrowerId, @NotNull Instant dueAt, String notes,
			@NotNull @NotEmpty @Valid List<LoanLineRequestDto> lines) {
	}

	public record ReturnRequest(@NotNull @Positive Integer quantity) {
	}

	public record ReservationResponse(Long id, Long requesterId, String requesterName, Long itemId, String itemName,
			Long locationId, String locationCode, int quantity, Instant desiredFrom, Instant desiredUntil,
			ReservationStatus status, Long decidedById, Instant decidedAt, Instant createdAt) {

		public static ReservationResponse from(Reservation reservation) {
			return new ReservationResponse(reservation.getId(), reservation.getRequester().getId(),
					reservation.getRequester().getFullName(), reservation.getItem().getId(),
					reservation.getItem().getName(),
					reservation.getLocation() != null ? reservation.getLocation().getId() : null,
					reservation.getLocation() != null ? reservation.getLocation().getCode() : null,
					reservation.getQuantity(), reservation.getDesiredFrom(), reservation.getDesiredUntil(),
					reservation.getStatus(),
					reservation.getDecidedBy() != null ? reservation.getDecidedBy().getId() : null,
					reservation.getDecidedAt(), reservation.getCreatedAt());
		}

	}

	public record LoanLineResponse(Long id, Long itemId, String itemName, Long locationId, String locationCode,
			int quantity, int quantityReturned, int remaining) {

		public static LoanLineResponse from(LoanLine line) {
			return new LoanLineResponse(line.getId(), line.getItem().getId(), line.getItem().getName(),
					line.getLocation().getId(), line.getLocation().getCode(), line.getQuantity(),
					line.getQuantityReturned(), line.getRemaining());
		}

	}

	public record LoanResponse(Long id, Long borrowerId, String borrowerName, Long createdById, LoanStatus status,
			Instant borrowedAt, Instant dueAt, Instant returnedAt, boolean overdue, String notes,
			List<LoanLineResponse> lines) {

		public static LoanResponse from(Loan loan, boolean overdue) {
			return new LoanResponse(loan.getId(), loan.getBorrower().getId(), loan.getBorrower().getFullName(),
					loan.getCreatedBy().getId(), loan.getStatus(), loan.getBorrowedAt(), loan.getDueAt(),
					loan.getReturnedAt(), overdue, loan.getNotes(),
					loan.getLines().stream().map(LoanLineResponse::from).toList());
		}

	}

}
