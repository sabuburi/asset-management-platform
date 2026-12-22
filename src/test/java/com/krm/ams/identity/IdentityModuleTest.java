package com.krm.ams.identity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@Transactional
class IdentityModuleTest {

	@Autowired
	private UserService userService;

	@Autowired
	private UserRepository userRepository;

	@Autowired
	private AmsUserDetailsService userDetailsService;

	@Autowired
	private PasswordEncoder passwordEncoder;

	@Test
	void createUserNormalizesEmailAndHashesPassword() {
		User user = userService.createUser("  Alice@Example.COM ", "s3cret-pass", " Alice Smith ", Role.STUDENT, "  12345 ");

		assertThat(user.getId()).isNotNull();
		assertThat(user.getEmail()).isEqualTo("alice@example.com");
		assertThat(user.getFullName()).isEqualTo("Alice Smith");
		assertThat(user.getStudentId()).isEqualTo("12345");
		assertThat(user.getPasswordHash()).isNotEqualTo("s3cret-pass");
		assertThat(passwordEncoder.matches("s3cret-pass", user.getPasswordHash())).isTrue();
		assertThat(user.getCreatedAt()).isNotNull();
		assertThat(user.getUpdatedAt()).isNotNull();
		assertThat(userRepository.findByEmailIgnoreCase("ALICE@example.com")).isPresent();
	}

	@Test
	void duplicateEmailIsRejected() {
		userService.createUser("bob@example.com", "password-1", "Bob", Role.STAFF, null);

		assertThatThrownBy(() -> userService.createUser("BOB@example.com", "password-2", "Other Bob", Role.STAFF, null))
			.isInstanceOf(DuplicateUserException.class);
	}

	@Test
	void duplicateStudentIdIsRejected() {
		userService.createUser("carol@example.com", "password-1", "Carol", Role.STUDENT, "S-001");

		assertThatThrownBy(() -> userService.createUser("dave@example.com", "password-2", "Dave", Role.STUDENT, "S-001"))
			.isInstanceOf(DuplicateUserException.class);
	}

	@Test
	void shortPasswordIsRejected() {
		assertThatThrownBy(() -> userService.createUser("eve@example.com", "short", "Eve", Role.STUDENT, null))
			.isInstanceOf(IllegalArgumentException.class);
	}

	@Test
	void blankStudentIdBecomesNull() {
		User first = userService.createUser("f1@example.com", "password-1", "F1", Role.STUDENT, "  ");
		User second = userService.createUser("f2@example.com", "password-2", "F2", Role.STUDENT, null);

		assertThat(first.getStudentId()).isNull();
		assertThat(second.getStudentId()).isNull();
	}

	@Test
	void userDetailsServiceLoadsRoleAndActiveFlag() {
		userService.createUser("grace@example.com", "password-1", "Grace", Role.STAFF, null);

		UserDetails details = userDetailsService.loadUserByUsername("GRACE@example.com");

		assertThat(details.getUsername()).isEqualTo("grace@example.com");
		assertThat(details.getAuthorities()).extracting("authority").containsExactly("ROLE_STAFF");
		assertThat(details.isEnabled()).isTrue();
	}

	@Test
	void inactiveUserIsReportedAsDisabled() {
		User user = userService.createUser("henry@example.com", "password-1", "Henry", Role.STUDENT, null);
		user.setActive(false);
		userRepository.saveAndFlush(user);

		UserDetails details = userDetailsService.loadUserByUsername("henry@example.com");

		assertThat(details.isEnabled()).isFalse();
	}

	@Test
	void unknownEmailThrowsUsernameNotFound() {
		assertThatThrownBy(() -> userDetailsService.loadUserByUsername("nobody@example.com"))
			.isInstanceOf(UsernameNotFoundException.class);
	}

}
