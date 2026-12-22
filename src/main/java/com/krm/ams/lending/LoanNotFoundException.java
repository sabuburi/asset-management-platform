package com.krm.ams.lending;

/**
 * Thrown when a referenced loan does not exist.
 */
public class LoanNotFoundException extends RuntimeException {

	public LoanNotFoundException(String message) {
		super(message);
	}

}
