package com.krm.ams.catalog.web;

import java.time.Instant;

import com.krm.ams.catalog.Category;
import com.krm.ams.catalog.Item;
import com.krm.ams.catalog.Location;

import jakarta.validation.constraints.NotBlank;

public final class CatalogDtos {

	private CatalogDtos() {
	}

	public record CategoryRequest(@NotBlank String name) {
	}

	public record CategoryResponse(Long id, String name, Instant createdAt) {

		public static CategoryResponse from(Category category) {
			return new CategoryResponse(category.getId(), category.getName(), category.getCreatedAt());
		}

	}

	public record LocationRequest(@NotBlank String code, String description) {
	}

	public record LocationResponse(Long id, String code, String description, Instant createdAt) {

		public static LocationResponse from(Location location) {
			return new LocationResponse(location.getId(), location.getCode(), location.getDescription(),
					location.getCreatedAt());
		}

	}

	public record ItemRequest(@NotBlank String name, String description, Long categoryId, String unit) {
	}

	public record ActiveRequest(Boolean active) {
	}

	public record ItemResponse(Long id, String name, String description, Long categoryId, String categoryName,
			String unit, boolean active, Instant createdAt, Instant updatedAt) {

		public static ItemResponse from(Item item) {
			Category category = item.getCategory();
			return new ItemResponse(item.getId(), item.getName(), item.getDescription(),
					category != null ? category.getId() : null,
					category != null ? category.getName() : null,
					item.getUnit(), item.isActive(), item.getCreatedAt(), item.getUpdatedAt());
		}

	}

}
