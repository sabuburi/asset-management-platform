package com.krm.ams.web;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;

import com.krm.ams.catalog.CatalogService;
import com.krm.ams.catalog.Item;
import com.krm.ams.catalog.Location;
import com.krm.ams.identity.Role;
import com.krm.ams.identity.User;
import com.krm.ams.identity.UserService;
import com.krm.ams.inventory.AdjustmentType;
import com.krm.ams.inventory.InventoryService;
import com.krm.ams.lending.LendingService;
import com.krm.ams.lending.Loan;
import com.krm.ams.lending.LoanStatus;
import com.krm.ams.lending.ReservationStatus;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class PageFlowTest {

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private UserService userService;

	@Autowired
	private CatalogService catalogService;

	@Autowired
	private InventoryService inventoryService;

	@Autowired
	private LendingService lendingService;

	private User admin;
	private User staff;
	private User student;

	@BeforeEach
	void setUp() {
		admin = userService.createUser("admin@example.com", "password-123", "Admin User", Role.ADMIN, null);
		staff = userService.createUser("staff@example.com", "password-123", "Staff User", Role.STAFF, null);
		student = userService.createUser("student@example.com", "password-123", "Student User", Role.STUDENT, "S-001");
	}

	private static RequestPostProcessor asStudent() {
		return user("student@example.com").roles("STUDENT");
	}

	private static RequestPostProcessor asStaff() {
		return user("staff@example.com").roles("STAFF");
	}

	private static RequestPostProcessor asAdmin() {
		return user("admin@example.com").roles("ADMIN");
	}

	private Item stockedItem(int quantity) {
		Item item = catalogService.createItem("Gluegun", "Hot glue", null, null);
		Location location = catalogService.createLocation("R1-C2", "Top shelf");
		inventoryService.adjustStock(item.getId(), location.getId(), AdjustmentType.NEW, quantity, "Initial", staff.getId());
		return item;
	}

	// ---- Dashboards and navigation ----

	@Test
	void studentSeesStudentDashboardAndReadOnlyInventory() throws Exception {
		stockedItem(5);

		mockMvc.perform(get("/dashboard").with(asStudent()))
			.andExpect(status().isOk())
			.andExpect(content().string(containsString("My reservations")))
			.andExpect(content().string(containsString("My loans")))
			.andExpect(content().string(not(containsString("Pending reservation requests"))));

		mockMvc.perform(get("/inventory").with(asStudent()))
			.andExpect(status().isOk())
			.andExpect(content().string(containsString("Gluegun")))
			.andExpect(content().string(containsString("R1-C2")))
			.andExpect(content().string(not(containsString("Adjust stock"))))
			.andExpect(content().string(containsString("Adjustment history")))
			.andExpect(content().string(containsString("Initial")))
			.andExpect(content().string(containsString("Staff User")));
	}

	@Test
	void staffSeesStaffDashboardAndManagementPages() throws Exception {
		mockMvc.perform(get("/dashboard").with(asStaff()))
			.andExpect(status().isOk())
			.andExpect(content().string(containsString("Pending reservation requests")))
			.andExpect(content().string(containsString("Overdue loans")));

		mockMvc.perform(get("/inventory").with(asStaff()))
			.andExpect(status().isOk())
			.andExpect(content().string(containsString("Adjust stock")));

		mockMvc.perform(get("/staff/catalog").with(asStaff()))
			.andExpect(status().isOk())
			.andExpect(content().string(containsString("Categories")))
			.andExpect(content().string(containsString("Storage locations")));

		mockMvc.perform(get("/staff/reservations").with(asStaff()))
			.andExpect(status().isOk())
			.andExpect(content().string(containsString("Reservation requests")));

		mockMvc.perform(get("/staff/loans").with(asStaff()))
			.andExpect(status().isOk())
			.andExpect(content().string(containsString("Create loan")));
	}

	@Test
	void adminCanUseStaffPagesButStaffCannotUseAdminPages() throws Exception {
		mockMvc.perform(get("/staff/catalog").with(asAdmin())).andExpect(status().isOk());
		mockMvc.perform(get("/staff/loans").with(asAdmin())).andExpect(status().isOk());
		mockMvc.perform(get("/admin/users").with(asAdmin()))
			.andExpect(status().isOk())
			.andExpect(content().string(containsString("Create user")));

		mockMvc.perform(get("/admin/users").with(asStaff())).andExpect(status().isForbidden());
		mockMvc.perform(get("/staff/catalog").with(asStudent())).andExpect(status().isForbidden());
		mockMvc.perform(get("/staff/loans").with(asStudent())).andExpect(status().isForbidden());
	}

	@Test
	void unauthenticatedPagesRedirectToLogin() throws Exception {
		mockMvc.perform(get("/dashboard")).andExpect(status().is3xxRedirection()).andExpect(redirectedUrl("/login"));
		mockMvc.perform(get("/inventory")).andExpect(status().is3xxRedirection()).andExpect(redirectedUrl("/login"));
		mockMvc.perform(get("/staff/catalog")).andExpect(status().is3xxRedirection()).andExpect(redirectedUrl("/login"));
		mockMvc.perform(get("/admin/users")).andExpect(status().is3xxRedirection()).andExpect(redirectedUrl("/login"));
	}

	// ---- Catalog pages ----

	@Test
	void staffCanCreateAndToggleCatalogEntriesThroughForms() throws Exception {
		mockMvc.perform(post("/staff/catalog/categories").with(asStaff()).with(csrf()).param("name", "Tools"))
			.andExpect(status().is3xxRedirection())
			.andExpect(redirectedUrl("/staff/catalog"))
			.andExpect(flash().attribute("success", "Category created."));

		mockMvc.perform(post("/staff/catalog/locations").with(asStaff()).with(csrf())
				.param("code", "r1-c2")
				.param("description", "Top shelf"))
			.andExpect(status().is3xxRedirection())
			.andExpect(redirectedUrl("/staff/catalog"));

		Long categoryId = catalogService.listCategories().get(0).getId();
		mockMvc.perform(post("/staff/catalog/items").with(asStaff()).with(csrf())
				.param("name", "Gluegun")
				.param("description", "Hot glue")
				.param("categoryId", categoryId.toString())
				.param("unit", "piece"))
			.andExpect(status().is3xxRedirection())
			.andExpect(redirectedUrl("/staff/catalog"));

		mockMvc.perform(get("/staff/catalog").with(asStaff()))
			.andExpect(status().isOk())
			.andExpect(content().string(containsString("Gluegun")))
			.andExpect(content().string(containsString("Tools")))
			.andExpect(content().string(containsString("R1-C2")));

		Long itemId = catalogService.listItems(true).get(0).getId();
		mockMvc.perform(post("/staff/catalog/items/" + itemId + "/toggle").with(asStaff()).with(csrf()))
			.andExpect(status().is3xxRedirection())
			.andExpect(redirectedUrl("/staff/catalog"));
		assertThat(catalogService.getItem(itemId).isActive()).isFalse();
	}

	@Test
	void invalidCatalogFormShowsFlashError() throws Exception {
		catalogService.createCategory("Tools");

		mockMvc.perform(post("/staff/catalog/categories").with(asStaff()).with(csrf()).param("name", "tools"))
			.andExpect(status().is3xxRedirection())
			.andExpect(redirectedUrl("/staff/catalog"))
			.andExpect(flash().attributeExists("error"));
	}

	@Test
	void staffCanEditItemThroughFormIncludingClearingOptionalFields() throws Exception {
		var tools = catalogService.createCategory("Tools");
		var safety = catalogService.createCategory("Safety");
		Item item = catalogService.createItem("Gluegun", "Hot glue", tools.getId(), "piece");

		mockMvc.perform(get("/staff/catalog/items/" + item.getId() + "/edit").with(asStaff()))
			.andExpect(status().isOk())
			.andExpect(content().string(containsString("Edit item")))
			.andExpect(content().string(containsString("Gluegun")))
			.andExpect(content().string(containsString("Tools")));

		mockMvc.perform(get("/staff/catalog/items/" + item.getId() + "/edit").with(asStudent()))
			.andExpect(status().isForbidden());

		mockMvc.perform(post("/staff/catalog/items/" + item.getId()).with(asStaff()).with(csrf())
				.param("name", "Safety Gluegun")
				.param("description", "Lab eye protection")
				.param("categoryId", safety.getId().toString())
				.param("unit", "PAIR"))
			.andExpect(status().is3xxRedirection())
			.andExpect(redirectedUrl("/staff/catalog"))
			.andExpect(flash().attribute("success", "Item updated."));

		Item updated = catalogService.getItem(item.getId());
		assertThat(updated.getName()).isEqualTo("Safety Gluegun");
		assertThat(updated.getDescription()).isEqualTo("Lab eye protection");
		assertThat(updated.getCategory().getId()).isEqualTo(safety.getId());
		assertThat(updated.getUnit()).isEqualTo("pair");

		mockMvc.perform(post("/staff/catalog/items/" + item.getId()).with(asStaff()).with(csrf())
				.param("name", "Safety Gluegun")
				.param("description", "")
				.param("categoryId", "")
				.param("unit", ""))
			.andExpect(status().is3xxRedirection())
			.andExpect(redirectedUrl("/staff/catalog"));

		Item cleared = catalogService.getItem(item.getId());
		assertThat(cleared.getDescription()).isNull();
		assertThat(cleared.getCategory()).isNull();
		assertThat(cleared.getUnit()).isEqualTo("piece");
	}

	@Test
	void duplicateItemRenameRedirectsBackToEditWithError() throws Exception {
		catalogService.createItem("Stapler", null, null, null);
		Item gluegun = catalogService.createItem("Gluegun", null, null, null);

		mockMvc.perform(post("/staff/catalog/items/" + gluegun.getId()).with(asStaff()).with(csrf())
				.param("name", "stapler"))
			.andExpect(status().is3xxRedirection())
			.andExpect(redirectedUrl("/staff/catalog/items/" + gluegun.getId() + "/edit"))
			.andExpect(flash().attributeExists("error"));
	}

	// ---- Inventory adjustment form ----

	@Test
	void staffCanAdjustStockThroughForm() throws Exception {
		Item item = catalogService.createItem("Gluegun", null, null, null);
		Location location = catalogService.createLocation("R1-C2", null);

		mockMvc.perform(post("/staff/stock/adjustments").with(asStaff()).with(csrf())
				.param("itemId", item.getId().toString())
				.param("locationId", location.getId().toString())
				.param("type", "NEW")
				.param("quantity", "7")
				.param("reason", "Delivery"))
			.andExpect(status().is3xxRedirection())
			.andExpect(redirectedUrl("/inventory"))
			.andExpect(flash().attribute("success", "Stock updated."));

		assertThat(inventoryService.getStock(item.getId(), location.getId()).getOnHand()).isEqualTo(7);

		mockMvc.perform(get("/inventory").with(asStudent()).param("q", "r1-c2"))
			.andExpect(status().isOk())
			.andExpect(content().string(containsString("Gluegun")));

		mockMvc.perform(get("/inventory").with(asStudent()).param("q", "no-such-item"))
			.andExpect(status().isOk())
			.andExpect(content().string(containsString("No stock entries match")));

		mockMvc.perform(get("/inventory").with(asStudent()))
			.andExpect(status().isOk())
			.andExpect(content().string(containsString("Adjustment history")))
			.andExpect(content().string(containsString("Delivery")))
			.andExpect(content().string(containsString("Staff User")))
			.andExpect(content().string(containsString("+7")));
	}

	// ---- Student reservation pages ----

	@Test
	void studentCanRequestAndCancelReservationThroughForms() throws Exception {
		Item item = stockedItem(5);

		mockMvc.perform(post("/reservations").with(asStudent()).with(csrf())
				.param("itemId", item.getId().toString())
				.param("quantity", "2")
				.param("desiredFrom", "2027-01-10T08:00")
				.param("desiredUntil", "2027-01-12T08:00"))
			.andExpect(status().is3xxRedirection())
			.andExpect(redirectedUrl("/reservations"))
			.andExpect(flash().attribute("success", "Reservation request submitted."));

		var reservations = lendingService.listReservationsForRequester(student.getId());
		assertThat(reservations).hasSize(1);
		Long reservationId = reservations.get(0).getId();
		assertThat(reservations.get(0).getStatus()).isEqualTo(ReservationStatus.PENDING);

		mockMvc.perform(get("/reservations").with(asStudent()))
			.andExpect(status().isOk())
			.andExpect(content().string(containsString("Gluegun")))
			.andExpect(content().string(containsString("PENDING")));

		mockMvc.perform(post("/reservations/" + reservationId + "/cancel").with(asStudent()).with(csrf()))
			.andExpect(status().is3xxRedirection())
			.andExpect(redirectedUrl("/reservations"))
			.andExpect(flash().attribute("success", "Reservation cancelled."));

		assertThat(lendingService.getReservation(reservationId).getStatus()).isEqualTo(ReservationStatus.CANCELLED);
	}

	@Test
	void invalidReservationDatesShowFlashError() throws Exception {
		Item item = stockedItem(5);

		mockMvc.perform(post("/reservations").with(asStudent()).with(csrf())
				.param("itemId", item.getId().toString())
				.param("quantity", "1")
				.param("desiredFrom", "not-a-date")
				.param("desiredUntil", "2027-01-12T08:00"))
			.andExpect(status().is3xxRedirection())
			.andExpect(redirectedUrl("/reservations"))
			.andExpect(flash().attributeExists("error"));

		assertThat(lendingService.listReservationsForRequester(student.getId())).isEmpty();
	}

	// ---- Staff reservation and loan pages ----

	@Test
	void staffReservationPageShowsAvailabilityAndDisablesInsufficientLocations() throws Exception {
		Item item = catalogService.createItem("Gluegun", null, null, null);
		Location full = catalogService.createLocation("FULL", null);
		Location low = catalogService.createLocation("LOW", null);
		catalogService.createLocation("EMPTY", null);
		inventoryService.adjustStock(item.getId(), full.getId(), AdjustmentType.NEW, 5, null, staff.getId());
		inventoryService.adjustStock(item.getId(), low.getId(), AdjustmentType.NEW, 2, null, staff.getId());
		lendingService.requestReservation(student.getId(), item.getId(), 3,
				Instant.parse("2027-01-10T08:00:00Z"), Instant.parse("2027-01-12T08:00:00Z"));
		lendingService.requestReservation(student.getId(), item.getId(), 10,
				Instant.parse("2027-01-10T08:00:00Z"), Instant.parse("2027-01-12T08:00:00Z"));

		mockMvc.perform(get("/staff/reservations").with(asStaff()))
			.andExpect(status().isOk())
			.andExpect(content().string(containsString("FULL · 5 available")))
			.andExpect(content().string(containsString("LOW · 2 available")))
			.andExpect(content().string(containsString("EMPTY · 0 available")))
			.andExpect(content().string(containsString("disabled=\"disabled\"")))
			.andExpect(content().string(containsString("No stock")));
	}

	@Test
	void approvingWithoutEnoughStockShowsFlashErrorAndLeavesRequestPending() throws Exception {
		Item item = catalogService.createItem("Gluegun", null, null, null);
		Location shelf = catalogService.createLocation("R1-C2", null);
		inventoryService.adjustStock(item.getId(), shelf.getId(), AdjustmentType.NEW, 2, null, staff.getId());
		var reservation = lendingService.requestReservation(student.getId(), item.getId(), 3,
				Instant.parse("2027-01-10T08:00:00Z"), Instant.parse("2027-01-12T08:00:00Z"));

		mockMvc.perform(post("/staff/reservations/" + reservation.getId() + "/approve")
				.with(asStaff()).with(csrf())
				.param("locationId", shelf.getId().toString()))
			.andExpect(status().is3xxRedirection())
			.andExpect(redirectedUrl("/staff/reservations"))
			.andExpect(flash().attributeExists("error"));

		assertThat(lendingService.getReservation(reservation.getId()).getStatus())
			.isEqualTo(ReservationStatus.PENDING);
	}

	@Test
	void staffCanApproveAndFulfillReservationThroughPages() throws Exception {
		Item item = stockedItem(5);
		Location location = catalogService.listLocations().get(0);
		var reservation = lendingService.requestReservation(student.getId(), item.getId(), 2,
				Instant.parse("2027-01-10T08:00:00Z"), Instant.parse("2027-01-12T08:00:00Z"));

		mockMvc.perform(get("/staff/reservations").with(asStaff()))
			.andExpect(status().isOk())
			.andExpect(content().string(containsString("Gluegun")))
			.andExpect(content().string(containsString("Student User")));

		mockMvc.perform(post("/staff/reservations/" + reservation.getId() + "/approve").with(asStaff()).with(csrf())
				.param("locationId", location.getId().toString()))
			.andExpect(status().is3xxRedirection())
			.andExpect(redirectedUrl("/staff/reservations"))
			.andExpect(flash().attributeExists("success"));

		assertThat(lendingService.getReservation(reservation.getId()).getStatus())
			.isEqualTo(ReservationStatus.APPROVED);

		mockMvc.perform(post("/staff/reservations/" + reservation.getId() + "/fulfill").with(asStaff()).with(csrf())
				.param("dueAt", "2027-01-15T08:00"))
			.andExpect(status().is3xxRedirection())
			.andExpect(redirectedUrl("/staff/reservations"))
			.andExpect(flash().attributeExists("success"));

		List<Loan> loans = lendingService.listLoansForBorrower(student.getId());
		assertThat(loans).hasSize(1);
		assertThat(loans.get(0).getStatus()).isEqualTo(LoanStatus.ACTIVE);
		Long loanId = loans.get(0).getId();
		Long lineId = loans.get(0).getLines().get(0).getId();

		mockMvc.perform(get("/staff/loans").with(asStaff()).param("scope", "active"))
			.andExpect(status().isOk())
			.andExpect(content().string(containsString("Return all")))
			.andExpect(content().string(containsString("R1-C2")));

		mockMvc.perform(post("/staff/loans/" + loanId + "/lines/" + lineId + "/return-all")
				.with(asStaff()).with(csrf()))
			.andExpect(status().is3xxRedirection())
			.andExpect(redirectedUrl("/staff/loans"))
			.andExpect(flash().attributeExists("success"));

		assertThat(lendingService.getLoan(loanId).getStatus()).isEqualTo(LoanStatus.RETURNED);
	}

	@Test
	void staffCanCreateDirectLoanAndReturnItThroughPages() throws Exception {
		Item item = stockedItem(10);
		Location location = catalogService.listLocations().get(0);

		mockMvc.perform(get("/staff/loans").with(asStaff()))
			.andExpect(status().isOk())
			.andExpect(content().string(containsString("Student User")));

		mockMvc.perform(post("/staff/loans").with(asStaff()).with(csrf())
				.param("borrowerId", student.getId().toString())
				.param("itemId", item.getId().toString())
				.param("locationId", location.getId().toString())
				.param("quantity", "3")
				.param("dueAt", "2027-02-01T08:00")
				.param("notes", "Class project"))
			.andExpect(status().is3xxRedirection())
			.andExpect(redirectedUrl("/staff/loans"))
			.andExpect(flash().attribute("success", "Loan created."));

		List<Loan> loans = lendingService.listLoansForBorrower(student.getId());
		assertThat(loans).hasSize(1);
		Long loanId = loans.get(0).getId();

		mockMvc.perform(get("/loans").with(asStudent()))
			.andExpect(status().isOk())
			.andExpect(content().string(containsString("Gluegun")))
			.andExpect(content().string(containsString("Class project")));

		mockMvc.perform(post("/staff/loans/" + loanId + "/return-all").with(asStaff()).with(csrf()))
			.andExpect(status().is3xxRedirection())
			.andExpect(redirectedUrl("/staff/loans"))
			.andExpect(flash().attribute("success", "Loan fully returned."));

		assertThat(lendingService.getLoan(loanId).getStatus()).isEqualTo(LoanStatus.RETURNED);
		assertThat(inventoryService.getStock(item.getId(), location.getId()).available()).isEqualTo(10);
	}

	// ---- Admin users page ----

	@Test
	void adminCanCreateUserThroughForm() throws Exception {
		mockMvc.perform(get("/admin/users").with(asAdmin()))
			.andExpect(status().isOk())
			.andExpect(content().string(containsString("staff@example.com")));

		mockMvc.perform(post("/admin/users").with(asAdmin()).with(csrf())
				.param("email", "new.student@example.com")
				.param("password", "password-123")
				.param("fullName", "New Student")
				.param("role", "STUDENT")
				.param("studentId", "S-002"))
			.andExpect(status().is3xxRedirection())
			.andExpect(redirectedUrl("/admin/users"))
			.andExpect(flash().attribute("success", "User created."));

		assertThat(userService.getByEmail("new.student@example.com").getRole()).isEqualTo(Role.STUDENT);

		mockMvc.perform(get("/admin/users").with(asAdmin()))
			.andExpect(status().isOk())
			.andExpect(content().string(containsString("new.student@example.com")));
	}

	@Test
	void duplicateUserFormShowsFlashError() throws Exception {
		mockMvc.perform(post("/admin/users").with(asAdmin()).with(csrf())
				.param("email", "student@example.com")
				.param("password", "password-123")
				.param("fullName", "Duplicate")
				.param("role", "STUDENT"))
			.andExpect(status().is3xxRedirection())
			.andExpect(redirectedUrl("/admin/users"))
			.andExpect(flash().attributeExists("error"));
	}

}
