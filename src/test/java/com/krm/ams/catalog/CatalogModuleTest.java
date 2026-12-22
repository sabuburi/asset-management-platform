package com.krm.ams.catalog;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@Transactional
class CatalogModuleTest {

	@Autowired
	private CatalogService catalogService;

	@Test
	void createCategoryTrimsNameAndRejectsDuplicates() {
		Category category = catalogService.createCategory("  Stationery ");

		assertThat(category.getId()).isNotNull();
		assertThat(category.getName()).isEqualTo("Stationery");
		assertThat(category.getCreatedAt()).isNotNull();
		assertThatThrownBy(() -> catalogService.createCategory("stationery"))
			.isInstanceOf(DuplicateCatalogEntryException.class);
	}

	@Test
	void blankCategoryNameIsRejected() {
		assertThatThrownBy(() -> catalogService.createCategory("   "))
			.isInstanceOf(IllegalArgumentException.class);
	}

	@Test
	void createLocationUppercasesCodeAndRejectsDuplicates() {
		Location location = catalogService.createLocation(" r1-c2 ", "  Top shelf  ");

		assertThat(location.getCode()).isEqualTo("R1-C2");
		assertThat(location.getDescription()).isEqualTo("Top shelf");
		assertThatThrownBy(() -> catalogService.createLocation("R1-C2", null))
			.isInstanceOf(DuplicateCatalogEntryException.class);
	}

	@Test
	void blankLocationCodeIsRejected() {
		assertThatThrownBy(() -> catalogService.createLocation("  ", "x"))
			.isInstanceOf(IllegalArgumentException.class);
	}

	@Test
	void createItemDefaultsUnitAndLinksCategory() {
		Category tools = catalogService.createCategory("Tools");

		Item item = catalogService.createItem(" Gluegun ", "  Hot glue gun ", tools.getId(), null);

		assertThat(item.getId()).isNotNull();
		assertThat(item.getName()).isEqualTo("Gluegun");
		assertThat(item.getDescription()).isEqualTo("Hot glue gun");
		assertThat(item.getUnit()).isEqualTo("piece");
		assertThat(item.getCategory().getId()).isEqualTo(tools.getId());
		assertThat(item.isActive()).isTrue();
		assertThat(item.getCreatedAt()).isNotNull();
		assertThat(item.getUpdatedAt()).isNotNull();
	}

	@Test
	void createItemRejectsDuplicateNameIgnoringCase() {
		catalogService.createItem("Stapler", null, null, null);

		assertThatThrownBy(() -> catalogService.createItem("STAPLER", null, null, null))
			.isInstanceOf(DuplicateCatalogEntryException.class);
	}

	@Test
	void createItemRejectsUnknownCategory() {
		assertThatThrownBy(() -> catalogService.createItem("Goggles", null, 999L, null))
			.isInstanceOf(CatalogNotFoundException.class);
	}

	@Test
	void updateItemChangesDetailsAndRejectsNameCollision() {
		Category safety = catalogService.createCategory("Safety");
		Item goggles = catalogService.createItem("Goggles", null, null, "pair");
		Item apron = catalogService.createItem("ApronL", null, null, null);

		Item updated = catalogService.updateItem(goggles.getId(), "Safety Goggles", "Lab eye protection", safety.getId(), "PAIR");

		assertThat(updated.getName()).isEqualTo("Safety Goggles");
		assertThat(updated.getDescription()).isEqualTo("Lab eye protection");
		assertThat(updated.getCategory().getId()).isEqualTo(safety.getId());
		assertThat(updated.getUnit()).isEqualTo("pair");

		assertThatThrownBy(() -> catalogService.updateItem(apron.getId(), "safety goggles", null, null, null))
			.isInstanceOf(DuplicateCatalogEntryException.class);
	}

	@Test
	void updateItemDetailsCanClearOptionalFieldsAndDefaultsUnit() {
		Category tools = catalogService.createCategory("Tools");
		Item item = catalogService.createItem("Gluegun", "Hot glue", tools.getId(), "box");
		catalogService.createItem("Stapler", null, null, null);

		Item updated = catalogService.updateItemDetails(item.getId(), " Gluegun ", "  ", null, " ");

		assertThat(updated.getName()).isEqualTo("Gluegun");
		assertThat(updated.getDescription()).isNull();
		assertThat(updated.getCategory()).isNull();
		assertThat(updated.getUnit()).isEqualTo("piece");
		assertThatThrownBy(() -> catalogService.updateItemDetails(item.getId(), "stapler", null, null, null))
			.isInstanceOf(DuplicateCatalogEntryException.class);
	}

	@Test
	void inactiveItemsAreHiddenFromDefaultListing() {
		catalogService.createItem("Stapler", null, null, null);
		Item gluegun = catalogService.createItem("Gluegun", null, null, null);

		catalogService.setItemActive(gluegun.getId(), false);

		assertThat(catalogService.listItems(false)).extracting(Item::getName).containsExactly("Stapler");
		assertThat(catalogService.listItems(true)).extracting(Item::getName).containsExactly("Gluegun", "Stapler");
	}

	@Test
	void listItemsByCategoryReturnsOnlyThatCategory() {
		Category stationery = catalogService.createCategory("Stationery");
		Category tools = catalogService.createCategory("Tools");
		catalogService.createItem("Stapler", null, stationery.getId(), null);
		catalogService.createItem("Scissors", null, stationery.getId(), null);
		catalogService.createItem("Aardvark", null, stationery.getId(), null);
		catalogService.createItem("Gluegun", null, tools.getId(), null);

		assertThat(catalogService.listItemsByCategory(stationery.getId()))
			.extracting(Item::getName)
			.containsExactly("Aardvark", "Scissors", "Stapler");
		assertThat(catalogService.listCategories()).extracting(Category::getName)
			.containsExactly("Stationery", "Tools");
	}

	@Test
	void missingEntriesThrowNotFound() {
		assertThatThrownBy(() -> catalogService.getItem(999L)).isInstanceOf(CatalogNotFoundException.class);
		assertThatThrownBy(() -> catalogService.getCategory(999L)).isInstanceOf(CatalogNotFoundException.class);
		assertThatThrownBy(() -> catalogService.getLocation(999L)).isInstanceOf(CatalogNotFoundException.class);
	}

}
