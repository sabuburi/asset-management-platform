package com.krm.ams.web;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import com.krm.ams.identity.Role;
import com.krm.ams.identity.UserService;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class WebShellTest {

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private UserService userService;

	@Test
	void homePageIsPublic() throws Exception {
		mockMvc.perform(get("/"))
			.andExpect(status().isOk())
			.andExpect(content().string(org.hamcrest.Matchers.containsString("Track equipment")))
			.andExpect(content().string(org.hamcrest.Matchers.containsString("Log in to continue")));
	}

	@Test
	void loginPageIsPublicAndRendersForm() throws Exception {
		mockMvc.perform(get("/login"))
			.andExpect(status().isOk())
			.andExpect(content().string(org.hamcrest.Matchers.containsString("name=\"username\"")))
			.andExpect(content().string(org.hamcrest.Matchers.containsString("name=\"password\"")));
	}

	@Test
	void healthEndpointIsPublic() throws Exception {
		mockMvc.perform(get("/api/health"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.status").value("UP"));
	}

	@Test
	void apiEndpointsRequireAuthentication() throws Exception {
		mockMvc.perform(get("/api/stock")).andExpect(status().isUnauthorized());
		mockMvc.perform(get("/api/me")).andExpect(status().isUnauthorized());
	}

	@Test
	void formLoginAuthenticatesAndRedirectsHome() throws Exception {
		userService.createUser("teacher@example.com", "password-123", "Teacher", Role.STAFF, null);

		mockMvc.perform(post("/login").with(csrf())
				.param("username", "TEACHER@example.com")
				.param("password", "password-123"))
			.andExpect(status().is3xxRedirection())
			.andExpect(redirectedUrl("/"));

		mockMvc.perform(post("/login").with(csrf())
				.param("username", "teacher@example.com")
				.param("password", "wrong-password"))
			.andExpect(status().is3xxRedirection())
			.andExpect(redirectedUrl("/login?error"));
	}

	@Test
	void loginPostRequiresCsrf() throws Exception {
		mockMvc.perform(post("/login").param("username", "a@b.c").param("password", "whatever"))
			.andExpect(status().isForbidden());
	}

	@Test
	@WithMockUser
	void unknownPageReturnsNotFoundStatus() throws Exception {
		mockMvc.perform(get("/this-page-does-not-exist"))
			.andExpect(status().isNotFound());
	}

	@Test
	void errorPageRendersNotFoundTemplate() throws Exception {
		mockMvc.perform(get("/error").accept(org.springframework.http.MediaType.TEXT_HTML)
				.requestAttr(jakarta.servlet.RequestDispatcher.ERROR_STATUS_CODE, 404))
			.andExpect(status().isNotFound())
			.andExpect(content().string(org.hamcrest.Matchers.containsString("Page not found")));
	}

	@Test
	void staffAreaRequiresStaffRole() throws Exception {
		mockMvc.perform(get("/staff/anything").with(user("student").roles("STUDENT")))
			.andExpect(status().isForbidden());
		mockMvc.perform(get("/admin/anything").with(user("student").roles("STUDENT")))
			.andExpect(status().isForbidden());
	}

	@Test
	void unauthenticatedWebRequestRedirectsToLogin() throws Exception {
		mockMvc.perform(get("/some/protected/page"))
			.andExpect(status().is3xxRedirection())
			.andExpect(redirectedUrl("/login"));
	}

}
