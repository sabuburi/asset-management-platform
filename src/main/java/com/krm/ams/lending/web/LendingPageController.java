package com.krm.ams.lending.web;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Locale;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.krm.ams.catalog.CatalogService;
import com.krm.ams.identity.Role;
import com.krm.ams.identity.User;
import com.krm.ams.identity.UserService;
import com.krm.ams.lending.LendingService;
import com.krm.ams.lending.Loan;
import com.krm.ams.lending.LoanLineRequest;
import com.krm.ams.lending.ReservationStatus;

@Controller
public class LendingPageController {

	private final LendingService lending;
	private final CatalogService catalog;
	private final UserService users;

	public LendingPageController(LendingService lending, CatalogService catalog, UserService users) {
		this.lending = lending;
		this.catalog = catalog;
		this.users = users;
	}

	// ---- Student pages ----

	@GetMapping("/reservations")
	public String myReservations(@AuthenticationPrincipal UserDetails principal, Model model) {
		User user = users.getByEmail(principal.getUsername());
		model.addAttribute("reservations", lending.listReservationsForRequester(user.getId()));
		model.addAttribute("items", catalog.listItems(false));
		return "reservations";
	}

	@PostMapping("/reservations")
	public String createReservation(@RequestParam Long itemId, @RequestParam int quantity,
			@RequestParam String desiredFrom, @RequestParam String desiredUntil,
			@AuthenticationPrincipal UserDetails principal, RedirectAttributes redirect) {
		try {
			User user = users.getByEmail(principal.getUsername());
			lending.requestReservation(user.getId(), itemId, quantity, parseDateTime(desiredFrom, "Desired from"),
					parseDateTime(desiredUntil, "Desired until"));
			redirect.addFlashAttribute("success", "Reservation request submitted.");
		}
		catch (RuntimeException ex) {
			redirect.addFlashAttribute("error", ex.getMessage());
		}
		return "redirect:/reservations";
	}

	@PostMapping("/reservations/{id}/cancel")
	public String cancelReservation(@PathVariable Long id, @AuthenticationPrincipal UserDetails principal,
			RedirectAttributes redirect) {
		try {
			User user = users.getByEmail(principal.getUsername());
			lending.cancelReservation(id, user.getId());
			redirect.addFlashAttribute("success", "Reservation cancelled.");
		}
		catch (RuntimeException ex) {
			redirect.addFlashAttribute("error", ex.getMessage());
		}
		return "redirect:/reservations";
	}

	@GetMapping("/loans")
	public String myLoans(@AuthenticationPrincipal UserDetails principal, Model model) {
		User user = users.getByEmail(principal.getUsername());
		model.addAttribute("loans", lending.listLoansForBorrower(user.getId()));
		return "loans";
	}

	// ---- Staff pages ----

	@GetMapping("/staff/reservations")
	@PreAuthorize("hasRole('STAFF')")
	public String staffReservations(@RequestParam(defaultValue = "PENDING") ReservationStatus status, Model model) {
		model.addAttribute("reservations", lending.listReservationsByStatus(status));
		model.addAttribute("selectedStatus", status);
		model.addAttribute("statuses", ReservationStatus.values());
		model.addAttribute("locations", catalog.listLocations());
		return "staff/reservations";
	}

	@PostMapping("/staff/reservations/{id}/approve")
	@PreAuthorize("hasRole('STAFF')")
	public String approveReservation(@PathVariable Long id, @RequestParam Long locationId,
			@AuthenticationPrincipal UserDetails principal, RedirectAttributes redirect) {
		try {
			lending.approveReservation(id, locationId, users.getByEmail(principal.getUsername()).getId());
			redirect.addFlashAttribute("success", "Reservation approved and stock reserved.");
		}
		catch (RuntimeException ex) {
			redirect.addFlashAttribute("error", ex.getMessage());
		}
		return "redirect:/staff/reservations";
	}

	@PostMapping("/staff/reservations/{id}/reject")
	@PreAuthorize("hasRole('STAFF')")
	public String rejectReservation(@PathVariable Long id, @AuthenticationPrincipal UserDetails principal,
			RedirectAttributes redirect) {
		try {
			lending.rejectReservation(id, users.getByEmail(principal.getUsername()).getId());
			redirect.addFlashAttribute("success", "Reservation rejected.");
		}
		catch (RuntimeException ex) {
			redirect.addFlashAttribute("error", ex.getMessage());
		}
		return "redirect:/staff/reservations";
	}

	@PostMapping("/staff/reservations/{id}/fulfill")
	@PreAuthorize("hasRole('STAFF')")
	public String fulfillReservation(@PathVariable Long id, @RequestParam String dueAt,
			@AuthenticationPrincipal UserDetails principal, RedirectAttributes redirect) {
		try {
			lending.fulfillReservation(id, parseDateTime(dueAt, "Due date"),
					users.getByEmail(principal.getUsername()).getId());
			redirect.addFlashAttribute("success", "Reservation fulfilled; loan created.");
		}
		catch (RuntimeException ex) {
			redirect.addFlashAttribute("error", ex.getMessage());
		}
		return "redirect:/staff/reservations";
	}

	@GetMapping("/staff/loans")
	@PreAuthorize("hasRole('STAFF')")
	public String staffLoans(@RequestParam(defaultValue = "all") String scope, Model model) {
		String normalized = scope.toLowerCase(Locale.ROOT);
		List<Loan> loans = switch (normalized) {
			case "active" -> lending.listActiveLoans();
			case "overdue" -> lending.listOverdueLoans();
			default -> {
				normalized = "all";
				yield lending.listAllLoans();
			}
		};
		model.addAttribute("loans", loans);
		model.addAttribute("scope", normalized);
		model.addAttribute("openStatuses", List.of(com.krm.ams.lending.LoanStatus.ACTIVE,
				com.krm.ams.lending.LoanStatus.PARTIALLY_RETURNED));
		model.addAttribute("items", catalog.listItems(false));
		model.addAttribute("locations", catalog.listLocations());
		model.addAttribute("students", users.listUsers()
			.stream()
			.filter(user -> user.getRole() == Role.STUDENT && user.isActive())
			.toList());
		return "staff/loans";
	}

	@PostMapping("/staff/loans")
	@PreAuthorize("hasRole('STAFF')")
	public String createLoan(@RequestParam Long borrowerId, @RequestParam Long itemId, @RequestParam Long locationId,
			@RequestParam int quantity, @RequestParam String dueAt,
			@RequestParam(required = false) String notes,
			@AuthenticationPrincipal UserDetails principal, RedirectAttributes redirect) {
		try {
			lending.createLoan(borrowerId, users.getByEmail(principal.getUsername()).getId(),
					List.of(new LoanLineRequest(itemId, locationId, quantity)), parseDateTime(dueAt, "Due date"),
					notes);
			redirect.addFlashAttribute("success", "Loan created.");
		}
		catch (RuntimeException ex) {
			redirect.addFlashAttribute("error", ex.getMessage());
		}
		return "redirect:/staff/loans";
	}

	@PostMapping("/staff/loans/{loanId}/lines/{lineId}/return-all")
	@PreAuthorize("hasRole('STAFF')")
	public String returnLine(@PathVariable Long loanId, @PathVariable Long lineId, RedirectAttributes redirect) {
		try {
			Loan loan = lending.getLoan(loanId);
			var line = loan.getLines()
				.stream()
				.filter(candidate -> candidate.getId().equals(lineId))
				.findFirst()
				.orElseThrow(() -> new IllegalArgumentException("Loan line " + lineId + " not found"));
			int remaining = line.getRemaining();
			if (remaining <= 0) {
				throw new IllegalStateException("Nothing is outstanding on this line");
			}
			lending.returnLoanLine(loanId, lineId, remaining);
			redirect.addFlashAttribute("success", "Returned " + remaining + " unit(s).");
		}
		catch (RuntimeException ex) {
			redirect.addFlashAttribute("error", ex.getMessage());
		}
		return "redirect:/staff/loans";
	}

	@PostMapping("/staff/loans/{loanId}/return-all")
	@PreAuthorize("hasRole('STAFF')")
	public String returnAll(@PathVariable Long loanId, RedirectAttributes redirect) {
		try {
			lending.returnLoanFully(loanId);
			redirect.addFlashAttribute("success", "Loan fully returned.");
		}
		catch (RuntimeException ex) {
			redirect.addFlashAttribute("error", ex.getMessage());
		}
		return "redirect:/staff/loans";
	}

	private static Instant parseDateTime(String value, String field) {
		if (value == null || value.isBlank()) {
			throw new IllegalArgumentException(field + " is required");
		}
		try {
			return LocalDateTime.parse(value.trim()).atZone(ZoneId.systemDefault()).toInstant();
		}
		catch (DateTimeParseException ex) {
			throw new IllegalArgumentException(field + " must be a valid date and time");
		}
	}

}
