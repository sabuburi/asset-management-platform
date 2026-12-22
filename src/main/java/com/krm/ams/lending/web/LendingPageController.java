package com.krm.ams.lending.web;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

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
import com.krm.ams.catalog.Item;
import com.krm.ams.catalog.Location;
import com.krm.ams.identity.Role;
import com.krm.ams.identity.User;
import com.krm.ams.identity.UserService;
import com.krm.ams.inventory.InventoryService;
import com.krm.ams.inventory.StockEntry;
import com.krm.ams.lending.LendingService;
import com.krm.ams.lending.Loan;
import com.krm.ams.lending.LoanLineRequest;
import com.krm.ams.lending.Reservation;
import com.krm.ams.lending.ReservationStatus;

@Controller
public class LendingPageController {

	private final LendingService lending;
	private final CatalogService catalog;
	private final InventoryService inventory;
	private final UserService users;

	public LendingPageController(LendingService lending, CatalogService catalog, InventoryService inventory,
			UserService users) {
		this.lending = lending;
		this.catalog = catalog;
		this.inventory = inventory;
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
		List<Location> locations = catalog.listLocations();
		Map<String, Integer> availability = new HashMap<>();
		for (StockEntry entry : inventory.listStock()) {
			availability.put(availabilityKey(entry.getItem().getId(), entry.getLocation().getId()), entry.available());
		}
		List<ReservationRow> rows = lending.listReservationsByStatus(status)
			.stream()
			.map(reservation -> new ReservationRow(reservation, locations.stream()
				.map(location -> {
					int available = availability.getOrDefault(
							availabilityKey(reservation.getItem().getId(), location.getId()), 0);
					return new LocationOption(location.getId(), location.getCode(), available,
							available >= reservation.getQuantity());
				})
				.toList()))
			.toList();
		model.addAttribute("reservations", rows);
		model.addAttribute("selectedStatus", status);
		model.addAttribute("statuses", ReservationStatus.values());
		return "staff/reservations";
	}

	private static String availabilityKey(Long itemId, Long locationId) {
		return itemId + ":" + locationId;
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

	/**
	 * Reservation plus per-location stock availability for the approval form.
	 */
	public static final class ReservationRow {

		private final Reservation reservation;
		private final List<LocationOption> locationOptions;

		ReservationRow(Reservation reservation, List<LocationOption> locationOptions) {
			this.reservation = reservation;
			this.locationOptions = locationOptions;
		}

		public Long getId() {
			return reservation.getId();
		}

		public User getRequester() {
			return reservation.getRequester();
		}

		public Item getItem() {
			return reservation.getItem();
		}

		public int getQuantity() {
			return reservation.getQuantity();
		}

		public Instant getDesiredFrom() {
			return reservation.getDesiredFrom();
		}

		public Instant getDesiredUntil() {
			return reservation.getDesiredUntil();
		}

		public ReservationStatus getStatus() {
			return reservation.getStatus();
		}

		public Location getLocation() {
			return reservation.getLocation();
		}

		public List<LocationOption> getLocationOptions() {
			return locationOptions;
		}

		public boolean isApprovable() {
			return locationOptions.stream().anyMatch(LocationOption::isFeasible);
		}

	}

	/**
	 * A selectable storage location with its current availability for the requested item.
	 */
	public static final class LocationOption {

		private final Long id;
		private final String code;
		private final int available;
		private final boolean feasible;

		LocationOption(Long id, String code, int available, boolean feasible) {
			this.id = id;
			this.code = code;
			this.available = available;
			this.feasible = feasible;
		}

		public Long getId() {
			return id;
		}

		public String getCode() {
			return code;
		}

		public int getAvailable() {
			return available;
		}

		public boolean isFeasible() {
			return feasible;
		}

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
