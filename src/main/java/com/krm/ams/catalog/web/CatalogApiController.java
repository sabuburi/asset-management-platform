package com.krm.ams.catalog.web;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.krm.ams.catalog.CatalogService;
import com.krm.ams.catalog.web.CatalogDtos.ActiveRequest;
import com.krm.ams.catalog.web.CatalogDtos.CategoryRequest;
import com.krm.ams.catalog.web.CatalogDtos.CategoryResponse;
import com.krm.ams.catalog.web.CatalogDtos.ItemRequest;
import com.krm.ams.catalog.web.CatalogDtos.ItemResponse;
import com.krm.ams.catalog.web.CatalogDtos.LocationRequest;
import com.krm.ams.catalog.web.CatalogDtos.LocationResponse;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api")
public class CatalogApiController {

	private final CatalogService catalog;

	public CatalogApiController(CatalogService catalog) {
		this.catalog = catalog;
	}

	// ---- Categories ----

	@GetMapping("/categories")
	public List<CategoryResponse> listCategories() {
		return catalog.listCategories().stream().map(CategoryResponse::from).toList();
	}

	@GetMapping("/categories/{id}")
	public CategoryResponse getCategory(@PathVariable Long id) {
		return CategoryResponse.from(catalog.getCategory(id));
	}

	@PostMapping("/categories")
	@ResponseStatus(HttpStatus.CREATED)
	@PreAuthorize("hasRole('STAFF')")
	public CategoryResponse createCategory(@Valid @RequestBody CategoryRequest request) {
		return CategoryResponse.from(catalog.createCategory(request.name()));
	}

	// ---- Locations ----

	@GetMapping("/locations")
	public List<LocationResponse> listLocations() {
		return catalog.listLocations().stream().map(LocationResponse::from).toList();
	}

	@GetMapping("/locations/{id}")
	public LocationResponse getLocation(@PathVariable Long id) {
		return LocationResponse.from(catalog.getLocation(id));
	}

	@PostMapping("/locations")
	@ResponseStatus(HttpStatus.CREATED)
	@PreAuthorize("hasRole('STAFF')")
	public LocationResponse createLocation(@Valid @RequestBody LocationRequest request) {
		return LocationResponse.from(catalog.createLocation(request.code(), request.description()));
	}

	// ---- Items ----

	@GetMapping("/items")
	public List<ItemResponse> listItems(@RequestParam(defaultValue = "false") boolean includeInactive,
			@RequestParam(required = false) Long categoryId) {
		var items = categoryId != null ? catalog.listItemsByCategory(categoryId)
				: catalog.listItems(includeInactive);
		return items.stream().map(ItemResponse::from).toList();
	}

	@GetMapping("/items/{id}")
	public ItemResponse getItem(@PathVariable Long id) {
		return ItemResponse.from(catalog.getItem(id));
	}

	@PostMapping("/items")
	@ResponseStatus(HttpStatus.CREATED)
	@PreAuthorize("hasRole('STAFF')")
	public ItemResponse createItem(@Valid @RequestBody ItemRequest request) {
		return ItemResponse.from(catalog.createItem(request.name(), request.description(), request.categoryId(),
				request.unit()));
	}

	@PutMapping("/items/{id}")
	@PreAuthorize("hasRole('STAFF')")
	public ItemResponse updateItem(@PathVariable Long id, @Valid @RequestBody ItemRequest request) {
		return ItemResponse.from(catalog.updateItem(id, request.name(), request.description(), request.categoryId(),
				request.unit()));
	}

	@PatchMapping("/items/{id}/active")
	@PreAuthorize("hasRole('STAFF')")
	public ItemResponse setItemActive(@PathVariable Long id, @RequestBody ActiveRequest request) {
		if (request.active() == null) {
			throw new IllegalArgumentException("Field 'active' is required");
		}
		return ItemResponse.from(catalog.setItemActive(id, request.active()));
	}

}
