package com.krm.ams.inventory.web;

import java.util.List;
import java.util.Locale;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.krm.ams.catalog.CatalogService;
import com.krm.ams.identity.Role;
import com.krm.ams.identity.User;
import com.krm.ams.identity.UserService;
import com.krm.ams.inventory.AdjustmentType;
import com.krm.ams.inventory.InventoryService;
import com.krm.ams.inventory.StockEntry;

@Controller
public class InventoryPageController {

	private final InventoryService inventory;
	private final CatalogService catalog;
	private final UserService users;

	public InventoryPageController(InventoryService inventory, CatalogService catalog, UserService users) {
		this.inventory = inventory;
		this.catalog = catalog;
		this.users = users;
	}

	@GetMapping("/inventory")
	public String inventory(@RequestParam(required = false) String q,
			@AuthenticationPrincipal UserDetails principal, Model model) {
		User user = users.getByEmail(principal.getUsername());
		List<StockEntry> entries = inventory.listStock();
		if (q != null && !q.isBlank()) {
			String needle = q.trim().toLowerCase(Locale.ROOT);
			entries = entries.stream()
				.filter(entry -> entry.getItem().getName().toLowerCase(Locale.ROOT).contains(needle)
						|| entry.getLocation().getCode().toLowerCase(Locale.ROOT).contains(needle))
				.toList();
		}
		model.addAttribute("entries", entries);
		model.addAttribute("q", q == null ? "" : q);
		model.addAttribute("adjustments", inventory.listAdjustments().stream().limit(50).toList());
		boolean staff = user.getRole() == Role.STAFF || user.getRole() == Role.ADMIN;
		model.addAttribute("isStaff", staff);
		if (staff) {
			model.addAttribute("items", catalog.listItems(false));
			model.addAttribute("locations", catalog.listLocations());
			model.addAttribute("adjustmentTypes", AdjustmentType.values());
		}
		return "inventory";
	}

	@PostMapping("/staff/stock/adjustments")
	@PreAuthorize("hasRole('STAFF')")
	public String adjustStock(@RequestParam Long itemId, @RequestParam Long locationId,
			@RequestParam AdjustmentType type, @RequestParam int quantity,
			@RequestParam(required = false) String reason,
			@AuthenticationPrincipal UserDetails principal, RedirectAttributes redirect) {
		try {
			Long actorId = users.getByEmail(principal.getUsername()).getId();
			inventory.adjustStock(itemId, locationId, type, quantity, reason, actorId);
			redirect.addFlashAttribute("success", "Stock updated.");
		}
		catch (RuntimeException ex) {
			redirect.addFlashAttribute("error", ex.getMessage());
		}
		return "redirect:/inventory";
	}

}
