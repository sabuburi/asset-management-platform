package com.krm.ams.identity;

/**
 * Thrown when a referenced user account does not exist.
 */
public class UserNotFoundException extends RuntimeException {

	public UserNotFoundException(String message) {
		super(message);
	}

}
