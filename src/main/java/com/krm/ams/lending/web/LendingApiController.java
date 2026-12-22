package com.krm.ams.lending.web;

import java.util.List;
import java.util.Locale;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.krm.ams.identity.User;
import com.krm.ams.identity.UserService;
import com.krm.ams.lending.LendingService;
import com.krm.ams.lending.Loan;
import com.krm.ams.lending.LoanLineRequest;
import com.krm.ams.lending.ReservationStatus;
import com.krm.ams.lending.web.LendingDtos.ApproveReservationRequest;
import com.krm.ams.lending.web.LendingDtos.CreateLoanRequest;
import com.krm.ams.lending.web.LendingDtos.CreateReservationRequest;
import com.krm.ams.lending.web.LendingDtos.FulfillReservationRequest;
import com.krm.ams.lending.web.LendingDtos.LoanLineRequestDto;
import com.krm.ams.lending.web.LendingDtos.LoanResponse;
import com.krm.ams.lending.web.LendingDtos.ReservationResponse;
import com.krm.ams.lending.web.LendingDtos.ReturnRequest;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api")
public class LendingApiController {

	private final LendingService lending;
	private final UserService users;

	public LendingApiController(LendingService lending, UserService users) {
		this.lending = lending;
		this.users = users;
	}

	// ---- Reservations ----

	@PostMapping("/reservations")
	@ResponseStatus(HttpStatus.CREATED)
	public ReservationResponse requestReservation(@Valid @RequestBody CreateReservationRequest request,
			@AuthenticationPrincipal UserDetails principal) {
		User requester = currentUser(principal);
		var reservation = lending.requestReservation(requester.getId(), request.itemId(), request.quantity(),
				request.desiredFrom(), request.desiredUntil());
		return ReservationResponse.from(reservation);
	}

	@GetMapping("/reservations/mine")
	public List<ReservationResponse> myReservations(@AuthenticationPrincipal UserDetails principal) {
		return lending.listReservationsForRequester(currentUser(principal).getId())
			.stream()
			.map(ReservationResponse::from)
			.toList();
	}

	@GetMapping("/reservations")
	@PreAuthorize("hasRole('STAFF')")
	public List<ReservationResponse> listReservations(
			@RequestParam(defaultValue = "PENDING") ReservationStatus status) {
		return lending.listReservationsByStatus(status).stream().map(ReservationResponse::from).toList();
	}

	@PostMapping("/reservations/{id}/approve")
	@PreAuthorize("hasRole('STAFF')")
	public ReservationResponse approveReservation(@PathVariable Long id,
			@Valid @RequestBody ApproveReservationRequest request, @AuthenticationPrincipal UserDetails principal) {
		var reservation = lending.approveReservation(id, request.locationId(), currentUser(principal).getId());
		return ReservationResponse.from(reservation);
	}

	@PostMapping("/reservations/{id}/reject")
	@PreAuthorize("hasRole('STAFF')")
	public ReservationResponse rejectReservation(@PathVariable Long id,
			@AuthenticationPrincipal UserDetails principal) {
		return ReservationResponse.from(lending.rejectReservation(id, currentUser(principal).getId()));
	}

	@PostMapping("/reservations/{id}/cancel")
	public ReservationResponse cancelReservation(@PathVariable Long id,
			@AuthenticationPrincipal UserDetails principal) {
		return ReservationResponse.from(lending.cancelReservation(id, currentUser(principal).getId()));
	}

	@PostMapping("/reservations/{id}/fulfill")
	@ResponseStatus(HttpStatus.CREATED)
	@PreAuthorize("hasRole('STAFF')")
	public LoanResponse fulfillReservation(@PathVariable Long id,
			@Valid @RequestBody FulfillReservationRequest request, @AuthenticationPrincipal UserDetails principal) {
		Loan loan = lending.fulfillReservation(id, request.dueAt(), currentUser(principal).getId());
		return LoanResponse.from(loan, lending.isOverdue(loan));
	}

	// ---- Loans ----

	@PostMapping("/loans")
	@ResponseStatus(HttpStatus.CREATED)
	@PreAuthorize("hasRole('STAFF')")
	public LoanResponse createLoan(@Valid @RequestBody CreateLoanRequest request,
			@AuthenticationPrincipal UserDetails principal) {
		List<LoanLineRequest> lines = request.lines()
			.stream()
			.map(line -> new LoanLineRequest(line.itemId(), line.locationId(), line.quantity()))
			.toList();
		Loan loan = lending.createLoan(request.borrowerId(), currentUser(principal).getId(), lines, request.dueAt(),
				request.notes());
		return LoanResponse.from(loan, lending.isOverdue(loan));
	}

	@GetMapping("/loans/mine")
	public List<LoanResponse> myLoans(@AuthenticationPrincipal UserDetails principal) {
		return toResponses(lending.listLoansForBorrower(currentUser(principal).getId()));
	}

	@GetMapping("/loans")
	@PreAuthorize("hasRole('STAFF')")
	public List<LoanResponse> listLoans(@RequestParam(defaultValue = "all") String scope) {
		List<Loan> loans = switch (scope.toLowerCase(Locale.ROOT)) {
			case "all" -> lending.listAllLoans();
			case "active" -> lending.listActiveLoans();
			case "overdue" -> lending.listOverdueLoans();
			default -> throw new IllegalArgumentException("Unsupported scope '" + scope + "'; use all, active or overdue");
		};
		return toResponses(loans);
	}

	@GetMapping("/loans/{id}")
	public LoanResponse getLoan(@PathVariable Long id, @AuthenticationPrincipal UserDetails principal) {
		Loan loan = lending.getLoan(id);
		User current = currentUser(principal);
		if (!loan.getBorrower().getId().equals(current.getId()) && !isStaff(principal)) {
			throw new AccessDeniedException("You can only view your own loans");
		}
		return LoanResponse.from(loan, lending.isOverdue(loan));
	}

	@PostMapping("/loans/{id}/lines/{lineId}/return")
	@PreAuthorize("hasRole('STAFF')")
	public LoanResponse returnLoanLine(@PathVariable Long id, @PathVariable Long lineId,
			@Valid @RequestBody ReturnRequest request) {
		Loan loan = lending.returnLoanLine(id, lineId, request.quantity());
		return LoanResponse.from(loan, lending.isOverdue(loan));
	}

	@PostMapping("/loans/{id}/return")
	@PreAuthorize("hasRole('STAFF')")
	public LoanResponse returnLoanFully(@PathVariable Long id) {
		Loan loan = lending.returnLoanFully(id);
		return LoanResponse.from(loan, lending.isOverdue(loan));
	}

	// ---- Helpers ----

	private User currentUser(UserDetails principal) {
		return users.getByEmail(principal.getUsername());
	}

	private static boolean isStaff(UserDetails principal) {
		return principal.getAuthorities()
			.stream()
			.anyMatch(authority -> authority.getAuthority().equals("ROLE_STAFF")
					|| authority.getAuthority().equals("ROLE_ADMIN"));
	}

	private List<LoanResponse> toResponses(List<Loan> loans) {
		return loans.stream().map(loan -> LoanResponse.from(loan, lending.isOverdue(loan))).toList();
	}

}
