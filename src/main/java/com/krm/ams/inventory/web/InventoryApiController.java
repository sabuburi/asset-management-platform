package com.krm.ams.inventory.web;

import java.util.List;

import org.springframework.http.HttpStatus;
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

import com.krm.ams.identity.UserService;
import com.krm.ams.inventory.InventoryService;
import com.krm.ams.inventory.web.InventoryDtos.AdjustStockRequest;
import com.krm.ams.inventory.web.InventoryDtos.StockAdjustmentResponse;
import com.krm.ams.inventory.web.InventoryDtos.StockEntryResponse;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/stock")
public class InventoryApiController {

	private final InventoryService inventory;
	private final UserService users;

	public InventoryApiController(InventoryService inventory, UserService users) {
		this.inventory = inventory;
		this.users = users;
	}

	@GetMapping
	public List<StockEntryResponse> listStock() {
		return inventory.listStock().stream().map(StockEntryResponse::from).toList();
	}

	@GetMapping("/item/{itemId}")
	public List<StockEntryResponse> listStockForItem(@PathVariable Long itemId) {
		return inventory.listStockForItem(itemId).stream().map(StockEntryResponse::from).toList();
	}

	@GetMapping("/item/{itemId}/location/{locationId}")
	public StockEntryResponse getStock(@PathVariable Long itemId, @PathVariable Long locationId) {
		return StockEntryResponse.from(inventory.getStock(itemId, locationId));
	}

	@GetMapping("/adjustments")
	public List<StockAdjustmentResponse> listAdjustments(@RequestParam(required = false) Long itemId) {
		var adjustments = itemId != null ? inventory.listAdjustmentsForItem(itemId) : inventory.listAdjustments();
		return adjustments.stream().map(StockAdjustmentResponse::from).toList();
	}

	@PostMapping("/adjustments")
	@ResponseStatus(HttpStatus.CREATED)
	@PreAuthorize("hasRole('STAFF')")
	public StockEntryResponse adjustStock(@Valid @RequestBody AdjustStockRequest request,
			@AuthenticationPrincipal UserDetails principal) {
		Long actorId = users.getByEmail(principal.getUsername()).getId();
		inventory.adjustStock(request.itemId(), request.locationId(), request.type(), request.quantity(),
				request.reason(), actorId);
		return StockEntryResponse.from(inventory.getStock(request.itemId(), request.locationId()));
	}

}
