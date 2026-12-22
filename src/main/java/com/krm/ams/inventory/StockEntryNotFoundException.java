package com.krm.ams.inventory;

/**
 * Thrown when no stock entry exists for the requested item/location pair.
 */
public class StockEntryNotFoundException extends RuntimeException {

	public StockEntryNotFoundException(String message) {
		super(message);
	}

}
