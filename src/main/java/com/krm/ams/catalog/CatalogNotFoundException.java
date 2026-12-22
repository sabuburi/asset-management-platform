package com.krm.ams.catalog;

/**
 * Thrown when a referenced category, location or item does not exist.
 */
public class CatalogNotFoundException extends RuntimeException {

	public CatalogNotFoundException(String message) {
		super(message);
	}

}
