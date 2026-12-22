package com.krm.ams.identity;

/**
 * Thrown when creating or updating a user would violate email or student ID uniqueness.
 */
public class DuplicateUserException extends RuntimeException {

	public DuplicateUserException(String message) {
		super(message);
	}

}
