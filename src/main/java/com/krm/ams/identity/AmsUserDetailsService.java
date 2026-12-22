package com.krm.ams.identity;

import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Bridges the platform's {@link User} accounts to Spring Security authentication.
 */
@Service
public class AmsUserDetailsService implements UserDetailsService {

	private final UserRepository users;

	public AmsUserDetailsService(UserRepository users) {
		this.users = users;
	}

	@Override
	@Transactional(readOnly = true)
	public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
		User user = users.findByEmailIgnoreCase(username)
			.orElseThrow(() -> new UsernameNotFoundException("No user found with email '" + username + "'"));
		return toUserDetails(user);
	}

	private UserDetails toUserDetails(User user) {
		return org.springframework.security.core.userdetails.User.withUsername(user.getEmail())
			.password(user.getPasswordHash())
			.roles(user.getRole().name())
			.disabled(!user.isActive())
			.build();
	}

}
