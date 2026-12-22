package com.krm.ams.inventory;

/**
 * Reason category for a manual stock adjustment.
 */
public enum AdjustmentType {
	/** New stock added: increases on-hand quantity. */
	NEW,
	/** Broken or otherwise removed stock: decreases on-hand quantity. */
	BROKEN,
	/** Correction: signed quantity delta applied as given. */
	CORRECTION
}
