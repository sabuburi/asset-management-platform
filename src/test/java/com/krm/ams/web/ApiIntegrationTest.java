package com.krm.ams.web;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import com.krm.ams.catalog.CatalogService;
import com.krm.ams.identity.Role;
import com.krm.ams.identity.User;
import com.krm.ams.identity.UserService;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class ApiIntegrationTest {

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private UserService userService;

	@Autowired
	private CatalogService catalogService;

	@Autowired
	private ObjectMapper objectMapper;

	private User admin;
	private User staff;
	private User student;
	private User otherStudent;

	@BeforeEach
	void setUp() {
		admin = userService.createUser("admin@example.com", "password-123", "Admin User", Role.ADMIN, null);
		staff = userService.createUser("staff@example.com", "password-123", "Staff User", Role.STAFF, null);
		student = userService.createUser("student@example.com", "password-123", "Student User", Role.STUDENT, "S-001");
		otherStudent = userService.createUser("other@example.com", "password-123", "Other Student", Role.STUDENT,
				"S-002");
	}

	private static String json(JsonNode node) {
		return node.toString();
	}

	// ---- Identity API ----

	@Test
	void meEndpointReturnsCurrentUser() throws Exception {
		mockMvc.perform(get("/api/me").with(httpBasic("student@example.com", "password-123")))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.email").value("student@example.com"))
			.andExpect(jsonPath("$.role").value("STUDENT"))
			.andExpect(jsonPath("$.studentId").value("S-001"));
	}

	@Test
	void adminCanManageUsersWhileStaffCannot() throws Exception {
		mockMvc.perform(post("/api/users").with(httpBasic("admin@example.com", "password-123"))
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"email":"new@example.com","password":"password-123","fullName":"New Teacher","role":"STAFF"}
						"""))
			.andExpect(status().isCreated())
			.andExpect(jsonPath("$.email").value("new@example.com"))
			.andExpect(jsonPath("$.role").value("STAFF"));

		mockMvc.perform(get("/api/users").with(httpBasic("admin@example.com", "password-123")))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$", hasSize(5)));

		mockMvc.perform(get("/api/users").with(httpBasic("staff@example.com", "password-123")))
			.andExpect(status().isForbidden());
		mockMvc.perform(post("/api/users").with(httpBasic("staff@example.com", "password-123"))
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"email":"x@example.com","password":"password-123","fullName":"X","role":"STUDENT"}
						"""))
			.andExpect(status().isForbidden());
	}

	@Test
	void duplicateUserReturnsConflict() throws Exception {
		mockMvc.perform(post("/api/users").with(httpBasic("admin@example.com", "password-123"))
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"email":"staff@example.com","password":"password-123","fullName":"Dup","role":"STAFF"}
						"""))
			.andExpect(status().isConflict())
			.andExpect(jsonPath("$.title").value("Conflict"));
	}

	// ---- Catalog API ----

	@Test
	void staffAndAdminCanCreateCatalogEntries() throws Exception {
		mockMvc.perform(post("/api/categories").with(httpBasic("staff@example.com", "password-123"))
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"name":"Tools"}
						"""))
			.andExpect(status().isCreated())
			.andExpect(jsonPath("$.name").value("Tools"));

		// ADMIN inherits STAFF permissions through the role hierarchy
		mockMvc.perform(post("/api/categories").with(httpBasic("admin@example.com", "password-123"))
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"name":"Safety"}
						"""))
			.andExpect(status().isCreated());

		mockMvc.perform(post("/api/locations").with(httpBasic("staff@example.com", "password-123"))
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"code":"r1-c2","description":"Top shelf"}
						"""))
			.andExpect(status().isCreated())
			.andExpect(jsonPath("$.code").value("R1-C2"));
	}

	@Test
	void catalogValidationAndAuthorizationErrors() throws Exception {
		mockMvc.perform(post("/api/categories").with(httpBasic("student@example.com", "password-123"))
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"name":"Forbidden"}
						"""))
			.andExpect(status().isForbidden());

		mockMvc.perform(post("/api/categories").with(httpBasic("staff@example.com", "password-123"))
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"name":"  "}
						"""))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.errors.name").exists());

		mockMvc.perform(get("/api/categories/999").with(httpBasic("student@example.com", "password-123")))
			.andExpect(status().isNotFound())
			.andExpect(jsonPath("$.title").value("Not Found"));

		mockMvc.perform(post("/api/items").with(httpBasic("staff@example.com", "password-123"))
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"name":"Gluegun","description":"Hot glue"}
						"""))
			.andExpect(status().isCreated())
			.andExpect(jsonPath("$.unit").value("piece"));

		mockMvc.perform(post("/api/items").with(httpBasic("staff@example.com", "password-123"))
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"name":"gluegun"}
						"""))
			.andExpect(status().isConflict());

		MvcResult created = mockMvc.perform(get("/api/items").with(httpBasic("student@example.com", "password-123")))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$", hasSize(1)))
			.andReturn();
		JsonNode items = objectMapper.readTree(created.getResponse().getContentAsString());
		long itemId = items.get(0).get("id").asLong();

		mockMvc.perform(patch("/api/items/" + itemId + "/active")
				.with(httpBasic("staff@example.com", "password-123"))
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"active":false}
						"""))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.active").value(false));
		mockMvc.perform(get("/api/items").with(httpBasic("student@example.com", "password-123")))
			.andExpect(jsonPath("$", hasSize(0)));
		mockMvc.perform(get("/api/items?includeInactive=true")
				.with(httpBasic("student@example.com", "password-123")))
			.andExpect(jsonPath("$", hasSize(1)));
	}

	// ---- Inventory API ----

	@Test
	void inventoryAdjustmentAndListingEndpoints() throws Exception {
		var item = catalogService.createItem("Gluegun", null, null, null);
		var location = catalogService.createLocation("R1-C2", null);

		mockMvc.perform(post("/api/stock/adjustments").with(httpBasic("staff@example.com", "password-123"))
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"itemId":%d,"locationId":%d,"type":"NEW","quantity":5,"reason":"Initial stock"}
						""".formatted(item.getId(), location.getId())))
			.andExpect(status().isCreated())
			.andExpect(jsonPath("$.onHand").value(5))
			.andExpect(jsonPath("$.available").value(5))
			.andExpect(jsonPath("$.itemName").value("Gluegun"))
			.andExpect(jsonPath("$.locationCode").value("R1-C2"));

		mockMvc.perform(get("/api/stock").with(httpBasic("student@example.com", "password-123")))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$", hasSize(1)));

		mockMvc.perform(get("/api/stock/item/" + item.getId())
				.with(httpBasic("student@example.com", "password-123")))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$[0].onHand").value(5));

		mockMvc.perform(get("/api/stock/adjustments?itemId=" + item.getId())
				.with(httpBasic("staff@example.com", "password-123")))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$[0].performedByName").value("Staff User"))
			.andExpect(jsonPath("$[0].quantityDelta").value(5));

		mockMvc.perform(post("/api/stock/adjustments").with(httpBasic("student@example.com", "password-123"))
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"itemId":%d,"locationId":%d,"type":"BROKEN","quantity":1}
						""".formatted(item.getId(), location.getId())))
			.andExpect(status().isForbidden());

		mockMvc.perform(post("/api/stock/adjustments").with(httpBasic("staff@example.com", "password-123"))
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"itemId":%d,"locationId":%d,"type":"BROKEN","quantity":99}
						""".formatted(item.getId(), location.getId())))
			.andExpect(status().isConflict())
			.andExpect(jsonPath("$.detail", containsString("Only 5")));

		mockMvc.perform(post("/api/stock/adjustments").with(httpBasic("staff@example.com", "password-123"))
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"itemId":%d,"locationId":%d}
						""".formatted(item.getId(), location.getId())))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.errors.type").exists());
	}

	// ---- Lending API ----

	@Test
	void reservationApprovalAndFulfillmentFlow() throws Exception {
		var item = catalogService.createItem("Gluegun", null, null, null);
		var location = catalogService.createLocation("R1-C2", null);
		mockMvc.perform(post("/api/stock/adjustments").with(httpBasic("staff@example.com", "password-123"))
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"itemId":%d,"locationId":%d,"type":"NEW","quantity":5}
						""".formatted(item.getId(), location.getId())))
			.andExpect(status().isCreated());

		MvcResult created = mockMvc.perform(post("/api/reservations")
				.with(httpBasic("student@example.com", "password-123"))
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"itemId":%d,"quantity":2,"desiredFrom":"2027-01-10T08:00:00Z","desiredUntil":"2027-01-12T08:00:00Z"}
						""".formatted(item.getId())))
			.andExpect(status().isCreated())
			.andExpect(jsonPath("$.status").value("PENDING"))
			.andExpect(jsonPath("$.requesterName").value("Student User"))
			.andReturn();
		long reservationId = objectMapper.readTree(created.getResponse().getContentAsString()).get("id").asLong();

		mockMvc.perform(get("/api/reservations/mine").with(httpBasic("student@example.com", "password-123")))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$", hasSize(1)));

		mockMvc.perform(post("/api/reservations/" + reservationId + "/approve")
				.with(httpBasic("student@example.com", "password-123"))
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"locationId":%d}
						""".formatted(location.getId())))
			.andExpect(status().isForbidden());

		mockMvc.perform(get("/api/reservations").with(httpBasic("staff@example.com", "password-123")))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$", hasSize(1)))
			.andExpect(jsonPath("$[0].status").value("PENDING"));

		mockMvc.perform(post("/api/reservations/" + reservationId + "/approve")
				.with(httpBasic("staff@example.com", "password-123"))
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"locationId":%d}
						""".formatted(location.getId())))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.status").value("APPROVED"))
			.andExpect(jsonPath("$.locationCode").value("R1-C2"));

		mockMvc.perform(get("/api/stock/item/" + item.getId())
				.with(httpBasic("staff@example.com", "password-123")))
			.andExpect(jsonPath("$[0].reserved").value(2))
			.andExpect(jsonPath("$[0].available").value(3));

		MvcResult fulfilled = mockMvc.perform(post("/api/reservations/" + reservationId + "/fulfill")
				.with(httpBasic("staff@example.com", "password-123"))
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"dueAt":"2027-01-15T08:00:00Z"}
						"""))
			.andExpect(status().isCreated())
			.andExpect(jsonPath("$.status").value("ACTIVE"))
			.andExpect(jsonPath("$.lines", hasSize(1)))
			.andExpect(jsonPath("$.lines[0].quantity").value(2))
			.andReturn();
		long loanId = objectMapper.readTree(fulfilled.getResponse().getContentAsString()).get("id").asLong();

		mockMvc.perform(get("/api/loans/mine").with(httpBasic("student@example.com", "password-123")))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$", hasSize(1)))
			.andExpect(jsonPath("$[0].id").value(loanId));

		mockMvc.perform(get("/api/loans/" + loanId).with(httpBasic("other@example.com", "password-123")))
			.andExpect(status().isForbidden());

		mockMvc.perform(post("/api/loans/" + loanId + "/return")
				.with(httpBasic("staff@example.com", "password-123")))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.status").value("RETURNED"))
			.andExpect(jsonPath("$.overdue").value(false));

		mockMvc.perform(get("/api/stock/item/" + item.getId())
				.with(httpBasic("staff@example.com", "password-123")))
			.andExpect(jsonPath("$[0].onLoan").value(0))
			.andExpect(jsonPath("$[0].reserved").value(0))
			.andExpect(jsonPath("$[0].available").value(5));
	}

	@Test
	void staffCanCreateDirectLoanAndProcessPartialReturn() throws Exception {
		var item = catalogService.createItem("Gluegun", null, null, null);
		var location = catalogService.createLocation("R1-C2", null);
		mockMvc.perform(post("/api/stock/adjustments").with(httpBasic("staff@example.com", "password-123"))
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"itemId":%d,"locationId":%d,"type":"NEW","quantity":10}
						""".formatted(item.getId(), location.getId())))
			.andExpect(status().isCreated());

		MvcResult created = mockMvc.perform(post("/api/loans")
				.with(httpBasic("staff@example.com", "password-123"))
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"borrowerId":%d,"dueAt":"2027-02-01T08:00:00Z","notes":"Class project",
						 "lines":[{"itemId":%d,"locationId":%d,"quantity":4}]}
						""".formatted(student.getId(), item.getId(), location.getId())))
			.andExpect(status().isCreated())
			.andExpect(jsonPath("$.status").value("ACTIVE"))
			.andExpect(jsonPath("$.borrowerId").value(student.getId()))
			.andExpect(jsonPath("$.createdById").value(staff.getId()))
			.andReturn();
		JsonNode loan = objectMapper.readTree(created.getResponse().getContentAsString());
		long loanId = loan.get("id").asLong();
		long lineId = loan.get("lines").get(0).get("id").asLong();

		mockMvc.perform(post("/api/loans").with(httpBasic("student@example.com", "password-123"))
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"borrowerId":%d,"dueAt":"2027-02-01T08:00:00Z",
						 "lines":[{"itemId":%d,"locationId":%d,"quantity":1}]}
						""".formatted(student.getId(), item.getId(), location.getId())))
			.andExpect(status().isForbidden());

		mockMvc.perform(get("/api/loans/" + loanId).with(httpBasic("student@example.com", "password-123")))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.notes").value("Class project"));

		mockMvc.perform(post("/api/loans/" + loanId + "/lines/" + lineId + "/return")
				.with(httpBasic("staff@example.com", "password-123"))
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"quantity":1}
						"""))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.status").value("PARTIALLY_RETURNED"))
			.andExpect(jsonPath("$.lines[0].quantityReturned").value(1))
			.andExpect(jsonPath("$.lines[0].remaining").value(3));

		mockMvc.perform(get("/api/loans?scope=active").with(httpBasic("staff@example.com", "password-123")))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$", hasSize(1)));
		mockMvc.perform(get("/api/loans?scope=overdue").with(httpBasic("staff@example.com", "password-123")))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$", hasSize(0)));
		mockMvc.perform(get("/api/loans?scope=bogus").with(httpBasic("staff@example.com", "password-123")))
			.andExpect(status().isBadRequest());
	}

}
