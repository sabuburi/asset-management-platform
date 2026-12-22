package com.krm.ams.lending;

/**
 * Input for a single line when creating a loan.
 */
public record LoanLineRequest(Long itemId, Long locationId, int quantity) {
}
