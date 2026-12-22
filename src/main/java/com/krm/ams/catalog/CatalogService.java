package com.krm.ams.catalog;

import java.util.List;
import java.util.Locale;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Management of the catalog: categories, storage locations and item types.
 */
@Service
public class CatalogService {

	public static final String DEFAULT_UNIT = "piece";

	private final CategoryRepository categories;
	private final LocationRepository locations;
	private final ItemRepository items;

	public CatalogService(CategoryRepository categories, LocationRepository locations, ItemRepository items) {
		this.categories = categories;
		this.locations = locations;
		this.items = items;
	}

	// ---- Categories ----

	@Transactional
	public Category createCategory(String name) {
		String normalized = requireText(name, "Category name").trim();
		if (categories.existsByNameIgnoreCase(normalized)) {
			throw new DuplicateCatalogEntryException("Category '" + normalized + "' already exists");
		}
		return categories.save(new Category(normalized));
	}

	@Transactional(readOnly = true)
	public List<Category> listCategories() {
		return categories.findAllByOrderByNameAsc();
	}

	@Transactional(readOnly = true)
	public Category getCategory(Long id) {
		return categories.findById(id).orElseThrow(() -> new CatalogNotFoundException("Category " + id + " not found"));
	}

	// ---- Locations ----

	@Transactional
	public Location createLocation(String code, String description) {
		String normalizedCode = requireText(code, "Location code").trim().toUpperCase(Locale.ROOT);
		if (locations.existsByCodeIgnoreCase(normalizedCode)) {
			throw new DuplicateCatalogEntryException("Location '" + normalizedCode + "' already exists");
		}
		return locations.save(new Location(normalizedCode, trimToNull(description)));
	}

	@Transactional(readOnly = true)
	public List<Location> listLocations() {
		return locations.findAllByOrderByCodeAsc();
	}

	@Transactional(readOnly = true)
	public Location getLocation(Long id) {
		return locations.findById(id).orElseThrow(() -> new CatalogNotFoundException("Location " + id + " not found"));
	}

	// ---- Items ----

	@Transactional
	public Item createItem(String name, String description, Long categoryId, String unit) {
		String normalizedName = requireText(name, "Item name").trim();
		if (items.existsByNameIgnoreCase(normalizedName)) {
			throw new DuplicateCatalogEntryException("Item '" + normalizedName + "' already exists");
		}
		Category category = resolveCategory(categoryId);
		String normalizedUnit = normalizeUnit(unit);
		return items.save(new Item(normalizedName, trimToNull(description), category, normalizedUnit));
	}

	@Transactional
	public Item updateItem(Long id, String name, String description, Long categoryId, String unit) {
		Item item = getItem(id);
		if (name != null) {
			String normalizedName = requireText(name, "Item name").trim();
			items.findByNameIgnoreCase(normalizedName)
				.filter(existing -> !existing.getId().equals(id))
				.ifPresent(existing -> {
					throw new DuplicateCatalogEntryException("Item '" + normalizedName + "' already exists");
				});
			item.setName(normalizedName);
		}
		if (description != null) {
			item.setDescription(trimToNull(description));
		}
		if (categoryId != null) {
			item.setCategory(resolveCategory(categoryId));
		}
		if (unit != null) {
			item.setUnit(normalizeUnit(unit));
		}
		return items.save(item);
	}

	/**
	 * Replaces the editable details of an item. Optional fields are cleared when
	 * {@code null}/blank, and a missing unit falls back to the default unit.
	 */
	@Transactional
	public Item updateItemDetails(Long id, String name, String description, Long categoryId, String unit) {
		Item item = getItem(id);
		String normalizedName = requireText(name, "Item name").trim();
		items.findByNameIgnoreCase(normalizedName)
			.filter(existing -> !existing.getId().equals(id))
			.ifPresent(existing -> {
				throw new DuplicateCatalogEntryException("Item '" + normalizedName + "' already exists");
			});
		Category category = resolveCategory(categoryId);
		item.setName(normalizedName);
		item.setDescription(trimToNull(description));
		item.setCategory(category);
		item.setUnit(normalizeUnit(unit));
		return items.save(item);
	}

	@Transactional
	public Item setItemActive(Long id, boolean active) {
		Item item = getItem(id);
		item.setActive(active);
		return items.save(item);
	}

	@Transactional(readOnly = true)
	public Item getItem(Long id) {
		return items.findWithCategoryById(id)
			.orElseThrow(() -> new CatalogNotFoundException("Item " + id + " not found"));
	}

	@Transactional(readOnly = true)
	public List<Item> listItems(boolean includeInactive) {
		return includeInactive ? items.findAllByOrderByNameAsc() : items.findAllByActiveTrueOrderByNameAsc();
	}

	@Transactional(readOnly = true)
	public List<Item> listItemsByCategory(Long categoryId) {
		return items.findAllByCategoryIdOrderByNameAsc(categoryId);
	}

	// ---- Helpers ----

	private Category resolveCategory(Long categoryId) {
		return categoryId == null ? null : getCategory(categoryId);
	}

	private static String normalizeUnit(String unit) {
		String normalized = trimToNull(unit);
		return normalized == null ? DEFAULT_UNIT : normalized.toLowerCase(Locale.ROOT);
	}

	private static String requireText(String value, String field) {
		if (value == null || value.isBlank()) {
			throw new IllegalArgumentException(field + " is required");
		}
		return value;
	}

	private static String trimToNull(String value) {
		if (value == null) {
			return null;
		}
		String trimmed = value.trim();
		return trimmed.isEmpty() ? null : trimmed;
	}

}
