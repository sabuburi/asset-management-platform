package com.krm.ams.identity;

import java.util.Locale;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Application-level user management: normalizes identifiers, hashes passwords
 * and enforces uniqueness rules.
 */
@Service
public class UserService {

	public static final int MIN_PASSWORD_LENGTH = 8;

	private final UserRepository users;
	private final PasswordEncoder passwordEncoder;

	public UserService(UserRepository users, PasswordEncoder passwordEncoder) {
		this.users = users;
		this.passwordEncoder = passwordEncoder;
	}

	@Transactional
	public User createUser(String email, String rawPassword, String fullName, Role role, String studentId) {
		if (rawPassword == null || rawPassword.length() < MIN_PASSWORD_LENGTH) {
			throw new IllegalArgumentException("Password must be at least " + MIN_PASSWORD_LENGTH + " characters");
		}
		String normalizedEmail = normalizeEmail(email);
		if (users.existsByEmailIgnoreCase(normalizedEmail)) {
			throw new DuplicateUserException("A user with email '" + normalizedEmail + "' already exists");
		}
		String normalizedStudentId = normalizeStudentId(studentId);
		if (normalizedStudentId != null && users.findByStudentId(normalizedStudentId).isPresent()) {
			throw new DuplicateUserException("A user with student ID '" + normalizedStudentId + "' already exists");
		}
		User user = new User(normalizedEmail, passwordEncoder.encode(rawPassword), fullName.trim(), role, normalizedStudentId);
		return users.save(user);
	}

	@Transactional(readOnly = true)
	public User getUser(Long id) {
		return users.findById(id).orElseThrow(() -> new UserNotFoundException("User " + id + " not found"));
	}

	@Transactional(readOnly = true)
	public User getByEmail(String email) {
		return users.findByEmailIgnoreCase(email)
			.orElseThrow(() -> new UserNotFoundException("User '" + email + "' not found"));
	}

	@Transactional(readOnly = true)
	public java.util.List<User> listUsers() {
		return users.findAllByOrderByEmailAsc();
	}

	private static String normalizeEmail(String email) {
		if (email == null || email.isBlank()) {
			throw new IllegalArgumentException("Email is required");
		}
		return email.trim().toLowerCase(Locale.ROOT);
	}

	private static String normalizeStudentId(String studentId) {
		if (studentId == null || studentId.isBlank()) {
			return null;
		}
		return studentId.trim();
	}

}
