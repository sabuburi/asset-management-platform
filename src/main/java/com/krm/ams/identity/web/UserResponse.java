package com.krm.ams.identity.web;

import java.time.Instant;

import com.krm.ams.identity.Role;
import com.krm.ams.identity.User;

public record UserResponse(Long id, String email, String fullName, Role role, String studentId, boolean active,
		Instant createdAt) {

	public static UserResponse from(User user) {
		return new UserResponse(user.getId(), user.getEmail(), user.getFullName(), user.getRole(),
				user.getStudentId(), user.isActive(), user.getCreatedAt());
	}

}
