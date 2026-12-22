package com.krm.ams.catalog;

/**
 * Thrown when creating or renaming a catalog entry would violate uniqueness
 * (category name, location code or item name).
 */
public class DuplicateCatalogEntryException extends RuntimeException {

	public DuplicateCatalogEntryException(String message) {
		super(message);
	}

}
