package com.krm.ams.inventory;

/**
 * Thrown when an operation would make available stock negative.
 */
public class InsufficientStockException extends RuntimeException {

	public InsufficientStockException(String message) {
		super(message);
	}

}
