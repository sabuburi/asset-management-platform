package com.krm.ams.shared.web;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

import com.krm.ams.identity.Role;
import com.krm.ams.identity.User;
import com.krm.ams.identity.UserService;
import com.krm.ams.inventory.InventoryService;
import com.krm.ams.lending.LendingService;
import com.krm.ams.lending.ReservationStatus;

@Controller
public class DashboardController {

	private final UserService users;
	private final InventoryService inventory;
	private final LendingService lending;

	public DashboardController(UserService users, InventoryService inventory, LendingService lending) {
		this.users = users;
		this.inventory = inventory;
		this.lending = lending;
	}

	@GetMapping("/dashboard")
	public String dashboard(@AuthenticationPrincipal UserDetails principal, Model model) {
		User user = users.getByEmail(principal.getUsername());
		boolean staff = user.getRole() == Role.STAFF || user.getRole() == Role.ADMIN;
		model.addAttribute("isStaff", staff);
		if (staff) {
			model.addAttribute("pendingReservations", lending.listReservationsByStatus(ReservationStatus.PENDING));
			model.addAttribute("activeLoans", lending.listActiveLoans());
			model.addAttribute("overdueLoans", lending.listOverdueLoans());
			model.addAttribute("stockEntries", inventory.listStock());
		}
		else {
			model.addAttribute("myReservations", lending.listReservationsForRequester(user.getId()));
			model.addAttribute("myLoans", lending.listLoansForBorrower(user.getId()));
		}
		return "dashboard";
	}

}
