package com.krm.ams.identity.web;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.krm.ams.identity.UserService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api")
public class UserApiController {

	private final UserService users;

	public UserApiController(UserService users) {
		this.users = users;
	}

	@GetMapping("/me")
	public UserResponse me(@AuthenticationPrincipal UserDetails principal) {
		return UserResponse.from(users.getByEmail(principal.getUsername()));
	}

	@GetMapping("/users")
	@PreAuthorize("hasRole('ADMIN')")
	public List<UserResponse> listUsers() {
		return users.listUsers().stream().map(UserResponse::from).toList();
	}

	@PostMapping("/users")
	@ResponseStatus(HttpStatus.CREATED)
	@PreAuthorize("hasRole('ADMIN')")
	public UserResponse createUser(@Valid @RequestBody CreateUserRequest request) {
		return UserResponse.from(users.createUser(request.email(), request.password(), request.fullName(),
				request.role(), request.studentId()));
	}

}
