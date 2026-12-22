package com.krm.ams.identity.web;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.krm.ams.identity.Role;
import com.krm.ams.identity.UserService;

@Controller
public class UserPageController {

	private final UserService users;

	public UserPageController(UserService users) {
		this.users = users;
	}

	@GetMapping("/admin/users")
	@PreAuthorize("hasRole('ADMIN')")
	public String usersPage(Model model) {
		model.addAttribute("users", users.listUsers());
		model.addAttribute("roles", Role.values());
		return "admin/users";
	}

	@PostMapping("/admin/users")
	@PreAuthorize("hasRole('ADMIN')")
	public String createUser(@RequestParam String email, @RequestParam String password,
			@RequestParam String fullName, @RequestParam Role role,
			@RequestParam(required = false) String studentId, RedirectAttributes redirect) {
		try {
			users.createUser(email, password, fullName, role, studentId);
			redirect.addFlashAttribute("success", "User created.");
		}
		catch (RuntimeException ex) {
			redirect.addFlashAttribute("error", ex.getMessage());
		}
		return "redirect:/admin/users";
	}

}
