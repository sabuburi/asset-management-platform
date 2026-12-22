package com.krm.ams.lending;

/**
 * Thrown when a referenced reservation does not exist.
 */
public class ReservationNotFoundException extends RuntimeException {

	public ReservationNotFoundException(String message) {
		super(message);
	}

}
